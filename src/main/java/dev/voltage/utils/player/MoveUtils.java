package dev.voltage.utils.player;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class MoveUtils {
   public static boolean isInSlowEnvironment() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return false;
      } else if (!mc.player.isInWater() && !mc.player.isInLava() && !mc.player.isSwimming()) {
         BlockPos feet = mc.player.blockPosition();
         BlockPos below = feet.below();
         return isSlowBlock(mc.level.getBlockState(feet).getBlock()) || isSlowBlock(mc.level.getBlockState(below).getBlock());
      } else {
         return true;
      }
   }

   private static boolean isSlowBlock(Block block) {
      return block == Blocks.SOUL_SAND
         || block == Blocks.MAGMA_BLOCK
         || block == Blocks.HONEY_BLOCK
         || block == Blocks.SLIME_BLOCK
         || block == Blocks.POWDER_SNOW
         || block == Blocks.COBWEB;
   }

   public static boolean isMoving() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null ? false : mc.player.input.getMoveVector().x != 0.0F || mc.player.input.getMoveVector().y != 0.0F;
   }

   public static double getSpeed() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0.0;
      }

      Vec3 velocity = mc.player.getDeltaMovement();
      return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
   }

   public static void setMotion(double motion) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         double forward = mc.player.input.getMoveVector().y;
         double strafe = mc.player.input.getMoveVector().x;
         float yaw = mc.player.getYRot();
         if (forward == 0.0 && strafe == 0.0) {
            mc.player.setDeltaMovement(0.0, mc.player.getDeltaMovement().y, 0.0);
         } else {
            if (forward != 0.0) {
               if (strafe > 0.0) {
                  yaw += forward > 0.0 ? -45 : 45;
               } else if (strafe < 0.0) {
                  yaw += forward > 0.0 ? 45 : -45;
               }

               strafe = 0.0;
               if (forward > 0.0) {
                  forward = 1.0;
               } else if (forward < 0.0) {
                  forward = -1.0;
               }
            }

            double motionX = forward * motion * Mth.cos((float)Math.toRadians(yaw + 90.0F)) + strafe * motion * Mth.sin((float)Math.toRadians(yaw + 90.0F));
            double motionZ = forward * motion * Mth.sin((float)Math.toRadians(yaw + 90.0F)) - strafe * motion * Mth.cos((float)Math.toRadians(yaw + 90.0F));
            mc.player.setDeltaMovement(motionX, mc.player.getDeltaMovement().y, motionZ);
         }
      }
   }

   public static double[] calculateDirection(double distance) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return new double[]{0.0, 0.0};
      }

      float forward = mc.player.input.getMoveVector().y;
      float sideways = mc.player.input.getMoveVector().x;
      float yaw = mc.player.getYRot();
      if (forward != 0.0F) {
         if (sideways > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
         } else if (sideways < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
         }

         sideways = 0.0F;
         forward = forward > 0.0F ? 1.0F : -1.0F;
      }

      double sinYaw = Math.sin(Math.toRadians(yaw + 90.0F));
      double cosYaw = Math.cos(Math.toRadians(yaw + 90.0F));
      double xMovement = forward * distance * cosYaw + sideways * distance * sinYaw;
      double zMovement = forward * distance * sinYaw - sideways * distance * cosYaw;
      return new double[]{xMovement, zMovement};
   }

   public static void setVelocity(double velocity) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         double[] direction = calculateDirection(velocity);
         mc.player.setDeltaMovement(direction[0], mc.player.getDeltaMovement().y, direction[1]);
      }
   }

   public static void setVelocity(double velocity, double y) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         double[] direction = calculateDirection(velocity);
         mc.player.setDeltaMovement(direction[0], y, direction[1]);
      }
   }

   public static void strafe() {
      strafe(getSpeed());
   }

   public static void strafe(double speed) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         float yaw = mc.player.getYRot();
         double forward = mc.player.input.getMoveVector().y;
         double strafe = mc.player.input.getMoveVector().x;
         if (forward == 0.0 && strafe == 0.0) {
            mc.player.setDeltaMovement(0.0, mc.player.getDeltaMovement().y, 0.0);
         } else {
            if (forward != 0.0) {
               if (strafe > 0.0) {
                  yaw += forward > 0.0 ? -45.0F : 45.0F;
               } else if (strafe < 0.0) {
                  yaw += forward > 0.0 ? 45.0F : -45.0F;
               }

               strafe = 0.0;
               forward = forward > 0.0 ? 1.0 : -1.0;
            }

            double rad = Math.toRadians(yaw + 90.0F);
            double motionX = forward * speed * Math.cos(rad) + strafe * speed * Math.sin(rad);
            double motionZ = forward * speed * Math.sin(rad) - strafe * speed * Math.cos(rad);
            mc.player.setDeltaMovement(motionX, mc.player.getDeltaMovement().y, motionZ);
         }
      }
   }
}
