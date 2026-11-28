package dev.voltage.modules.impl.render.weather;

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
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Только клиентские каналы-молнии: без сущности LightningBolt, изменения погоды или сетевого трафика.
 * Порт Lightning / LightningPattern из Visual Client Community (Alatic, MIT).
 */
public final class Lightning extends Module {
   private static final Random RANDOM = new Random();
   private static final int MAX_BOLTS = 2;
   private static final List<Bolt> BOLTS = new ArrayList<>(MAX_BOLTS);
   private static final ArrayDeque<Thunder> SOUNDS = new ArrayDeque<>(4);
   private static Object world;
   private static int ticks;
   private static int countdown;
   private static double previousFrequency;

   private static final DepthStencilState DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/lightning"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE = RenderType.create(
      "lightning",
      RenderSetup.builder(PIPELINE)
         .withTexture("Sampler0", Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png"))
         .withTexture("Sampler2", Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png"))
         .createRenderSetup()
   );

   static {
      AfterTerrainTypes.register(TYPE);
   }

   private final SliderSetting frequency = this.setting(new SliderSetting("Частота ударов (в мин)", "Основное", 12.0, 1.0, 60.0, 1.0));
   private final SliderSetting distance = this.setting(new SliderSetting("Дистанция ударов", "Основное", 48.0, 16.0, 96.0, 1.0));
   private final BooleanSetting thunder = this.setting(new BooleanSetting("Звуки грома", "Основное", true));
   private final SliderSetting flashIntensity = this.setting(new SliderSetting("Вспышка", "Основное", 0.4, 0.0, 1.0, 0.05));
   private final ColorSetting color = this.setting(new ColorSetting("Цвет молнии", "Основное", ColorUtil.rgb(184, 215, 255)));

   private record Bolt(Vec3 origin, List<LightningPattern.Segment> segments, int born) {
   }

   private record Thunder(int due, double distance) {
   }

   public Lightning() {
      super("Lightning", "Зубчатые каналы молний с развилками, резкими ответвлениями, горячим ядром и цветным гало. Независимо от Storm.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   private static boolean enabled() {
      Lightning self = INSTANCE;
      return self != null && self.isEnabled()
         && Minecraft.getInstance().level != null
         && Minecraft.getInstance().player != null;
   }

   private static Lightning INSTANCE;

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != world || !enabled()) {
         BOLTS.clear();
         SOUNDS.clear();
         ticks = 0;
         countdown = 0;
         previousFrequency = 0.0;
         world = mc.level;
      }
      if (!enabled() || mc.isPaused()) {
         return;
      }
      ticks++;

      double frequency = this.frequency.get();
      if (countdown == 0 || frequency != previousFrequency) {
         countdown = LightningPattern.intervalTicks(frequency, RANDOM.nextDouble());
         previousFrequency = frequency;
      }

      BOLTS.removeIf(bolt -> ticks - bolt.born() >= 20);
      if (!this.thunder.get()) {
         SOUNDS.clear();
      }
      while (!SOUNDS.isEmpty() && SOUNDS.peekFirst().due() <= ticks) {
         Thunder sound = SOUNDS.removeFirst();
         Vec3 camera = mc.gameRenderer.mainCamera().position();
         boolean outdoors = mc.level.canSeeSky(BlockPos.containing(camera.x, camera.y, camera.z));
         float volume = (float)((outdoors ? 0.85 : 0.3) * (1.0 - 0.45 * sound.distance() / 96.0));
         float pitch = 0.85F + RANDOM.nextFloat() * 0.15F;
         mc.getSoundManager().play(new SimpleSoundInstance(
            SoundEvents.LIGHTNING_BOLT_THUNDER.location(), SoundSource.WEATHER, volume, pitch,
            RandomSource.create(), false, 0, SimpleSoundInstance.Attenuation.LINEAR,
            camera.x, camera.y, camera.z, false));
      }

      if (--countdown > 0) {
         return;
      }
      countdown = LightningPattern.intervalTicks(frequency, RANDOM.nextDouble());

      Vec3 camera = mc.gameRenderer.mainCamera().position();
      double distanceValue = LightningPattern.distance(this.distance.get());
      // Никогда не запрашиваем незагруженные чанки и не делаем запросы террейна на каждый кадр.
      Quaternionf rotation = mc.gameRenderer.mainCamera().rotation();
      Vector3f look = new Vector3f(0.0F, 0.0F, -1.0F).rotate(rotation);
      double heading = Math.atan2(look.z, look.x);
      for (int attempt = 0; attempt < 8; attempt++) {
         // Предпочитаем текущий вид; при блокировке террейна падаем на удары вокруг игрока.
         double angle = attempt < 6
            ? heading + (RANDOM.nextDouble() - 0.5) * Math.toRadians(80.0)
            : RANDOM.nextDouble() * Math.PI * 2.0;
         double radius = distanceValue * (0.8 + 0.2 * RANDOM.nextDouble());
         int x = (int)Math.floor(camera.x + Math.cos(angle) * radius);
         int z = (int)Math.floor(camera.z + Math.sin(angle) * radius);
         if (!mc.level.hasChunk(x >> 4, z >> 4)) {
            continue;
         }
         int y = mc.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z)).getY();
         if (y <= mc.level.getMinY()) {
            continue;
         }
         if (BOLTS.size() == MAX_BOLTS) {
            BOLTS.removeFirst();
         }
         BOLTS.add(new Bolt(
            new Vec3(x + 0.5, y + 0.04, z + 0.5),
            LightningPattern.create(RANDOM.nextLong(), 38.0 + RANDOM.nextDouble() * 70.0),
            ticks));
         if (this.thunder.get() && SOUNDS.size() < 4) {
            SOUNDS.addLast(new Thunder(ticks + LightningPattern.thunderTicks(radius), radius));
         }
         break;
      }
   }

   /** Яркость вспышки неба (0..~0.3). */
   public static double flash() {
      if (!enabled() || world != Minecraft.getInstance().level) {
         return 0.0;
      }
      Lightning self = INSTANCE;
      if (self == null) {
         return 0.0;
      }
      double intensity = LightningPattern.unit(self.flashIntensity.get());
      float delta = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
      double maximum = 0.0;
      for (Bolt bolt : BOLTS) {
         maximum = Math.max(maximum, LightningPattern.opacity((ticks - bolt.born() + delta) / 20.0));
      }
      return maximum * intensity * 0.3;
   }

   private static int color() {
      Lightning self = INSTANCE;
      int value = 0xFFFFFF;
      if (self != null && self.isEnabled()) {
         value = self.color.get();
      }
      return value;
   }

   /** Подсветка неба цветом молнии во время вспышки. */
   public static int skyColor(int original) {
      double amount = flash();
      if (amount == 0.0) {
         return original;
      }
      int tint = color();
      int result = original & 0xFF000000;
      for (int shift = 0; shift <= 16; shift += 8) {
         result |= (int)Math.min(255.0,
            ((original >>> shift) & 255) + ((tint >>> shift) & 255) * amount) << shift;
      }
      return result;
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (!enabled() || world != mc.level || BOLTS.isEmpty()
         || mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) {
         return;
      }
      Vec3 camera = mc.gameRenderer.mainCamera().position();
      float delta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      int tint = color();
      collector.submitCustomGeometry(poseStack, TYPE, (pose, consumer) -> {
         Matrix4f matrix = pose.pose();
         for (Bolt bolt : BOLTS) {
            double alpha = LightningPattern.opacity((ticks - bolt.born() + delta) / 20.0);
            if (alpha < 0.005) {
               continue;
            }
            for (LightningPattern.Segment segment : bolt.segments()) {
               double dx = segment.x1() - segment.x0();
               double dy = segment.y1() - segment.y0();
               double dz = segment.z1() - segment.z0();
               double vx = camera.x - bolt.origin().x - (segment.x0() + segment.x1()) * 0.5;
               double vy = camera.y - bolt.origin().y - (segment.y0() + segment.y1()) * 0.5;
               double vz = camera.z - bolt.origin().z - (segment.z0() + segment.z1()) * 0.5;
               double nx = dy * vz - dz * vy;
               double ny = dz * vx - dx * vz;
               double nz = dx * vy - dy * vx;
               double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
               if (length < 0.0001) {
                  nx = 1.0;
                  ny = 0.0;
                  nz = 0.0;
                  length = 1.0;
               }
               nx /= length;
               ny /= length;
               nz /= length;
               // Три вложенных мягко оперённых ширины: атмосферное гало, цветной канал, горячее ядро.
               for (int layer = 0; layer < 3; layer++) {
                  double scale = layer == 0 ? 7.0 : layer == 1 ? 2.3 : 0.8;
                  double w0 = segment.width0() * scale;
                  double w1 = segment.width1() * scale;
                  double opacity = alpha * (layer == 0 ? 0.075 : layer == 1 ? 0.24 : 0.95)
                     * (segment.branch() ? 0.78 : 1.0);
                  int rgb = layer < 2 ? tint : coreColor(tint);
                  int rgba = ((int)(opacity * 255.0) << 24) | (rgb & 0xFFFFFF);
                  vertex(consumer, matrix, bolt.origin().x + segment.x0() - nx * w0, bolt.origin().y + segment.y0() - ny * w0, bolt.origin().z + segment.z0() - nz * w0, camera, 0.0F, 0.0F, rgba);
                  vertex(consumer, matrix, bolt.origin().x + segment.x0() + nx * w0, bolt.origin().y + segment.y0() + ny * w0, bolt.origin().z + segment.z0() + nz * w0, camera, 1.0F, 0.0F, rgba);
                  vertex(consumer, matrix, bolt.origin().x + segment.x1() + nx * w1, bolt.origin().y + segment.y1() + ny * w1, bolt.origin().z + segment.z1() + nz * w1, camera, 1.0F, 1.0F, rgba);
                  vertex(consumer, matrix, bolt.origin().x + segment.x1() - nx * w1, bolt.origin().y + segment.y1() - ny * w1, bolt.origin().z + segment.z1() - nz * w1, camera, 0.0F, 1.0F, rgba);
               }
            }
         }
      });
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, double x, double y, double z,
                              Vec3 camera, float u, float v, int rgba) {
      consumer.addVertex(matrix, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z))
         .setColor(rgba >>> 16 & 0xFF, rgba >>> 8 & 0xFF, rgba & 0xFF, rgba >>> 24 & 0xFF)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static int coreColor(int tint) {
      int result = 0;
      for (int shift = 0; shift <= 16; shift += 8) {
         int channel = (int)(((tint >>> shift) & 255) * 0.45 + 255.0 * 0.55);
         result |= Math.min(255, channel) << shift;
      }
      return result;
   }
}
