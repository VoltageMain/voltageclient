package dev.voltage.modules.impl.render.skin;

import java.util.List;

/**
 * Цвета глаз для Custom Vanilla: сплошной, градиент, анимированный градиент и радуга.
 * Порт VanillaTotemEyes из Visual Client Community (Alatic, MIT).
 */
public final class VanillaTotemEyes {
   private VanillaTotemEyes() {
   }

   public static List<Integer> colors(String mode, int a, int b, double time) {
      double phase = Double.isFinite(time) ? time * 0.2 : 0.0;
      return switch (mode) {
         case "Градиент" -> List.of(a, b);
         case "Анимированный градиент" -> List.of(mix(a, b, 0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0)), mix(a, b, 0.5 - 0.5 * Math.sin(phase * Math.PI * 2.0)));
         case "Радуга" -> List.of(rainbow(phase), rainbow(phase + 0.12));
         default -> List.of(a, a);
      };
   }

   static int mix(int a, int b, double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return 0xFF000000
         | ((int)(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t) << 16)
         | ((int)(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t) << 8)
         | (int)((a & 255) * (1.0 - t) + (b & 255) * t);
   }

   static int rainbow(double phase) {
      double t = phase % 1.0;
      if (t < 0.0) {
         t += 1.0;
      }

      double v = 6.0 * t;
      int i = (int)Math.floor(v);
      double f = v - i;
      int q = (int)(255 * (1.0 - f));
      int w = (int)(255 * f);
      return switch (i % 6) {
         case 0 -> 0xFF000000 | (255 << 16) | (w << 8);
         case 1 -> 0xFF000000 | (q << 16) | (255 << 8);
         case 2 -> 0xFF000000 | (255 << 8) | w;
         case 3 -> 0xFF000000 | (q << 8) | 255;
         case 4 -> 0xFF000000 | (w << 16) | 255;
         default -> 0xFF000000 | (255 << 16) | q;
      };
   }
}
