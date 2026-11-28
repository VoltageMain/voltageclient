package dev.voltage.modules.impl.render.environment;

/**
 * Pure bounded wind parameters, independent of game state.
 * Port of WindMath from Visual Client Community (Alatic, MIT).
 */
public final class WindMath {
   public static double strength(double base, double rain, boolean thunder) {
      return Math.clamp(base, 0.0, 3.0) * (1.0 + Math.clamp(rain, 0.0, 1.0) * 0.45 + (thunder ? 0.55 : 0.0));
   }

   public static double gust(double time, double frequency) {
      if (frequency <= 0.0) {
         return 1.0;
      }
      double t = time * frequency;
      double pulse = Math.max(0.0, Math.sin(t * 0.43) * 0.55 + Math.sin(t * 0.17 + 1.3) * 0.45);
      return 1.0 + 0.8 * pulse * pulse * pulse;
   }

   public static double streakRate(double force) {
      return force <= 0.01 ? 0.0 : Math.min(16.0, 8.0 + force * 5.0);
   }

   public static double streakSpeed(double force, double speed) {
      return force <= 0.01 ? 0.0 : Math.min(12.0, (1.0 + force * 4.0) * Math.clamp(speed, 0.1, 3.0));
   }

   public static double streakAlpha(double age, double life, double distance, double force) {
      double fade = Math.clamp(age / 10.0, 0.0, 1.0) * Math.clamp((life - age) / 16.0, 0.0, 1.0);
      double range = Math.clamp((distance - 0.8) / 1.8, 0.0, 1.0) * Math.clamp((24.0 - distance) / 6.0, 0.0, 1.0);
      return fade * range * Math.min(0.45, 0.23 + force * 0.1) * Math.clamp(force / 0.12, 0.0, 1.0);
   }

   private WindMath() {
   }
}
