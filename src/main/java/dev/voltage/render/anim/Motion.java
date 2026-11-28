package dev.voltage.render.anim;

public final class Motion {
   public static final float SNAP_STIFFNESS = 320.0F;
   public static final float SNAP_DAMPING = 26.0F;
   public static final float INDICATOR_STIFFNESS = 185.0F;
   public static final float INDICATOR_DAMPING = 19.0F;
   public static final float PANEL_STIFFNESS = 150.0F;
   public static final float PANEL_DAMPING = 24.0F;

   private Motion() {
   }

   public static float hashOffset(int index) {
      float x = (index + 1) * 0.618034F;
      return x - (float)Math.floor(x);
   }

   public static float reveal(float progress, float delay, float span) {
      return Easing.clamp01((progress - delay) / Math.max(1.0E-4F, span));
   }

   public static float revealIndexed(float progress, int index, int count, float span) {
      float step = 0.55F / Math.max(1, count);
      return reveal(progress, index * step, span);
   }

   public static float timedReveal(float ageSeconds, int index, float rate) {
      return Easing.clamp01(ageSeconds * rate - hashOffset(index) * 0.45F);
   }

   public static float velocityStretch(float velocity, double gain, float max) {
      return (float)Math.min(max, Math.abs(velocity) * gain);
   }
}
