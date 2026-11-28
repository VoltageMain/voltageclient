package dev.voltage.modules.impl.render.environment;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.modules.Category;import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Общий движок world-space эффектов. Порт WorldEffects / WorldEffectKind /
 * AmbientClock / WorldEffectDistribution из Visual Client Community (Alatic, MIT).
 * Геометрия рисуется вершинными цветами вместо кастомного шейдера-атласа.
 */
public final class EnvFXEngine {
   private static final int MAX_QUADS = 8192;
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/envfx"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE = translucentType("envfx", "pipeline/envfx");

   static {
      AfterTerrainTypes.register(TYPE);
   }

   /** Свежий RenderType на общем emissive/translucent пайплайне (белая текстура, вершинные цвета). */
   public static RenderType translucentType(String name, String location) {
      return translucentType(name, location, Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png"));
   }

   /** То же, но со своей текстурой на Sampler0 (для рендера поверхностей банnotes/монет). */
   public static RenderType translucentType(String name, String location, Identifier sampler0) {
      return RenderType.create(
         name,
         RenderSetup.builder(PIPELINE)
            .withTexture("Sampler0", sampler0)
            .withTexture("Sampler2", Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png"))
            .createRenderSetup()
      );
   }

   private static final List<Active> ACTIVE = new ArrayList<>();
   private static final List<Active> DRAW_ORDER = new ArrayList<>();
   private static final EnvFXClock CLOCK = new EnvFXClock();
   private static final RandomSource RANDOM = RandomSource.create(73921L);
   private static final List<EnvFXModule> MODULES = new ArrayList<>();
   private static Object world;
   private static int cursor;
   private static int renderedQuads;

   private EnvFXEngine() {
   }

   static void register(EnvFXModule module) {
      MODULES.add(module);
   }

   static EnvFXClock clock() {
      return CLOCK;
   }

   public static void tick(Minecraft mc) {
      if (mc.level != world) {
         ACTIVE.clear();
         DRAW_ORDER.clear();
         CLOCK.reset();
         world = mc.level;
         cursor = 0;
      }
      if (mc.level == null || mc.player == null) {
         ACTIVE.clear();
         return;
      }

      boolean anyEnabled = false;
      for (EnvFXModule module : MODULES) {
         if (module.isEnabled()) {
            anyEnabled = true;
         }
      }
      if (!anyEnabled) {
         ACTIVE.clear();
         return;
      }

      double now = CLOCK.advance(System.nanoTime(), mc.isPaused());
      if (mc.isPaused()) {
         return;
      }

      int[] counts = new int[4];
      int[] caps = new int[4];
      for (EnvFXModule module : MODULES) caps[module.kind().ordinal()] = 0;
      for (EnvFXModule module : MODULES) {
         if (module.isEnabled() && (!module.night.get() || !isDay(mc))) {
            caps[module.kind().ordinal()] = Math.min(
               module.count.get().intValue(),
               288 / Math.max(1, MODULES.size())
            );
         }
      }

      Vec3 player = mc.player.position();
      Iterator<Active> iterator = ACTIVE.iterator();

      while (iterator.hasNext()) {
         Active active = iterator.next();
         active.previousClearance = active.clearance;
         active.age = now - active.born;
         if (!active.kind.grounded) {
            EnvFXModule owner = active.module;
            Vec3 at = position(active, active.age * owner.speed.get());
            if (active.clearance < 1.0
               || !mc.level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z)).isAir()
               || !mc.level.getBlockState(BlockPos.containing(at.x, at.y, at.z)).isAir()) {
               active.clearance = Math.max(0.0, active.clearance - 0.2);
            }
         }

         EnvFXModule settings = active.module;
         double radius = settings.radius.get() + 5.0;
         Vec3 current = position(active, active.age * settings.speed.get());
         if ((active.retiredAt >= 0.0 && now - active.retiredAt >= 0.6)
            || active.clearance <= 0.0
            || active.age >= active.life
            || player.distanceToSqr(current) > radius * radius
            || active.module.kind() != settings.kind()
            || !mc.level.hasChunk(Mth.floor(active.anchor.x) >> 4, Mth.floor(active.anchor.z) >> 4)
            || (active.retiredAt < 0.0 && ++counts[active.kind.ordinal()] > caps[active.kind.ordinal()])) {
            iterator.remove();
         }
      }

      int[][] sectors = new int[4][4];
      for (Active active : ACTIVE) {
         if (active.retiredAt < 0.0) {
            counts[active.kind.ordinal()]++;
            Vec3 at = position(active, active.age * active.module.speed.get()).subtract(player);
            sectors[active.kind.ordinal()][EnvFXDistribution.sector(at.x, at.z)]++;
         }
      }

      // Движущийся игрок должен пополнять только что вошедшее пространство.
      for (EnvFXModule module : MODULES) {
         int k = module.kind().ordinal();
         int least = EnvFXDistribution.least(sectors[k], cursor % 4);
         if (counts[k] < caps[k] && sectors[k][least] < Math.max(1, caps[k] / 4)) {
            boolean retiredWaiting = false;
            for (Active active : ACTIVE) {
               if (active.kind == module.kind() && active.retiredAt >= 0.0) {
                  retiredWaiting = true;
                  break;
               }
            }
            if (!retiredWaiting) {
               for (Active active : ACTIVE) {
                  if (active.kind != module.kind() || active.retiredAt >= 0.0) {
                     Vec3 at = position(active, active.age * module.speed.get()).subtract(player);
                     int sector = EnvFXDistribution.sector(at.x, at.z);
                     if (sectors[k][sector] > Math.max(1, caps[k] / 4)) {
                        active.retiredAt = now;
                        sectors[k][sector]--;
                        counts[k]--;
                        break;
                     }
                  }
               }
            }
         }
      }

      // Round-robin не даёт каждому второму виду остаться без квоты.
      int attempts = 0;
      for (int i = 0; i < MODULES.size() * 4 && attempts < 12; i++) {
         EnvFXModule module = MODULES.get((cursor + i) % MODULES.size());
         int k = module.kind().ordinal();
         if (counts[k] >= caps[k]) {
            continue;
         }

         attempts++;
         int sector = EnvFXDistribution.least(sectors[k], (cursor + i) % 4);
         double angle = EnvFXDistribution.angle(sector, RANDOM.nextDouble());
         double radius = EnvFXDistribution.radius(module.radius.get(), RANDOM.nextDouble());
         Vec3 pos = player.add(Math.cos(angle) * radius, 1.0 + RANDOM.nextDouble() * 3.0, Math.sin(angle) * radius);
         BlockPos block = BlockPos.containing(pos.x, pos.y, pos.z);
         if (!mc.level.hasChunk(block.getX() >> 4, block.getZ() >> 4)) {
            continue;
         }

         if (module.kind().grounded) {
            HitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(
               pos.add(0.0, 3.0, 0.0), pos.add(0.0, -14.0, 0.0),
               net.minecraft.world.level.ClipContext.Block.COLLIDER,
               net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.BLOCK) {
               continue;
            }
            net.minecraft.world.phys.BlockHitResult blockHit = (net.minecraft.world.phys.BlockHitResult)hit;
            if (blockHit.getDirection() != net.minecraft.core.Direction.UP) {
               continue;
            }
            pos = blockHit.getLocation().add(0.0, 0.025, 0.0);
            if (!mc.level.getFluidState(BlockPos.containing(pos.x, pos.y, pos.z)).isEmpty()) {
               continue;
            }
         } else if (!mc.level.getBlockState(block).isAir()) {
            continue;
         }

         ACTIVE.add(new Active(module, pos));
         counts[k]++;
         sectors[k][sector]++;
      }
      cursor = (cursor + 1) % MODULES.size();
   }

   private static boolean isDay(Minecraft mc) {
      return mc.level == null ? false : mc.level.getGameTime() % 24000L < 12000L;
   }

   private static Vec3 position(Active instance, double t) {
      double phase = instance.phase;
      return switch (instance.kind) {
         case SHARDS -> instance.anchor.add(new Vec3(Math.sin(t * 0.3 + phase) * 0.45, Math.sin(t * 0.6 + phase) * 0.3, Math.cos(t * 0.4 + phase) * 0.4));
         case RIFTS -> instance.anchor;
      };
   }

   private static final Vec3 AXIS_X = new Vec3(1.0, 0.0, 0.0);
   private static final Vec3 AXIS_Y = new Vec3(0.0, 1.0, 0.0);
   private static final Vec3 AXIS_Z = new Vec3(0.0, 0.0, 1.0);

   public static void render(EnvFXModule module, PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.level != world || ACTIVE.isEmpty()) {
         return;
      }

      Vec3 camera = mc.gameRenderer.mainCamera().position();
      DRAW_ORDER.clear();
      double nightFactor = 1.0;
      for (Active instance : ACTIVE) {
         if (instance.module != module || !module.isEnabled()) {
            continue;
         }
         instance.renderAge = Math.max(0.0, CLOCK.seconds() - instance.born);
         instance.renderPosition = position(instance, instance.renderAge * module.speed.get());
         instance.sortDistance = instance.renderPosition.distanceToSqr(camera);
         double radius = module.radius.get() + 3.0;
         if (instance.sortDistance >= radius * radius) {
            continue;
         }
         if (module.night.get()) {
            nightFactor = isNightFactor(mc);
         }
         DRAW_ORDER.add(instance);
      }
      if (DRAW_ORDER.isEmpty()) {
         return;
      }

      DRAW_ORDER.sort(Comparator.comparingDouble((Active instance) -> instance.sortDistance).reversed());
      collector.submitCustomGeometry(poseStack, TYPE, (pose, consumer) -> {
         Matrix4f matrix = pose.pose();
         renderedQuads = 0;
         for (Active instance : DRAW_ORDER) {
            double age = instance.renderAge;
            double t = age * module.speed.get();
            double size = instance.kind.size * module.size.get() * instance.variation;
            Vec3 pos = instance.renderPosition;
            double distance = Math.sqrt(instance.sortDistance);
            double clearance = instance.previousClearance + (instance.clearance - instance.previousClearance) * 0.5;
            double alpha = clearance
               * EnvFXKind.fade(age, instance.life)
               * module.opacity.get()
               * EnvFXKind.smooth((module.radius.get() + 3.0 - distance) / 4.0)
               * EnvFXKind.smooth((distance - 1.1) / 1.7);
            if (instance.retiredAt >= 0.0) {
               alpha *= EnvFXKind.smooth(1.0 - (CLOCK.seconds() - instance.retiredAt) / 0.6);
            }
            if (module.night.get()) {
               alpha *= isNightFactor(mc);
            }
            if (alpha < 0.005) {
               continue;
            }

            int primary = alpha(module.customColors.get() ? module.color.get() : parseHex(instance.kind.primary), alpha);
            int secondary = alpha(module.customColors.get() ? module.secondary.get() : parseHex(instance.kind.secondary), alpha);
            draw(instance, pos, t, size, primary, secondary, matrix, camera, consumer);
            if (renderedQuads >= MAX_QUADS) {
               break;
            }
         }
      });
   }

   private static int parseHex(String hex) {
      try {
         return Integer.parseInt(hex.replace("#", ""), 16);
      } catch (Exception e) {
         return 8566703;
      }
   }

   private static int alpha(int color, double a) {
      a = Math.clamp(a, 0.0, 1.0);
      return ((int)(a * 255.0) << 24) | (color & 0xFFFFFF);
   }

   private static int mix(int a, int b, double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return 0xFF000000
         | ((int)(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t) << 16)
         | ((int)(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t) << 8)
         | (int)((a & 255) * (1.0 - t) + (b & 255) * t);
   }

   private static int shade(int color, double light) {
      return (color & 0xFF000000)
         | ((int)((color >> 16 & 255) * light) << 16)
         | ((int)((color >> 8 & 255) * light) << 8)
         | (int)((color & 255) * light);
   }

   private static int nightFactorCache;
   private static double isNightFactor(Minecraft mc) {
      // Прямоугольная маска: 1 ночью, плавный спад на рассвете... сглаживание по времени игры.
      double time = (mc.level.getGameTime() % 24000L) / 1000.0;
      double v;
      if (time < 12.0) v = 0.0;
      else if (time < 13.0) v = 1.0 - (time - 12.0);
      else if (time < 22.5) v = 1.0;
      else v = 1.0 - (time - 22.5) / 1.5;
      return Math.clamp(v, 0.0, 1.0);
   }

   private static void draw(Active instance, Vec3 pos, double t, double s, int color, int highlight, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      double phase = instance.phase;
      switch (instance.kind) {
         case SHARDS -> crystal(pos, s, s * 2.0, t * 0.5 + phase, color, highlight, matrix, camera, consumer);
         case RIFTS -> {
            double pulse = Math.pow(0.5 + 0.5 * Math.sin(t * 2.8 + phase), 10.0);
            if (pulse < 0.04) {
               break;
            }
            Vec3 last = pos.add(0.0, s * 0.3, 0.0);
            for (int i = 1; i <= 9; i++) {
               Vec3 next = pos.add(
                  Math.sin(i * 19.1 + phase) * s * 0.3,
                  s * (0.3 + i * 0.27),
                  Math.cos(i * 8.7 + phase) * s * 0.12);
               line(last, next, s * 0.12, faded(color, pulse * 0.25), matrix, camera, consumer);
               line(last, next, s * 0.023, faded(highlight, pulse), matrix, camera, consumer);
               if (i == 4 || i == 7) {
                  line(next, next.add(s * 0.6, s * 0.22, -s * 0.2), s * 0.015, faded(color, pulse), matrix, camera, consumer);
               }
               last = next;
            }
         }
      }
   }

   private static int faded(int color, double factor) {
      return alpha(color, (color >>> 24) / 255.0 * factor);
   }

   private static void crystal(Vec3 p, double radius, double height, double angle, int color, int highlight, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      for (int i = 0; i < 4; i++) {
         double a = angle + i * Math.PI / 2.0;
         double b = a + Math.PI / 2.0;
         Vec3 v = p.add(new Vec3(Math.cos(a) * radius, 0.0, Math.sin(a) * radius));
         Vec3 w = p.add(new Vec3(Math.cos(b) * radius, 0.0, Math.sin(b) * radius));
         double lighting = 0.48 + 0.52 * Math.max(0.0, Math.cos(a + Math.PI / 4.0 - 0.8));
         int shade = shade((color & 0xFF000000) | (mix(color, highlight, 0.28) & 0xFFFFFF), lighting);
         triangle(v, w, p.add(0.0, height, 0.0), shade, matrix, camera, consumer);
         triangle(w, v, p.add(0.0, -height * 0.65, 0.0), shade(shade, 0.65), matrix, camera, consumer);
      }
   }

   private static void quad(Vec3 p, Vec3 r, Vec3 u, int color, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      emit(p.subtract(r).subtract(u), p.subtract(r).add(u), p.add(r).add(u), p.add(r).subtract(u), color, matrix, camera, consumer);
   }

   private static void line(Vec3 a, Vec3 b, double width, int color, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      if (a.distanceToSqr(b) < 1.0E-6) {
         return;
      }
      Vec3 side = b.subtract(a).cross(camera.subtract(a));
      if (side.lengthSqr() < 1.0E-6) {
         side = new Vec3(0.0, 1.0, 0.0);
      }
      side = side.normalize().scale(width);
      emit(a.subtract(side), b.subtract(side), b.add(side), a.add(side), color, matrix, camera, consumer);
   }

   private static void triangle(Vec3 a, Vec3 b, Vec3 c, int color, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      emit(center(a, b, c), a, b, c, color, matrix, camera, consumer);
   }

   private static Vec3 center(Vec3 a, Vec3 b, Vec3 c) {
      return new Vec3((a.x + b.x + c.x) / 3.0, (a.y + b.y + c.y) / 3.0, (a.z + b.z + c.z) / 3.0);
   }

   private static void emit(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, Matrix4f matrix, Vec3 camera, VertexConsumer consumer) {
      if (renderedQuads >= MAX_QUADS) {
         return;
      }
      renderedQuads++;
      vertex(matrix, consumer, a, camera, color);
      vertex(matrix, consumer, b, camera, color);
      vertex(matrix, consumer, c, camera, color);
      vertex(matrix, consumer, d, camera, color);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer consumer, Vec3 p, Vec3 camera, int color) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      consumer.addVertex(matrix, (float)(p.x - camera.x), (float)(p.y - camera.y), (float)(p.z - camera.z))
         .setColor(r, g, b, a)
         .setUv(0.5F, 0.5F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static final class Active {
      final EnvFXModule module;
      final EnvFXKind kind;
      final Vec3 anchor;
      final double phase;
      final double life;
      final double variation;
      final double born;
      double age;
      double sortDistance;
      double renderAge;
      double clearance = 1.0;
      double previousClearance = 1.0;
      double retiredAt = -1.0;
      Vec3 renderPosition;

      Active(EnvFXModule module, Vec3 anchor) {
         this.module = module;
         this.kind = module.kind();
         this.anchor = anchor;
         this.born = CLOCK.seconds();
         this.phase = RANDOM.nextDouble() * Math.PI * 2.0;
         this.life = module.kind().grounded ? 18.0 + RANDOM.nextDouble() * 10.0 : 9.0 + RANDOM.nextDouble() * 7.0;
         this.variation = 0.8 + RANDOM.nextDouble() * 0.4;
      }
   }

   /** Портированный AmbientClock: монотонное время, пауза замораживает. */
   static final class EnvFXClock {
      private long last = -1L;
      private double seconds;

      double advance(long nanos, boolean paused) {
         if (this.last >= 0L && !paused) {
            this.seconds += Math.clamp((nanos - this.last) / 1.0E9, 0.0, 0.1);
         }
         this.last = nanos;
         return this.seconds;
      }

      double seconds() {
         return this.seconds;
      }

      void reset() {
         this.last = -1L;
         this.seconds = 0.0;
      }
   }

   /** Camera-independent распределение вокруг игрока (WorldEffectDistribution). */
   static final class EnvFXDistribution {
      private EnvFXDistribution() {
      }

      static int sector(double x, double z) {
         return Math.floorMod((int)Math.floor(Math.atan2(z, x) / (Math.PI / 2.0)), 4);
      }

      static int least(int[] counts, int start) {
         int best = Math.floorMod(start, 4);
         for (int i = 1; i < 4; i++) {
            int candidate = (start + i) % 4;
            if (counts[candidate] < counts[best]) {
               best = candidate;
            }
         }
         return best;
      }

      static double angle(int sector, double random) {
         return (double)(sector + random) * Math.PI / 2.0;
      }

      static double radius(double range, double random) {
         return range * (0.18 + 0.65 * random);
      }
   }
}
