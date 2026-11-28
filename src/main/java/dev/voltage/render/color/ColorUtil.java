package dev.voltage.render.color;

import java.awt.Color;

public final class ColorUtil {
   private ColorUtil() {
   }

   public static int rgba(int r, int g, int b, int a) {
      return clamp255(a) << 24 | clamp255(r) << 16 | clamp255(g) << 8 | clamp255(b);
   }

   public static int rgba(int r, int g, int b) {
      return rgba(r, g, b, 255);
   }

   public static int rgb(int r, int g, int b) {
      return rgba(r, g, b, 255);
   }

   public static int withAlpha(int argb, int alpha) {
      return argb & 16777215 | clamp255(alpha) << 24;
   }

   public static int multiplyAlpha(int argb, float alpha) {
      int a = Math.round((argb >>> 24 & 0xFF) * clamp01(alpha));
      return withAlpha(argb, a);
   }

   public static int lerp(int from, int to, float delta) {
      float t = clamp01(delta);
      int fa = from >>> 24 & 0xFF;
      int fr = from >> 16 & 0xFF;
      int fg = from >> 8 & 0xFF;
      int fb = from & 0xFF;
      int ta = to >>> 24 & 0xFF;
      int tr = to >> 16 & 0xFF;
      int tg = to >> 8 & 0xFF;
      int tb = to & 0xFF;
      return rgba(Math.round(fr + (tr - fr) * t), Math.round(fg + (tg - fg) * t), Math.round(fb + (tb - fb) * t), Math.round(fa + (ta - fa) * t));
   }

   public static float clamp01(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   public static int hsb(float hue, float saturation, float brightness) {
      return 0xFF000000 | Color.HSBtoRGB(clamp01(hue), clamp01(saturation), clamp01(brightness)) & 16777215;
   }

   public static int darken(int argb, float factor) {
      float f = clamp01(factor);
      int a = argb >>> 24 & 0xFF;
      int r = Math.round((argb >> 16 & 0xFF) * f);
      int g = Math.round((argb >> 8 & 0xFF) * f);
      int b = Math.round((argb & 0xFF) * f);
      return rgba(r, g, b, a);
   }

   public static int rainbow(int speed, int offset, float saturation, float brightness, float alpha) {
      float hue = ((float)(System.currentTimeMillis() % (speed * 1000L)) / (float)(speed * 1000L) + offset / 360.0F) % 1.0F;
      int rgb = Color.HSBtoRGB(hue, clamp01(saturation), clamp01(brightness));
      return withAlpha(0xFF000000 | rgb & 16777215, Math.round(clamp01(alpha) * 255.0F));
   }

   public static int getAlpha(int argb) {
      return argb >>> 24 & 0xFF;
   }

   private static int clamp255(int value) {
      return Math.max(0, Math.min(255, value));
   }
}
