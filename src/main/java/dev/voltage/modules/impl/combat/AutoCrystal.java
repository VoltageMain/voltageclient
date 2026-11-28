package dev.voltage.modules.impl.combat;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.crystal.AutoCrystalTargeting;
import dev.voltage.modules.impl.combat.crystal.CrystalDamagePolicy;
import dev.voltage.modules.impl.combat.crystal.CrystalLethality;
import dev.voltage.modules.impl.combat.crystal.CrystalPlacementKind;
import dev.voltage.modules.impl.combat.crystal.CrystalPlacementResult;
import dev.voltage.modules.impl.combat.crystal.CrystalPlacementValidator;
import dev.voltage.modules.impl.combat.crystal.CrystalTargetDamage;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.combat.BlockSampleMode;
import dev.voltage.utils.combat.BoxUtils;
import dev.voltage.utils.combat.CrystalPlacement;
import dev.voltage.utils.combat.ElapsedTimer;
import dev.voltage.utils.combat.ExplosionDamage;
import dev.voltage.utils.combat.Packets;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.player.SlotSearchResult;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AutoCrystal — полный порт mio AutoCrystalModule.
 * <p>
 * Сохранена вся логика оригинала: асинхронный подбор опоры, damage-policy
 * (фейсплейс, летальность, анти-суицид, damage sync), экстраполяция цели,
 * лоу-хитбокс, 1.12, StrictDirection, BasePlace с добиванием опоры,
 * sequential/instant подрыв по пакету спавна, Weakness/Factor, AutoSwap
 * (Normal/Silent + Alternative), SwapBack/StrictTiming/SwapPenalty,
 * паузы (майнинг/еда/мендинг/якорь) и рендер с фейдом и уроном.
 */
public final class AutoCrystal extends Module {
   public static AutoCrystal INSTANCE;

   private static final int AIM_PRIORITY = 6;
   private static final EquipmentSlot[] ARMOR_SLOTS = {
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };
   private static final ExecutorService CALCULATION_EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
      Thread thread = new Thread(runnable, "voltage-autocrystal");
      thread.setDaemon(true);
      return thread;
   });

   private final Minecraft mc = Minecraft.getInstance();

   // ------------------------------------------------------------------- place
   public final BooleanSetting placeSetting = this.setting(new BooleanSetting("Place", "Place", true));
   public final SliderSetting placeDelaySetting = this.setting(
      new SliderSetting("Delay", "Place", 0.0, 0.0, 1000.0, 1.0).visibleWhen(this.placeSetting::get)
   );
   public final SliderSetting placeRangeSetting = this.setting(
      new SliderSetting("Range", "Place", 6.0, 0.0, 6.0, 0.1).visibleWhen(this.placeSetting::get)
   );
   public final SliderSetting placeWallRangeSetting = this.setting(
      new SliderSetting("WallRange", "Place", 6.0, 0.0, 6.0, 0.1).visibleWhen(this.placeSetting::get)
   );
   public final SliderSetting minPlaceDamageSetting = this.setting(
      new SliderSetting("MinDamage", "Place", 6.0, 0.1, 20.1, 0.1).visibleWhen(this.placeSetting::get)
   );
   public final SliderSetting maxPlaceSelfDamageSetting = this.setting(
      new SliderSetting("MaxSelfDamage", "Place", 12.0, 0.0, 20.0, 0.1).visibleWhen(this.placeSetting::get)
   );
   public final SliderSetting placeDamageRatioSetting = this.setting(
      new SliderSetting("DamageRatio", "Place", 1.0, 0.5, 2.0, 0.05).visibleWhen(this.placeSetting::get)
   );
   public final ModeSetting sequentialSetting = this.setting(
      new ModeSetting("Sequential", "Place", "Strict", "None", "Strict", "Strong").visibleWhen(this.placeSetting::get)
   );
   public final BooleanSetting requireUpperAirSetting = this.setting(
      new BooleanSetting("1.12", "Place", false).visibleWhen(this.placeSetting::get)
   );
   public final BooleanSetting strictDirectionSetting = this.setting(
      new BooleanSetting("StrictDirection", "Place", false).visibleWhen(this.placeSetting::get)
   );
   public final BooleanSetting lowerHitBoxSetting = this.setting(
      new BooleanSetting("LowerHitBox", "Place", false).visibleWhen(this.placeSetting::get)
   );
   public final BooleanSetting mineIgnoreSetting = this.setting(
      new BooleanSetting("MineIgnore", "Place", true).visibleWhen(this.placeSetting::get)
   );
   public final BooleanSetting alwaysIgnoreMiningSetting = this.setting(
      new BooleanSetting("Always", "Place", false).visibleWhen(() -> this.placeSetting.get() && this.mineIgnoreSetting.get())
   );
   public final SliderSetting miningIgnoreThresholdSetting = this.setting(
      new SliderSetting("Threshold", "Place", 1.0, 1.0, 5.0, 1.0).visibleWhen(() -> this.placeSetting.get() && this.mineIgnoreSetting.get())
   );
   public final BooleanSetting basePlaceSetting = this.setting(new BooleanSetting("BasePlace", "Place", false));
   public final SliderSetting basePlaceDelaySetting = this.setting(
      new SliderSetting("Delay", "Base", 500.0, 0.0, 1000.0, 1.0).visibleWhen(this.basePlaceSetting::get)
   );
   public final BooleanSetting basePlaceAirSetting = this.setting(
      new BooleanSetting("Air", "Base", false).visibleWhen(this.basePlaceSetting::get)
   );

   // ------------------------------------------------------------------- break
   public final BooleanSetting breakSetting = this.setting(new BooleanSetting("Break", "Break", true));
   public final SliderSetting breakDelaySetting = this.setting(
      new SliderSetting("Delay", "Break", 0.0, 0.0, 1000.0, 1.0).visibleWhen(this.breakSetting::get)
   );
   public final SliderSetting attackFactorSetting = this.setting(
      new SliderSetting("Factor", "Break", 1.0, 1.0, 5.0, 1.0).visibleWhen(this.breakSetting::get)
   );
   public final SliderSetting breakRangeSetting = this.setting(
      new SliderSetting("Range", "Break", 6.0, 0.0, 6.0, 0.1).visibleWhen(this.breakSetting::get)
   );
   public final SliderSetting breakWallRangeSetting = this.setting(
      new SliderSetting("WallRange", "Break", 6.0, 0.0, 6.0, 0.1).visibleWhen(this.breakSetting::get)
   );
   public final SliderSetting minBreakDamageSetting = this.setting(
      new SliderSetting("MinDamage", "Break", 3.0, 0.1, 20.0, 0.1).visibleWhen(this.breakSetting::get)
   );
   public final SliderSetting maxBreakSelfDamageSetting = this.setting(
      new SliderSetting("MaxSelfDamage", "Break", 8.0, 0.0, 20.0, 0.1).visibleWhen(this.breakSetting::get)
   );
   public final BooleanSetting antiSuicideSetting = this.setting(
      new BooleanSetting("AntiSuicide", "Break", true).visibleWhen(this.breakSetting::get)
   );
   public final ModeSetting instantSetting = this.setting(
      new ModeSetting("Instant", "Break", "Always", "Always", "Strict", "None").visibleWhen(this.breakSetting::get)
   );
   public final BooleanSetting awaitSetting = this.setting(
      new BooleanSetting("Await", "Break", true).visibleWhen(() -> this.breakSetting.get() && !this.instantSetting.is("None"))
   );
   public final SliderSetting ticksExistedSetting = this.setting(
      new SliderSetting("TicksExisted", "Break", 2.0, 0.0, 40.0, 1.0).visibleWhen(() -> this.breakSetting.get() && !this.instantSetting.is("Always"))
   );
   public final ModeSetting weaknessSetting = this.setting(
      new ModeSetting("Weakness", "Break", "None", "None", "Normal", "Silent").visibleWhen(this.breakSetting::get)
   );

   // ---------------------------------------------------------------- rotate
   public final BooleanSetting rotateSetting = this.setting(new BooleanSetting("Rotate", "Rotation", false));
   public final BooleanSetting rotatePlaceSetting = this.setting(
      new BooleanSetting("Place", "Rotation", true).visibleWhen(this.rotateSetting::get)
   );
   public final BooleanSetting rotateBreakSetting = this.setting(
      new BooleanSetting("Break", "Rotation", true).visibleWhen(this.rotateSetting::get)
   );

   // --------------------------------------------------------------- faceplace
   public final BooleanSetting facePlaceSetting = this.setting(new BooleanSetting("FacePlace", "FacePlace", false));
   public final SliderSetting facePlaceHealthSetting = this.setting(
      new SliderSetting("Health", "FacePlace", 4.0, 0.0, 36.0, 0.5).visibleWhen(this.facePlaceSetting::get)
   );
   public final SliderSetting facePlaceArmorThresholdSetting = this.setting(
      new SliderSetting("ArmorThreshold", "FacePlace", 10.0, 0.0, 100.0, 1.0).visibleWhen(this.facePlaceSetting::get)
   );
   public final BooleanSetting facePlaceShieldBreakerSetting = this.setting(
      new BooleanSetting("ShieldBreaker", "FacePlace", false).visibleWhen(this.facePlaceSetting::get)
   );
   public final BooleanSetting damageSyncSetting = this.setting(
      new BooleanSetting("DamageSync", "FacePlace", false).visibleWhen(this.facePlaceSetting::get)
   );

   // -------------------------------------------------------------- prediction
   public final BooleanSetting predictionSetting = this.setting(new BooleanSetting("Extrapolation", "Prediction", true));
   public final SliderSetting predictionTicksSetting = this.setting(
      new SliderSetting("Ticks", "Prediction", 4.0, 1.0, 8.0, 1.0).visibleWhen(this.predictionSetting::get)
   );
   public final BooleanSetting drawPredictionSetting = this.setting(
      new BooleanSetting("Draw", "Prediction", false).visibleWhen(this.predictionSetting::get)
   );

   // ------------------------------------------------------------------ render
   public final BooleanSetting renderSetting = this.setting(new BooleanSetting("Render", "Render", true));
   public final ColorSetting fillSetting = this.setting(
      new ColorSetting("Fill", "Render", ColorUtil.rgba(90, 140, 255, 55)).visibleWhen(this.renderSetting::get)
   );
   public final ColorSetting outlineSetting = this.setting(
      new ColorSetting("Outline", "Render", ColorUtil.rgba(90, 140, 255, 190)).visibleWhen(this.renderSetting::get)
   );
   public final SliderSetting lineWidthSetting = this.setting(
      new SliderSetting("LineWidth", "Render", 1.0, 0.1, 3.0, 0.05).visibleWhen(this.renderSetting::get)
   );
   public final BooleanSetting renderDamageSetting = this.setting(
      new BooleanSetting("Damage", "Render", false).visibleWhen(this.renderSetting::get)
   );
   public final BooleanSetting fadeSetting = this.setting(
      new BooleanSetting("Fade", "Render", true).visibleWhen(this.renderSetting::get)
   );
   public final BooleanSetting multiFadeSetting = this.setting(
      new BooleanSetting("MultiFade", "Render", false).visibleWhen(() -> this.renderSetting.get() && this.fadeSetting.get())
   );
   public final SliderSetting fadeTimeSetting = this.setting(
      new SliderSetting("FadeTime", "Render", 1.0, 0.1, 1.5, 0.05).visibleWhen(() -> this.renderSetting.get() && this.fadeSetting.get())
   );

   // ------------------------------------------------------------------- pause
   public final BooleanSetting pauseMiningSetting = this.setting(new BooleanSetting("Mining", "Pause", false));
   public final BooleanSetting pauseEatingSetting = this.setting(new BooleanSetting("Eating", "Pause", false));
   public final BooleanSetting pauseMendingSetting = this.setting(new BooleanSetting("Mending", "Pause", false));

   // --------------------------------------------------------------- targeting
   public final BooleanSetting bossesSetting = this.setting(new BooleanSetting("Bosses", "Targeting", false));
   public final SliderSetting targetRangeSetting = this.setting(new SliderSetting("TargetRange", "Targeting", 12.0, 1.0, 16.0, 0.5));
   public final SliderSetting crystalRangeSetting = this.setting(new SliderSetting("CrystalRange", "Targeting", 8.0, 0.1, 12.0, 0.1));
   public final BooleanSetting antiFriendKillSetting = this.setting(new BooleanSetting("AntiFriendKill", "Targeting", false));
   public final BooleanSetting antiQuiverSetting = this.setting(new BooleanSetting("AntiQuiver", "Targeting", false));
   public final BooleanSetting ignoreNakedsSetting = this.setting(new BooleanSetting("IgnoreNakeds", "Targeting", false));
   public final BooleanSetting assumeBestArmorSetting = this.setting(new BooleanSetting("AssumeBestArmor", "Targeting", false));
   public final BooleanSetting forceSuicideSetting = this.setting(new BooleanSetting("ForceSuicide", "Targeting", false));
   public final BooleanSetting forceSuicideNoArmorSetting = this.setting(
      new BooleanSetting("NoArmor", "Targeting", false).visibleWhen(() -> this.forceSuicideSetting.get() && this.targetingSettingsVisible())
   );
   public final BooleanSetting assumeInvincibilitySetting = this.setting(new BooleanSetting("AssumeInvincibility", "Targeting", false));
   public final BooleanSetting assumeSelfInvincibilitySetting = this.setting(
      new BooleanSetting("Self", "Invincibility", true).visibleWhen(this.assumeInvincibilitySetting::get)
   );
   public final SliderSetting invincibilityTimeoutSetting = this.setting(
      new SliderSetting("Timeout", "Invincibility", 0.0, 0.0, 4.0, 0.1).visibleWhen(this.assumeInvincibilitySetting::get)
   );

   // -------------------------------------------------------------------- misc
   public final ModeSetting autoSwapSetting = this.setting(new ModeSetting("AutoSwap", "Misc", "None", "None", "Normal", "Silent"));
   public final ModeSetting silentSetting = this.setting(
      new ModeSetting("Silent", "Misc", "Normal", "Normal", "Alternative").visibleWhen(() -> this.autoSwapSetting.is("Silent"))
   );
   public final BooleanSetting swapBackSetting = this.setting(
      new BooleanSetting("SwapBack", "Misc", true).visibleWhen(() -> this.autoSwapSetting.is("Normal"))
   );
   public final BooleanSetting strictTimingSetting = this.setting(
      new BooleanSetting("StrictTiming", "Misc", false)
         .visibleWhen(() -> this.autoSwapSetting.is("Silent") && this.silentSetting.is("Alternative"))
   );
   public final SliderSetting swapDelaySetting = this.setting(
      new SliderSetting("SwapDelay", "Misc", 0.0, 0.0, 10.0, 0.5).visibleWhen(() -> this.autoSwapSetting.is("Normal"))
   );
   public final SliderSetting swapPenaltySetting = this.setting(new SliderSetting("SwapPenalty", "Misc", 0.0, 0.0, 10.0, 0.5));
   public final BooleanSetting multipointSetting = this.setting(new BooleanSetting("Multipoint", "Misc", false));

   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderPipeline LINE_PIPE = glowPipeline("autocrystal_line", NO_DEPTH);
   private static final RenderPipeline FILL_PIPE = glowPipeline("autocrystal_fill", NO_DEPTH);
   private static final RenderType LINE_TYPE = dummyType("autocrystal_line", LINE_PIPE);
   private static final RenderType FILL_TYPE = dummyType("autocrystal_fill", FILL_PIPE);

   private final AutoCrystalTargeting targeting = new AutoCrystalTargeting(this);
   private final ElapsedTimer crystalHoldingTimer = new ElapsedTimer();
   public final AtomicReference<CrystalPlacementResult> placementData = new AtomicReference<>();
   private final AtomicReference<Vec3> rotationTarget = new AtomicReference<>();
   private final AtomicBoolean placementGate = new AtomicBoolean();
   private final ElapsedTimer rotationTimer = new ElapsedTimer();
   private final ElapsedTimer placeTimer = new ElapsedTimer();
   private final ElapsedTimer breakTimer = new ElapsedTimer();
   private final ElapsedTimer swapDelayTimer = new ElapsedTimer();
   private final ElapsedTimer swapPenaltyTimer = new ElapsedTimer();
   private final ElapsedTimer sequentialPlacementTimer = new ElapsedTimer();
   private final ElapsedTimer attackRetryTimer = new ElapsedTimer();
   private final ElapsedTimer basePlaceTimer = new ElapsedTimer();
   private final LinkedList<Long> placementTimes = new LinkedList<>();
   private final List<Integer> predictedAttackIds = Collections.synchronizedList(new ArrayList<>());
   private volatile Set<BlockPos> ignoredBlocks = Set.of();
   private final List<RenderBox> renderBoxes = new ArrayList<>();
   private final Set<BlockPos> ownBases = new HashSet<>();
   private CompletableFuture<CrystalPlacementResult> calculationFuture;

   private volatile BlockPos lastPlacedBase;
   private volatile BlockPos lastAttackedBase;
   private volatile BlockPos lastForcedBase;
   private volatile boolean spawnFollowupQueued;
   private volatile boolean breakRotationRequested;
   public volatile boolean obsidianDropNearTarget;
   public volatile boolean quiverThreatActive;
   public volatile float selectedDamage;
   public volatile LivingEntity target;
   public LivingEntity previousTarget;
   private Vec3 eyePosition;
   private int lastAttackedCrystalId = -1;
   private int attackRetries;
   private int ignoredSlotChanges;
   private int restoreSlot = -1;
   private int lastSelectedSlot = -1;
   private BlockPos previousPlacement;
   private boolean skip;
   private boolean auraHasAttackTarget;
   private long lastInteractionMillis;

   public AutoCrystal() {
      super("AutoCrystal", "Автокристалл: установка, опора и подрыв кристаллов (полный порт mio)", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   private boolean targetingSettingsVisible() {
      return true;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      this.updateEyePosition();
      this.lastAttackedCrystalId = -1;
      this.previousTarget = this.target;
      this.target = null;
      this.lastPlacedBase = null;
      this.placementData.set(null);
      this.selectedDamage = 0.0F;
      if (this.calculationFuture != null) {
         try {
            this.calculationFuture.complete(null);
         } catch (CancellationException ignored) {
         }
      }

      this.swapDelayTimer.reset();
      this.basePlaceTimer.clear();
      this.restoreSlot = -1;
      this.skip = false;
      this.placementGate.set(false);
      this.renderBoxes.clear();
      this.ownBases.clear();
      this.ignoredBlocks = Set.of();
      this.predictedAttackIds.clear();
      this.lastSelectedSlot = this.mc.player == null ? -1 : this.mc.player.getInventory().getSelectedSlot();
      Packets.resetSequence();
   }

   @Override
   protected void onDisable() {
      this.restoreSelectedSlot();
      if (this.calculationFuture != null) {
         this.calculationFuture.complete(null);
      }

      this.renderBoxes.clear();
      this.placementData.set(null);
      this.rotationTarget.set(null);
      RotationStorage storage = RotationStorage.instance;
      if (storage.isRotating() && storage.currentPriority() <= AIM_PRIORITY) {
         storage.stopRotation();
      }

      super.onDisable();
   }

   // ==================================================================== тик

   @Override
   public void onClientTickStart() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         this.placementData.set(null);
         return;
      }

      this.tickSlotPenalty();
      this.breakRotationRequested = false;
      this.lastAttackedBase = null;
      this.updateEyePosition();
      this.updateIgnoredBlocks();
      this.updateCalculation();
      this.updateQuiverThreat();

      if (!this.shouldPause()) {
         this.runBreakCycle();
         if (this.placeTimer.hasElapsed(this.placeDelaySetting.get().longValue())) {
            this.runPlacementCycle();
         }

         this.requestRotation();
      }

      this.refreshTargeting();
   }

   private void tickSlotPenalty() {
      if (this.mc.player == null) {
         return;
      }

      int selected = this.mc.player.getInventory().getSelectedSlot();
      if (this.lastSelectedSlot != -1 && selected != this.lastSelectedSlot) {
         if (this.ignoredSlotChanges > 0) {
            this.ignoredSlotChanges--;
         } else {
            this.swapPenaltyTimer.reset();
            this.swapDelayTimer.reset();
         }
      }

      this.lastSelectedSlot = selected;
   }

   private void refreshTargeting() {
      this.targeting.refresh();
      this.auraHasAttackTarget = false;
      this.spawnFollowupQueued = false;

      if (this.forceSuicideSetting.get() && this.forceSuicideNoArmorSetting.get()) {
         this.throwUnboundArmor();
      }

      LivingEntity proximityTarget = this.targeting.findProximityTarget();
      this.obsidianDropNearTarget = proximityTarget != null && this.targeting.hasObsidianDropNear(proximityTarget);
   }

   private void updateCalculation() {
      if (this.calculationFuture != null && this.calculationFuture.isDone()) {
         try {
            CrystalPlacementResult calculated = this.calculationFuture.get();
            if (calculated == null) {
               this.placementData.set(null);
               this.selectedDamage = 0.0F;
            } else {
               this.placementData.set(calculated);
               this.selectedDamage = (float)calculated.damage();
               this.target = calculated.target();
            }
         } catch (InterruptedException | ExecutionException failure) {
            this.placementData.set(null);
         }
      }

      if (!this.prepareCalculation()) {
         return;
      }

      if (this.calculationFuture == null || this.calculationFuture.isDone() || this.calculationFuture.isCancelled()) {
         this.clearInvalidTarget();
         List<LivingEntity> targets = this.targeting.snapshot();
         CompletableFuture<CrystalPlacementResult> scheduled = CompletableFuture.supplyAsync(() -> {
            try {
               return this.calculatePlacement(targets);
            } catch (Throwable failure) {
               return null;
            }
         }, CALCULATION_EXECUTOR);
         this.calculationFuture = scheduled.completeOnTimeout(null, 750L, TimeUnit.MILLISECONDS).exceptionally(failure -> null);
      }

      synchronized (this.predictedAttackIds) {
         if (this.mc.level != null) {
            for (Integer predictedId : this.predictedAttackIds) {
               Entity entity = this.mc.level.getEntity(predictedId);
               if (entity instanceof EndCrystal crystal) {
                  this.ownBases.add(crystal.blockPosition().below());
               }
            }

            this.predictedAttackIds.removeIf(predictedId -> this.mc.level.getEntity(predictedId) != null);
         }
      }
   }

   private boolean prepareCalculation() {
      if (this.mc.player == null) {
         return false;
      }

      boolean holdingShulker = this.mc.player.getMainHandItem().is(Items.SHULKER_BOX)
         || this.mc.player.getOffhandItem().is(Items.SHULKER_BOX);
      if (holdingShulker) {
         this.crystalHoldingTimer.reset();
         return false;
      }

      if (this.calculationFuture != null && !this.calculationFuture.isDone()) {
         this.completeCalculation();
      }

      return true;
   }

   public void completeCalculation() {
      CompletableFuture<CrystalPlacementResult> pending = this.calculationFuture;
      if (pending != null && !pending.isDone() && !pending.isCancelled()) {
         pending.complete(null);
      }
   }

   private void updateEyePosition() {
      if (this.mc.player != null) {
         this.eyePosition = this.mc.player.getEyePosition();
      }
   }

   private void clearInvalidTarget() {
      if (this.isInvalidTarget(this.target)) {
         this.target = null;
      }
   }

   // ============================================================== вычисление

   private CrystalPlacementResult calculatePlacement(List<LivingEntity> targets) {
      float selectedCrystalRange = this.shouldIgnoreMiningBlock() ? 999.0F : this.breakRangeSetting.get().floatValue();
      boolean ignoreMiningBlock = this.shouldIgnoreMiningBlock();
      Vec3 eye = this.eyePosition;
      if (eye == null) {
         return null;
      }

      CrystalPlacementResult currentPlacement = this.placementData.get();
      CrystalTargetDamage currentTargetDamage = null;
      CrystalPlacementResult bestPlacement = null;

      CrystalPlacementValidator validator = new CrystalPlacementValidator()
         .requireUpperAir(this.requireUpperAirSetting.get())
         .lowerHitbox(this.lowerHitBoxSetting.get())
         .expandMovingPlayers(!ignoreMiningBlock)
         .ignoreBaseBlock(this.basePlaceSetting.get())
         .ignoreYoungItems(ignoreMiningBlock)
         .predictionTicks(this.predictionSetting.get() ? this.predictionTicksSetting.get().intValue() : 0)
         .ignoredCrystalRange(selectedCrystalRange);

      if (currentPlacement != null && validator.canPlace(currentPlacement.base())) {
         boolean currentHasBase = CrystalPlacement.isBedrockOrObsidian(currentPlacement.base());
         currentTargetDamage = CrystalTargetDamage.calculateForBase(this, currentPlacement.base(), currentHasBase, targets);
      }

      float range = this.placeRangeSetting.get().floatValue();
      int radius = (int)Math.ceil(range);

      for (int offsetX = -radius; offsetX <= radius; offsetX++) {
         for (int offsetY = -radius; offsetY <= radius; offsetY++) {
            for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
               Vec3 scan = eye.add(offsetX, offsetY, offsetZ);
               BlockPos base = BlockPos.containing(scan);
               boolean hasCrystalBase = CrystalPlacement.isBedrockOrObsidian(base);
               if (bestPlacement != null && bestPlacement.kind() != CrystalPlacementKind.OBSIDIAN && !hasCrystalBase) {
                  continue;
               }

               double distance = eye.distanceTo(Vec3.atCenterOf(base));
               if (distance > range || distance > selectedCrystalRange || !validator.canPlace(base)) {
                  continue;
               }

               boolean visible = true;
               if (this.placeWallRangeSetting.get() < this.placeRangeSetting.get()) {
                  BlockSampleMode mode = this.multipointSetting.get() ? BlockSampleMode.X8 : BlockSampleMode.FAST;
                  visible = CrystalPlacement.canSeeAny(eye, mode.sampleBlock(base));
               }

               if (!visible && distance > this.placeWallRangeSetting.get()) {
                  continue;
               }

               if (this.strictDirectionSetting.get() && CrystalPlacement.getStrictDirections(base).isEmpty()) {
                  continue;
               }

               Vec3 explosionPosition = new Vec3(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
               AABB selfBounds = this.mc.player.getBoundingBox();
               double selfDamage = ExplosionDamage.explosion(
                  explosionPosition, this.mc.player, selfBounds, 6.0, true, this.ignoredBlocks, base
               );
               CrystalTargetDamage candidateTargetDamage = CrystalTargetDamage.calculateForBase(this, base, hasCrystalBase, targets);
               if (candidateTargetDamage == null) {
                  continue;
               }

               if (CrystalDamagePolicy.PLACE.shouldRejectDamage(
                  candidateTargetDamage.target(), selfDamage, candidateTargetDamage.damage(), candidateTargetDamage.lethality()
               )) {
                  continue;
               }

               CrystalPlacementKind kind = CrystalPlacementKind.NONE;
               if (currentTargetDamage != null
                  && !currentPlacement.base().equals(base)
                  && (double)Math.round(currentTargetDamage.damage()) >= candidateTargetDamage.damage()) {
                  continue;
               }

               if (!visible && distance > this.placeWallRangeSetting.get()) {
                  kind = CrystalPlacementKind.RAYTRACE;
               }

               if (this.basePlaceSetting.get() && !hasCrystalBase) {
                  AABB targetBoundsUnion = this.getTargetBounds(candidateTargetDamage.target()).minmax(candidateTargetDamage.target().getBoundingBox());
                  if (targetBoundsUnion.intersects(new AABB(base))
                     || !CrystalPlacement.canPlaceAt(base, false)
                     || !this.basePlaceAirSetting.get() && CrystalPlacement.findSupportDirection(base, false) == null) {
                     continue;
                  }

                  kind = CrystalPlacementKind.OBSIDIAN;
               }

               if (!(this.target instanceof Player)) {
                  kind = CrystalPlacementKind.NON_PLAYER;
               }

               CrystalPlacementResult result = new CrystalPlacementResult(base, candidateTargetDamage.target(), candidateTargetDamage.damage(), kind);
               bestPlacement = result.selectBetterPlacement(bestPlacement);
            }
         }
      }

      return bestPlacement;
   }

   // ================================================================ помещение

   private void runPlacementCycle() {
      if (!this.shouldIgnoreMiningBlock()) {
         this.placementGate.set(false);
      }

      if (!this.placeSetting.get() || this.isSwapPenaltyActive() || this.placementGate.get() || this.mc.player == null) {
         return;
      }

      boolean crystalInOffhand = this.mc.player.getOffhandItem().is(Items.END_CRYSTAL);
      boolean holdingCrystal = this.mc.player.getMainHandItem().is(Items.END_CRYSTAL) || crystalInOffhand;
      boolean missingTarget = this.target == null;

      if (this.damageSyncSetting.get() || this.obsidianDropNearTarget || this.quiverThreatActive || missingTarget) {
         float damage = this.selectedDamage;
         if (missingTarget || damage < this.minPlaceDamageSetting.get().floatValue()) {
            if ((missingTarget || damage < 5.0F) && !this.placeTimer.hasElapsed(this.getTickDurationMillis())) {
               return;
            }
         }
      }

      CrystalPlacementResult selectedPlacement = this.placementData.get();
      if (selectedPlacement == null) {
         this.restoreSelectedSlot();
         return;
      }

      BlockPos base = selectedPlacement.base();
      if (base == null || this.target == null) {
         this.restoreSelectedSlot();
         return;
      }

      double minimumDamage = CrystalDamagePolicy.PLACE.getMinimumDamage(this.target);
      Vec3 explosionPosition = new Vec3(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
      AABB predictedBounds = this.getTargetBounds(this.target);
      double targetDamage = ExplosionDamage.explosion(
         explosionPosition, this.target, predictedBounds, 6.0, true, this.ignoredBlocks, base
      );
      if (this.predictionSetting.get() && targetDamage > 2.0 && targetDamage < minimumDamage) {
         double currentDamage = this.calculateExplosionDamage(base, this.target, BoxUtils.getInterpolationBounds(this.target), true);
         targetDamage = Math.max(targetDamage, currentDamage);
      }

      if (targetDamage < minimumDamage) {
         this.restoreSelectedSlot();
         return;
      }

      if (!CrystalPlacement.isBedrockOrObsidian(base)) {
         if (selectedPlacement.kind() == CrystalPlacementKind.OBSIDIAN && this.basePlaceSetting.get()) {
            this.runForcedPlacement(base);
         }

         return;
      }

      if (this.isSequentialBlocked(base)) {
         return;
      }

      int originalSlot = -1;
      int crystalSlot = this.hotbarSlot(Items.END_CRYSTAL);
      if (this.mc.player.isUsingItem() && this.mc.player.getUseItem().is(Items.FLINT_AND_STEEL)
         && this.mc.level.getBlockState(base.above()).is(Blocks.FIRE)) {
         Packets.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
            base.above(),
            Direction.UP
         ));
         Packets.send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
            net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
            base.above(),
            Direction.UP
         ));
         return;
      }

      boolean alternativeSwap = this.isSilentSwap() && this.silentSetting.is("Alternative");
      boolean alternativeSlotSearch = false;
      boolean miningSwapReset = false;
      if (alternativeSwap && this.skip) {
         this.skip = false;
         return;
      }

      if (alternativeSwap && crystalSlot == -1) {
         crystalSlot = this.menuSlot(Items.END_CRYSTAL);
      }

      if (!this.autoSwapSetting.is("None") && !holdingCrystal && !this.isSwapDelayActive() && crystalSlot != -1) {
         originalSlot = this.mc.player.getInventory().getSelectedSlot();
         if (alternativeSwap) {
            this.swapIntoSelectedSlot(crystalSlot);
            alternativeSlotSearch = true;
            this.placementGate.set(miningSwapReset);
         } else if (this.autoSwapSetting.is("Silent")) {
            this.ignoreNextSlotChange();
            this.restoreSlot = originalSlot;
            Packets.selectSlot(crystalSlot);
         } else {
            if (this.autoSwapSetting.is("Normal")) {
               this.restoreSlot = originalSlot;
               HotbarUtil.switchTo(crystalSlot);
            }
         }
      }

      holdingCrystal = this.mc.player.getMainHandItem().is(Items.END_CRYSTAL) || this.mc.player.getOffhandItem().is(Items.END_CRYSTAL);
      if (!holdingCrystal && originalSlot == -1) {
         return;
      }

      this.placeCrystal(base, crystalInOffhand || this.mc.player.getOffhandItem().is(Items.END_CRYSTAL), targetDamage);

      if (!this.isSilentSwap() && !alternativeSlotSearch) {
         return;
      }

      if (originalSlot != -1) {
         if (alternativeSlotSearch) {
            this.swapIntoSelectedSlot(crystalSlot);
         } else if (this.autoSwapSetting.is("Silent")) {
            this.ignoreNextSlotChange();
            Packets.selectSlot(originalSlot);
         }
      }

      if (this.strictTimingSetting.get() || miningSwapReset || this.skip) {
         this.skip = !this.skip;
      }
   }

   private boolean isSequentialBlocked(BlockPos base) {
      if (this.sequentialSetting.is("None") || this.mc.level == null) {
         return false;
      }

      AABB area = new AABB(base).inflate(4.0);
      for (EndCrystal crystal : this.mc.level.getEntitiesOfClass(EndCrystal.class, area)) {
         if (!crystal.isAlive()) {
            continue;
         }

         BlockPos crystalBase = crystal.blockPosition().below();
         if (this.sequentialSetting.is("Strict")) {
            return true;
         }

         if (this.ownBases.contains(crystalBase) || this.ownBases.contains(base)) {
            return true;
         }
      }

      return false;
   }

   private void placeCrystal(BlockPos base, boolean offhand, double damage) {
      if (base == null || this.mc.level == null || this.mc.player == null) {
         return;
      }

      Direction direction = this.selectPlacementDirection(base);
      if (direction == null) {
         return;
      }

      if (this.lastAttackedBase != null && !base.equals(this.lastAttackedBase) && this.sequentialSetting.is("None")) {
         return;
      }

      Vec3 hitPoint = Vec3.atCenterOf(base).relative(direction, 0.5);
      Optional<Vec3> corner = BoxUtils.faceCorners(base, direction)
         .stream()
         .filter(point -> this.isPlacementHitVisible(point, base, direction))
         .min(Comparator.comparingDouble(point -> this.eyePosition == null ? 0.0 : this.eyePosition.distanceTo(point)));
      if (corner.isPresent()) {
         hitPoint = corner.get();
      }

      if (this.placeRangeSetting.get().doubleValue() == this.placeWallRangeSetting.get().doubleValue()) {
         if (direction.getAxis() == Direction.Axis.Y) {
            hitPoint = Vec3.atCenterOf(base).relative(direction, 0.5);
         } else {
            hitPoint = Vec3.atCenterOf(base).relative(direction, 0.5).add(0.0, 0.5, 0.0);
         }
      }

      if (this.rotatePlaceSetting.get() && this.rotateSetting.get() && !this.breakRotationRequested) {
         this.setRotationTarget(hitPoint);
      }

      InteractionHand hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
      Packets.useItemOn(hand, new BlockHitResult(hitPoint, direction, base, false));
      Packets.swing(hand);
      this.lastInteractionMillis = System.currentTimeMillis();
      this.lastPlacedBase = base;
      this.ownBases.add(base);
      if (this.renderSetting.get()) {
         this.renderBoxes.add(new RenderBox(base, System.currentTimeMillis(), (float)damage));
         while (this.renderBoxes.size() > 32) {
            this.renderBoxes.removeFirst();
         }
      }

      this.placeTimer.reset();
   }

   private Direction selectPlacementDirection(BlockPos base) {
      List<Direction> directions = CrystalPlacement.getStrictDirections(base);
      if (directions.isEmpty()) {
         directions = List.of(Direction.values());
      }

      return directions.stream()
         .filter(direction -> this.isPlacementFaceVisible(base, direction))
         .min(Comparator.comparingDouble(direction -> {
            if (this.eyePosition == null) {
               return 0.0;
            }

            return this.eyePosition.distanceTo(Vec3.atCenterOf(base).relative(direction, 0.5));
         }))
         .orElse(null);
   }

   private boolean isPlacementFaceVisible(BlockPos base, Direction direction) {
      if (this.placeRangeSetting.get().doubleValue() == this.placeWallRangeSetting.get().doubleValue()) {
         return true;
      }

      if (this.eyePosition == null) {
         return false;
      }

      double distance = this.eyePosition.distanceTo(Vec3.atCenterOf(base));
      if (distance < this.placeRangeSetting.get()) {
         return true;
      }

      return CrystalPlacement.canSeeAny(BlockModeHolder.X8_FACE.sampleFace(base, direction));
   }

   private boolean isPlacementHitVisible(Vec3 point, BlockPos base, Direction direction) {
      if (this.placeRangeSetting.get().doubleValue() == this.placeWallRangeSetting.get().doubleValue()) {
         return true;
      }

      if (this.eyePosition == null) {
         return false;
      }

      double distance = this.eyePosition.distanceTo(point);
      if (distance < this.placeWallRangeSetting.get()) {
         return true;
      }

      return CrystalPlacement.canSee(this.eyePosition, point, base, direction);
   }

   // ================================================================ подрыв

   private void runBreakCycle() {
      if (!this.breakSetting.get() || this.mc.level == null || this.mc.player == null) {
         return;
      }

      if (!this.breakTimer.hasElapsed(this.breakDelaySetting.get().longValue()) || this.isSwapPenaltyActive()) {
         return;
      }

      if (this.isPlayerInvulnerable(this.target)) {
         return;
      }

      if (!this.sequentialPlacementTimer.hasElapsed(120L) && !this.instantSetting.is("None") && this.awaitSetting.get()) {
         return;
      }

      EndCrystal bestCrystal = null;
      double bestDamage = -1337.0;
      BlockPos miningBlock = this.getMiningPos();
      if (!CrystalPlacement.canMineBlock(miningBlock)) {
         miningBlock = null;
      }

      for (Entity entity : this.mc.level.entitiesForRendering()) {
         if (!(entity instanceof EndCrystal crystal) || !this.canAttackCrystal(crystal)) {
            continue;
         }

         double targetDamage;
         if (this.skip) {
            targetDamage = this.target == null ? 0.0 : ExplosionDamage.crystal(crystal.position(), this.target, this.getTargetBounds(this.target));
         } else {
            BlockPos crystalBase = crystal.blockPosition().below();
            targetDamage = this.target == null
               ? 0.0
               : this.calculateExplosionDamage(crystalBase, this.target, this.getTargetBounds(this.target), false);
         }

         boolean recentPlacementIntersection = false;
         if (this.lastPlacedBase != null
            && !crystal.blockPosition().equals(this.lastPlacedBase.above())
            && crystal.getBoundingBox().intersects(new AABB(this.lastPlacedBase.above()))
            && !this.placeTimer.hasElapsed(200L)) {
            recentPlacementIntersection = true;
         }

         double selfDamage = ExplosionDamage.crystal(crystal.position(), this.mc.player, this.mc.player.getBoundingBox());
         CrystalLethality lethality = CrystalLethality.classifyLethality(this.target, targetDamage);
         if (recentPlacementIntersection) {
            lethality = CrystalLethality.INTERSECTION;
         }

         if (this.target == null) {
            continue;
         }

         boolean forced = this.forceSuicideSetting.get();
         boolean lethal = lethality.lethalDamage;
         if (targetDamage <= selfDamage && !forced && !lethal && !recentPlacementIntersection) {
            continue;
         }

         if (CrystalDamagePolicy.HIT.shouldRejectDamage(this.target, selfDamage, targetDamage, lethality)) {
            continue;
         }

         if (recentPlacementIntersection && bestCrystal == null && miningBlock == null) {
            bestCrystal = crystal;
         }

         if (targetDamage < CrystalDamagePolicy.HIT.getMinimumDamage(this.target) || !(targetDamage > bestDamage)) {
            continue;
         }

         bestDamage = targetDamage;
         bestCrystal = crystal;
      }

      if (bestCrystal != null) {
         this.attackCrystal(bestCrystal);
      }
   }

   public boolean canAttackCrystal(EndCrystal crystal) {
      if (this.target == null || this.mc.player == null) {
         return false;
      }

      int crystalAge = crystal.time;
      if (crystalAge < this.ticksExistedSetting.get().intValue() && !this.shouldIgnoreMiningBlock()) {
         return false;
      }

      if (crystal.isRemoved() || !crystal.isAlive()) {
         return false;
      }

      boolean visible = this.mc.player.hasLineOfSight(crystal);
      Vec3 position = crystal.position();
      double distance = this.mc.player.getEyePosition().distanceTo(position);
      double selectedRange = visible ? this.breakRangeSetting.get() : this.breakWallRangeSetting.get();
      return distance <= selectedRange;
   }

   private void attackCrystal(EndCrystal crystal) {
      int crystalId = crystal.getId();
      this.attackRetries = crystal.getId() == this.lastAttackedCrystalId
            && this.attackRetryTimer.hasElapsed(500L)
            && crystal.isAlive()
            && !crystal.isRemoved()
         ? ++this.attackRetries
         : 0;
      this.lastAttackedCrystalId = crystalId;
      if (this.attackRetries >= 5) {
         this.attackRetryTimer.reset();
      }

      if (this.attackEntity(crystalId, false)) {
         BlockPos crystalPosition = crystal.blockPosition();
         this.lastAttackedBase = crystalPosition.below();
         this.ownBases.add(this.lastAttackedBase);
         this.ownBases.remove(crystalPosition);
         this.sendFactorAttacks(crystalId);
         if (this.rotateBreakSetting.get() && this.rotateSetting.get()) {
            this.setRotationTarget(BoxUtils.getLowerQuarterCenter(crystal.getBoundingBox()));
            this.breakRotationRequested = true;
         }

         this.breakTimer.reset();
         this.basePlaceTimer.reset();
         this.sequentialPlacementTimer.reset();
         if (this.renderSetting.get()) {
            this.renderBoxes.add(new RenderBox(crystalPosition.below(), System.currentTimeMillis(), 0.0F));
         }
      }
   }

   private void sendFactorAttacks(int crystalId) {
      int factor = this.attackFactorSetting.get().intValue();
      for (int index = 1; index < factor; index++) {
         int predictedId = crystalId + index;
         Packets.attack(predictedId);
         Packets.swing(InteractionHand.MAIN_HAND);
         this.predictedAttackIds.add(predictedId);
      }
   }

   public boolean attackEntity(int entityId, boolean instantAttack) {
      if (this.mc.player == null || this.mc.level == null) {
         return false;
      }

      if (this.instantSetting.is("None") && instantAttack) {
         return false;
      }

      int previousSlot = this.mc.player.getInventory().getSelectedSlot();
      Entity entity = this.mc.level.getEntity(entityId);
      boolean switchedForWeakness = false;
      if (entity instanceof EndCrystal) {
         switchedForWeakness = this.selectWeaknessWeapon();
      }

      InteractionHand hand = entity instanceof EndCrystal && !instantAttack
         ? (this.mc.player.getOffhandItem().is(Items.END_CRYSTAL) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)
         : InteractionHand.MAIN_HAND;
      Packets.attack(entityId);
      this.mc.player.swing(InteractionHand.MAIN_HAND);
      if (!instantAttack) {
         this.mc.player.swing(hand);
      }

      this.lastInteractionMillis = System.currentTimeMillis();
      if (switchedForWeakness && this.weaknessSetting.is("Silent")) {
         this.ignoreNextSlotChange();
         Packets.selectSlot(previousSlot);
      }

      return true;
   }

   private boolean selectWeaknessWeapon() {
      if (this.weaknessSetting.is("None") || this.mc.player == null || !this.mc.player.hasEffect(MobEffects.WEAKNESS)) {
         return false;
      }

      ItemStack held = this.mc.player.getMainHandItem();
      if (isWeapon(held)) {
         return false;
      }

      SlotSearchResult weapon = HotbarUtil.findInHotBar(AutoCrystal::isWeapon);
      if (!weapon.found() || weapon.isOffhand()) {
         return false;
      }

      if (this.weaknessSetting.is("Silent")) {
         Packets.selectSlot(weapon.slot());
         this.ignoreNextSlotChange();
      } else {
         HotbarUtil.switchTo(weapon.slot());
      }

      return true;
   }

   private static boolean isWeapon(ItemStack stack) {
      return stack.is(net.minecraft.tags.ItemTags.SWORDS)
         || stack.is(net.minecraft.tags.ItemTags.AXES)
         || stack.is(net.minecraft.tags.ItemTags.PICKAXES)
         || stack.is(net.minecraft.tags.ItemTags.SHOVELS)
         || stack.is(net.minecraft.tags.ItemTags.HOES);
   }

   // ================================================================ опора

   private void runForcedPlacement(BlockPos base) {
      if (this.mc.player == null || !this.canRetryBasePlacement()) {
         return;
      }

      int baseSlot = this.hotbarSlot(Items.OBSIDIAN);
      boolean alternativeSwap = this.isSilentSwap() && this.silentSetting.is("Alternative");
      if (alternativeSwap && baseSlot == -1) {
         baseSlot = this.menuSlot(Items.OBSIDIAN);
      }

      if (baseSlot == -1) {
         return;
      }

      boolean strictDirection = this.strictDirectionSetting.get();
      boolean minimumWallRange = this.placeWallRangeSetting.get() <= 0.0;
      Direction direction = CrystalPlacement.findSupportDirection(base, strictDirection, minimumWallRange);
      Vec3 hitPoint = Vec3.atCenterOf(base);
      if (direction != null) {
         Optional<Vec3> candidate = BlockSampleMode.X8.sampleFace(base, direction)
            .stream()
            .filter(point -> this.isPlacementHitVisible(point, base, direction))
            .min(Comparator.comparingDouble(point -> this.eyePosition == null ? 0.0 : this.eyePosition.distanceTo(point)));
         hitPoint = candidate.orElse(Vec3.atCenterOf(base).relative(direction, 0.5));
      }

      if (direction == null && !this.basePlaceAirSetting.get()) {
         return;
      }

      if (!CrystalPlacement.canPlaceAt(base, false, true)) {
         return;
      }

      int originalSlot = this.mc.player.getInventory().getSelectedSlot();
      if (baseSlot != originalSlot) {
         if (alternativeSwap) {
            this.swapIntoSelectedSlot(baseSlot);
         } else {
            HotbarUtil.switchTo(baseSlot);
         }
      }

      CrystalPlacement.placeBlockIgnoringCrystals(base, hitPoint, direction, this.basePlaceAirSetting.get(), InteractionHand.MAIN_HAND);
      this.basePlaceTimer.reset();
      if (this.rotatePlaceSetting.get() && this.rotateSetting.get()) {
         this.setRotationTarget(hitPoint);
      }

      this.lastForcedBase = base;
      if (this.renderSetting.get()) {
         this.renderBoxes.add(new RenderBox(base, System.currentTimeMillis(), 0.0F));
      }

      if (baseSlot != originalSlot) {
         if (alternativeSwap) {
            this.swapIntoSelectedSlot(baseSlot);
         } else {
            HotbarUtil.switchTo(originalSlot);
         }
      }
   }

   private boolean canRetryBasePlacement() {
      if (this.lastForcedBase != null && this.target != null) {
         if (!CrystalPlacement.canPlaceCrystal(
            this.lastForcedBase,
            this.requireUpperAirSetting.get(),
            true,
            false,
            true,
            this.lowerHitBoxSetting.get(),
            true
         )) {
            return true;
         }

         BlockSampleMode mode = this.multipointSetting.get() ? BlockSampleMode.X8 : BlockSampleMode.FAST;
         boolean visible = CrystalPlacement.canSeeAny(mode.sampleBlock(this.lastForcedBase));
         Vec3 eye = this.mc.player == null ? null : this.mc.player.getEyePosition();
         if (eye == null) {
            return true;
         }

         double distance = eye.distanceTo(Vec3.atCenterOf(this.lastForcedBase));
         if (distance > this.placeRangeSetting.get()) {
            return true;
         }

         if (!visible && distance > this.placeWallRangeSetting.get()) {
            return true;
         }

         Vec3 explosion = new Vec3(this.lastForcedBase.getX() + 0.5, this.lastForcedBase.getY() + 1.0, this.lastForcedBase.getZ() + 0.5);
         double damage = ExplosionDamage.crystal(explosion, this.target, this.getTargetBounds(this.target));
         if (damage >= CrystalDamagePolicy.PLACE.getMinimumDamage(this.target)) {
            return false;
         }
      }

      long tickDuration = this.getTickDurationMillis();
      long retryDelay = Math.max(tickDuration, this.basePlaceDelaySetting.get().longValue());
      return this.basePlaceTimer.hasElapsed(retryDelay);
   }

   // ================================================================ утилиты

   public AABB getTargetBounds(LivingEntity target) {
      if (target == null) {
         return new AABB(0, 0, 0, 0, 0, 0);
      }

      if (this.predictionSetting.get() && target instanceof Player player) {
         return BoxUtils.getPredictedBoundingBox(player, this.predictionTicksSetting.get().intValue());
      }

      return BoxUtils.getInterpolationBounds(target);
   }

   public double calculateExplosionDamage(BlockPos base, LivingEntity target, AABB bounds, boolean ignoreBaseBlock) {
      boolean useIgnored = ignoreBaseBlock || this.shouldIgnoreMiningBlock();
      Collection<BlockPos> ignored = useIgnored ? this.ignoredBlocks : Collections.emptySet();
      BlockPos solid = ignoreBaseBlock ? base : null;
      Vec3 explosion = new Vec3(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
      return ExplosionDamage.explosion(explosion, target, bounds, 6.0, true, ignored, solid);
   }

   private long getTickDurationMillis() {
      return 50L;
   }

   private boolean isSwapDelayActive() {
      return this.autoSwapSetting.is("Normal") && !this.swapDelayTimer.hasElapsed((long)(50.0F * this.swapDelaySetting.get().floatValue()));
   }

   private boolean isSwapPenaltyActive() {
      return !this.swapPenaltyTimer.hasElapsed((long)(50.0F * this.swapPenaltySetting.get().floatValue()));
   }

   private boolean isSilentSwap() {
      return this.autoSwapSetting.is("Silent");
   }

   private boolean shouldRestoreSlot() {
      return this.autoSwapSetting.is("Normal") && this.swapBackSetting.get();
   }

   private void restoreSelectedSlot() {
      if (this.mc.player != null && this.shouldRestoreSlot() && this.restoreSlot != -1) {
         HotbarUtil.switchTo(this.restoreSlot);
         this.restoreSlot = -1;
      }
   }

   public void ignoreNextSlotChange() {
      this.ignoredSlotChanges++;
   }

   private int hotbarSlot(Item item) {
      if (this.mc.player == null) {
         return -1;
      }

      for (int slot = 0; slot < 9; slot++) {
         if (this.mc.player.getInventory().getItem(slot).is(item)) {
            return slot;
         }
      }

      return -1;
   }

   private int menuSlot(Item item) {
      if (this.mc.player == null) {
         return -1;
      }

      for (int slot = 9; slot < 40; slot++) {
         if (this.mc.player.getInventory().getItem(slot).is(item)) {
            return slot;
         }
      }

      return -1;
   }

   private void swapIntoSelectedSlot(int slot) {
      if (this.mc.player == null || this.mc.gameMode == null) {
         return;
      }

      int selected = this.mc.player.getInventory().getSelectedSlot();
      int containerSlot = slot < 9 ? slot + 36 : slot;
      this.mc.gameMode.handleContainerInput(0, containerSlot, selected, ContainerInput.SWAP, this.mc.player);
   }

   private void throwUnboundArmor() {
      EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

      for (EquipmentSlot slot : slots) {
         ItemStack stack = this.mc.player.getItemBySlot(slot);
         if (stack.isEmpty() || dev.voltage.utils.player.InventoryUtils.getEnchantmentLevel(
               stack, net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE
            ) <= 0) {
            continue;
         }

         int containerSlot = switch (slot) {
            case HEAD -> 5;
            case CHEST -> 6;
            case LEGS -> 7;
            default -> 8;
         };
         this.mc.gameMode.handleContainerInput(0, containerSlot, 1, ContainerInput.THROW, this.mc.player);
         break;
      }
   }

   public void setRotationTarget(Vec3 point) {
      if (point != null) {
         this.rotationTimer.reset();
         this.rotationTarget.set(point);
      }
   }

   private void requestRotation() {
      Vec3 point = this.rotationTarget.get();
      if (!this.rotateSetting.get() || point == null || this.mc.player == null) {
         return;
      }

      Rotation rotation = RotationUtils.fromVec3d(point);
      RotationStorage.updateRaw(rotation, 180.0F, 180.0F, 180.0F, 180.0F, 4, AIM_PRIORITY, false);
      if (this.rotationTimer.hasElapsed(400L)) {
         this.placementData.lazySet(null);
         this.rotationTarget.lazySet(null);
      }
   }

   public boolean isFacePlaceEnabled() {
      return this.facePlaceSetting.get() && (!this.auraHasAttackTarget || !this.damageSyncSetting.get());
   }

   public boolean isSelfInvulnerable() {
      if (!this.assumeSelfInvincibilitySetting.get() || this.mc.player == null) {
         return false;
      }

      if (!this.assumeInvincibilitySetting.get()) {
         return false;
      }

      float age = this.mc.player.tickCount / 20.0F;
      return age < this.invincibilityTimeoutSetting.get().floatValue();
   }

   private boolean isPlayerInvulnerable(LivingEntity candidate) {
      return false;
   }

   private boolean shouldPause() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return true;
      }

      if (this.isInvalidTarget(this.target)) {
         return true;
      }

      if (this.mc.player.isSpectator()) {
         return true;
      }

      if (this.mc.player.isUsingItem() && this.pauseEatingSetting.get()) {
         return true;
      }

      if (this.pauseMendingSetting.get() && dev.voltage.modules.impl.player.FastExp.INSTANCE != null
         && dev.voltage.modules.impl.player.FastExp.INSTANCE.isEnabled()) {
         return true;
      }

      if (this.mc.gameMode.isDestroying() && this.pauseMiningSetting.get()) {
         return true;
      }

      AnchorAura anchor = AnchorAura.INSTANCE;
      CrystalPlacementResult ownPlacement = this.placementData.get();
      if (this.forceSuicideSetting.get()
         && anchor != null
         && anchor.isEnabled()
         && anchor.getTargetDamage() != null
         && ownPlacement != null
         && anchor.getTargetDamage().damage() > ownPlacement.damage()) {
         return true;
      }

      if (this.mc.player.isFallFlying() && this.rotateSetting.get()) {
         return true;
      }

      return this.mc.player.isDeadOrDying();
   }

   public boolean shouldIgnoreMiningBlock() {
      if (this.mc.player == null || this.mc.level == null) {
         return false;
      }

      BlockPos mining = this.getMiningPos();
      boolean nearlyBroken = false;
      if (this.mc.gameMode != null && this.mc.gameMode.isDestroying() && mining != null) {
         int stage = this.mc.gameMode.getDestroyStage();
         nearlyBroken = stage >= Math.min(9, 2 + this.miningIgnoreThresholdSetting.get().intValue());
      }

      if (this.mineIgnoreSetting.get()) {
         if (nearlyBroken) {
            return true;
         }

         if (this.alwaysIgnoreMiningSetting.get() && mining != null) {
            return true;
         }
      }

      return false;
   }

   private BlockPos getMiningPos() {
      if (this.mc.hitResult instanceof BlockHitResult hit && this.mc.gameMode != null && this.mc.gameMode.isDestroying()) {
         return hit.getBlockPos();
      }

      return null;
   }

   private void updateIgnoredBlocks() {
      if (this.mineIgnoreSetting.get() && this.shouldIgnoreMiningBlock()) {
         BlockPos mining = this.getMiningPos();
         this.ignoredBlocks = mining == null ? Set.of() : Set.of(mining);
      } else {
         this.ignoredBlocks = Set.of();
      }
   }

   private void updateQuiverThreat() {
      this.quiverThreatActive = this.isQuiverThreatPresent();
   }

   private boolean isQuiverThreatPresent() {
      if (!this.antiQuiverSetting.get() || !(this.target instanceof Player) || !this.target.isAlive() || this.mc.level == null) {
         return false;
      }

      for (Entity entity : this.mc.level.entitiesForRendering()) {
         if (!(entity instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow)) {
            continue;
         }

         if (entity.getY() < this.target.getY()) {
            continue;
         }

         Vec3 arrowPosition = entity.position();
         Vec3 targetEye = this.target.getEyePosition();
         double horizontal = Math.hypot(arrowPosition.x - targetEye.x, arrowPosition.z - targetEye.z);
         double vertical = Math.abs(this.target.getY() - entity.getY());
         if (horizontal < 0.5 && vertical < 4.0) {
            return true;
         }
      }

      return false;
   }

   public boolean isInvalidTarget(LivingEntity candidate) {
      if (candidate == null || this.mc.player == null) {
         return true;
      }

      if (this.forceSuicideSetting.get()) {
         return candidate != this.mc.player;
      }

      if (candidate instanceof Player player && (this.isFriend(player) || player.isCreative() || player.isSpectator())) {
         return true;
      }

      if (!candidate.isAlive() || candidate.isSpectator() || candidate.isRemoved()) {
         return true;
      }

      double distance = candidate.distanceTo(this.mc.player);
      return distance > this.targetRangeSetting.get() || this.mc.player == candidate;
   }

   public boolean isFriend(LivingEntity entity) {
      if (!(entity instanceof Player player)) {
         return false;
      }

      try {
         return ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString());
      } catch (Throwable ignored) {
         return false;
      }
   }

   public CrystalPlacementResult getPlacementData() {
      return this.placementData.get();
   }

   // =============================================================== плагины

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundAddEntityPacket spawn) {
         if (this.isSwapPenaltyActive() || this.shouldPause()) {
            return;
         }

         if (!EntityType.getKey(spawn.getType()).getPath().equals("end_crystal")) {
            return;
         }

         if (this.mc.level != null && this.mc.level.isLoaded(BlockPos.containing(spawn.getX(), spawn.getY(), spawn.getZ()))) {
            this.onCrystalSpawn(spawn);
         }
      } else if (packet instanceof ClientboundEntityEventPacket event) {
         if (event.getEventId() == 3 && this.target != null && this.mc.level != null) {
            Entity entity = event.getEntity(this.mc.level);
            if (entity == this.target) {
               this.target = null;
            }
         }
      } else if (packet instanceof ClientboundPlayerCombatKillPacket) {
         this.forceSuicideSetting.set(false);
      }
   }

   private void onCrystalSpawn(ClientboundAddEntityPacket packet) {
      if (this.target == null || this.mc.player == null || this.mc.level == null) {
         return;
      }

      Vec3 spawnPosition = new Vec3(packet.getX(), packet.getY(), packet.getZ());
      if (this.lastPlacedBase != null && spawnPosition.distanceToSqr(Vec3.atCenterOf(this.lastPlacedBase)) <= 9.0) {
         this.placementTimes.add(System.currentTimeMillis());
      }

      if (this.instantSetting.is("None") || !this.breakSetting.get()) {
         return;
      }

      if (this.isPlayerInvulnerable(this.target)) {
         return;
      }

      if (this.shouldIgnoreMiningBlock() && this.awaitSetting.get()) {
         return;
      }

      boolean visible = true;
      if (this.breakRangeSetting.get().doubleValue() != this.breakWallRangeSetting.get().doubleValue()) {
         visible = CrystalPlacement.canSee(this.eyePosition, spawnPosition);
      }

      double distance = this.mc.player.getEyePosition().distanceTo(spawnPosition);
      double selectedRange = visible ? this.breakRangeSetting.get() : this.breakWallRangeSetting.get();
      if (distance > selectedRange) {
         return;
      }

      double targetDamage = ExplosionDamage.crystal(spawnPosition, this.target, this.getTargetBounds(this.target));
      double selfDamage = ExplosionDamage.crystal(spawnPosition, this.mc.player, this.mc.player.getBoundingBox());
      CrystalLethality lethality = CrystalLethality.classifyLethality(this.target, targetDamage);
      if (targetDamage <= selfDamage && !this.forceSuicideSetting.get() && !lethality.lethalDamage) {
         return;
      }

      if (targetDamage < CrystalDamagePolicy.HIT.getMinimumDamage(this.target)) {
         return;
      }

      if (CrystalDamagePolicy.HIT.shouldRejectDamage(this.target, selfDamage, targetDamage, lethality)) {
         return;
      }

      BlockPos crystalPosition = BlockPos.containing(spawnPosition);
      if (this.instantSetting.is("Strict") && crystalPosition.equals(this.previousPlacement)) {
         return;
      }

      if (this.rotateSetting.get() && this.rotateBreakSetting.get()) {
         this.setRotationTarget(spawnPosition);
      }

      if (this.attackEntity(packet.getId(), true)) {
         this.lastAttackedBase = crystalPosition.below();
         this.ownBases.add(crystalPosition.below());
         this.previousPlacement = crystalPosition;
         this.lastAttackedCrystalId = packet.getId();
         this.attackRetries = 0;
         this.basePlaceTimer.reset();
      }

      boolean followupAllowed = this.mc.player.getMainHandItem().is(Items.END_CRYSTAL)
         || this.mc.player.getHealth() + this.mc.player.getAbsorptionAmount() >= 8.0F;
      if (this.sequentialSetting.is("None") || this.spawnFollowupQueued || !followupAllowed) {
         return;
      }

      this.sequentialPlacementTimer.reset();
      this.runPlacementCycle();
      if (this.sequentialSetting.is("Strict")) {
         this.spawnFollowupQueued = true;
      }

      this.sendFactorAttacks(packet.getId());
   }

   // ================================================================ рендер

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (!this.renderSetting.get() || this.renderBoxes.isEmpty() || this.mc.level == null) {
         return;
      }

      long now = System.currentTimeMillis();
      this.renderBoxes.removeIf(box -> this.fadeSetting.get() && now - box.time() > this.fadeTimeSetting.get() * 1000.0);
      Camera camera = this.mc.gameRenderer.mainCamera();
      Vec3 cam = camera.position();
      float lineWidth = this.lineWidthSetting.get().floatValue() * 0.012F;
      List<RenderBox> snapshot = new ArrayList<>(this.renderBoxes);

      for (RenderBox box : snapshot) {
         float fade = 1.0F;
         if (this.fadeSetting.get()) {
            float duration = this.fadeTimeSetting.get().floatValue() * 1000.0F;
            fade = 1.0F - Math.min(1.0F, (float)(now - box.time()) / Math.max(1.0F, duration));
            if (!this.multiFadeSetting.get() && box != this.renderBoxes.getLast()) {
               fade = 0.0F;
            }
         }

         if (fade <= 0.01F) {
            continue;
         }

         AABB area = new AABB(box.position()).move(-cam.x, -cam.y, -cam.z);
         int fill = ColorUtil.withAlpha(this.fillSetting.get(), (int)(ColorUtil.getAlpha(this.fillSetting.get()) * fade));
         int outline = ColorUtil.withAlpha(this.outlineSetting.get(), (int)(ColorUtil.getAlpha(this.outlineSetting.get()) * fade));
         int fillAlpha = ColorUtil.getAlpha(fill);
         int lineAlpha = ColorUtil.getAlpha(outline);
         if (fillAlpha > 2) {
            collector.submitCustomGeometry(poseStack, FILL_TYPE, (pose, consumer) -> this.emitFaces(consumer, pose.pose(), area, fill));
         }

         if (lineAlpha > 2) {
            Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
            collector.submitCustomGeometry(
               poseStack, LINE_TYPE, (pose, consumer) -> this.emitEdges(consumer, pose.pose(), area, right, lineWidth, outline, lineAlpha)
            );
         }
      }
   }

   @Override
   public void onRender2D(dev.voltage.render.Renderer2D renderer, net.minecraft.client.DeltaTracker deltaTracker) {
      if (!this.renderSetting.get() || !this.renderDamageSetting.get() || this.renderBoxes.isEmpty()) {
         return;
      }

      RenderBox latest = this.renderBoxes.getLast();
      if (latest.damage() <= 0.0F) {
         return;
      }

      Vec2 screen = this.worldToScreen(latest.position().getX() + 0.5, latest.position().getY() + 0.75, latest.position().getZ() + 0.5);
      if (screen == null) {
         return;
      }

      String text = String.format(java.util.Locale.ROOT, "%.1f", latest.damage());
      float fontSize = 9.0F;
      float width = Fonts.SF_SEMIBOLD.width(text, fontSize);
      Fonts.SF_SEMIBOLD.draw(renderer, text, screen.x - width / 2.0F, screen.y, fontSize, ColorUtil.withAlpha(this.outlineSetting.get(), 255));
   }

   private Vec2 worldToScreen(double worldX, double worldY, double worldZ) {
      Camera camera = this.mc.gameRenderer.mainCamera();
      if (camera == null) {
         return null;
      }

      Vec3 cam = camera.position();
      Vector3f relative = new Vector3f((float)(worldX - cam.x), (float)(worldY - cam.y), (float)(worldZ - cam.z));
      relative.rotate(new Quaternionf(camera.rotation()).conjugate());
      float depth = -relative.z;
      if (depth <= 0.05F) {
         return null;
      }

      double halfFov = Math.toRadians(camera.getFov() * 0.5);
      double height = depth * Math.tan(halfFov);
      double screenWidth = this.mc.getWindow().getGuiScaledWidth();
      double screenHeight = this.mc.getWindow().getGuiScaledHeight();
      double aspect = screenWidth / screenHeight;
      double screenX = screenWidth / 2.0 + relative.x / (height * aspect) * (screenWidth / 2.0);
      double screenY = screenHeight / 2.0 - relative.y / height * (screenHeight / 2.0);
      return new Vec2((float)screenX, (float)screenY);
   }

   private void emitEdges(VertexConsumer consumer, Matrix4f matrix, AABB box, Vector3f right, float width, int base, int alpha) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      float[][] corners = new float[][]{
         {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1},
         {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}
      };
      int[][] edges = new int[][]{
         {0, 1}, {1, 2}, {2, 3}, {3, 0},
         {4, 5}, {5, 6}, {6, 7}, {7, 4},
         {0, 4}, {1, 5}, {2, 6}, {3, 7}
      };
      float half = width * 0.5F;
      float rx = right.x() * half;
      float ry = right.y() * half;
      float rz = right.z() * half;
      int r = (base >> 16) & 0xFF;
      int g = (base >> 8) & 0xFF;
      int b = base & 0xFF;

      for (int[] edge : edges) {
         float[] p1 = corners[edge[0]];
         float[] p2 = corners[edge[1]];
         this.vertex(consumer, matrix, p1[0] - rx, p1[1] - ry, p1[2] - rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p1[0] + rx, p1[1] + ry, p1[2] + rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p2[0] + rx, p2[1] + ry, p2[2] + rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p2[0] - rx, p2[1] - ry, p2[2] - rz, r, g, b, alpha);
      }
   }

   private void emitFaces(VertexConsumer consumer, Matrix4f matrix, AABB box, int color) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      int r = (color >> 16) & 0xFF;
      int g = (color >> 8) & 0xFF;
      int b = color & 0xFF;
      int a = ColorUtil.getAlpha(color);
      float[][][] faces = new float[][][]{
         {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
         {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},
         {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}},
         {{x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}},
         {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},
         {{x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}}
      };

      for (float[][] face : faces) {
         for (float[] v : face) {
            this.vertex(consumer, matrix, v[0], v[1], v[2], r, g, b, a);
         }
      }
   }

   private void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, int r, int g, int b, int a) {
      consumer.addVertex(matrix, x, y, z)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static RenderPipeline glowPipeline(String name, DepthStencilState depth) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/" + name))
            .withShaderDefine("NO_OVERLAY")
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(depth)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .build()
      );
   }

   private static RenderType dummyType(String name, RenderPipeline pipe) {
      return RenderType.create(
         name,
         RenderSetup.builder(pipe)
            .withTexture("Sampler0", DUMMY_TEXTURE)
            .withTexture("Sampler2", DUMMY_TEXTURE)
            .sortOnUpload()
            .createRenderSetup()
      );
   }

   private record RenderBox(BlockPos position, long time, float damage) {
   }

   private static final class BlockModeHolder {
      private static final BlockSampleMode X8_FACE = BlockSampleMode.X8;
   }
}
