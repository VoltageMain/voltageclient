package dev.voltage.utils.math;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class MathUtils {
   public static FastRandom fastRandomize = new FastRandom();

   public static double direction(float rotationYaw, double moveForward, double moveStrafing) {
      if (moveForward < 0.0) {
         rotationYaw += 180.0F;
      }

      float forward = 1.0F;
      if (moveForward < 0.0) {
         forward = -0.5F;
      } else if (moveForward > 0.0) {
         forward = 0.5F;
      }

      if (moveStrafing > 0.0) {
         rotationYaw -= 90.0F * forward;
      }

      if (moveStrafing < 0.0) {
         rotationYaw += 90.0F * forward;
      }

      return Math.toRadians(rotationYaw);
   }

   public static float randomNew(double min, double max) {
      return min > max ? (float)(fastRandomize.nextFloat() * (min - max) + max) : (float)(fastRandomize.nextFloat() * (max - min) + min);
   }

   public static double getBps(Entity player) {
      double dx = player.getX() - player.xo;
      double dy = player.getY() - player.yo;
      double dz = player.getZ() - player.zo;
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      return distance * 20.0;
   }

   public static float calculateBPS() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0.0F;
      }

      double dx = mc.player.getX() - mc.player.xo;
      double dy = mc.player.getY() - mc.player.yo;
      double dz = mc.player.getZ() - mc.player.zo;
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      float timerSpeed = 1.0F;
      float bps = (float)(distance * timerSpeed * 20.0);
      return Math.round(bps * 10.0F) / 10.0F;
   }

   public static double getTargetCompensatedSpeed(Entity target) {
      double baseSpeed = 1.5;
      if (target == null) {
         return 1.5;
      }

      double targetBps = calculateBPS();
      double speedFactor = 0.00342;
      double bonusSpeed = targetBps * 0.00342;
      return 1.5 + bonusSpeed;
   }

   public static float random(float min, float max) {
      SecureRandom secureRandom = new SecureRandom();
      double randA = secureRandom.nextDouble();
      double randB = secureRandom.nextDouble();
      double randC = secureRandom.nextGaussian() * 0.02F;
      double smoothFactor = Math.pow(randA, 1.0 + secureRandom.nextDouble() * 0.7);
      double mixFactor = (randB * 0.8 + 0.1) * (Math.log1p(randA * 3.0) * 0.5 + 0.5);
      return (float)(min + (max - min) * smoothFactor * mixFactor + randC);
   }

   public static double randomBest(double min, double max) {
      return ThreadLocalRandom.current().nextDouble() * (max - min) + min;
   }

   public static boolean isHovered(double x, double y, double width, double height, double mouseX, double mouseY) {
      return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
   }

   public static float interpolate(float prev, float to, float value) {
      return prev + (to - prev) * value;
   }

   public static Vec3 interpolate(Vec3 end, Vec3 start, float multiple) {
      return new Vec3(interpolate(end.x, start.x, multiple), interpolate(end.y, start.y, multiple), interpolate(end.z, start.z, multiple));
   }

   public static Vec3 interpolate(Entity entity, float partialTicks) {
      double posX = Mth.lerp(partialTicks, entity.xo, entity.getX());
      double posY = Mth.lerp(partialTicks, entity.yo, entity.getY());
      double posZ = Mth.lerp(partialTicks, entity.zo, entity.getZ());
      return new Vec3(posX, posY, posZ);
   }

   public static double interpolate(double current, double old, double scale) {
      return old + (current - old) * scale;
   }

   public static float round(float number) {
      return Math.round(number * 10.0F) / 10.0F;
   }

   public static double round(double num, double increment) {
      double v = Math.round(num / increment) * increment;
      BigDecimal bd = new BigDecimal(v);
      bd = bd.setScale(2, RoundingMode.HALF_UP);
      return bd.doubleValue();
   }

   public static float lerp(float current, float old, float scale) {
      return current + (old - current) * clamp(scale, 0.0F, 1.0F);
   }

   public static float clamp(float value, float min, float max) {
      return value <= min ? min : Math.min(value, max);
   }

   public static double clamp(double min, double max, double n) {
      return Math.max(min, Math.min(max, n));
   }

   public static <T extends Number> T ler1p(T input, T target, double step) {
      double start = input.doubleValue();
      double end = target.doubleValue();
      double result = start + step * (end - start);
      if (input instanceof Integer) {
         return (T)Integer.valueOf((int)Math.round(result));
      } else if (input instanceof Double) {
         return (T)Double.valueOf(result);
      } else if (input instanceof Float) {
         return (T)Float.valueOf((float)result);
      } else if (input instanceof Long) {
         return (T)Long.valueOf(Math.round(result));
      } else if (input instanceof Short) {
         return (T)Short.valueOf((short)Math.round(result));
      } else if (input instanceof Byte) {
         return (T)Byte.valueOf((byte)Math.round(result));
      } else {
         throw new IllegalArgumentException("Unsupported type: " + input.getClass().getSimpleName());
      }
   }
}
