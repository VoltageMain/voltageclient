package dev.voltage.modules.impl.render;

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
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class RainCircles extends Module {
   private static final int MAX_CIRCLES = 64;
   private static final int MAX_STREAKS = 64;
   private static final float BASE_LIFETIME_MS = 1400.0F;
   private static final float APPEAR_FRAC = 0.15F;
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/raincircles"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier TEXTURE_WHITE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final Identifier TEXTURE_CIRCLE = Identifier.fromNamespaceAndPath("voltage", "textures/jumpcircle/circle.png");
   private static final RenderType RENDER_TYPE_PROCEDURAL = RenderType.create(
      "raincircles_procedural",
      RenderSetup.builder(GLOW_PIPELINE).withTexture("Sampler0", TEXTURE_WHITE).withTexture("Sampler2", TEXTURE_WHITE).createRenderSetup()
   );
   private static final RenderType RENDER_TYPE_CIRCLE = RenderType.create(
      "raincircles_circle",
      RenderSetup.builder(GLOW_PIPELINE).withTexture("Sampler0", TEXTURE_CIRCLE).withTexture("Sampler2", TEXTURE_CIRCLE).createRenderSetup()
   );
   private static final RenderType RENDER_TYPE_STREAK = RenderType.create(
      "raincircles_streak",
      RenderSetup.builder(GLOW_PIPELINE).withTexture("Sampler0", TEXTURE_WHITE).withTexture("Sampler2", TEXTURE_WHITE).createRenderSetup()
   );
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы", "Основное", true));
   private final ColorSetting color = this.setting(new ColorSetting("Цвет 1", "Основное", ColorUtil.rgb(180, 220, 255)).visibleWhen(() -> !this.theme.get()));
   private final ColorSetting color2 = this.setting(new ColorSetting("Цвет 2", "Основное", ColorUtil.rgb(100, 180, 255)).visibleWhen(() -> !this.theme.get()));
   private final ModeSetting renderMode = this.setting(new ModeSetting("Режим", "Основное", "Геометрия", "Геометрия", "Текстура"));
   private final BooleanSetting onlyRaining = this.setting(new BooleanSetting("Только при дожде", "Основное", true));
   private final BooleanSetting rainStreaks = this.setting(new BooleanSetting("Полоски дождя", "Настройка", true));
   private final SliderSetting streakLength = this.setting(
      new SliderSetting("Длина полоски", "Настройка", 1.2, 0.3, 3.0, 0.1).visibleWhen(this.rainStreaks::get)
   );
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус кругов", "Настройка", 1.2, 0.3, 3.0, 0.05));
   private final SliderSetting thickness = this.setting(
      new SliderSetting("Толщина кольца", "Настройка", 1.0, 0.2, 3.0, 0.1).visibleWhen(() -> "Геометрия".equalsIgnoreCase(this.renderMode.get()))
   );
   private final SliderSetting segments = this.setting(
      new SliderSetting("Детализация", "Настройка", 48.0, 16.0, 64.0, 4.0).visibleWhen(() -> "Геометрия".equalsIgnoreCase(this.renderMode.get()))
   );
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Настройка", 1.2, 0.3, 3.0, 0.1));
   private final SliderSetting fade = this.setting(new SliderSetting("Затухание", "Настройка", 1.5, 0.5, 4.0, 0.1));
   private final SliderSetting density = this.setting(new SliderSetting("Количество каплей", "Настройка", 12.0, 1.0, 40.0, 1.0));
   private final SliderSetting spawnRadius = this.setting(new SliderSetting("Дистанция", "Настройка", 16.0, 4.0, 32.0, 1.0));
   private final List<RainCircles.CircleData> circles = new ArrayList<>();
   private final List<RainCircles.StreakData> streaks = new ArrayList<>();
   private final RandomSource random = RandomSource.create();

   public RainCircles() {
      super("RainCircles", "Процедурные круги на полу под дождем с расширением из центра.", Category.VISUALS, "Эффекты");
   }

   @Override
   protected void onDisable() {
      synchronized (this.circles) {
         this.circles.clear();
         this.streaks.clear();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         boolean raining = mc.level.isRaining() && mc.level.getRainLevel(1.0F) > 0.001F;
         synchronized (this.circles) {
            if (this.onlyRaining.get() && !raining) {
               this.streaks.clear();
            } else {
               int count = (int)Math.round(this.density.get());
               double dist = this.spawnRadius.get();
               long now = System.currentTimeMillis();

               for (int i = 0; i < count && this.circles.size() + this.streaks.size() < 128; i++) {
                  double angle = this.random.nextDouble() * Math.PI * 2.0;
                  double r = Math.sqrt(this.random.nextDouble()) * dist;
                  double x = player.getX() + Math.cos(angle) * r;
                  double z = player.getZ() + Math.sin(angle) * r;
                  BlockPos checkPos = BlockPos.containing(x, player.getY() + 10.0, z);
                  BlockPos surfacePos = mc.level.getHeightmapPos(Types.MOTION_BLOCKING, checkPos);
                  double surfaceY = surfacePos.getY() + 0.03;
                  if (!(Math.abs(surfaceY - player.getY()) > 20.0)) {
                     if (this.rainStreaks.get()) {
                        double fallDist = 3.0 + this.random.nextDouble() * 3.0;
                        double startY = surfaceY + fallDist;
                        this.streaks.add(new RainCircles.StreakData(new Vec3(x, startY, z), surfaceY, fallDist, now));
                     } else {
                        this.circles.add(new RainCircles.CircleData(new Vec3(x, surfaceY, z), now));
                     }
                  }
               }
            }

            long now = System.currentTimeMillis();
            float fallSpeedMultiplier = (float)this.speed.get().doubleValue();
            Iterator<RainCircles.StreakData> it = this.streaks.iterator();

            while (it.hasNext()) {
               RainCircles.StreakData streak = it.next();
               float ageSec = (float)(now - streak.startMs) / 1000.0F;
               double currentY = streak.startPos.y - ageSec * 15.0F * fallSpeedMultiplier;
               if (currentY <= streak.targetY) {
                  this.circles.add(new RainCircles.CircleData(new Vec3(streak.startPos.x, streak.targetY, streak.startPos.z), now));
                  it.remove();
               } else if (ageSec > 2.0F) {
                  it.remove();
               }
            }

            while (this.circles.size() > 64) {
               this.circles.remove(0);
            }

            long lifetime = (long)(this.lifetimeMs() * 1.2F);
            this.circles.removeIf(c -> now - c.startMs > lifetime);
         }
      } else {
         synchronized (this.circles) {
            this.circles.clear();
            this.streaks.clear();
         }
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (!this.circles.isEmpty() || !this.streaks.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
            Vec3 cam = mc.gameRenderer.mainCamera().position();
            long now = System.currentTimeMillis();
            int base1 = this.theme.get() ? Theme.ACCENT : this.color.get();
            int rBase1 = base1 >> 16 & 0xFF;
            int gBase1 = base1 >> 8 & 0xFF;
            int bBase1 = base1 & 0xFF;
            int base2 = this.theme.get() ? Theme.ACCENT : this.color2.get();
            int rBase2 = base2 >> 16 & 0xFF;
            int gBase2 = base2 >> 8 & 0xFF;
            int bBase2 = base2 & 0xFF;
            if (this.rainStreaks.get() && !this.streaks.isEmpty()) {
               float sLen = (float)this.streakLength.get().doubleValue();
               float fallSpeedMultiplier = (float)this.speed.get().doubleValue();
               collector.submitCustomGeometry(poseStack, RENDER_TYPE_STREAK, (pose, consumer) -> {
                  Matrix4f matrix = pose.pose();

                  for (RainCircles.StreakData streak : this.streaks) {
                     float ageSec = (float)(now - streak.startMs) / 1000.0F;
                     double curY = streak.startPos.y - ageSec * 15.0F * fallSpeedMultiplier;
                     if (!(curY < streak.targetY)) {
                        double topY = curY;
                        double botY = Math.max(streak.targetY, curY - sLen);
                        float normHeight = ColorUtil.clamp01((float)((curY - streak.targetY) / streak.fallDist));
                        float alphaStreak = ColorUtil.clamp01(1.0F - normHeight * 0.4F);
                        int aTop = 0;
                        int aBot = Math.round(alphaStreak * 220.0F);
                        int colTop = ColorUtil.rgba(rBase1, gBase1, bBase1, aTop);
                        int colBot = ColorUtil.rgba(rBase1, gBase1, bBase1, aBot);
                        float sx = (float)(streak.startPos.x - cam.x);
                        float sz = (float)(streak.startPos.z - cam.z);
                        float len = (float)Math.sqrt(sx * sx + sz * sz);
                        if (len < 0.001F) {
                           len = 1.0F;
                        }

                        float halfW = 0.025F;
                        float px = -sz / len * halfW;
                        float pz = sx / len * halfW;
                        vertex3D(matrix, consumer, sx - px, (float)(botY - cam.y), sz - pz, 0.0F, 1.0F, colBot);
                        vertex3D(matrix, consumer, sx + px, (float)(botY - cam.y), sz + pz, 1.0F, 1.0F, colBot);
                        vertex3D(matrix, consumer, sx + px, (float)(topY - cam.y), sz + pz, 1.0F, 0.0F, colTop);
                        vertex3D(matrix, consumer, sx - px, (float)(topY - cam.y), sz - pz, 0.0F, 0.0F, colTop);
                     }
                  }
               });
            }

            if (!this.circles.isEmpty()) {
               boolean isProcedural = "Геометрия".equalsIgnoreCase(this.renderMode.get());
               float lifetime = this.lifetimeMs();
               float maxRadius = (float)this.radius.get().doubleValue();
               float fadeSpeed = (float)this.fade.get().doubleValue();
               int segCount = Math.max(16, (int)Math.round(this.segments.get()));
               double step = (Math.PI * 2) / segCount;
               RenderType type = isProcedural ? RENDER_TYPE_PROCEDURAL : RENDER_TYPE_CIRCLE;
               collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
                  Matrix4f matrix = pose.pose();

                  for (RainCircles.CircleData circle : this.circles) {
                     long age = now - circle.startMs;
                     float progress = ColorUtil.clamp01((float)age / lifetime);
                     if (!(progress >= 1.0F)) {
                        float appear = ColorUtil.clamp01(progress / 0.15F);
                        float easeProgress = easeOutCubic(progress);
                        float rOuter = maxRadius * easeProgress;
                        float rem = ColorUtil.clamp01((progress - 0.15F) / Math.max(0.001F, 0.85F));
                        float alpha = appear * (1.0F - ColorUtil.clamp01(rem * fadeSpeed));
                        if (!(rOuter <= 0.001F) && !(alpha <= 0.005F)) {
                           float cx = (float)(circle.pos.x - cam.x);
                           float cy = (float)(circle.pos.y - cam.y + 0.02);
                           float cz = (float)(circle.pos.z - cam.z);
                           if (isProcedural) {
                              float maxThick = 0.12F * (float)this.thickness.get().doubleValue();
                              float currentThick = Math.min(rOuter * 0.7F, maxThick * easeOutQuad(Math.min(1.0F, progress * 3.0F)));
                              float rInner = Math.max(0.0F, rOuter - currentThick);
                              float rCenter = (rInner + rOuter) * 0.5F;
                              int aPeak = Math.round(alpha * 255.0F);
                              int aEdge = Math.round(alpha * 25.0F);
                              int aCenter = Math.round(alpha * 110.0F * (1.0F - progress));
                              int colPeak = ColorUtil.rgba(rBase1, gBase1, bBase1, aPeak);
                              int colEdge = ColorUtil.rgba(rBase2, gBase2, bBase2, aEdge);
                              int colCenter = ColorUtil.rgba(rBase1, gBase1, bBase1, aCenter);
                              int colZero = ColorUtil.rgba(rBase2, gBase2, bBase2, 0);

                              for (int i = 0; i < segCount; i++) {
                                 double a1 = i * step;
                                 double a2 = (i + 1) * step;
                                 float cos1 = (float)Math.cos(a1);
                                 float sin1 = (float)Math.sin(a1);
                                 float cos2 = (float)Math.cos(a2);
                                 float sin2 = (float)Math.sin(a2);
                                 float xIn1 = rInner * cos1;
                                 float zIn1 = rInner * sin1;
                                 float xIn2 = rInner * cos2;
                                 float zIn2 = rInner * sin2;
                                 float xMid1 = rCenter * cos1;
                                 float zMid1 = rCenter * sin1;
                                 float xMid2 = rCenter * cos2;
                                 float zMid2 = rCenter * sin2;
                                 float xOut1 = rOuter * cos1;
                                 float zOut1 = rOuter * sin1;
                                 float xOut2 = rOuter * cos2;
                                 float zOut2 = rOuter * sin2;
                                 if (rInner > 0.001F) {
                                    vertex3D(matrix, consumer, cx, cy, cz, 0.5F, 0.5F, colCenter);
                                    vertex3D(matrix, consumer, cx + xIn1, cy, cz + zIn1, 0.0F, 0.0F, colZero);
                                    vertex3D(matrix, consumer, cx + xIn2, cy, cz + zIn2, 1.0F, 0.0F, colZero);
                                    vertex3D(matrix, consumer, cx, cy, cz, 0.5F, 0.5F, colCenter);
                                 }

                                 vertex3D(matrix, consumer, cx + xIn1, cy, cz + zIn1, 0.0F, 0.0F, colEdge);
                                 vertex3D(matrix, consumer, cx + xIn2, cy, cz + zIn2, 1.0F, 0.0F, colEdge);
                                 vertex3D(matrix, consumer, cx + xMid2, cy, cz + zMid2, 1.0F, 1.0F, colPeak);
                                 vertex3D(matrix, consumer, cx + xMid1, cy, cz + zMid1, 0.0F, 1.0F, colPeak);
                                 vertex3D(matrix, consumer, cx + xMid1, cy, cz + zMid1, 0.0F, 0.0F, colPeak);
                                 vertex3D(matrix, consumer, cx + xMid2, cy, cz + zMid2, 1.0F, 0.0F, colPeak);
                                 vertex3D(matrix, consumer, cx + xOut2, cy, cz + zOut2, 1.0F, 1.0F, colEdge);
                                 vertex3D(matrix, consumer, cx + xOut1, cy, cz + zOut1, 0.0F, 1.0F, colEdge);
                              }
                           } else {
                              int a = Math.round(alpha * 255.0F);
                              int col1 = ColorUtil.rgba(rBase1, gBase1, bBase1, a);
                              int col2 = ColorUtil.rgba(rBase2, gBase2, bBase2, a);
                              int[] cornerColors = new int[]{col1, col2, col1, col2};
                              float half = rOuter * 0.5F;
                              quadFlat(matrix, consumer, cx, cy, cz, half, cornerColors);
                           }
                        }
                     }
                  }
               });
            }
         }
      }
   }

   private static void quadFlat(Matrix4f matrix, VertexConsumer consumer, float cx, float cy, float cz, float half, int[] colors) {
      for (int i = 0; i < 4; i++) {
         int argb = colors[i];
         int a = argb >>> 24 & 0xFF;
         int r = argb >> 16 & 0xFF;
         int g = argb >> 8 & 0xFF;
         int b = argb & 0xFF;
         float u = i != 2 && i != 3 ? 0.0F : 1.0F;
         float v = i != 0 && i != 3 ? 0.0F : 1.0F;
         float x = i != 2 && i != 3 ? -half : half;
         float z = i != 1 && i != 2 ? -half : half;
         vertex3D(matrix, consumer, cx + x, cy, cz + z, u, v, r, g, b, a);
      }
   }

   private static void quad(Matrix4f matrix, VertexConsumer consumer, float half, int[] colors) {
      for (int i = 0; i < 4; i++) {
         int argb = colors[i];
         int a = argb >>> 24 & 0xFF;
         int r = argb >> 16 & 0xFF;
         int g = argb >> 8 & 0xFF;
         int b = argb & 0xFF;
         float u = i != 2 && i != 3 ? 0.0F : 1.0F;
         float v = i != 0 && i != 3 ? 0.0F : 1.0F;
         float x = i != 2 && i != 3 ? -half : half;
         float y = i != 1 && i != 2 ? -half : half;
         vertex3D(matrix, consumer, x, y, 0.0F, u, v, r, g, b, a);
      }
   }

   private static void vertex3D(Matrix4f matrix, VertexConsumer consumer, float x, float y, float z, float u, float v, int col) {
      int a = col >>> 24 & 0xFF;
      int r = col >> 16 & 0xFF;
      int g = col >> 8 & 0xFF;
      int b = col & 0xFF;
      vertex3D(matrix, consumer, x, y, z, u, v, r, g, b, a);
   }

   private static void vertex3D(Matrix4f matrix, VertexConsumer consumer, float x, float y, float z, float u, float v, int r, int g, int b, int a) {
      consumer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
   }

   private float lifetimeMs() {
      return 1400.0F / Math.max(0.25F, (float)this.speed.get().doubleValue());
   }

   private static float easeOutCubic(float t) {
      float u = 1.0F - t;
      return 1.0F - u * u * u;
   }

   private static float easeOutQuad(float t) {
      float u = 1.0F - t;
      return 1.0F - u * u;
   }

   static {
      AfterTerrainTypes.register(RENDER_TYPE_PROCEDURAL);
      AfterTerrainTypes.register(RENDER_TYPE_CIRCLE);
      AfterTerrainTypes.register(RENDER_TYPE_STREAK);
   }

   private record CircleData(Vec3 pos, long startMs) {
      private CircleData {
      }
   }

   private record StreakData(Vec3 startPos, double targetY, double fallDist, long startMs) {
      private StreakData {
      }
   }
}
