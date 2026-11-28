package dev.voltage.utils.prediction;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class FallingPlayer {
   private final LocalPlayer player;
   private double x;
   private double y;
   private double z;
   private double motionX;
   private double motionY;
   private double motionZ;
   private final float yaw;
   private int simulatedTicks;

   public FallingPlayer(LocalPlayer player, double x, double y, double z, double motionX, double motionY, double motionZ, float yaw) {
      this.player = player;
      this.x = x;
      this.y = y;
      this.z = z;
      this.motionX = motionX;
      this.motionY = motionY;
      this.motionZ = motionZ;
      this.yaw = yaw;
      this.simulatedTicks = 0;
   }

   public static FallingPlayer fromPlayer(LocalPlayer player) {
      return new FallingPlayer(
         player,
         player.getX(),
         player.getY(),
         player.getZ(),
         player.getDeltaMovement().x,
         player.getDeltaMovement().y,
         player.getDeltaMovement().z,
         player.getYRot()
      );
   }

   public boolean findFall(float fallDist) {
      Vec3 rotationVec = this.player.getViewVector(0.0F);
      double tempMotionX = this.motionX;
      double tempMotionY = this.motionY;
      double tempMotionZ = this.motionZ;
      double d = 0.08;
      float n = Mth.cos(this.player.getXRot() * (float) (Math.PI / 180.0));
      n = (float)(n * n * Math.min(rotationVec.length() / 0.4, 1.0));
      Vec3 vec3d = new Vec3(tempMotionX, tempMotionY, tempMotionZ).add(0.0, d * (-1.0 + n * 0.75), 0.0);
      tempMotionY = vec3d.y * 0.98F;
      return tempMotionY < fallDist;
   }

   public boolean findFall(float fallDist, int ticks) {
      Vec3 rotationVec = this.player.getViewVector(0.0F);
      double tempMotionX = this.motionX;
      double tempMotionY = this.motionY;
      double tempMotionZ = this.motionZ;
      double d = 0.08;
      float n = Mth.cos(this.player.getXRot() * (float) (Math.PI / 180.0));
      n = (float)(n * n * Math.min(rotationVec.length() / 0.4, 1.0));

      for (int i = 0; i < ticks; i++) {
         Vec3 vec3d = new Vec3(tempMotionX, tempMotionY, tempMotionZ).add(0.0, d * (-1.0 + n * 0.75), 0.0);
         tempMotionY = vec3d.y * 0.98F;
         if (tempMotionY >= fallDist) {
            return false;
         }
      }

      return true;
   }
}
