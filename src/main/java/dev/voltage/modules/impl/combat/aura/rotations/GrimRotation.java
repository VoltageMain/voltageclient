package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Обычная (линейная) ротация под Grim: доводим взгляд к точке прицеливания
 * ограниченным шагом, без снапов и телепортации камеры. Шаг квантуется по GCD,
 * чтобы дельты совпадали с реальным движением мыши, а у самой цели доводка точная —
 * иначе удар уходит мимо из-за остатка в долю градуса.
 */
public final class GrimRotation extends RotateModel {
   private static final float MAX_YAW_STEP = 45.0F;
   private static final float MAX_PITCH_STEP = 30.0F;
   private static final float SLOW_RADIUS = 18.0F;
   private static final float SNAP_RADIUS = 1.2F;
   private static final float MIN_STEP = 0.01F;

   private LivingEntity lastTarget;
   private float lastYawStep;
   private float lastPitchStep;

   public GrimRotation() {
   }

   @Override
   public Rotation update(Rotation currentRotation, LivingEntity target) {
      if (this.mc.player == null || target == null || currentRotation == null) {
         return currentRotation;
      }

      if (target != this.lastTarget) {
         this.lastTarget = target;
         this.lastYawStep = 0.0F;
         this.lastPitchStep = 0.0F;
      }

      this.target = target;
      Rotation desired = this.calcAim(this.aimPoint(target));

      float yawDelta = Mth.wrapDegrees(desired.getYaw() - currentRotation.getYaw());
      float pitchDelta = Mth.clamp(desired.getPitch() - currentRotation.getPitch(), -90.0F, 90.0F);

      float yawStep = this.step(yawDelta, this.lastYawStep, MAX_YAW_STEP);
      float pitchStep = this.step(pitchDelta, this.lastPitchStep, MAX_PITCH_STEP);
      this.lastYawStep = yawStep;
      this.lastPitchStep = pitchStep;

      yawStep = quantizeOrZero(yawStep);
      pitchStep = quantizeOrZero(pitchStep);

      float yaw = currentRotation.getYaw() + yawStep;
      float pitch = Mth.clamp(currentRotation.getPitch() + pitchStep, -89.0F, 89.0F);

      // Доводка: у самой цели остаток меньше GCD не даст шага, а промах на доли
      // градуса на сервере уже режет хитбокс.
      if (Math.abs(yawDelta) <= SNAP_RADIUS) {
         yaw = currentRotation.getYaw() + yawDelta;
      }

      if (Math.abs(pitchDelta) <= SNAP_RADIUS) {
         pitch = currentRotation.getPitch() + pitchDelta;
      }

      return new Rotation(yaw, Mth.clamp(pitch, -89.0F, 89.0F));
   }

   /**
    * Плавное наращивание скорости: вблизи цели шаг маленький (как у руки),
    * на большом угле — почти мгновенный разворот в пределах лимита.
    */
   private float step(float delta, float previousStep, float maxStep) {
      float absolute = Math.abs(delta);
      float limit = maxStep;

      if (absolute < SLOW_RADIUS) {
         limit = Math.max(MIN_STEP, maxStep * (absolute / SLOW_RADIUS) * 0.85F);
      }

      float targetStep = Mth.clamp(delta, -limit, limit);
      float smoothed = previousStep + (targetStep - previousStep) * 0.65F;
      return Math.abs(smoothed) > Math.abs(delta) ? delta : smoothed;
   }

   private Vec3 aimPoint(LivingEntity target) {
      Vec3 velocity = target.getDeltaMovement();
      double predictedX = target.getX() + velocity.x * 0.6;
      double predictedZ = target.getZ() + velocity.z * 0.6;
      AABB box = target.getBoundingBox().move(predictedX - target.getX(), 0.0, predictedZ - target.getZ());
      Vec3 eyes = this.mc.player.getEyePosition();
      double minY = box.minY + box.getYsize() * 0.3;
      double maxY = box.minY + box.getYsize() * 0.85;
      double y = Mth.clamp(eyes.y, minY, maxY);
      return new Vec3((box.minX + box.maxX) * 0.5, y, (box.minZ + box.maxZ) * 0.5);
   }

   private static float quantizeOrZero(float step) {
      float quantized = GCDUtil.quantize(step);
      if (quantized == 0.0F && Math.abs(step) > 1.0E-4F) {
         float gcd = GCDUtil.getGCDValue();
         return gcd > 0.0F ? Math.copySign(gcd, step) : step;
      }

      return quantized;
   }
}
