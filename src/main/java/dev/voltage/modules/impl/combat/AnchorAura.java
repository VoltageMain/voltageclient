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
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.crystal.AnchorPlacementResult;
import dev.voltage.modules.impl.combat.crystal.AnchorTargetDamage;
import dev.voltage.modules.impl.combat.crystal.CrystalPlacementResult;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.utils.combat.BlockSampleMode;
import dev.voltage.utils.combat.CrystalPlacement;
import dev.voltage.utils.combat.ElapsedTimer;
import dev.voltage.utils.combat.ExplosionDamage;
import dev.voltage.utils.combat.Packets;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.player.SlotSearchResult;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AnchorAura — полный порт mio AnchorAuraModule.
 * <p>
 * Логика оригинала: асинхронный подбор позиции под якорь (строгие направления,
 * AirPlace/LiquidPlace, MineIgnore), зарядка глоустоуном, подрыв, Inhibit,
 * последовательная установка следующего якоря по пакету блока, паузы
 * (майнинг/еда/здоровье/кристалл выгоднее) и рендер с фейдом.
 * В Нижнем мире якорь не взрывается — модуль выключается.
 */
public final class AnchorAura extends Module {
   public static AnchorAura INSTANCE;

   private static final int AIM_PRIORITY = 5;
   private static final ExecutorService CALCULATION_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "voltage-anchoraura");
      thread.setDaemon(true);
      return thread;
   });

   private final Minecraft mc = Minecraft.getInstance();

   public final SliderSetting delaySetting = this.setting(new SliderSetting("Delay", "Основное", 50.0, 0.0, 1000.0, 1.0));
   public final SliderSetting rangeSetting = this.setting(new SliderSetting("Range", "Основное", 5.0, 0.0, 6.0, 0.1));
   public final SliderSetting wallRangeSetting = this.setting(new SliderSetting("WallRange", "Основное", 5.0, 0.0, 6.0, 0.1));
   public final SliderSetting targetRangeSetting = this.setting(new SliderSetting("TargetRange", "Цель", 6.0, 1.0, 16.0, 0.5));
   public final SliderSetting minDamageSetting = this.setting(new SliderSetting("MinDamage", "Цель", 6.0, 0.1, 20.0, 0.1));
   public final SliderSetting maxSelfDamageSetting = this.setting(new SliderSetting("MaxSelfDamage", "Цель", 12.0, 0.0, 20.0, 0.1));
   public final BooleanSetting antiSuicideSetting = this.setting(new BooleanSetting("AntiSuicide", "Цель", true));
   public final BooleanSetting rotateSetting = this.setting(new BooleanSetting("Rotate", "Основное", false));
   public final BooleanSetting airPlaceSetting = this.setting(new BooleanSetting("AirPlace", "Основное", false));
   public final BooleanSetting liquidPlaceSetting = this.setting(new BooleanSetting("LiquidPlace", "Основное", false));
   public final BooleanSetting inhibitSetting = this.setting(new BooleanSetting("Inhibit", "Основное", true));
   public final BooleanSetting sequentialSetting = this.setting(new BooleanSetting("Sequential", "Основное", true));
   public final BooleanSetting mineIgnoreSetting = this.setting(new BooleanSetting("MineIgnore", "Основное", false));

   public final BooleanSetting pauseMiningSetting = this.setting(new BooleanSetting("Mining", "Пауза", false));
   public final BooleanSetting pauseEatingSetting = this.setting(new BooleanSetting("Eating", "Пауза", false));
   public final SliderSetting healthSetting = this.setting(new SliderSetting("Health", "Пауза", 4.0, 0.0, 36.0, 0.5));

   public final BooleanSetting renderSetting = this.setting(new BooleanSetting("Render", "Рендер", true));
   public final ColorSetting fillSetting = this.setting(
      new ColorSetting("Fill", "Рендер", ColorUtil.rgba(255, 80, 90, 55)).visibleWhen(this.renderSetting::get)
   );
   public final ColorSetting outlineSetting = this.setting(
      new ColorSetting("Outline", "Рендер", ColorUtil.rgba(255, 80, 90, 190)).visibleWhen(this.renderSetting::get)
   );
   public final BooleanSetting fadeSetting = this.setting(
      new BooleanSetting("Fade", "Рендер", true).visibleWhen(this.renderSetting::get)
   );
   public final SliderSetting fadeTimeSetting = this.setting(
      new SliderSetting("FadeTime", "Рендер", 1.0, 0.1, 1.0, 0.05).visibleWhen(() -> this.renderSetting.get() && this.fadeSetting.get())
   );

   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderPipeline LINE_PIPE = glowPipeline("anchoraura_line", NO_DEPTH);
   private static final RenderPipeline FILL_PIPE = glowPipeline("anchoraura_fill", NO_DEPTH);
   private static final RenderType LINE_TYPE = dummyType("anchoraura_line", LINE_PIPE);
   private static final RenderType FILL_TYPE = dummyType("anchoraura_fill", FILL_PIPE);

   private final AtomicReference<AnchorPlacementResult> placementData = new AtomicReference<>();
   private final ElapsedTimer actionTimer = new ElapsedTimer();
   private final List<RenderBox> renderBoxes = new ArrayList<>();
   private CompletableFuture<AnchorPlacementResult> calculationFuture;
   private AnchorTargetDamage targetDamage;
   private long lastInteractionMillis;

   public AnchorAura() {
      super("AnchorAura", "Подрыв якорей возрождения (полный порт mio, не работает в Нижнем мире)", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      this.targetDamage = null;
      this.placementData.set(null);
      this.renderBoxes.clear();
      if (this.calculationFuture != null) {
         try {
            this.calculationFuture.complete(null);
         } catch (CancellationException ignored) {
         }
      }

      this.actionTimer.reset();
      Packets.resetSequence();
   }

   @Override
   protected void onDisable() {
      this.targetDamage = null;
      this.placementData.set(null);
      this.renderBoxes.clear();
      if (this.calculationFuture != null) {
         this.calculationFuture.complete(null);
      }

      RotationStorage storage = RotationStorage.instance;
      if (storage.isRotating() && storage.currentPriority() <= AIM_PRIORITY) {
         storage.stopRotation();
      }

      super.onDisable();
   }

   public AnchorTargetDamage getTargetDamage() {
      return this.targetDamage;
   }

   // ==================================================================== тик

   @Override
   public void onClientTickStart() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return;
      }

      if (this.mc.level.dimension() == Level.NETHER) {
         return;
      }

      this.updateCalculation();
      if (this.shouldPause()) {
         return;
      }

      AnchorPlacementResult placement = this.placementData.get();
      if (placement == null) {
         return;
      }

      InteractionHand hand = this.selectAnchorHand();
      if (hand == null) {
         return;
      }

      BlockPos position = placement.base();
      BlockState state = this.mc.level.getBlockState(position);
      int originalSlot = this.mc.player.getInventory().getSelectedSlot();
      if (!state.is(Blocks.RESPAWN_ANCHOR) && !this.actionTimer.hasElapsed(this.delaySetting.get().longValue())) {
         return;
      }

      if (state.is(Blocks.RESPAWN_ANCHOR)) {
         Direction direction = this.selectSupportDirection(position);
         if (direction == null) {
            return;
         }

         if (!this.actionTimer.hasElapsed(this.delaySetting.get().longValue())) {
            return;
         }

         int charges = state.getValue(BlockStateProperties.RESPAWN_ANCHOR_CHARGES);
         if (charges == 0) {
            this.chargeAnchor(position, direction, originalSlot);
         }

         if (this.rotateSetting.get()) {
            this.requestRotation(Vec3.atCenterOf(position));
         }

         this.interactWithAnchor(position, direction, Vec3.atCenterOf(position), InteractionHand.MAIN_HAND);
         if (this.inhibitSetting.get()) {
            this.mc.level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
         }
      }

      this.placeAnchor(position, placement.direction(), this.selectAnchorHand());
   }

   private boolean shouldPause() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return true;
      }

      if (!this.mc.player.isAlive()) {
         return true;
      }

      if (this.mc.player.isSpectator()) {
         return true;
      }

      if (this.mc.player.isUsingItem() && this.pauseEatingSetting.get()) {
         return true;
      }

      if (this.mc.gameMode.isDestroying() && this.pauseMiningSetting.get()) {
         return true;
      }

      AutoCrystal autoCrystal = AutoCrystal.INSTANCE;
      CrystalPlacementResult crystalPlacement = autoCrystal == null ? null : autoCrystal.getPlacementData();
      if (autoCrystal != null
         && autoCrystal.isEnabled()
         && crystalPlacement != null
         && this.targetDamage != null
         && crystalPlacement.damage() > this.targetDamage.damage()) {
         return true;
      }

      float selfHealth = this.mc.player.getHealth() + this.mc.player.getAbsorptionAmount();
      return selfHealth < this.healthSetting.get().floatValue();
   }

   public boolean shouldIgnoreMiningBlock() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return false;
      }

      if (!this.mineIgnoreSetting.get()) {
         return false;
      }

      if (this.mc.gameMode.isDestroying() && this.mc.hitResult instanceof BlockHitResult hit) {
         return this.mc.gameMode.getDestroyStage() >= 2;
      }

      return false;
   }

   private void updateCalculation() {
      AnchorPlacementResult current = this.placementData.get();
      if (current != null && this.isInvalidPlacement(current.base())) {
         this.placementData.set(null);
      }

      if (this.calculationFuture != null && this.calculationFuture.isDone() && this.placementData.get() == null) {
         try {
            AnchorPlacementResult completed = this.calculationFuture.get();
            if (completed != null) {
               this.placementData.set(completed);
               this.targetDamage = completed.targetDamage();
            }
         } catch (InterruptedException | ExecutionException failure) {
            this.placementData.set(null);
         }
      }

      if (this.calculationFuture != null && !this.calculationFuture.isDone() && !this.calculationFuture.isCancelled()) {
         return;
      }

      if (this.targetDamage != null && AnchorTargetDamage.isInvalidTarget(this.targetDamage.target(), this.targetRangeSetting.get())) {
         this.targetDamage = null;
      }

      CompletableFuture<AnchorPlacementResult> future = CompletableFuture.supplyAsync(() -> {
         try {
            return this.calculatePlacement();
         } catch (Throwable failure) {
            return null;
         }
      }, CALCULATION_EXECUTOR);
      this.calculationFuture = future.completeOnTimeout(null, 750L, java.util.concurrent.TimeUnit.MILLISECONDS).exceptionally(failure -> null);
   }

   // ============================================================== вычисление

   private AnchorPlacementResult calculatePlacement() {
      AnchorPlacementResult bestPlacement = null;
      float range = this.rangeSetting.get().floatValue();
      Vec3 eyePosition = this.mc.player.getEyePosition();
      int radius = (int)Math.ceil(range);

      for (int offsetX = -radius; offsetX <= radius; offsetX++) {
         for (int offsetY = -radius; offsetY <= radius; offsetY++) {
            for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
               BlockPos position = BlockPos.containing(this.mc.player.getX() + offsetX, this.mc.player.getY() + offsetY, this.mc.player.getZ() + offsetZ);
               if (CrystalPlacement.isOutsidePlacementBounds(position)) {
                  continue;
               }

               boolean miningBlockIgnored = false;
               if (this.shouldIgnoreMiningBlock()
                  && this.mc.hitResult instanceof BlockHitResult hit
                  && hit.getBlockPos().equals(position)) {
                  miningBlockIgnored = true;
               }

               if ((CrystalPlacement.isPlacementOccupied(position) && !miningBlockIgnored && !this.isAnchorBlock(position))
                  || CrystalPlacement.hasBlockingEntity(new AABB(position), true, true) && !this.isAnchorBlock(position)) {
                  continue;
               }

               List<Vec3> samples = BlockSampleMode.X8.sampleBlock(position);
               boolean visible = CrystalPlacement.canSeeAny(samples);
               double distance = eyePosition.distanceTo(Vec3.atCenterOf(position));
               if ((!visible && distance > this.wallRangeSetting.get()) || distance > this.rangeSetting.get()) {
                  continue;
               }

               Direction direction = CrystalPlacement.findSupportDirection(position, false, this.wallRangeSetting.get() <= 0.0);
               AnchorTargetDamage damage = AnchorTargetDamage.calculateForBase(this, position);
               BlockState state = this.mc.level.getBlockState(position);
               if (direction == null && this.airPlaceSetting.get()) {
                  direction = Direction.UP;
               } else if (this.isAnchorBlock(position)) {
                  direction = Direction.UP;
               }

               if (direction == null && !state.getFluidState().isEmpty() && this.liquidPlaceSetting.get()) {
                  direction = Direction.UP;
               }

               if (direction == null || damage == null || this.shouldRejectDamage(position, damage)) {
                  continue;
               }

               AnchorPlacementResult candidate = new AnchorPlacementResult(position, direction, damage);
               if (this.isAnchorBlock(position)) {
                  return candidate;
               }

               bestPlacement = candidate.selectHigherDamage(bestPlacement);
            }
         }
      }

      return bestPlacement;
   }

   private boolean shouldRejectDamage(BlockPos position, AnchorTargetDamage targetDamage) {
      if (targetDamage == null) {
         return true;
      }

      BlockPos miningBlock = this.shouldIgnoreMiningBlock() && this.mc.hitResult instanceof BlockHitResult hit ? hit.getBlockPos() : null;
      boolean existingAnchor = this.isAnchorBlock(position);
      BlockPos selfIgnored = existingAnchor ? position : miningBlock;
      double selfDamage = ExplosionDamage.explosion(
         Vec3.atCenterOf(position),
         this.mc.player,
         this.mc.player.getBoundingBox(),
         5.0,
         true,
         selfIgnored == null ? java.util.Set.of() : java.util.Set.of(selfIgnored),
         null
      );
      double storedDamage = targetDamage.damage();
      boolean lethalTarget = storedDamage >= (double)(targetDamage.target().getHealth() + targetDamage.target().getAbsorptionAmount());
      BlockPos targetIgnored = existingAnchor ? position : miningBlock;
      double recomputedTargetDamage = ExplosionDamage.explosion(
         Vec3.atCenterOf(position),
         targetDamage.target(),
         targetDamage.target().getBoundingBox(),
         5.0,
         true,
         targetIgnored == null ? java.util.Set.of() : java.util.Set.of(targetIgnored),
         null
      );
      boolean selfRejection = false;
      if (!lethalTarget) {
         selfRejection = selfDamage >= this.maxSelfDamageSetting.get();
      }

      if (!selfRejection && selfDamage >= (double)(this.mc.player.getHealth() + this.mc.player.getAbsorptionAmount())) {
         selfRejection = this.antiSuicideSetting.get();
      }

      if (existingAnchor && !selfRejection) {
         return false;
      }

      return this.minDamageSetting.get() > recomputedTargetDamage || recomputedTargetDamage < 0.5 || selfRejection;
   }

   private boolean isInvalidPlacement(BlockPos position) {
      List<Vec3> samples = BlockSampleMode.X8.sampleBlock(position);
      double placementRange = CrystalPlacement.canSeeAny(samples) ? this.rangeSetting.get() : this.wallRangeSetting.get();
      AnchorTargetDamage damage = AnchorTargetDamage.calculateForBase(this, position);
      if (this.shouldRejectDamage(position, damage)) {
         return true;
      }

      if (this.mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(position)) > placementRange) {
         return true;
      }

      BlockState state = this.mc.level.getBlockState(position);
      if (state.isAir() || state.canBeReplaced()) {
         boolean hasSupport = this.selectSupportDirection(position) != null
            && CrystalPlacement.findSupportDirection(position, false, this.wallRangeSetting.get() <= 0.0) != null;
         if (!hasSupport && !this.airPlaceSetting.get()) {
            return true;
         }
      }

      return !CrystalPlacement.canPlaceBlock(position, true, false) && !this.isAnchorBlock(position);
   }

   // =============================================================== действия

   private InteractionHand selectAnchorHand() {
      if (this.mc.player == null) {
         return null;
      }

      if (this.mc.player.getOffhandItem().is(Items.RESPAWN_ANCHOR)) {
         return InteractionHand.OFF_HAND;
      }

      return this.hotbarSlot(Items.RESPAWN_ANCHOR) != -1 ? InteractionHand.MAIN_HAND : null;
   }

   private Direction selectSupportDirection(BlockPos position) {
      List<Direction> directions = CrystalPlacement.getStrictDirections(position);
      return directions.isEmpty() ? Direction.DOWN : directions.getFirst();
   }

   private Vec3 selectHitPoint(BlockPos position) {
      Vec3 eye = this.mc.player.getEyePosition();
      Optional<Vec3> selected = BlockSampleMode.X8.sampleBlock(position)
         .stream()
         .filter(sample -> CrystalPlacement.canSeeFromEyes(sample) || eye.distanceTo(sample) <= this.wallRangeSetting.get())
         .min(Comparator.comparingDouble(eye::distanceTo));
      return selected.orElse(Vec3.atCenterOf(position));
   }

   private void interactWithAnchor(BlockPos position, Direction direction, Vec3 hitPoint, InteractionHand hand) {
      Packets.useItemOn(hand, new BlockHitResult(hitPoint, direction, position, false));
      this.lastInteractionMillis = System.currentTimeMillis();
   }

   private void chargeAnchor(BlockPos position, Direction direction, int originalSlot) {
      Vec3 hitPoint = Vec3.atCenterOf(position).relative(direction, 0.5);
      InteractionHand glowstoneHand = this.mc.player.getOffhandItem().is(Items.GLOWSTONE) ? InteractionHand.OFF_HAND : null;
      if (this.rotateSetting.get()) {
         this.requestRotation(hitPoint);
      }

      if (glowstoneHand != null) {
         this.interactWithAnchor(position, direction, hitPoint, InteractionHand.MAIN_HAND);
      } else {
         int glowstoneSlot = this.hotbarSlot(Items.GLOWSTONE);
         if (glowstoneSlot != -1) {
            Packets.selectSlot(glowstoneSlot);
            this.interactWithAnchor(position, direction, hitPoint, InteractionHand.MAIN_HAND);
            Packets.selectSlot(originalSlot);
         }
      }

      this.actionTimer.reset();
   }

   private void placeAnchor(BlockPos position, Direction direction, InteractionHand hand) {
      if (this.isAnchorBlock(position) || this.mc.player == null) {
         return;
      }

      int originalSlot = this.mc.player.getInventory().getSelectedSlot();
      int anchorSlot = this.hotbarSlot(Items.RESPAWN_ANCHOR);
      boolean offhandAnchor = this.mc.player.getOffhandItem().is(Items.RESPAWN_ANCHOR);
      if (anchorSlot == -1 && !offhandAnchor) {
         return;
      }

      boolean airPlace = this.airPlaceSetting.get() && CrystalPlacement.findSupportDirection(position, false) == null;
      Direction placementDirection = direction;
      Vec3 rotationPoint = Vec3.atCenterOf(position).relative(direction, 0.5);
      BlockPos relativeHitPosition;
      if (airPlace) {
         placementDirection = null;
         relativeHitPosition = position;
      } else {
         relativeHitPosition = position.relative(direction);
      }

      if (this.rotateSetting.get()) {
         this.requestRotation(rotationPoint);
      }

      boolean selectedSwap = !offhandAnchor && !this.mc.player.getMainHandItem().is(Items.RESPAWN_ANCHOR) && anchorSlot != -1;
      if (selectedSwap) {
         Packets.selectSlot(anchorSlot);
      }

      Vec3 hitPoint = this.selectHitPoint(relativeHitPosition);
      InteractionHand useHand = offhandAnchor ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
      if (CrystalPlacement.sendPlacement(position, hitPoint, placementDirection, airPlace, useHand)) {
         this.lastInteractionMillis = System.currentTimeMillis();
         this.actionTimer.reset();
         if (this.renderSetting.get()) {
            this.renderBoxes.add(new RenderBox(position, System.currentTimeMillis()));
            while (this.renderBoxes.size() > 32) {
               this.renderBoxes.removeFirst();
            }
         }
      }

      if (selectedSwap) {
         Packets.selectSlot(originalSlot);
      }
   }

   private void requestRotation(Vec3 point) {
      if (this.mc.player == null) {
         return;
      }

      Rotation rotation = RotationUtils.fromVec3d(point);
      RotationStorage.updateRaw(rotation, 180.0F, 180.0F, 180.0F, 180.0F, 4, AIM_PRIORITY, false);
   }

   public boolean isAnchorBlock(BlockPos position) {
      if (this.mc.level == null || position == null) {
         return false;
      }

      return this.mc.level.getBlockState(position).is(Blocks.RESPAWN_ANCHOR);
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

   // ================================================================ пакеты

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.sequentialSetting.get() || this.placementData.get() == null) {
         return;
      }

      if (!(packet instanceof ClientboundBlockUpdatePacket update)) {
         return;
      }

      AnchorPlacementResult placement = this.placementData.get();
      if (this.targetDamage == null || !update.getBlockState().isAir() || !update.getPos().equals(placement.base())) {
         return;
      }

      InteractionHand hand = this.selectAnchorHand();
      if (hand != null) {
         this.placeAnchor(placement.base(), placement.direction(), hand);
      }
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
      List<RenderBox> snapshot = new ArrayList<>(this.renderBoxes);

      for (RenderBox box : snapshot) {
         float fade = 1.0F;
         if (this.fadeSetting.get()) {
            float duration = this.fadeTimeSetting.get().floatValue() * 1000.0F;
            fade = 1.0F - Math.min(1.0F, (float)(now - box.time()) / Math.max(1.0F, duration));
         }

         if (fade <= 0.01F) {
            continue;
         }

         AABB area = new AABB(box.position()).move(-cam.x, -cam.y, -cam.z);
         int fill = ColorUtil.withAlpha(this.fillSetting.get(), (int)(ColorUtil.getAlpha(this.fillSetting.get()) * fade));
         int outline = ColorUtil.withAlpha(
            this.outlineSetting.get(), (int)(ColorUtil.getAlpha(this.outlineSetting.get()) * fade)
         );
         int fillAlpha = ColorUtil.getAlpha(fill);
         int lineAlpha = ColorUtil.getAlpha(outline);
         if (fillAlpha > 2) {
            collector.submitCustomGeometry(poseStack, FILL_TYPE, (pose, consumer) -> this.emitFaces(consumer, pose.pose(), area, fill));
         }

         if (lineAlpha > 2) {
            Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
            collector.submitCustomGeometry(
               poseStack, LINE_TYPE, (pose, consumer) -> this.emitEdges(consumer, pose.pose(), area, right, 0.012F, outline, lineAlpha)
            );
         }
      }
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

   private record RenderBox(BlockPos position, long time) {
   }
}
