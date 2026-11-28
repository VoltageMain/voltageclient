package dev.voltage.modules.impl.combat;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.aura.AuraChecks;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.impl.render.FreeLook;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.utils.math.GCDUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AimAssist extends Module {
   public static AimAssist INSTANCE;

   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
      EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
   };

   private final ModeSetting profile = this.setting(
      new ModeSetting("Античит", "Ротация", "Grim", "Grim", "Matrix", "Intave", "Legit", "Custom")
   );
   private final SliderSetting customSpeed = this.setting(
      new SliderSetting("Скорость", "Свои", 8.0, 1.0, 25.0, 0.1).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final SliderSetting customSmoothing = this.setting(
      new SliderSetting("Сглаживание", "Свои", 3.5, 0.5, 10.0, 0.1).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final SliderSetting customAcceleration = this.setting(
      new SliderSetting("Ускорение", "Свои", 2.0, 0.2, 15.0, 0.1).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final SliderSetting customNoise = this.setting(
      new SliderSetting("Дрожание", "Свои", 0.12, 0.0, 1.0, 0.01).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final SliderSetting customPrediction = this.setting(
      new SliderSetting("Предсказание", "Свои", 0.35, 0.0, 1.0, 0.01).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final SliderSetting customReaction = this.setting(
      new SliderSetting("Реакция (мс)", "Свои", 130.0, 0.0, 400.0, 10.0).visibleWhen(() -> this.profile.is("Custom"))
   );
   private final ModeSetting priority = this.setting(
      new ModeSetting("Приоритет", "Цели", "Угол", "Угол", "Дистанция", "Здоровье")
   );
   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Цели", 4.5, 1.0, 6.0, 0.1));
   private final SliderSetting fov = this.setting(new SliderSetting("Фов", "Цели", 360.0, 20.0, 360.0, 1.0));
   private final SliderSetting holdAfterHit = this.setting(new SliderSetting("Удержание после удара", "Цели", 5.0, 0.0, 30.0, 1.0));
   private final BooleanSetting onlyLastHit = this.setting(new BooleanSetting("Только ластхит", "Цели", false));
   private final BooleanSetting crossbowAim = this.setting(new BooleanSetting("Наводка с арбалетом", "Цели", false));
   private final SliderSetting crossbowRange = this.setting(
      new SliderSetting("Дистанция арбалета", "Цели", 20.0, 1.0, 100.0, 0.5).visibleWhen(this.crossbowAim::get)
   );
   private final MultiSetting targets = this.setting(
      new MultiSetting("Цели", "Цели", List.of("Только игроки", "Невидимые", "Только в броне", "Только в незерите", "Голые"), "Только игроки", "Голые")
   );
   private final MultiSetting conditions = this.setting(
      new MultiSetting(
         "Условия",
         "Цели",
         List.of(
            "Только с оружием",
            "Не целить в инвентаре",
            "Не целить при использовании",
            "Проверка стен",
            "Только по X",
            "Выкл. при смене мира",
            "Уступать Aura"
         ),
         "Только с оружием",
         "Не целить в инвентаре",
         "Не целить при использовании",
         "Проверка стен",
         "Уступать Aura"
      )
   );
   private final BooleanSetting respectMouse = this.setting(new BooleanSetting("Не мешать мыши", "Ротация", true));
   private final BooleanSetting gcdQuantize = this.setting(new BooleanSetting("GCD-квантование", "Ротация", true));

   private final Map<UUID, AimSample> samples = new HashMap<>();
   private LivingEntity target;
   private Entity lastHitTarget;
   private long targetSince;
   private long lastHitTime;
   private long reactionUntil;
   private long lastFrameNanos;
   private ResourceKey<Level> dimension;
   private Vec3 lastPlayerPos;
   private Vec3 lastTargetPos;
   private double teleportScore;
   private double yawVelocity;
   private double pitchVelocity;
   private double manualFactor;
   private float lastAppliedYaw;
   private float lastAppliedPitch;
   private boolean hasApplied;
   private double phaseYaw;
   private double phasePitch;
   private double phaseSpeedYaw;
   private double phaseSpeedPitch;
   private Vec3 aimOffset = Vec3.ZERO;
   private long aimOffsetUntil;

   public AimAssist() {
      super("AimAssist", "Плавно доводит прицел до выбранной цели", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.resetState();
         return;
      }

      if (FreeLook.INSTANCE != null && FreeLook.INSTANCE.isActive()) {
         this.clearTarget();
         return;
      }

      if (FreeCam.INSTANCE != null && FreeCam.INSTANCE.controlsLocalPlayer()) {
         this.clearTarget();
         return;
      }

      if (this.conditions.isSelected("Уступать Aura") && Aura.INSTANCE != null && Aura.INSTANCE.isEnabled()) {
         this.clearTarget();
         return;
      }

      ResourceKey<Level> currentDimension = mc.level.dimension();
      if (this.dimension == null) {
         this.dimension = currentDimension;
      } else if (!this.dimension.equals(currentDimension)) {
         if (this.conditions.isSelected("Выкл. при смене мира")) {
            this.setEnabled(false);
            return;
         }

         this.resetState();
         this.dimension = currentDimension;
         return;
      }

      Vec3 playerPos = mc.player.position();
      if (this.lastPlayerPos != null && playerPos.distanceToSqr(this.lastPlayerPos) > 64.0) {
         this.resetState();
         this.dimension = currentDimension;
      }

      this.lastPlayerPos = playerPos;
      if (this.conditions.isSelected("Не целить в инвентаре") && mc.gui.screen() instanceof AbstractContainerScreen) {
         this.clearTarget();
         return;
      }

      if (this.conditions.isSelected("Не целить при использовании") && mc.player.isUsingItem()) {
         this.clearTarget();
         return;
      }

      boolean crossbow = this.crossbowAim.get() && isChargedCrossbow(mc.player);
      if (this.conditions.isSelected("Только с оружием") && !hasCombatWeapon(mc.player) && !crossbow) {
         this.clearTarget();
         return;
      }

      double dt = this.frameTicks();
      LivingEntity selected = this.findTarget(crossbow);
      if (selected == null) {
         long holdMs = this.holdAfterHit.get().longValue() * 1000L;
         long now = System.currentTimeMillis();
         boolean retained = holdMs > 0L
            && (this.lastHitTarget != null && now - this.lastHitTime < holdMs || this.target != null && now - this.targetSince < holdMs);
         if (!retained) {
            this.clearTarget();
            return;
         }

         selected = this.target;
      }

      if (selected == null) {
         this.clearTarget();
         return;
      }

      Vec3 selectedPos = selected.position();
      if (selected == this.target && this.lastTargetPos != null) {
         double movement = selectedPos.distanceTo(this.lastTargetPos);
         double speed = movement / Math.max(dt, 0.05);
         this.teleportScore = speed > 3.0 ? this.teleportScore + speed - 3.0 : Math.max(0.0, this.teleportScore - 3.0 * dt);
         if (movement > 12.0 || this.teleportScore > 20.0) {
            this.samples.computeIfAbsent(selected.getUUID(), ignored -> new AimSample()).ignoreUntil = System.currentTimeMillis() + 250L;
            this.teleportScore = 0.0;
            this.lastTargetPos = selectedPos;
            return;
         }
      } else {
         this.teleportScore = 0.0;
      }

      this.lastTargetPos = selectedPos;
      if (selected != this.target) {
         this.target = selected;
         this.targetSince = System.currentTimeMillis();
         this.reactionUntil = this.targetSince + (long)this.tuning().reaction();
         this.yawVelocity = 0.0;
         this.pitchVelocity = 0.0;
         this.manualFactor = 0.0;
         this.hasApplied = false;
         this.resetNoise();
      }

      if (System.currentTimeMillis() < this.reactionUntil) {
         return;
      }

      if (crossbow) {
         this.applyRotation(selected, dt, true);
      } else {
         this.applyRotation(selected, dt, false);
      }
   }

   private void applyRotation(LivingEntity living, double dt, boolean crossbow) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return;
      }

      float currentYaw = mc.player.getYRot();
      float currentPitch = mc.player.getXRot();
      if (this.hasApplied) {
         double manualYaw = Math.abs(Mth.wrapDegrees(currentYaw - this.lastAppliedYaw));
         double manualPitch = Math.abs(currentPitch - this.lastAppliedPitch);
         double manual = manualYaw + manualPitch;
         if (manual > 0.06) {
            this.manualFactor = Math.min(1.0, this.manualFactor + manual * 0.35);
         } else {
            this.manualFactor *= Math.pow(0.72, Math.max(dt, 0.05));
         }
      } else {
         this.manualFactor = 0.0;
      }

      double assist = this.respectMouse.get() ? 1.0 - 0.7 * Mth.clamp(this.manualFactor, 0.0, 1.0) : 1.0;
      double distance = mc.player.distanceTo(living);
      Vec3 point = this.aimPoint(living, distance, crossbow);
      float[] desired = this.rotationsTo(point);
      Tuning tuning = this.tuning();

      this.phaseYaw += this.phaseSpeedYaw * dt;
      this.phasePitch += this.phaseSpeedPitch * dt;
      desired[0] = (float)(desired[0] + Math.sin(this.phaseYaw) * tuning.noise() * 0.32);
      desired[1] = (float)(desired[1] + Math.cos(this.phasePitch) * tuning.noise() * 0.2);

      double yawError = Mth.wrapDegrees(desired[0] - currentYaw);
      double pitchError = desired[1] - currentPitch;
      boolean xOnly = this.conditions.isSelected("Только по X");
      if (xOnly) {
         pitchError = 0.0;
      }

      double angle = Math.hypot(yawError, pitchError);
      if (angle < 0.01) {
         return;
      }

      double targetAngular = Math.max(0.25, Math.toDegrees(Math.atan2(living.getBbWidth(), Math.max(distance, 0.1))));
      double fitts = Math.log(1.0 + angle / (targetAngular * 0.5)) / Math.log(1.0 + 90.0 / (targetAngular * 0.5));
      double peak = tuning.speed() * Mth.clamp(0.2 + fitts * 0.8, 0.2, 1.0);
      double omega = 2.0 / Math.max(0.5, tuning.smoothing());
      double maxAcceleration = tuning.acceleration();

      double yawAcceleration = omega * omega * yawError - 2.0 * tuning.damping() * omega * this.yawVelocity;
      double pitchAcceleration = (omega * 0.88) * (omega * 0.88) * pitchError - 2.0 * tuning.damping() * (omega * 0.88) * this.pitchVelocity;
      this.yawVelocity += this.limit(yawAcceleration, maxAcceleration) * dt;
      this.pitchVelocity += this.limit(pitchAcceleration, maxAcceleration * 0.8) * dt;
      this.yawVelocity = Mth.clamp(this.yawVelocity, -peak, peak);
      this.pitchVelocity = Mth.clamp(this.pitchVelocity, -peak * 0.8, peak * 0.8);

      double yawStep = this.yawVelocity * dt * assist;
      double pitchStep = this.pitchVelocity * dt * assist;
      yawStep = this.limitOvershoot(yawStep, yawError, 1.08);
      pitchStep = this.limitOvershoot(pitchStep, pitchError, 1.0);

      if (this.gcdQuantize.get()) {
         yawStep = this.quantize(yawStep, yawError);
         pitchStep = this.quantize(pitchStep, pitchError);
      }

      if (Math.abs(yawStep) < 0.0005 && Math.abs(pitchStep) < 0.0005) {
         return;
      }

      float newYaw = currentYaw + (float)yawStep;
      float newPitch = Mth.clamp(currentPitch + (float)pitchStep, -89.0F, 89.0F);
      mc.player.setYRot(newYaw);
      mc.player.setXRot(newPitch);
      this.lastAppliedYaw = newYaw;
      this.lastAppliedPitch = newPitch;
      this.hasApplied = true;
   }

   private Vec3 aimPoint(LivingEntity living, double distance, boolean crossbow) {
      AABB box = living.getBoundingBox();
      Vec3 eye = Minecraft.getInstance().player.getEyePosition();
      if (box.inflate(0.05).contains(eye)) {
         return box.getCenter();
      }

      if (distance < 1.9) {
         return new Vec3(
            Mth.clamp(eye.x, box.minX, box.maxX),
            Mth.clamp(eye.y, box.minY, box.maxY),
            Mth.clamp(eye.z, box.minZ, box.maxZ)
         );
      }

      Vec3 velocity = living.getDeltaMovement();
      double lead = this.tuning().prediction() * (0.35 + distance * 0.09);
      Vec3 center = box.getCenter().add(velocity.scale(lead));
      this.updateAimOffset(living);
      double height = crossbow ? this.crossbowHeight(distance) : 0.58 + Math.sin(this.phasePitch * 0.7) * 0.015;
      return new Vec3(
         center.x + this.aimOffset.x,
         box.minY + box.getYsize() * Mth.clamp(height, 0.2, 0.9) + this.aimOffset.y,
         center.z + this.aimOffset.z
      );
   }

   private void updateAimOffset(LivingEntity living) {
      long now = System.currentTimeMillis();
      if (now < this.aimOffsetUntil) {
         return;
      }

      ThreadLocalRandom random = ThreadLocalRandom.current();
      double spread = Math.max(0.03, living.getBbWidth() * 0.18);
      this.aimOffset = new Vec3(
         random.nextDouble(-spread, spread),
         random.nextDouble(-0.05, 0.05),
         random.nextDouble(-spread, spread)
      );
      this.aimOffsetUntil = now + random.nextLong(350L, 800L);
   }

   private double crossbowHeight(double distance) {
      if (distance <= 4.0) {
         return 0.55;
      }

      if (distance <= 12.0) {
         return 0.55 + (distance - 4.0) / 8.0 * 0.3;
      }

      return 0.85 + Mth.clamp((distance - 12.0) / 13.0, 0.0, 1.0) * 0.2;
   }

   private LivingEntity findTarget(boolean crossbow) {
      Minecraft mc = Minecraft.getInstance();
      double maxRange = crossbow ? this.crossbowRange.get() : this.range.get();
      double halfFov = crossbow ? 45.0 : this.fov.get() / 2.0;
      long now = System.currentTimeMillis();
      this.samples.entrySet().removeIf(entry -> now - entry.getValue().lastSeen > 2000L);
      if (this.onlyLastHit.get()) {
         return this.lastHitTarget instanceof LivingEntity living && this.valid(living, maxRange, halfFov, true) ? living : null;
      }

      long holdMs = this.holdAfterHit.get().longValue() * 1000L;
      Entity locked = null;
      if (holdMs > 0L) {
         if (this.lastHitTarget != null && now - this.lastHitTime < holdMs) {
            locked = this.lastHitTarget;
         } else if (this.target != null && now - this.targetSince < holdMs) {
            locked = this.target;
         }
      }

      if (locked instanceof LivingEntity living && this.valid(living, maxRange, halfFov, true)) {
         return living;
      }

      LivingEntity best = null;
      double bestScore = Double.MAX_VALUE;
      AABB search = mc.player.getBoundingBox().inflate(maxRange);
      for (LivingEntity living : mc.level.getEntitiesOfClass(LivingEntity.class, search)) {
         if (!this.valid(living, maxRange, halfFov, false)) {
            continue;
         }

         AimSample sample = this.samples.computeIfAbsent(living.getUUID(), ignored -> new AimSample());
         Vec3 pos = living.position();
         if (sample.position != null) {
            double movement = pos.distanceTo(sample.position);
            double seconds = Math.max(1L, now - sample.lastSeen) / 1000.0;
            if (movement > 12.0 || movement / seconds > 60.0) {
               sample.ignoreUntil = now + 200L;
            }
         }

         sample.position = pos;
         sample.lastSeen = now;
         if (now < sample.ignoreUntil) {
            continue;
         }

         double score = switch (this.priority.get()) {
            case "Здоровье" -> living.getHealth();
            case "Угол" -> this.angleTo(living);
            default -> mc.player.distanceTo(living);
         };
         if (score < bestScore) {
            bestScore = score;
            best = living;
         }
      }

      if (this.target != null && best != null && best != this.target && this.valid(this.target, maxRange, halfFov, true)) {
         double oldScore = switch (this.priority.get()) {
            case "Здоровье" -> this.target.getHealth();
            case "Угол" -> this.angleTo(this.target);
            default -> mc.player.distanceTo(this.target);
         };
         double hysteresis = this.priority.is("Угол") ? 8.0 : (this.priority.is("Здоровье") ? 4.0 : 0.75);
         if (bestScore > oldScore - hysteresis) {
            return this.target;
         }
      }

      return best;
   }

   private boolean valid(LivingEntity living, double maxRange, double halfFov, boolean retained) {
      Minecraft mc = Minecraft.getInstance();
      if (living == mc.player || !living.isAlive() || living.getHealth() <= 0.0F || living instanceof ArmorStand || living.isSpectator()) {
         return false;
      }

      if (this.targets.isSelected("Только игроки") && !(living instanceof Player)) {
         return false;
      }

      if (living instanceof Player player) {
         if (ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) {
            return false;
         }

         if (AntiBot.checkBot(player)) {
            return false;
         }
      }

      if (!this.targets.isSelected("Невидимые") && living.isInvisible()) {
         return false;
      }

      boolean armoured = hasArmor(living);
      if (this.targets.isSelected("Только в броне") && !armoured) {
         return false;
      }

      if (this.targets.isSelected("Только в незерите") && !hasNetherite(living)) {
         return false;
      }

      if (!this.targets.isSelected("Голые") && !armoured) {
         return false;
      }

      double distance = mc.player.distanceTo(living);
      if (distance > maxRange || distance < 0.5) {
         return false;
      }

      if (this.angleTo(living) > halfFov) {
         return false;
      }

      if (this.conditions.isSelected("Проверка стен") && !mc.player.hasLineOfSight(living)) {
         return false;
      }

      AimSample sample = this.samples.get(living.getUUID());
      return retained || sample == null || System.currentTimeMillis() >= sample.ignoreUntil;
   }

   @Override
   public void onAttack(Entity attacked) {
      if (attacked instanceof LivingEntity living && this.basicTarget(living)) {
         this.lastHitTarget = attacked;
         this.lastHitTime = System.currentTimeMillis();
      }
   }

   private boolean basicTarget(LivingEntity living) {
      return living.isAlive()
         && !(living instanceof ArmorStand)
         && !(living instanceof Player player && ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString()));
   }

   private float[] rotationsTo(Vec3 point) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 eye = mc.player.getEyePosition();
      double dx = point.x - eye.x;
      double dy = point.y - eye.y;
      double dz = point.z - eye.z;
      return new float[]{
         (float)Math.toDegrees(Math.atan2(-dx, dz)),
         (float)(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))))
      };
   }

   private double angleTo(LivingEntity living) {
      float[] rotation = this.rotationsTo(living.position().add(0.0, living.getBbHeight() * 0.6, 0.0));
      Minecraft mc = Minecraft.getInstance();
      return Math.hypot(Mth.wrapDegrees(rotation[0] - mc.player.getYRot()), rotation[1] - mc.player.getXRot());
   }

   private Tuning tuning() {
      return switch (this.profile.get()) {
         case "Matrix" -> new Tuning(14.0, 3.0, 3.2, 0.18, 0.42, 105.0, 0.93);
         case "Intave" -> new Tuning(7.0, 5.0, 1.4, 0.08, 0.3, 180.0, 0.98);
         case "Legit" -> new Tuning(5.0, 6.0, 1.0, 0.22, 0.25, 220.0, 1.0);
         case "Custom" -> new Tuning(
            this.customSpeed.get(),
            this.customSmoothing.get(),
            this.customAcceleration.get(),
            this.customNoise.get(),
            this.customPrediction.get(),
            this.customReaction.get(),
            0.95
         );
         default -> new Tuning(9.0, 4.0, 2.0, 0.12, 0.35, 140.0, 0.96);
      };
   }

   private double frameTicks() {
      long now = System.nanoTime();
      if (this.lastFrameNanos == 0L) {
         this.lastFrameNanos = now;
         return 0.333;
      }

      double ticks = (now - this.lastFrameNanos) / 5.0E7;
      this.lastFrameNanos = now;
      return Mth.clamp(ticks, 0.02, 2.0);
   }

   private double quantize(double step, double error) {
      if (Math.abs(step) < 1.0E-5) {
         return 0.0;
      }

      float quantized = GCDUtil.quantize((float)step);
      if (Math.abs(quantized) < 1.0E-5) {
         float gcd = GCDUtil.getGCDValue();
         if (gcd > 0.0F) {
            return Math.copySign(Math.min(gcd, Math.abs(error)), step);
         }
      }

      return Math.copySign(Math.min(Math.abs(quantized), Math.abs(error)), quantized);
   }

   private double limitOvershoot(double step, double error, double factor) {
      if (Math.abs(step) <= Math.abs(error) * factor) {
         return step;
      }

      return error * factor;
   }

   private double limit(double value, double max) {
      return Mth.clamp(value, -max, max);
   }

   private void resetNoise() {
      ThreadLocalRandom random = ThreadLocalRandom.current();
      this.phaseYaw = random.nextDouble(Math.PI * 2.0);
      this.phasePitch = random.nextDouble(Math.PI * 2.0);
      this.phaseSpeedYaw = random.nextDouble(0.04, 0.13);
      this.phaseSpeedPitch = random.nextDouble(0.03, 0.1);
   }

   private void clearTarget() {
      this.target = null;
      this.targetSince = 0L;
      this.lastTargetPos = null;
      this.teleportScore = 0.0;
      this.yawVelocity = 0.0;
      this.pitchVelocity = 0.0;
      this.hasApplied = false;
      this.aimOffset = Vec3.ZERO;
      this.aimOffsetUntil = 0L;
   }

   private void resetState() {
      this.clearTarget();
      this.lastHitTarget = null;
      this.lastHitTime = 0L;
      this.reactionUntil = 0L;
      this.lastFrameNanos = 0L;
      this.dimension = null;
      this.lastPlayerPos = null;
      this.manualFactor = 0.0;
      this.samples.clear();
      this.resetNoise();
   }

   @Override
   protected void onEnable() {
      this.resetState();
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }

   public LivingEntity getTarget() {
      return this.target;
   }

   private static boolean hasArmor(LivingEntity living) {
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         if (!living.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private static boolean hasNetherite(LivingEntity living) {
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         ItemStack stack = living.getItemBySlot(slot);
         if (stack.is(Items.NETHERITE_HELMET)
            || stack.is(Items.NETHERITE_CHESTPLATE)
            || stack.is(Items.NETHERITE_LEGGINGS)
            || stack.is(Items.NETHERITE_BOOTS)) {
            return true;
         }
      }

      return false;
   }

   private static boolean hasCombatWeapon(Player player) {
      return AuraChecks.isHoldingCombatWeapon(Minecraft.getInstance());
   }

   private static boolean isChargedCrossbow(Player player) {
      return player.getMainHandItem().getItem() instanceof CrossbowItem && CrossbowItem.isCharged(player.getMainHandItem())
         || player.getOffhandItem().getItem() instanceof CrossbowItem && CrossbowItem.isCharged(player.getOffhandItem());
   }

   private record Tuning(
      double speed,
      double smoothing,
      double acceleration,
      double noise,
      double prediction,
      double reaction,
      double damping
   ) {
   }

   private static final class AimSample {
      private Vec3 position;
      private long lastSeen;
      private long ignoreUntil;
   }
}
