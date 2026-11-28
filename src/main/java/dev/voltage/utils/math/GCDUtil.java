package dev.voltage.utils.math;

import net.minecraft.client.Minecraft;

public class GCDUtil {
   public static float getFixedRotation(float rot) {
      return quantize(rot);
   }

   public static float quantize(float delta) {
      float gcd = getGCDValue();
      return Float.isFinite(gcd) && !(gcd <= 0.0F) && Float.isFinite(delta) ? Math.round(delta / gcd) * gcd : delta;
   }

   public static float getGCDValue() {
      float gcd = getGCD() * 0.15F;
      return Float.isFinite(gcd) && gcd > 0.0F ? gcd : 0.0F;
   }

   public static float getGCD() {
      Minecraft mc = Minecraft.getInstance();
      double sensitivity = 0.5;
      if (mc.options != null) {
         sensitivity = (Double)mc.options.sensitivity().get();
      }

      double f = sensitivity * 0.6F + 0.2F;
      return (float)(f * f * f * 8.0);
   }

   public static float getDeltaMouse(float delta) {
      float gcd = getGCDValue();
      return Float.isFinite(gcd) && !(gcd <= 0.0F) ? Math.round(delta / gcd) : delta;
   }
}
