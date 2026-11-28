package dev.voltage.utils.player;

import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class BoostUtils {
   private static final float BASE_HORIZONTAL = 1.61F;
   private static final float BASE_VERTICAL = 1.5F;
   private static final float[] YAW_TABLE = new float[]{
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.62F,
      1.62F,
      1.62F,
      1.63F,
      1.63F,
      1.64F,
      1.65F,
      1.65F,
      1.66F,
      1.67F,
      1.68F,
      1.69F,
      1.7F,
      1.71F,
      1.72F,
      1.73F,
      1.73F,
      1.75F,
      1.76F,
      1.78F,
      1.79F,
      1.81F,
      1.83F,
      1.85F,
      1.87F,
      1.89F,
      1.91F,
      1.93F,
      1.95F,
      1.98F,
      2.01F,
      2.03F,
      2.06F,
      2.09F,
      2.12F,
      2.16F,
      2.19F,
      2.23F,
      2.27F,
      2.31F,
      2.35F,
      2.31F,
      2.27F,
      2.23F,
      2.19F,
      2.16F,
      2.12F,
      2.09F,
      2.06F,
      2.03F,
      2.01F,
      1.98F,
      1.95F,
      1.93F,
      1.89F,
      1.87F,
      1.85F,
      1.83F,
      1.81F,
      1.79F,
      1.78F,
      1.76F,
      1.75F,
      1.73F,
      1.72F,
      1.71F,
      1.7F,
      1.69F,
      1.68F,
      1.67F,
      1.66F,
      1.65F,
      1.64F,
      1.63F,
      1.63F,
      1.63F,
      1.62F,
      1.62F,
      1.62F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F
   };
   private static final float[] PITCH_TABLE = new float[]{
      1.61F,
      1.61F,
      1.61F,
      1.62F,
      1.62F,
      1.62F,
      1.63F,
      1.63F,
      1.64F,
      1.65F,
      1.65F,
      1.66F,
      1.67F,
      1.68F,
      1.69F,
      1.7F,
      1.71F,
      1.72F,
      1.73F,
      1.73F,
      1.75F,
      1.76F,
      1.78F,
      1.79F,
      1.81F,
      1.83F,
      1.85F,
      1.87F,
      1.89F,
      1.91F,
      1.93F,
      1.95F,
      1.98F,
      2.01F,
      2.03F,
      2.06F,
      2.09F,
      2.12F,
      2.16F,
      2.19F,
      2.23F,
      2.24F,
      2.21F,
      2.21F,
      2.21F,
      2.23F,
      2.23F,
      2.19F,
      2.16F,
      2.12F,
      2.09F,
      2.06F,
      2.03F,
      2.01F,
      1.98F,
      1.95F,
      1.93F,
      1.89F,
      1.87F,
      1.85F,
      1.83F,
      1.81F,
      1.79F,
      1.78F,
      1.76F,
      1.75F,
      1.73F,
      1.72F,
      1.71F,
      1.7F,
      1.69F,
      1.68F,
      1.67F,
      1.66F,
      1.65F,
      1.64F,
      1.63F,
      1.63F,
      1.63F,
      1.62F,
      1.62F,
      1.62F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F,
      1.61F
   };

   public static Vec3 getBoost(LivingEntity entity) {
      float speed = getRageSpeed(entity);
      Vec3 vec3d = entity.getLookAngle();
      Vec3 oldVelocity = Vec3.directionFromRotation(entity.getXRot(), entity.getYRot()).scale(speed);
      float f = entity.getXRot() * (float) (Math.PI / 180.0);
      double d = Math.sqrt(vec3d.x * vec3d.x + vec3d.z * vec3d.z);
      double e = Math.sqrt(oldVelocity.x * oldVelocity.x + oldVelocity.z * oldVelocity.z);
      boolean bl = entity.getDeltaMovement().y <= 0.0;
      double g = bl && entity.hasEffect(MobEffects.SLOW_FALLING) ? Math.min(entity.getGravity(), 0.01) : entity.getGravity();
      double h = Mth.square(Math.cos(f));
      oldVelocity = oldVelocity.add(0.0, g * (-1.0 + h * 0.75), 0.0);
      if (oldVelocity.y < 0.0 && d > 0.0) {
         double i = oldVelocity.y * -0.1 * h;
         oldVelocity = oldVelocity.add(vec3d.x * i / d, i, vec3d.z * i / d);
      }

      if (f < 0.0F && d > 0.0) {
         double i = e * -Mth.sin(f) * 0.04;
         oldVelocity = oldVelocity.add(-vec3d.x * i / d, i * 3.2, -vec3d.z * i / d);
      }

      if (d > 0.0) {
         oldVelocity = oldVelocity.add((vec3d.x / d * e - oldVelocity.x) * 0.1, 0.0, (vec3d.z / d * e - oldVelocity.z) * 0.1);
      }

      double length = oldVelocity.length();
      return new Vec3(length, length, length).multiply(0.99, 0.98, 0.99);
   }

   private static float getRageSpeed(LivingEntity entity) {
      float yawAbs = Math.abs(Mth.wrapDegrees(entity.getYRot()));
      float yawFolded = foldYaw(yawAbs);
      float pitchAbs = Math.abs(clampPitch(entity.getXRot()));
      if (pitchAbs >= 70.0F && pitchAbs <= 90.0F) {
         return 1.615F;
      }

      float yawSpeed = YAW_TABLE[Math.min((int)Math.ceil(yawFolded), 90)];
      int pitchIndex = Math.min((int)Math.ceil(pitchAbs), PITCH_TABLE.length - 1);
      float pitchSpeed = PITCH_TABLE[pitchIndex];
      float speed = pitchAbs >= 75.0F ? pitchSpeed : Math.max(yawSpeed, pitchSpeed);
      return Math.max(speed, pitchAbs >= 75.0F ? 1.5F : 1.61F);
   }

   private static float foldYaw(float yawAbs) {
      float folded180 = yawAbs > 180.0F ? 360.0F - yawAbs : yawAbs;
      return folded180 > 90.0F ? 180.0F - folded180 : folded180;
   }

   private static float clampPitch(float pitch) {
      return Math.max(-90.0F, Math.min(90.0F, pitch));
   }

   public static Vec3 getBoostslime(LivingEntity entity) {
      return getBoostCustom(entity, 42.0F);
   }

   public static Vec3 getBoostbravo(LivingEntity entity) {
      return getBoostCustom(entity, 39.0F);
   }

   public static Vec3 getBoostrw(LivingEntity entity) {
      return getBoostCustom(entity, 33.2F);
   }

   public static Vec3 getBoostCustom(LivingEntity entity, float targetBps) {
      float maxSpeed = targetBps / 20.0F;
      float yaw = Math.abs((entity.getYRot() - 360.0F) % 360.0F);
      float pitch = entity.getXRot();
      float minSpeed = Math.min(maxSpeed * 0.7F, 1.67F);
      float[] centers = new float[]{45.0F, 135.0F, 225.0F, 315.0F};
      float minDiff = 9999.0F;

      for (float c : centers) {
         float diff = Math.abs(yaw - c);
         if (diff < minDiff) {
            minDiff = diff;
         }
      }

      float yawFactor = 1.0F - minDiff / 45.0F;
      yawFactor = Math.max(0.0F, Math.min(1.0F, yawFactor));
      float pitchFactor = getPitchFactor(pitch);
      float combinedFactor = yawFactor * pitchFactor;
      float speed = minSpeed + (maxSpeed - minSpeed) * combinedFactor;
      Vec3 vec3d = entity.getLookAngle();
      Vec3 oldVelocity = Vec3.directionFromRotation(pitch, entity.getYRot()).scale(speed);
      float f = pitch * (float) (Math.PI / 180.0);
      double d = Math.sqrt(vec3d.x * vec3d.x + vec3d.z * vec3d.z);
      double e = Math.sqrt(oldVelocity.x * oldVelocity.x + oldVelocity.z * oldVelocity.z);
      boolean bl = entity.getDeltaMovement().y <= 0.0;
      double g = bl && entity.hasEffect(MobEffects.SLOW_FALLING) ? Math.min(entity.getGravity(), 0.01) : entity.getGravity();
      double h = Mth.square(Math.cos(f));
      oldVelocity = oldVelocity.add(0.0, g * (-1.0 + h * 0.75), 0.0);
      if (oldVelocity.y < 0.0 && d > 0.0) {
         double i = oldVelocity.y * -0.1 * h;
         oldVelocity = oldVelocity.add(vec3d.x * i / d, i, vec3d.z * i / d);
      }

      if (f < 0.0F && d > 0.0) {
         double i = e * -Mth.sin(f) * 0.04;
         oldVelocity = oldVelocity.add(-vec3d.x * i / d, i * 3.2, -vec3d.z * i / d);
      }

      if (d > 0.0) {
         oldVelocity = oldVelocity.add((vec3d.x / d * e - oldVelocity.x) * 0.1, 0.0, (vec3d.z / d * e - oldVelocity.z) * 0.1);
      }

      double length = oldVelocity.length();
      return new Vec3(length, length, length).multiply(0.99, 0.98, 0.99);
   }

   private static float getPitchFactor(float pitch) {
      float absPitch = Math.abs(pitch);
      if (absPitch <= 5.0F) {
         return 1.0F;
      } else if (absPitch <= 15.0F) {
         return 0.95F;
      } else if (absPitch <= 25.0F) {
         return 0.85F;
      } else if (absPitch <= 35.0F) {
         return 0.75F;
      } else if (absPitch <= 45.0F) {
         return 0.65F;
      } else if (absPitch <= 55.0F) {
         return 0.55F;
      } else if (absPitch <= 65.0F) {
         return 0.45F;
      } else {
         return absPitch <= 75.0F ? 0.35F : 0.25F;
      }
   }

   private BoostUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
