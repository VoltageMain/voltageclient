package dev.voltage.utils.input;

import dev.voltage.api.storages.FreeLookStorage;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class MovingUtil {
   private static Field moveVectorField;
   private static Field forwardImpulseField;
   private static Field leftImpulseField;

   public static void setMoveVector(ClientInput input, Vec2 value) {
      try {
         if (moveVectorField != null) {
            moveVectorField.set(input, value);
         }

         if (forwardImpulseField != null) {
            forwardImpulseField.set(input, value.y);
         }

         if (leftImpulseField != null) {
            leftImpulseField.set(input, value.x);
         }

         if (input.keyPresses != null) {
            float forward = value.y;
            float strafe = value.x;
            input.keyPresses = new Input(
               forward > 0.0F, forward < 0.0F, strafe > 0.0F, strafe < 0.0F, input.keyPresses.jump(), input.keyPresses.shift(), input.keyPresses.sprint()
            );
         }
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   public static boolean hasPlayerMovement() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      Vec2 mv = mc.player.input.getMoveVector();
      return mv.x != 0.0F || mv.y != 0.0F;
   }

   public static double[] calculateDirection(double distance) {
      Minecraft mc = Minecraft.getInstance();
      Vec2 mv = mc.player.input.getMoveVector();
      float forward = mv.y;
      float sideways = mv.x;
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

   public static double getSpeedSqrt(Entity entity) {
      double dx = entity.getX() - entity.xo;
      double dy = entity.getY() - entity.yo;
      double dz = entity.getZ() - entity.zo;
      return Math.sqrt(dx * dx + dz * dz + dy * dy);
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

   public static double getDegreesRelativeToView(Vec3 positionRelativeToPlayer, float yaw) {
      float optimalYaw = (float)Math.atan2(-positionRelativeToPlayer.x, positionRelativeToPlayer.z);
      double currentYaw = Math.toRadians(Mth.wrapDegrees(yaw));
      return Math.toDegrees(Mth.wrapDegrees(optimalYaw - currentYaw));
   }

   public static void fixMovementTargeted(ClientInput input, float targetYaw) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Vec2 mv = input.getMoveVector();
         if (mv.x != 0.0F || mv.y != 0.0F) {
            float basisYaw = FreeLookStorage.getFreeYaw();
            float angleDiff = Mth.wrapDegrees(targetYaw - basisYaw);
            boolean forward = false;
            boolean back = false;
            boolean left = false;
            boolean right = false;
            if (angleDiff >= -22.5F && angleDiff < 22.5F) {
               forward = true;
            } else if (angleDiff >= 22.5F && angleDiff < 67.5F) {
               forward = true;
               right = true;
            } else if (angleDiff >= 67.5F && angleDiff < 112.5F) {
               right = true;
            } else if (angleDiff >= 112.5F && angleDiff < 157.5F) {
               back = true;
               right = true;
            } else if (angleDiff >= -67.5F && angleDiff < -22.5F) {
               forward = true;
               left = true;
            } else if (angleDiff >= -112.5F && angleDiff < -67.5F) {
               left = true;
            } else if (angleDiff >= -157.5F && angleDiff < -112.5F) {
               back = true;
               left = true;
            } else {
               back = true;
            }

            float strafe = (left ? 1.0F : 0.0F) - (right ? 1.0F : 0.0F);
            float impulse = (forward ? 1.0F : 0.0F) - (back ? 1.0F : 0.0F);
            setMoveVector(input, new Vec2(strafe, impulse));
         }
      }
   }

   public static void fixMovementFree(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Vec2 mv = input.getMoveVector();
         float forward = mv.y;
         float strafe = mv.x;
         if (forward != 0.0F || strafe != 0.0F) {
            double angle = Mth.wrapDegrees(
               Math.toDegrees(direction(mc.player.isFallFlying() ? mc.player.getYRot() : FreeLookStorage.getFreeYaw(), forward, strafe))
            );
            float closestForward = 0.0F;
            float closestStrafe = 0.0F;
            float closestDifference = Float.MAX_VALUE;

            for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward++) {
               for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe++) {
                  if (predictedStrafe != 0.0F || predictedForward != 0.0F) {
                     double predictedAngle = Mth.wrapDegrees(Math.toDegrees(direction(mc.player.getYRot(), predictedForward, predictedStrafe)));
                     float difference = Math.abs(Mth.wrapDegrees((float)(angle - predictedAngle)));
                     if (difference < closestDifference) {
                        closestDifference = difference;
                        closestForward = predictedForward;
                        closestStrafe = predictedStrafe;
                     }
                  }
               }
            }

            setMoveVector(input, new Vec2(closestStrafe, closestForward));
         }
      }
   }

   public static double direction(float rotationYaw, float moveForward, float moveStrafing) {
      if (moveForward < 0.0F) {
         rotationYaw += 180.0F;
      }

      float forward = 1.0F;
      if (moveForward < 0.0F) {
         forward = -0.5F;
      }

      if (moveForward > 0.0F) {
         forward = 0.5F;
      }

      if (moveStrafing > 0.0F) {
         rotationYaw -= 90.0F * forward;
      }

      if (moveStrafing < 0.0F) {
         rotationYaw += 90.0F * forward;
      }

      return Math.toRadians(rotationYaw);
   }

   private MovingUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   static {
      try {
         moveVectorField = ClientInput.class.getDeclaredField("moveVector");
         moveVectorField.setAccessible(true);
      } catch (Exception var5) {
      }

      try {
         forwardImpulseField = ClientInput.class.getDeclaredField("forwardImpulse");
         forwardImpulseField.setAccessible(true);
      } catch (Exception var4) {
      }

      try {
         leftImpulseField = ClientInput.class.getDeclaredField("leftImpulse");
         leftImpulseField.setAccessible(true);
      } catch (Exception var3) {
      }

      if (forwardImpulseField == null) {
         try {
            forwardImpulseField = ClientInput.class.getDeclaredField("movementForward");
            forwardImpulseField.setAccessible(true);
         } catch (Exception var2) {
         }
      }

      if (leftImpulseField == null) {
         try {
            leftImpulseField = ClientInput.class.getDeclaredField("movementSideways");
            leftImpulseField.setAccessible(true);
         } catch (Exception var1) {
         }
      }
   }
}
