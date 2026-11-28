package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * HvH-ротация: мгновенный довод на цель.
 * <p>
 * В отличие от плавных моделей не тратит тики на разгон: угол выставляется
 * сразу, поэтому в плотном контакте (когда соперник крутится вплотную)
 * серверная ротация не отстаёт и удары не уходят мимо. Вплотную целимся в
 * ближайшую точку хитбокса, а не в центр модели — иначе при дистанции меньше
 * блока вектор взгляда уходит за цель.
 */
public final class HvHRotation extends RotateModel {
   private static final float JITTER_DEGREES = 0.35F;
   private static final double CLOSE_RANGE = 1.9;

   @Override
   public Rotation update(Rotation current, LivingEntity target) {
      if (this.mc.player == null || target == null) {
         return current;
      }

      this.target = target;
      Vec3 aim = this.aimPoint(target);
      Vec3 eye = this.mc.player.getEyePosition();
      Vec3 diff = aim.subtract(eye);
      double horizontal = Math.sqrt(diff.x * diff.x + diff.z * diff.z);

      float yaw = (float)Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(diff.y, horizontal)));

      yaw += (this.random.nextFloat() - 0.5F) * JITTER_DEGREES * 2.0F;
      pitch += (this.random.nextFloat() - 0.5F) * JITTER_DEGREES * 2.0F;
      pitch = Mth.clamp(pitch, -89.0F, 89.0F);

      float newYaw = current.getYaw() + GCDUtil.quantize(Mth.wrapDegrees(yaw - current.getYaw()));
      float newPitch = current.getPitch() + GCDUtil.quantize(pitch - current.getPitch());
      return new Rotation(newYaw, Mth.clamp(newPitch, -89.0F, 89.0F));
   }

   private Vec3 aimPoint(LivingEntity target) {
      AABB box = target.getBoundingBox();
      Vec3 eye = this.mc.player.getEyePosition();
      Vec3 center = box.getCenter();

      if (box.inflate(0.05).contains(eye)) {
         return center;
      }

      double distance = eye.distanceTo(center);
      if (distance <= 0.08) {
         return center;
      }

      if (distance <= CLOSE_RANGE) {
         return new Vec3(
            Mth.clamp(eye.x, box.minX, box.maxX),
            Mth.clamp(eye.y, box.minY, box.maxY),
            Mth.clamp(eye.z, box.minZ, box.maxZ)
         );
      }

      Vec3 velocity = target.getDeltaMovement();
      Vec3 aim = new Vec3(center.x, box.minY + box.getYsize() * 0.55, center.z);
      return aim.add(velocity.scale(0.45));
   }
}
