package dev.voltage.render.anim;

public final class Easing {
   private Easing() {
   }

   public static float clamp01(float x) {
      if (x <= 0.0F) {
         return 0.0F;
      } else {
         return x >= 1.0F ? 1.0F : x;
      }
   }

   public static float outExpo(float x) {
      x = clamp01(x);
      return x >= 1.0F ? 1.0F : (float)(1.0 - Math.pow(2.0, -10.0 * x));
   }

   public static float inExpo(float x) {
      x = clamp01(x);
      return x <= 0.0F ? 0.0F : (float)Math.pow(2.0, 10.0 * (x - 1.0));
   }

   public static float outCubic(float x) {
      x = clamp01(x);
      return 1.0F - (float)Math.pow(1.0 - x, 3.0);
   }

   public static float inCubic(float x) {
      x = clamp01(x);
      return x * x * x;
   }

   public static float outBack(float x) {
      x = clamp01(x);
      if (x >= 1.0F) {
         return 1.0F;
      }

      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return (float)(1.0 + c3 * Math.pow(x - 1.0, 3.0) + c1 * Math.pow(x - 1.0, 2.0));
   }

   public static float outQuart(float x) {
      x = clamp01(x);
      return 1.0F - (float)Math.pow(1.0 - x, 4.0);
   }

   public static float inQuart(float x) {
      x = clamp01(x);
      return x * x * x * x;
   }

   public static float inOutCubic(float x) {
      x = clamp01(x);
      return (float)(x < 0.5 ? 4.0 * x * x * x : 1.0 - Math.pow(-2.0 * x + 2.0, 3.0) / 2.0);
   }

   public static float outElastic(float x) {
      x = clamp01(x);
      if (x == 0.0F) {
         return 0.0F;
      }

      if (x == 1.0F) {
         return 1.0F;
      }

      float c4 = (float) (Math.PI * 2.0 / 3.0);
      return (float)(Math.pow(2.0, -10.0 * x) * Math.sin((x * 10.0F - 0.75F) * c4) + 1.0);
   }

   public static float outQuint(float x) {
      x = clamp01(x);
      return 1.0F - (float)Math.pow(1.0 - x, 5.0);
   }

   public static float inOutQuint(float x) {
      x = clamp01(x);
      return (float)(x < 0.5 ? 16.0 * x * x * x * x * x : 1.0 - Math.pow(-2.0 * x + 2.0, 5.0) / 2.0);
   }

   public static float outBackSoft(float x) {
      x = clamp01(x);
      if (x >= 1.0F) {
         return 1.0F;
      }

      float c1 = 0.9F;
      float c3 = c1 + 1.0F;
      return (float)(1.0 + c3 * Math.pow(x - 1.0, 3.0) + c1 * Math.pow(x - 1.0, 2.0));
   }
}
