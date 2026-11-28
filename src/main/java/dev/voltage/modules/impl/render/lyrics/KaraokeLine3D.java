package dev.voltage.modules.impl.render.lyrics;

import dev.voltage.render.Renderer2D;
import dev.voltage.render.font.FontRenderer;
import net.minecraft.world.phys.Vec3;

public class KaraokeLine3D {
   private static final int SUNG_RGB = 16777215;
   private static final int UNSUNG_RGB = 6974058;
   private static final int SHADOW_RGB = 0;
   private static final float ENTRANCE_SPREAD = 260.0F;
   private static final float ENTRANCE_CHAR = 340.0F;
   private static final float COLOR_BLEND = 180.0F;
   private static final float HIT_FLASH = 380.0F;
   private static final float EXIT_TOTAL = 430.0F;
   private static final float EXIT_CHAR_STEP = 9.0F;
   private final String text;
   private final Vec3 basePosition;
   private final long spawnTimeMs;
   private final long durationMs;
   private final boolean shadow;
   private final boolean test;
   private boolean forceExpired = false;

   public KaraokeLine3D(String text, Vec3 basePosition, long spawnTimeMs, long durationMs, boolean shadow) {
      this(text, basePosition, spawnTimeMs, durationMs, shadow, false);
   }

   public KaraokeLine3D(String text, Vec3 basePosition, long spawnTimeMs, long durationMs, boolean shadow, boolean test) {
      this.text = text;
      this.basePosition = basePosition;
      this.spawnTimeMs = spawnTimeMs;
      this.durationMs = durationMs;
      this.shadow = shadow;
      this.test = test;
   }

   public Vec3 getBasePosition() {
      return this.basePosition;
   }

   public void dismiss() {
      this.forceExpired = true;
   }

   public boolean isTest() {
      return this.test;
   }

   public boolean isDead(long nowMs) {
      return this.forceExpired || nowMs - this.spawnTimeMs >= this.durationMs;
   }

   public void renderScreen(Renderer2D renderer, FontRenderer font, float anchorX, float anchorY, float fontSize, boolean shadowOn, long nowMs) {
      long elapsed = nowMs - this.spawnTimeMs;
      if (elapsed >= 0L && elapsed < this.durationMs && !this.forceExpired) {
         int len = this.text.length();
         if (len != 0) {
            long singDuration = (long)((float)this.durationMs * 0.93F);
            float[] advances = new float[len];
            float totalWidth = 0.0F;

            for (int i = 0; i < len; i++) {
               advances[i] = font.width(this.text.substring(i, i + 1), fontSize);
               totalWidth += advances[i];
            }

            if (!(totalWidth <= 0.0F)) {
               float penX = anchorX - totalWidth / 2.0F;
               long exitStart = this.durationMs - 430L;
               float ascentBase = font.ascent(fontSize);

               for (int i = 0; i < len; i++) {
                  char ch = this.text.charAt(i);
                  float width = advances[i];
                  float alpha = 1.0F;
                  float offsetY = 0.0F;
                  float sizeMul = 1.0F;
                  float delayIn = len > 1 ? (float)i / (len - 1) * 260.0F : 0.0F;
                  float tIn = clamp01(((float)elapsed - delayIn) / 340.0F);
                  if (tIn <= 0.0F) {
                     penX += width;
                  } else {
                     alpha *= Math.min(1.0F, tIn * 1.6F);
                     offsetY -= (1.0F - easeOutCubic(tIn)) * 18.0F;
                     sizeMul *= 0.55F + 0.45F * easeOutBack(tIn);
                     float charCenter = penX + width / 2.0F - (anchorX - totalWidth / 2.0F);
                     float hitAt = charCenter / totalWidth * (float)singDuration;
                     float colorT = clamp01(((float)elapsed - hitAt) / 180.0F);
                     float flashT = clamp01(((float)elapsed - hitAt) / 380.0F);
                     int rgb = blendRgb(6974058, 16777215, easeOutQuad(colorT));
                     float bump = (float)Math.sin(flashT * Math.PI);
                     sizeMul *= 1.0F + 0.3F * bump;
                     offsetY -= 2.8F * bump;
                     float wave = waveActivity(elapsed, singDuration);
                     offsetY += (float)Math.sin(nowMs * 0.0042 - i * 0.55) * 2.4F * wave;
                     float tExit = clamp01(((float)(elapsed - exitStart) - i * 9.0F) / 309.6F);
                     alpha *= 1.0F - easeInCubic(tExit);
                     offsetY -= easeInCubic(tExit) * 16.0F;
                     sizeMul *= 1.0F - 0.14F * tExit;
                     if (ch != ' ' && alpha > 0.01F) {
                        float size = fontSize * sizeMul;
                        float x = penX;
                        float y = anchorY + offsetY + (ascentBase - font.ascent(size)) * 0.5F;
                        int argb = (int)(alpha * 255.0F) << 24 | rgb;
                        if (shadowOn) {
                           int shadowArgb = (int)(alpha * 110.0F) << 24 | 0;
                           font.draw(renderer, this.text.substring(i, i + 1), x + 1.2F, y + 1.6F, size, shadowArgb);
                        }

                        font.draw(renderer, this.text.substring(i, i + 1), x, y, size, argb);
                     }

                     penX += width;
                  }
               }
            }
         }
      }
   }

   private static float waveActivity(long elapsed, long singDuration) {
      float rampIn = clamp01(((float)elapsed - 520.0F) / 450.0F);
      float rampOut = 1.0F - clamp01(((float)elapsed - ((float)singDuration - 450.0F)) / 550.0F);
      return rampIn * rampOut;
   }

   private static int blendRgb(int from, int to, float ratio) {
      int r = (int)MathHelperLerp(ratio, from >> 16 & 0xFF, to >> 16 & 0xFF);
      int g = (int)MathHelperLerp(ratio, from >> 8 & 0xFF, to >> 8 & 0xFF);
      int b = (int)MathHelperLerp(ratio, from & 0xFF, to & 0xFF);
      return clamp255(r) << 16 | clamp255(g) << 8 | clamp255(b);
   }

   private static float MathHelperLerp(float t, float a, float b) {
      return a + t * (b - a);
   }

   private static int clamp255(int v) {
      return v < 0 ? 0 : Math.min(v, 255);
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }

   private static float easeOutCubic(float t) {
      return 1.0F - (float)Math.pow(1.0F - t, 3.0);
   }

   private static float easeInCubic(float t) {
      return (float)Math.pow(t, 3.0);
   }

   private static float easeOutQuad(float t) {
      return 1.0F - (1.0F - t) * (1.0F - t);
   }

   private static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return 1.0F + c3 * (float)Math.pow(t - 1.0F, 3.0) + c1 * (float)Math.pow(t - 1.0F, 2.0);
   }
}
