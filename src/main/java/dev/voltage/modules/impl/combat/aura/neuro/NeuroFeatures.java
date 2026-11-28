package dev.voltage.modules.impl.combat.aura.neuro;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class NeuroFeatures {
   private boolean has;
   private int lastTargetId = -1;
   private float prevYawDiff;
   private float prevPitchDiff;
   private float prevCamYaw;
   private float prevCamPitch;
   private double prevTx;
   private double prevTy;
   private double prevTz;

   public void reset() {
      this.has = false;
      this.lastTargetId = -1;
   }

   public float[] compute(LocalPlayer player, float camYaw, float camPitch, LivingEntity target) {
      Vec3 eye = player.getEyePosition();
      Vec3 aim = NeuroData.aimPoint(target);
      double dx = aim.x - eye.x;
      double dy = aim.y - eye.y;
      double dz = aim.z - eye.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      double distance = Math.sqrt(horizontal * horizontal + dy * dy);
      float yawToTarget = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float pitchToTarget = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      float yawDiff = Mth.wrapDegrees(yawToTarget - camYaw);
      float pitchDiff = pitchToTarget - camPitch;
      boolean continuous = this.has && this.lastTargetId == target.getId();
      float forwardVelocity = 0.0F;
      float strafeVelocity = 0.0F;
      if (continuous && horizontal > 1.0E-4) {
         double vx = aim.x - this.prevTx;
         double vz = aim.z - this.prevTz;
         double hx = dx / horizontal;
         double hz = dz / horizontal;
         forwardVelocity = (float)(vx * hx + vz * hz);
         strafeVelocity = (float)(vx * -hz + vz * hx);
      }

      float yawErrorRate = continuous ? Mth.wrapDegrees(yawDiff - this.prevYawDiff) : 0.0F;
      float pitchErrorRate = continuous ? pitchDiff - this.prevPitchDiff : 0.0F;
      float yawSpeed = continuous ? Mth.wrapDegrees(camYaw - this.prevCamYaw) : 0.0F;
      float pitchSpeed = continuous ? camPitch - this.prevCamPitch : 0.0F;
      float[] features = new float[]{
         yawDiff,
         pitchDiff,
         (float)distance,
         (float)horizontal,
         (float)dy,
         forwardVelocity,
         strafeVelocity,
         yawErrorRate,
         pitchErrorRate,
         yawSpeed,
         pitchSpeed,
         (float)player.getDeltaMovement().y,
         player.onGround() ? 1.0F : 0.0F
      };
      this.prevYawDiff = yawDiff;
      this.prevPitchDiff = pitchDiff;
      this.prevCamYaw = camYaw;
      this.prevCamPitch = camPitch;
      this.prevTx = aim.x;
      this.prevTy = aim.y;
      this.prevTz = aim.z;
      this.lastTargetId = target.getId();
      this.has = true;
      return features;
   }
}
