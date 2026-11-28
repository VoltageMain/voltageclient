package dev.voltage.modules.impl.render.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Чистая ограниченная генерация молний; геометрия создаётся один раз, а не рандомизируется каждый кадр.
 * Порт LightningPattern из Visual Client Community (Alatic, MIT).
 */
public final class LightningPattern {
   public record Segment(double x0, double y0, double z0, double x1, double y1, double z1,
                         boolean branch, double width0, double width1) {
   }

   private record Point(double x, double y, double z) {
   }

   public static List<Segment> create(long seed, double height) {
      height = bound(height, 60.0, 32.0, 112.0);
      Random random = new Random(seed);
      List<Segment> segments = new ArrayList<>(256);
      int shape = random.nextInt(3);
      int depth = 5 + random.nextInt(2);
      double bearing = random.nextDouble() * Math.PI * 2.0;
      double lean = height * (0.1 + random.nextDouble() * 0.25);
      double width = 0.12 + random.nextDouble() * 0.12;
      Point top = new Point(Math.cos(bearing) * lean, height, Math.sin(bearing) * lean);
      Point ground = new Point(0.0, 0.0, 0.0);
      List<Point> trunk = channel(top, ground, depth, height * (shape == 0 ? 0.12 : 0.075), random);
      append(segments, trunk, false, width);
      int forks = shape == 0 ? 3 + random.nextInt(3) : 5 + random.nextInt(3);
      for (int fork = 0; fork < forks; fork++) {
         int index = 2 + random.nextInt(Math.max(1, (int)(trunk.size() * 0.72) - 2));
         Point start = trunk.get(index);
         double angle = bearing + (fork % 2 == 0 ? 1.0 : -1.0) * (1.0 + random.nextDouble() * 1.4);
         double reach = height * (shape == 2 ? 0.22 : 0.12) * (1.0 + random.nextDouble());
         double drop = Math.min(start.y - 0.5, height * (0.13 + random.nextDouble() * 0.3));
         Point tip = new Point(
            start.x + Math.cos(angle) * reach,
            start.y - drop,
            start.z + Math.sin(angle) * reach);
         double branchWidth = width * (0.35 + random.nextDouble() * 0.3);
         List<Point> branch = channel(start, tip, 4, reach * 0.17, random);
         append(segments, branch, true, branchWidth);
         if (random.nextDouble() < 0.7) {
            int attach = 4 + random.nextInt(7);
            if (attach >= branch.size()) {
               attach = branch.size() - 1;
            }
            Point twigStart = branch.get(attach);
            double side = angle + (random.nextBoolean() ? 1.0 : -1.0) * (0.6 + random.nextDouble());
            Point twigEnd = new Point(
               twigStart.x + Math.cos(side) * reach * 0.4,
               Math.max(0.1, twigStart.y - drop * 0.4),
               twigStart.z + Math.sin(side) * reach * 0.4);
            append(segments, channel(twigStart, twigEnd, 3, reach * 0.06, random), true,
               branchWidth * (1.0 - attach / 16.0) * 0.5);
         }
      }
      return List.copyOf(segments);
   }

   private static List<Point> channel(Point from, Point to, int depth, double roughness, Random random) {
      List<Point> points = new ArrayList<>();
      points.add(from);
      subdivide(points, from, to, depth, roughness, random);
      return points;
   }

   private static void subdivide(List<Point> out, Point from, Point to, int depth, double roughness, Random random) {
      if (depth == 0) {
         out.add(to);
         return;
      }
      Point mid = new Point(
         (from.x + to.x) * 0.5 + (random.nextDouble() * 2.0 - 1.0) * roughness,
         (from.y + to.y) * 0.5,
         (from.z + to.z) * 0.5 + (random.nextDouble() * 2.0 - 1.0) * roughness);
      subdivide(out, from, mid, depth - 1, roughness * 0.52, random);
      subdivide(out, mid, to, depth - 1, roughness * 0.52, random);
   }

   private static void append(List<Segment> out, List<Point> points, boolean branch, double width) {
      int count = points.size() - 1;
      for (int i = 0; i < count; i++) {
         Point a = points.get(i);
         Point b = points.get(i + 1);
         double start = width * (branch ? 1.0 - 0.92 * i / count : 0.86 + 0.14 * Math.sin(Math.PI * i / count));
         double end = width * (branch ? 1.0 - 0.92 * (i + 1) / count : 0.86 + 0.14 * Math.sin(Math.PI * (i + 1) / count));
         out.add(new Segment(a.x, a.y, a.z, b.x, b.y, b.z, branch,
            Math.max(0.002, start), Math.max(0.002, end)));
      }
   }

   public static double opacity(double seconds) {
      if (!Double.isFinite(seconds) || seconds <= 0.0 || seconds >= 0.9) {
         return 0.0;
      }
      double first = Math.exp(-Math.pow((seconds - 0.055) / 0.042, 2.0));
      double second = 0.8 * Math.exp(-Math.pow((seconds - 0.27) / 0.07, 2.0));
      double tail = 0.22 * Math.sin(Math.PI * seconds / 0.9);
      return Math.min(1.0, Math.max(first, second) + tail);
   }

   public static int intervalTicks(double frequency, double jitter) {
      return Math.max(20, (int)Math.round(1200.0 / bound(frequency, 12.0, 1.0, 60.0)
         * (0.8 + 0.4 * bound(jitter, 0.5, 0.0, 1.0))));
   }

   public static double distance(double value) {
      return bound(value, 48.0, 16.0, 96.0);
   }

   public static int thunderTicks(double distanceValue) {
      return (int)Math.round(4.0 + distance(distanceValue) / 90.0 * 20.0);
   }

   public static double unit(double value) {
      return bound(value, 0.0, 0.0, 1.0);
   }

   private static double bound(double value, double fallback, double min, double max) {
      return Math.clamp(Double.isFinite(value) ? value : fallback, min, max);
   }

   private LightningPattern() {
   }
}
