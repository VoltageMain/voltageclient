package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.aura.AuraAttackHandler;
import dev.voltage.modules.impl.combat.aura.AuraChecks;
import dev.voltage.modules.impl.combat.aura.AuraShieldBreaker;
import dev.voltage.modules.impl.combat.aura.AuraTargetSelector;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.modules.impl.combat.aura.rotations.RotationController;
import dev.voltage.modules.impl.combat.aura.rotations.SnapRotation;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.TimerManager;
import dev.voltage.utils.combat.ServerSprintTracker;
import dev.voltage.utils.combat.SprintManager;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;

public final class Aura extends Module {
   private static final int AURA_ROTATION_PRIORITY = 5;
   public static Aura INSTANCE;
   private final Minecraft mc = Minecraft.getInstance();
   public static boolean canAttack = false;
   private long baseAttackTimerDelayMs = 450L;
   private long baseAttackProgressDelayMs = 450L;
   private static final long HASTE_ATTACK_TIMER_REDUCTION_MS = 70L;
   private float dynamicCooldownThreshold = 0.85F;
   private long dynamicTimerReduction = 0L;
   private static final int[] ATTACK_TICK_INTERVALS = new int[]{7, 8, 7, 8};
   private int attackIntervalIndex = 0;
   public final ModeSetting rotationMode = this.setting(
      new ModeSetting("Режим ротации", "Наведение", "ReallyWorld", "ReallyWorld", "Grim", "SpookyTime", "FunTime", "Test", "Neuro", "Снап", "HvH", "Matrix")
   );
   public final SliderSetting snapRandomizationStrengthBeforeHit = this.setting(
      new SliderSetting("Snap рандом до удара", "Снап", 10.0, 0.0, 16.0, 1.0).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final SliderSetting snapRandomizationStrengthOnHit = this.setting(
      new SliderSetting("Snap рандом при ударе", "Снап", 10.0, 0.0, 16.0, 1.0).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final SliderSetting snapLerpBeforeHit = this.setting(
      new SliderSetting("Snap плавность до удара", "Снап", 1.0, 0.0, 1.0, 0.1).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final SliderSetting snapLerpOnHit = this.setting(
      new SliderSetting("Snap плавность при ударе", "Снап", 1.0, 0.0, 1.0, 0.1).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final SliderSetting snapFovSetting = this.setting(
      new SliderSetting("Snap FOV", "Снап", 40.0, 0.0, 180.0, 1.0).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final SliderSetting snapHitTiming = this.setting(
      new SliderSetting("Snap тайминг удара", "Снап", 0.7, 0.0, 1.0, 0.05).visibleWhen(() -> "Снап".equals(this.rotationMode.get()))
   );
   public final BooleanSetting snapBypass = this.setting(new BooleanSetting("Обход", "Снап", false).visibleWhen(() -> "Снап".equals(this.rotationMode.get())));
   public final MultiSetting targets = this.setting(
      new MultiSetting(
         "Цели",
         "Атака",
         List.of("Игроки", "Игроки без брони", "Тиммейты", "Невидимые", "Боты", "Моб", "Животные"),
         "Игроки",
         "Игроки без брони",
         "Невидимые",
         "Моб"
      )
   );
   private final BooleanSetting attackThroughBlocks = this.setting(new BooleanSetting("Через блоки", "Атака", false));
   public final ModeSetting targetSorting = this.setting(
      new ModeSetting("Сортировка", "Атака", "Дистанция", "Дистанция", "Здоровье", "Броня")
   );
   public final MultiSetting attack = this.setting(new MultiSetting("Атака", "Атака", List.of("Ломать щит", "Во время еды"), "Ломать щит"));
   private final SliderSetting attackRange = this.setting(new SliderSetting("Дистанция атаки", "Атака", 3.0, 2.0, 6.0, 0.1));
   private final BooleanSetting tpsSynchronization = this.setting(new BooleanSetting("Синхронизация TPS", "Атака", true));
   private final BooleanSetting smartCrits = this.setting(new BooleanSetting("Умные криты", "Атака", true));
   private final BooleanSetting onlyCrits = this.setting(new BooleanSetting("Только криты", "Атака", true).visibleWhen(() -> !this.smartCrits.get()));
   private final ModeSetting sprintResetMode = this.setting(new ModeSetting("Сброс спринта", "Атака", "Умный", "Выкл", "Умный", "Обычный", "Пакетный"));
   private final ModeSetting correctionType = this.setting(new ModeSetting("Тип коррекции", "Наведение", "Таргетированная", "Свободный", "Таргетированная"));
   private final BooleanSetting resetCamera = this.setting(new BooleanSetting("Ресет камеры", "Наведение", false));
   private final ModeSetting raytraceMode = this.setting(new ModeSetting("Режим рейтрейса", "Атака", "Выкл", "Выкл", "Всегда", "Умный"));
   private final BooleanSetting raytraceWhenFlying = this.setting(
      new BooleanSetting("Проверка при полёте", "Атака", true).visibleWhen(() -> "Умный".equals(this.raytraceMode.get()))
   );
   private final BooleanSetting raytraceWhenSwimming = this.setting(
      new BooleanSetting("Проверка при плавании", "Атака", true).visibleWhen(() -> "Умный".equals(this.raytraceMode.get()))
   );
   private final BooleanSetting raytraceWhenMoving = this.setting(
      new BooleanSetting("Проверка при движении", "Атака", true).visibleWhen(() -> "Умный".equals(this.raytraceMode.get()))
   );
   private final BooleanSetting autoMove = this.setting(new BooleanSetting("Авто движение", "Основное", false));
   public static LivingEntity target = null;
   public static LivingEntity subconsciousTarget = null;
   public volatile long lastAttackTime = 0L;
   private long lastTargetActiveTime = 0L;
   private int nextCpsDelay = 0;
   public boolean firstAttack = true;
   private long snapBypassUntil = 0L;
   private Rotation headVector = new Rotation(0.0F, 0.0F);
   private LivingEntity lastRotationTarget = null;
   private volatile float cachedAttackCooldown = 1.0F;
   private volatile long cachedTimeUntilNextAttack = 0L;
   private boolean autoMoveActive = false;
   private boolean critDropLatch = false;
   private int critDropHoldTicks = 0;
   private final RotationController rotationController = new RotationController();
   private final AuraAttackHandler attackHandler = new AuraAttackHandler(this);
   private static final float CRIT_STRENGTH_THRESHOLD = 0.88F;

   public Aura() {
      super("Aura", "Автоматически атакует сущностей вокруг вас", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      target = null;
      subconsciousTarget = null;
      this.firstAttack = true;
      this.lastRotationTarget = null;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         this.headVector = new Rotation(mc.player.getYRot(), mc.player.getXRot());
      }

      this.cachedAttackCooldown = 1.0F;
      this.cachedTimeUntilNextAttack = 0L;
      this.updateAttackCooldownCache();
      SnapRotation.snapIdle = false;
      this.rotationController.setRotationMode(this.rotationMode.get());
      this.rotationController.onEnable();
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      boolean hadTargetRecently = System.currentTimeMillis() - this.lastTargetActiveTime <= 500L;
      if (hadTargetRecently || RotationStorage.instance.isRotating()) {
         this.snapCameraToLastRotation();
         RotationStorage.instance.stopRotation();
      }

      target = null;
      subconsciousTarget = null;
      this.firstAttack = true;
      this.lastRotationTarget = null;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         this.headVector = new Rotation(mc.player.getYRot(), mc.player.getXRot());
      }

      this.cachedAttackCooldown = 1.0F;
      this.cachedTimeUntilNextAttack = 0L;
      this.rotationController.onDisable();
   }

   @Override
   public void onClientTick() {
   }

   public void onAuraTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         this.updateAttackCooldownCache();
         if (!this.isCurrentTargetValid()) {
            AuraTargetSelector.TargetResult result = AuraTargetSelector.selectTargets(mc, this);
            target = result.mainTarget;
            subconsciousTarget = result.subconsciousTarget;
         }

         if (target != null && target.isAlive()) {
            this.lastTargetActiveTime = System.currentTimeMillis();
            this.updateSmartCrits();
            this.applyAuraRotation();
            canAttack = this.canAttack() && this.canAttackTarget();
            this.attackHandler.tryAttackCurrentTarget(mc, target);
         } else {
            this.firstAttack = true;
            this.lastRotationTarget = null;
            this.headVector.setYaw(mc.player.getYRot());
            this.headVector.setPitch(mc.player.getXRot());
            this.snapCameraToLastRotation();
            this.startSmoothAuraReset();
         }

         this.updateAutoMove();
      } else {
         target = null;
         subconsciousTarget = null;
         this.lastRotationTarget = null;
      }
   }

   private void updateAutoMove() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.autoMove.get()) {
         if (target != null && target.isAlive()) {
            this.handleAutoMove();
            this.autoMoveActive = true;
         } else if (this.autoMoveActive) {
            this.stopAutoMove();
            this.autoMoveActive = false;
         }
      } else {
         if (this.autoMoveActive) {
            this.stopAutoMove();
            this.autoMoveActive = false;
         }
      }
   }

   private void handleAutoMove() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && target != null && mc.options != null) {
         mc.options.keyUp.setDown(true);
         if (getAttackCooldown() > 0.1F) {
            mc.options.keyJump.setDown(true);
         }
      }
   }

   private void stopAutoMove() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.keyUp.setDown(false);
         mc.options.keyJump.setDown(false);
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (target != null && target.isAlive()) {
         if ("Таргетированная".equals(this.correctionType.get())) {
            MovingUtil.fixMovementTargeted(input, this.calculateTargetYawForMovement(target));
         } else if ("Свободный".equals(this.correctionType.get())) {
            MovingUtil.fixMovementFree(input);
         }
      }
   }

   private float calculateTargetYawForMovement(LivingEntity target) {
      Minecraft mc = Minecraft.getInstance();
      if (target != null && mc.player != null) {
         double motionX = target.getX() - target.xo;
         double motionZ = target.getZ() - target.zo;
         double speed = Math.sqrt(motionX * motionX + motionZ * motionZ);
         double predictedX = target.getX();
         double predictedZ = target.getZ();
         if (speed > 0.001) {
            predictedX += motionX / speed * 0.87;
            predictedZ += motionZ / speed * 0.87;
         }

         float newTargetYaw = (float)Math.toDegrees(Math.atan2(predictedZ - mc.player.getZ(), predictedX - mc.player.getX())) - 90.0F;
         return Mth.wrapDegrees(newTargetYaw);
      } else {
         return mc.player != null ? mc.player.getYRot() : 0.0F;
      }
   }

   private boolean canAttack() {
      Minecraft mc = Minecraft.getInstance();
      long now = System.currentTimeMillis();
      if (now - this.lastAttackTime < this.getAttackTimerDelay()) {
         return false;
      } else {
         float cooldownThreshold = AuraChecks.isHoldingCombatWeapon(mc)
            ? this.getTpsScaledCooldownThreshold(this.dynamicCooldownThreshold)
            : this.dynamicCooldownThreshold;
         if (AuraChecks.isHoldingCombatWeapon(mc) && this.cachedAttackCooldown < cooldownThreshold) {
            return false;
         } else {
            return now - this.lastAttackTime < this.scaleByTps(50L) ? false : this.cachedTimeUntilNextAttack <= 0L;
         }
      }
   }

   private long getAttackTimerDelay() {
      return this.scaleByTps(Math.max(0L, this.baseAttackTimerDelayMs - this.getHasteAttackTimerReduction()));
   }

   private long getAttackProgressDelay() {
      return this.scaleByTps(Math.max(1L, this.baseAttackProgressDelayMs - this.getHasteAttackTimerReduction()));
   }

   private long getHasteAttackTimerReduction() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0L;
      }

      MobEffectInstance haste = mc.player.getEffect(MobEffects.HASTE);
      return haste == null ? 0L : (haste.getAmplifier() + 1) * 70L;
   }

   private boolean canAttackTarget() {
      Minecraft mc = Minecraft.getInstance();
      return target == null ? false : this.attack.isSelected("Во время еды") || !mc.player.isUsingItem() || AuraShieldBreaker.isUsingShield(mc);
   }

   public boolean isLegacyClickMode() {
      return false;
   }

   public static boolean isLegacyClickModeStatic() {
      return false;
   }

   public static float getNormalizedAttackCooldown() {
      if (INSTANCE != null && Minecraft.getInstance().player != null) {
         INSTANCE.updateAttackCooldownCache();
         return Mth.clamp(INSTANCE.cachedAttackCooldown, 0.0F, 1.0F);
      } else {
         return 1.0F;
      }
   }

   private long scaleByTps(long ms) {
      if (!this.tpsSynchronization.get()) {
         return ms;
      }

      float factor = TimerManager.getTimer();
      return Math.max(1L, Math.round((float)ms * factor));
   }

   private float getTpsScaledCooldownThreshold(float baseThreshold) {
      if (!this.tpsSynchronization.get()) {
         return baseThreshold;
      }

      float tps = 20.0F;
      if (TpsSync.INSTANCE != null && TpsSync.INSTANCE.isEnabled()) {
         tps = TimerManager.getTimer() * 20.0F;
      }

      if (tps >= 19.8F) {
         return baseThreshold;
      }

      float factor = 20.0F / Math.max(tps, 10.0F);
      return Math.min(0.95F, baseThreshold * factor);
   }

   public boolean canDealCrit() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
       } else {
          boolean waitForCrit = this.smartCrits.get() || this.onlyCrits.get();
          if (!waitForCrit) {
             return true;
          } else {
             return AuraChecks.isHoldingCombatWeapon(mc) && mc.player.getAttackStrengthScale(0.5F) < 0.88F ? false : this.isCriticalFallWindow(mc);
          }
      }
   }

   private boolean isCriticalFallWindow(Minecraft mc) {
      return mc.player != null
         && !mc.player.onGround()
         && mc.player.getDeltaMovement().y < -0.08
         && mc.player.fallDistance > 0.05F
         && !mc.player.isSprinting()
         && !ServerSprintTracker.isServerSprinting();
   }

   public void updateSmartCrits() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || target == null || !target.isAlive()) {
         this.critDropLatch = false;
         this.critDropHoldTicks = 0;
      } else if (this.smartCrits.get() && !this.shouldBypassCritCheckForAttack()) {
         boolean nearApexOrFalling = !mc.player.onGround() && mc.player.getDeltaMovement().y < 0.15;
         boolean cooldownReadySoon = this.cachedAttackCooldown >= 0.7F || !AuraChecks.isHoldingCombatWeapon(mc);
         if (nearApexOrFalling
            && cooldownReadySoon
            && this.usesSmartSprintReset()
            && !Sprint.isSaveSprint()
            && SprintManager.isMovingForReset(mc.player)
            && mc.player.isSprinting()
            && (ServerSprintTracker.isServerSprinting() || mc.player.isSprinting())) {
            SprintManager.armPreHitReset();
         }
      } else {
         this.critDropLatch = false;
         this.critDropHoldTicks = 0;
      }
   }

   private void updateAttackCooldownCache() {
      Minecraft mc = Minecraft.getInstance();
      long now = System.currentTimeMillis();
      if (mc.player == null) {
         this.cachedAttackCooldown = 1.0F;
         this.cachedTimeUntilNextAttack = 0L;
      } else if (AuraChecks.isHoldingCombatWeapon(mc)) {
         float cooldown = mc.player.getAttackStrengthScale(0.5F);
         this.cachedAttackCooldown = Mth.clamp(cooldown, 0.0F, 1.0F);
         if (this.cachedAttackCooldown >= 0.83F) {
            this.cachedTimeUntilNextAttack = 0L;
         } else {
            long rawTime = (long)((0.83F - this.cachedAttackCooldown) * 1000.0F);
            this.cachedTimeUntilNextAttack = this.scaleByTps(rawTime);
         }
      } else {
         long timeSinceLastAttack = now - this.lastAttackTime;
         long progressDelay = this.getAttackProgressDelay();
         this.cachedAttackCooldown = Math.min(1.0F, (float)timeSinceLastAttack / (float)progressDelay);
         this.cachedTimeUntilNextAttack = Math.max(0L, progressDelay - timeSinceLastAttack);
      }
   }

   public String getSprintResetMode() {
      return this.sprintResetMode.get();
   }

   public boolean shouldGateAttackOnSprintReset() {
      return this.isEnabled() && !"Выкл".equals(this.sprintResetMode.get());
   }

   public boolean usesSmartSprintReset() {
      return this.sprintResetMode.is("Умный");
   }

   public boolean usesPacketSprintReset() {
      return this.sprintResetMode.is("Пакетный");
   }

   public boolean usesPreAttackSprintReset() {
      return this.sprintResetMode.is("Обычный") || this.sprintResetMode.is("Пакетный");
   }

   public boolean shouldPreventSprinting() {
      return this.shouldGateAttackOnSprintReset()
         && !Sprint.isSaveSprint()
         && (SprintManager.shouldDropForwardImpulse() || SprintManager.isResetPending(Minecraft.getInstance().player));
   }

   private void applyAuraRotation() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && target != null && target.isAlive()) {
         if ("Снап".equals(this.rotationMode.get()) && SnapRotation.snapIdle) {
            boolean targetChanged = this.lastRotationTarget != target;
            float yawDiff = Math.abs(Mth.wrapDegrees(mc.player.getYRot() - this.headVector.getYaw()));
            float pitchDiff = Math.abs(mc.player.getXRot() - this.headVector.getPitch());
            if (!targetChanged && yawDiff < 5.0F && pitchDiff < 5.0F) {
               return;
            }

            this.headVector.setYaw(mc.player.getYRot());
            this.headVector.setPitch(mc.player.getXRot());
            SnapRotation.snapIdle = false;
         }

         if ("Снап".equals(this.rotationMode.get())) {
            SnapRotation.snapRandomizationStrengthBeforeHit = this.snapRandomizationStrengthBeforeHit.get().floatValue();
            SnapRotation.snapRandomizationStrengthOnHit = this.snapRandomizationStrengthOnHit.get().floatValue();
            SnapRotation.snapLerpBeforeHit = this.snapLerpBeforeHit.get().floatValue();
            SnapRotation.snapLerpOnHit = this.snapLerpOnHit.get().floatValue();
            SnapRotation.snapFovSetting = this.snapFovSetting.get().floatValue();
            SnapRotation.snapHitTiming = this.snapHitTiming.get().floatValue();
            SnapRotation.snapBypassEnabled = this.snapBypass.get();
            SnapRotation.snapBypassUntil = this.snapBypassUntil;
         }

         String currentMode = this.rotationMode.get();
         if (!this.rotationController.getCurrentMode().equals(currentMode)) {
            this.rotationController.setRotationMode(currentMode);
         }

         boolean targetReacquired = this.lastRotationTarget != target;
         if (targetReacquired) {
            boolean resumeFromCurrent = RotationStorage.instance.isRotating();
            float seedYaw = resumeFromCurrent ? RotationStorage.instance.serverYaw() : mc.player.getYRot();
            float seedPitch = resumeFromCurrent ? RotationStorage.instance.serverPitch() : mc.player.getXRot();
            this.headVector.setYaw(seedYaw);
            this.headVector.setPitch(seedPitch);
            if (!resumeFromCurrent) {
               RotateModel activeModel = this.rotationController.getCurrentRotation();
               if (activeModel != null) {
                  activeModel.onDisable();
                  activeModel.onEnable();
               }
            }

            this.lastRotationTarget = target;
         }

         Rotation baseRotation;
         if (targetReacquired) {
            baseRotation = new Rotation(this.headVector.getYaw(), this.headVector.getPitch());
         } else {
            baseRotation = RotationStorage.instance.isRotating()
               ? new Rotation(RotationStorage.instance.serverYaw(), RotationStorage.instance.serverPitch())
               : new Rotation(this.headVector.getYaw(), this.headVector.getPitch());
         }

         Rotation newRotation = this.rotationController.update(baseRotation, target);
         if (newRotation != null) {
            this.headVector.setYaw(newRotation.getYaw());
            this.headVector.setPitch(newRotation.getPitch());
            // Модель ротации уже отдаёт плавную траекторию, поэтому отправляем её
            // на сервер как есть. Раньше поверх неё RotationStorage срезал ещё 38%
            // дельты за тик — серверная ротация отставала и удары уходили мимо.
            Rotation packetRotation = new Rotation(newRotation.getYaw(), newRotation.getPitch());
            RotationStorage.updateRaw(packetRotation, Float.MAX_VALUE, Float.MAX_VALUE, 28.0F, 22.0F, 0, 5, false);
         }
      } else {
         this.lastRotationTarget = null;
         this.startSmoothAuraReset();
      }
   }

   private void startSmoothAuraReset() {
      if (RotationStorage.instance.isRotating()) {
         RotationStorage.instance.stopRotation();
      }
   }

   private void snapCameraToLastRotation() {
      Minecraft m = Minecraft.getInstance();
      if (m.player != null && this.resetCamera.get()) {
         if (RotationStorage.instance.isRotating()) {
            if (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.controlsLocalPlayer()) {
               float yaw = RotationStorage.instance.serverYaw();
               float pitch = Mth.clamp(RotationStorage.instance.serverPitch(), -90.0F, 90.0F);
               m.player.setYRot(yaw);
               m.player.setXRot(pitch);
               m.player.yRotO = yaw;
               m.player.xRotO = pitch;
               m.player.yHeadRot = yaw;
               m.player.yHeadRotO = yaw;
               m.player.yBodyRot = yaw;
               m.player.yBodyRotO = yaw;
            }
         }
      }
   }

   public void onAttackPerformedByHandler(long attackTime) {
      this.lastAttackTime = attackTime;
      int currentTicks = ATTACK_TICK_INTERVALS[this.attackIntervalIndex % ATTACK_TICK_INTERVALS.length];
      this.attackIntervalIndex++;
      this.baseAttackTimerDelayMs = currentTicks * 50L;
      this.baseAttackProgressDelayMs = currentTicks * 50L;
      this.dynamicCooldownThreshold = 0.85F;
      if (this.mc.player != null && this.mc.player.getMainHandItem().getItem() instanceof AxeItem) {
         this.dynamicCooldownThreshold = 0.4F;
      }

      if ("Снап".equals(this.rotationMode.get()) && this.snapBypass.get()) {
         this.snapBypassUntil = System.currentTimeMillis() + ThreadLocalRandom.current().nextLong(100L, 171L);
         SnapRotation.snapIdle = false;
      }

      this.cachedAttackCooldown = 0.0F;
      this.cachedTimeUntilNextAttack = this.getAttackProgressDelay();
      this.firstAttack = false;
      this.critDropLatch = false;
      this.critDropHoldTicks = 0;
   }

   private boolean isCurrentTargetValid() {
      Minecraft mc = Minecraft.getInstance();
      if (target == null) {
         return false;
      } else if (!target.isAlive()) {
         return false;
      } else if (mc.player == null) {
         return false;
      } else if (target instanceof Player player && ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) {
         return false;
      } else {
         double safeRange = this.getEffectiveAttackRange() + 0.5;
         return mc.player.distanceTo(target) > safeRange ? false : AuraTargetSelector.isValid(mc, this, target, safeRange * safeRange, mc.player.position());
      }
   }

   public boolean isAttackThroughBlocksEnabled() {
      return this.attackThroughBlocks.get();
   }

   public double getEffectiveAttackRange() {
      return this.attackRange.get() - 0.05F;
   }

   public double getEffectiveSearchRange() {
      double baseRange = this.attackRange.get();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.isFallFlying()) {
         baseRange = 35.0;
      }

      return baseRange + 0.25;
   }

   public static float getAttackCooldown() {
      return getNormalizedAttackCooldown();
   }

   public boolean canAttackNow() {
      return this.canAttack();
   }

   public boolean canAttackTargetNow() {
      return this.canAttackTarget();
   }

   public boolean shouldBypassCritCheckForAttack() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null
         ? false
         : mc.player.isInWater()
            || mc.player.isInLava()
            || mc.player.onClimbable()
            || mc.player.isShiftKeyDown()
            || AuraChecks.isInCobweb(mc)
            || AuraChecks.isPlayerInBlocks(mc)
            || AuraChecks.hasAnySideCollision(mc)
            || AuraChecks.isHeadBlocked(mc)
            || mc.player.hasEffect(MobEffects.BLINDNESS)
            || mc.player.hasEffect(MobEffects.MINING_FATIGUE)
            || mc.player.hasEffect(MobEffects.SLOW_FALLING)
            || mc.player.hasEffect(MobEffects.LEVITATION)
            || mc.player.isFallFlying();
   }

   public String getRaytraceMode() {
      return this.raytraceMode.get();
   }

   public boolean isRaytraceEnabled() {
      return !"Выкл".equals(this.raytraceMode.get());
   }

   public boolean isTestRotationMode() {
      return "Test".equals(this.rotationMode.get());
   }

   public boolean isRaytraceWhenFlyingEnabled() {
      return this.raytraceWhenFlying.get();
   }

   public boolean isRaytraceWhenSwimmingEnabled() {
      return this.raytraceWhenSwimming.get();
   }

   public boolean isRaytraceWhenMovingEnabled() {
      return this.raytraceWhenMoving.get();
   }

   public boolean isHvHMode() {
      return "HvH".equals(this.rotationMode.get());
   }

   public float getRaytraceYawForAttack() {
      return RotationStorage.instance.isRotating() ? RotationStorage.instance.serverYaw() : (this.mc.player != null ? this.mc.player.getYRot() : 0.0F);
   }

   public float getRaytracePitchForAttack() {
      return RotationStorage.instance.isRotating() ? RotationStorage.instance.serverPitch() : (this.mc.player != null ? this.mc.player.getXRot() : 0.0F);
   }

   public boolean isFirstAttack() {
      return this.firstAttack;
   }
}
