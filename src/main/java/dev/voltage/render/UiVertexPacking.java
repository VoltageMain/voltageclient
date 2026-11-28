package dev.voltage.render;

public final class UiVertexPacking {
   public static final float SIZE_SCALE = 8.0F;
   public static final float RADIUS_SCALE = 16.0F;
   public static final float MAX_DUAL_RADIUS = 255.9375F;
   private static final int MODE_FLAG = 4096;

   private UiVertexPacking() {
   }

   public static int packSize(float px) {
      return Math.clamp(Math.round(px * 8.0F), 0, 32767);
   }

   public static int packRadius(float px) {
      return Math.clamp(Math.round(px * 16.0F), 0, 32767);
   }

   public static float packZ(float valuePx, int alpha8, boolean mode) {
      return packZ(valuePx, alpha8, mode ? 1 : 0);
   }

   public static float packZ(float valuePx, int alpha8, int mode) {
      int units = Math.clamp(Math.round(valuePx * 16.0F), 0, 4095);
      int packedMode = Math.clamp(mode, 0, 2);
      return (units + packedMode * 4096) * 256.0F + Math.clamp(alpha8, 0, 255);
   }

   public static float packDual12(float hiPx, float loPx) {
      int hi = Math.clamp(Math.round(hiPx * 16.0F), 0, 4095);
      int lo = Math.clamp(Math.round(loPx * 16.0F), 0, 4095);
      return hi * 4096.0F + lo;
   }

   public static float snormChannel(int channel) {
      return Math.clamp(channel, 0, 255) / 127.5F - 1.0F;
   }
}
