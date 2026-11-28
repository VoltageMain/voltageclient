package dev.voltage.utils.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class PredictUtils {
   private static final Map<UUID, PredictUtils.PositionData> positionCache = new ConcurrentHashMap<>();

   public static void updateEntity(LivingEntity entity) {
      PredictUtils.PositionData data = positionCache.computeIfAbsent(entity.getUUID(), k -> new PredictUtils.PositionData());
      data.update(entity.getX(), entity.getY(), entity.getZ());
   }

   public static PredictUtils.PositionData getData(LivingEntity entity) {
      return positionCache.get(entity.getUUID());
   }

   public static Vec3 predict(LivingEntity entity, int ticks, float extraForward, boolean isMeFlying) {
      PredictUtils.PositionData data = getData(entity);
      Vec3 pos = new Vec3(entity.getX(), entity.getY() + entity.getEyeHeight() / 2.0F, entity.getZ());
      if (data == null) {
         return predictElytraPhysics(entity, pos, ticks);
      }

      Vec3 forward = data.getResolvedForward();
      double speed = data.getLastSpeed();
      boolean isHighSpeed = data.isSpeedChanged();
      if (entity.isFallFlying()) {
         double horizontalSpeed = Math.hypot(forward.x, forward.z) * 20.0;
         double verticalSpeed = Math.abs(forward.y) * 20.0;
         if (horizontalSpeed <= 5.0 && verticalSpeed <= 5.0) {
            return pos;
         }

         boolean shouldPredict = isMeFlying && entity.isFallFlying() && isHighSpeed;
         float predictMultiplier = shouldPredict ? ticks + 2 + extraForward : ticks;
         Vec3 linearPredict = pos.add(forward.scale(predictMultiplier));
         Vec3 physicsPredict = predictElytraPhysics(entity, pos, ticks);
         double weight = Mth.clamp(speed / 50.0, 0.3, 0.9);
         return new Vec3(
            Mth.lerp(weight, physicsPredict.x, linearPredict.x),
            Mth.lerp(weight, physicsPredict.y, linearPredict.y),
            Mth.lerp(weight, physicsPredict.z, linearPredict.z)
         );
      } else {
         return speed > 1.0 ? pos.add(forward.scale(ticks)) : pos;
      }
   }

   public static Vec3 predict(LivingEntity entity, Vec3 pos, int ticks) {
      PredictUtils.PositionData data = getData(entity);
      if (data != null && entity.isFallFlying()) {
         Vec3 forward = data.getResolvedForward();
         double horizontalSpeed = Math.hypot(forward.x, forward.z) * 20.0;
         double verticalSpeed = Math.abs(forward.y) * 20.0;
         return horizontalSpeed <= 5.0 && verticalSpeed <= 5.0 ? pos : pos.add(forward.scale(ticks));
      } else {
         return predictElytraPhysics(entity, pos, ticks);
      }
   }

   public static Vec3 predictElytraPhysics(LivingEntity entity, Vec3 pos, int ticks) {
      Vec3 velocity = entity.getDeltaMovement();
      if (!entity.isFallFlying()) {
         return pos.add(velocity.scale(ticks));
      }

      double horizontalDelta = Math.hypot(entity.xo - entity.getX(), entity.zo - entity.getZ()) * 20.0;
      double verticalDelta = Math.abs(entity.getY() - entity.yo) * 20.0;
      if (horizontalDelta <= 5.0 && verticalDelta <= 5.0) {
         return pos;
      }

      for (int i = 0; i < ticks; i++) {
         Vec3 rotation = entity.getLookAngle();
         float pitchRad = (float)Math.toRadians(entity.getXRot());
         double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
         double velocityLength = velocity.length();
         float cos = Mth.cos(pitchRad);
         cos = (float)(cos * cos * Math.min(1.0, rotation.length() / 0.4));
         velocity = velocity.add(0.0, -0.08 * (-1.0 + cos * 0.75), 0.0);
         if (velocity.y < 0.0 && horizontalSpeed > 0.0) {
            double d5 = velocity.y * -0.1 * cos;
            velocity = velocity.add(rotation.x * d5 / horizontalSpeed, d5, rotation.z * d5 / horizontalSpeed);
         }

         if (pitchRad < 0.0F && horizontalSpeed > 0.0) {
            double lift = velocityLength * -Mth.sin(pitchRad) * 0.04;
            velocity = velocity.add(-rotation.x * lift / horizontalSpeed, lift * 3.2, -rotation.z * lift / horizontalSpeed);
         }

         if (horizontalSpeed > 0.0) {
            velocity = velocity.add(
               (rotation.x / horizontalSpeed * velocityLength - velocity.x) * 0.1, 0.0, (rotation.z / horizontalSpeed * velocityLength - velocity.z) * 0.1
            );
         }

         velocity = new Vec3(velocity.x * 0.99, velocity.y * 0.98, velocity.z * 0.99);
         pos = pos.add(velocity);
      }

      return pos;
   }

   public static Vec3 bypasselytrahacking(LivingEntity target) {
      return target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
   }

   public static void cleanup() {
      long now = System.currentTimeMillis();
      positionCache.entrySet().removeIf(e -> now - e.getValue().getLastUpdate() > 10000L);
   }

   public static void clear() {
      positionCache.clear();
   }

   public static class PositionData {
      private double serverX;
      private double serverY;
      private double serverZ;
      private double prevServerX;
      private double prevServerY;
      private double prevServerZ;
      private double backUpX;
      private double backUpY;
      private double backUpZ;
      private double lastSpeed;
      private double prevSpeed;
      private long lastUpdate;

      public Vec3 getResolvedPos() {
         return new Vec3(this.serverX, this.serverY, this.serverZ);
      }

      public Vec3 getResolvedForward() {
         return new Vec3(this.serverX - this.prevServerX, this.serverY - this.prevServerY, this.serverZ - this.prevServerZ);
      }

      public void update(double x, double y, double z) {
         this.backUpX = this.prevServerX;
         this.backUpY = this.prevServerY;
         this.backUpZ = this.prevServerZ;
         this.prevServerX = this.serverX;
         this.prevServerY = this.serverY;
         this.prevServerZ = this.serverZ;
         this.serverX = x;
         this.serverY = y;
         this.serverZ = z;
         this.prevSpeed = this.lastSpeed;
         this.lastSpeed = this.getResolvedForward().length() * 20.0;
         this.lastUpdate = System.currentTimeMillis();
      }

      public boolean isSpeedChanged() {
         return this.lastSpeed >= 20.0 || this.lastSpeed != this.prevSpeed && this.lastSpeed == 0.0;
      }

      public double getLastSpeed() {
         return this.lastSpeed;
      }

      public long getLastUpdate() {
         return this.lastUpdate;
      }
   }
}
