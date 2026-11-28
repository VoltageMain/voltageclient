package dev.voltage.modules.impl.render.environment;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.AfterTerrainTypes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Камера-ориентированные ленты по локальным воздушным потокам. Обычная глубина, без terrain-шейдеров.
 * Порт WindStreaks из Visual Client Community (Alatic, MIT).
 */
final class WindStreaks {
   private static final int CAP = 48;
   private static final int HISTORY = 16;
   private static final List<Trail> TRAILS = new ArrayList<>();
   private static final java.util.Random RANDOM = new java.util.Random();
   private static Object world;
   private static double credit;
   private static double clock;
   private static double force;
   private static boolean failed;

   private static final RenderType TYPE = EnvFXEngine.translucentType("wind_streaks", "pipeline/wind_streaks");

   static {
      AfterTerrainTypes.register(TYPE);
   }

   private static final class Trail {
      final List<Vec3> path = new ArrayList<>(HISTORY);
      final double phase = RANDOM.nextDouble() * Math.PI * 2.0;
      final double width = 0.035 + RANDOM.nextDouble() * 0.035;
      final int life = 50 + RANDOM.nextInt(35);
      int age;
      double light = 0.7;
   }

   private WindStreaks() {
   }

   static void clear() {
      TRAILS.clear();
      credit = clock = force = 0.0;
      failed = false;
   }

   static void tick(Minecraft mc, boolean enabled, double windX, double windZ, double speed) {
      if (mc.level != world) {
         clear();
         world = mc.level;
      }
      if (!enabled || mc.level == null || mc.player == null || failed) {
         clear();
         return;
      }
      if (mc.isPaused()) {
         return;
      }
      try {
         update(mc, windX, windZ, speed);
      } catch (RuntimeException exception) {
         failed = true;
         com.mojang.logging.LogUtils.getLogger().warn("Wind streaks unavailable", exception);
      }
   }

   private static void update(Minecraft mc, double windX, double windZ, double speed) {
      clock += 0.05;
      force = Math.hypot(windX, windZ);
      Vec3 camera = mc.gameRenderer.mainCamera().position();
      double length = Math.max(0.001, force);
      double dx = windX / length;
      double dz = windZ / length;
      double movement = WindMath.streakSpeed(force, speed) * 0.05;

      Iterator<Trail> iterator = TRAILS.iterator();
      while (iterator.hasNext()) {
         Trail trail = iterator.next();
         Vec3 pos = trail.path.getLast();
         trail.age++;
         if (trail.age >= trail.life || pos.distanceToSqr(camera) > 24.0 * 24.0 || force < 0.01) {
            iterator.remove();
            continue;
         }
         double curl = Math.sin(clock * 2.0 + trail.phase) * 0.28;
         Vec3 next = pos.add(
            (dx - dz * curl) * movement,
            Math.sin(clock * 1.7 + trail.phase) * movement * 0.15,
            (dz + dx * curl) * movement);
         BlockPos block = BlockPos.containing(next.x, next.y, next.z);
         if (!mc.level.hasChunk(block.getX() >> 4, block.getZ() >> 4)
            || !mc.level.getFluidState(block).isEmpty()
            || mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER,
               ClipContext.Fluid.ANY, mc.player)).getType() != HitResult.Type.MISS) {
            iterator.remove();
            continue;
         }
         trail.light = 0.2 + 0.8 * Math.clamp(mc.level.getMaxLocalRawBrightness(block) / 15.0, 0.0, 1.0);
         trail.path.add(next);
         if (trail.path.size() > HISTORY) {
            trail.path.removeFirst();
         }
      }

      credit = Math.min(2.0, credit + WindMath.streakRate(force) * 0.05);
      while (credit >= 1.0) {
         credit--;
         if (TRAILS.size() >= CAP) {
            break;
         }
         spawn(mc, camera);
      }
   }

   private static void spawn(Minecraft mc, Vec3 camera) {
      Quaternionf rotation = mc.gameRenderer.mainCamera().rotation();
      Vector3f fwd = new Vector3f(0.0F, 0.0F, -1.0F).rotate(rotation);
      Vector3f rgt = new Vector3f(1.0F, 0.0F, 0.0F).rotate(rotation);
      Vec3 forward = new Vec3(fwd.x, fwd.y, fwd.z);
      Vec3 right = new Vec3(rgt.x, rgt.y, rgt.z);
      // Биас к видимой части сцены — иначе почти вся сила тратится за спиной.
      for (int attempt = 0; attempt < 3; attempt++) {
         Vec3 pos = camera
            .add(forward.scale(4.0 + RANDOM.nextDouble() * 12.0))
            .add(right.scale((RANDOM.nextDouble() - 0.5) * 18.0))
            .add(0.0, (RANDOM.nextDouble() - 0.5) * 6.0, 0.0);
         BlockPos at = BlockPos.containing(pos.x, pos.y, pos.z);
         if (!mc.level.hasChunk(at.getX() >> 4, at.getZ() >> 4)
            || !mc.level.getBlockState(at).isAir()
            || !mc.level.getFluidState(at).isEmpty()) {
            continue;
         }
         // Исключаем герметичные интерьеры и туннели; листва сверху всё ещё пропускает ветер.
         if (!mc.level.canSeeSky(at) && !mc.level.canSeeSky(at.above(3))) {
            continue;
         }
         Trail trail = new Trail();
         trail.path.add(pos);
         TRAILS.add(trail);
         return;
      }
   }

   static void render(Minecraft mc, PoseStack poseStack, SubmitNodeCollector collector) {
      if (failed || mc.level == null || mc.level != world || TRAILS.isEmpty()
         || mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) {
         return;
      }
      Vec3 camera = mc.gameRenderer.mainCamera().position();
      float delta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      TRAILS.sort(Comparator.comparingDouble((Trail trail) -> -trail.path.getLast().distanceToSqr(camera)));
      collector.submitCustomGeometry(poseStack, TYPE, (pose, consumer) -> {
         Matrix4f m = pose.pose();
         for (Trail trail : TRAILS) {
            int count = trail.path.size() - 1;
            if (count < 3) {
               continue;
            }
            double alpha = WindMath.streakAlpha(
               trail.age + delta, trail.life, trail.path.getLast().distanceTo(camera), force);
            if (alpha < 0.002) {
               continue;
            }
            Vec3[] points = new Vec3[count];
            Vec3[] sides = new Vec3[count];
            for (int i = 0; i < count; i++) {
               points[i] = trail.path.get(i).lerp(trail.path.get(i + 1), delta);
            }
            for (int i = 0; i < count; i++) {
               Vec3 tangent = points[Math.min(count - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
               Vec3 side = tangent.cross(camera.subtract(points[i]));
               if (side.lengthSqr() < 1.0E-8) {
                  side = new Vec3(0.0, 1.0, 0.0);
               }
               sides[i] = side.normalize().scale(trail.width);
            }
            int red = (int)(218.0 * trail.light);
            int green = (int)(231.0 * trail.light);
            int blue = (int)(235.0 * trail.light);
            for (int i = 0; i < count - 1; i++) {
               float a = i / (float)(count - 1);
               float b = (i + 1) / (float)(count - 1);
               vertex(consumer, m, points[i].subtract(sides[i]).subtract(camera), a, 0.0F, red, green, blue, alpha);
               vertex(consumer, m, points[i].add(sides[i]).subtract(camera), a, 1.0F, red, green, blue, alpha);
               vertex(consumer, m, points[i + 1].add(sides[i + 1]).subtract(camera), b, 1.0F, red, green, blue, alpha);
               vertex(consumer, m, points[i + 1].subtract(sides[i + 1]).subtract(camera), b, 0.0F, red, green, blue, alpha);
            }
         }
      });
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 p, float u, float v,
                              int r, int g, int b, double alpha) {
      consumer.addVertex(matrix, (float)p.x, (float)p.y, (float)p.z)
         .setColor(r, g, b, (int)(alpha * 255.0))
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
