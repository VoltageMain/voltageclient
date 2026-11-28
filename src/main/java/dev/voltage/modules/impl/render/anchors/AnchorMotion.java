package dev.voltage.modules.impl.render.anchors;

/**
 * Детерминированная пространственная хореография, отбираемая по ходу жизни эффекта.
 * Порт AnchorMotion из Visual Client Community (Alatic, MIT).
 */
public final class AnchorMotion {
   public record Point(double x, double y, double z) {
   }

   public static Point sample(String style, double progress, int index, int count) {
      double p = Math.clamp(progress, 0.0, 1.0);
      double t = (index + 0.5) / Math.max(1, count);
      double a = t * Math.PI * 2.0;
      double r;
      double y;
      switch (style) {
         case "Радиальные кольца" -> {
            a += p * Math.PI * 3.0;
            r = 0.65 + 0.15 * Math.sin(p * Math.PI);
            y = 0.25 + 0.5 * (index % 2) + 0.15 * Math.sin(a);
         }
         case "Спираль душ" -> {
            a += p * Math.PI * 5.0;
            r = 0.7 * (1.0 - p) + 0.12;
            y = 0.2 + p * 1.8;
         }
         case "Корона рун" -> {
            a = Math.floor(t * 8.0) * Math.PI / 4.0;
            r = 0.68;
            y = 0.45 + Math.sin(p * Math.PI) * 0.85 + (index % 3) * 0.09;
         }
         case "Ударная волна" -> {
            double wave = Math.max(0.0, p - (index % 3) * 0.09);
            r = 0.25 + wave * 4.5;
            y = -0.35 + (index % 3) * 0.35;
         }
         case "Нова душ" -> {
            a = index * 2.3999632297;
            double v = 1.0 - 2.0 * t;
            r = (0.1 + 4.0 * p) * Math.sqrt(1.0 - v * v);
            y = v * 4.0 * p;
         }
         case "Сжатие разлома" -> {
            a += p * Math.PI * 5.0;
            r = p < 0.3 ? 1.6 * (1.0 - p / 0.3) + 0.1 : 0.1 + 3.0 * (p - 0.3) / 0.7;
            y = (t - 0.5) * 2.0 * Math.sin(p * Math.PI);
         }
         default -> {
            a = index * 2.3999632297;
            double v = 1.0 - 2.0 * t;
            r = (0.2 + 3.0 * Math.sin(p * Math.PI * 0.5)) * Math.sqrt(1.0 - v * v);
            y = v * 2.7 * p;
         }
      }
      return new Point(Math.cos(a) * r, y, Math.sin(a) * r);
   }

   private AnchorMotion() {
   }
}
