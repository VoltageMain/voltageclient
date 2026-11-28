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
import dev.voltage.render.spirits.SpiritsFX;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class Trails extends Module {
   private static final String MODE_NORMAL = "Обычный";
   private static final String MODE_SHARDS = "Осколки";
   private static final String SPAWN_SHARDS = "Осколки";
   private static final String SPAWN_RIBBONS = "Линии";
   private static final String SPAWN_BOTH = "Оба";
   private static final String COLOR_RAINBOW = "Радуга";
   private static final String COLOR_CLIENT = "Клиент";
   private static final String COLOR_CUSTOM = "Свой";
   private static final float SPARK_COUNT = 5.0F;
   private static final long FADE_IN_MS = 80L;
   private static final double MIN_ADD_DISTANCE_SQ = 0.01;
   private static final int MAX_POINTS = 512;
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/glow.png");
   private static final Identifier BLOOM_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/bloom.png");
   private static final Identifier STAR_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/star.png");
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/trails"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType GLOW_TYPE = type("trails_glow", GLOW_TEXTURE);
   private static final RenderType BLOOM_TYPE = type("trails_bloom", BLOOM_TEXTURE);
   private static final RenderType STAR_TYPE = type("trails_star", STAR_TEXTURE);
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Обычный", "Обычный", "Осколки", "Spirits"));
   private final SliderSetting length = this.setting(new SliderSetting("Длина", "Основное", 20.0, 15.0, 25.0, 1.0));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 0.55, 0.3, 1.0, 0.05).visibleWhen(() -> this.mode.is("Обычный")));
   private final SliderSetting spiritCount = this.setting(
      new SliderSetting("Количество", "Spirits", 8.0, 3.0, 16.0, 1.0).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final ModeSetting spiritPalette = this.setting(
      new ModeSetting("Палитра", "Spirits", "Тема", "Тема", "Радуга", "Пламя", "Призрак", "Бездна", "Свой").visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final ColorSetting spiritColor1 = this.setting(
      new ColorSetting("Цвет 1", "Spirits", -8458497).visibleWhen(() -> this.mode.is("Spirits") && this.spiritPalette.is("Свой"))
   );
   private final ColorSetting spiritColor2 = this.setting(
      new ColorSetting("Цвет 2", "Spirits", -12329217).visibleWhen(() -> this.mode.is("Spirits") && this.spiritPalette.is("Свой"))
   );
   private final SliderSetting spiritSize = this.setting(
      new SliderSetting("Размер духов", "Spirits", 1.0, 0.4, 2.0, 0.05).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SliderSetting spiritSpeed = this.setting(
      new SliderSetting("Скорость", "Spirits", 1.0, 0.3, 3.0, 0.05).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SliderSetting spiritRadius = this.setting(
      new SliderSetting("Радиус орбиты", "Spirits", 1.15, 0.6, 2.5, 0.05).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SliderSetting spiritTrailLength = this.setting(
      new SliderSetting("Длина шлейфа", "Spirits", 0.55, 0.0, 1.5, 0.05).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SliderSetting spiritTrailWidth = this.setting(
      new SliderSetting("Ширина шлейфа", "Spirits", 1.0, 0.2, 2.0, 0.05).visibleWhen(() -> this.mode.is("Spirits") && this.spiritTrailLength.get() > 0.0)
   );
   private final SliderSetting spiritBrightness = this.setting(
      new SliderSetting("Яркость", "Spirits", 1.0, 0.2, 2.0, 0.05).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SliderSetting spiritSparkDensity = this.setting(
      new SliderSetting("Плотность искр", "Spirits", 1.0, 0.1, 3.0, 0.1).visibleWhen(() -> this.mode.is("Spirits"))
   );
   private final SpiritsFX spirits = new SpiritsFX();
   private final ModeSetting dupSpawn = this.setting(
      new ModeSetting("Что спавнить", "Осколки", "Осколки", "Осколки", "Линии", "Оба").visibleWhen(() -> this.mode.is("Осколки"))
   );
   private final SliderSetting dupBlur = this.setting(
      new SliderSetting("Длина осколков", "Осколки", 3.0, 0.0, 8.0, 0.25).visibleWhen(() -> this.mode.is("Осколки"))
   );
   private final SliderSetting dupDensity = this.setting(
      new SliderSetting("Плотность", "Осколки", 6.0, 1.0, 10.0, 1.0).visibleWhen(() -> this.mode.is("Осколки"))
   );
   private final SliderSetting dupAlpha = this.setting(
      new SliderSetting("Прозрачность", "Осколки", 0.7, 0.1, 1.0, 0.05).visibleWhen(() -> this.mode.is("Осколки"))
   );
   private final SliderSetting dupTint = this.setting(
      new SliderSetting("Подкрашивание", "Осколки", 100.0, 0.0, 100.0, 1.0).visibleWhen(() -> this.mode.is("Осколки"))
   );
   private final BooleanSetting dupSparks = this.setting(new BooleanSetting("Спарки", "Осколки", true).visibleWhen(() -> this.mode.is("Осколки")));
   private final ModeSetting colorMode = this.setting(new ModeSetting("Режим цвета", "Цвет", "Радуга", "Радуга", "Клиент", "Свой"));
   private final BooleanSetting useSecondColor = this.setting(new BooleanSetting("Второй цвет", "Цвет", false).visibleWhen(() -> this.colorMode.is("Свой")));
   private final ColorSetting customColor = this.setting(new ColorSetting("Цвет", "Цвет", -1).visibleWhen(() -> this.colorMode.is("Свой")));
   private final ColorSetting customSecondColor = this.setting(
      new ColorSetting("Цвет 2", "Цвет", -15724528).visibleWhen(() -> this.colorMode.is("Свой") && this.useSecondColor.get())
   );
   private final List<Trails.TailPoint> points = new ArrayList<>();
   private Vec3 lastAdded;
   private static final double[][] BODY_CUBOIDS = new double[][]{
      {-0.25, 1.22, -0.25, 0.25, 1.72, 0.25},
      {-0.25, 0.72, -0.125, 0.25, 1.22, 0.125},
      {-0.43, 0.72, -0.105, -0.25, 1.22, 0.105},
      {0.25, 0.72, -0.105, 0.43, 1.22, 0.105},
      {-0.24, 0.0, -0.105, -0.02, 0.72, 0.105},
      {0.02, 0.0, -0.105, 0.24, 0.72, 0.105}
   };
   private static final float[][] SHARD_FACES;
   private static final float SHARD_TOTAL_AREA;
   private static final float[] SIN_LUT;
   private static final float[] BEAM_BOW;
   private static final Trails.Shard[] EMPTY_SHARDS;
   private static final Trails.Ribbon[] EMPTY_RIBBONS;
   private static final Trails.Spark[] EMPTY_SPARKS;
   private final List<Trails.ScarBurst> bursts = new ArrayList<>();
   private final Trails.ColorCtx colorCtx = new Trails.ColorCtx();
   private Vec3 lastBurstPos;
   private long lastBurstMs;
   private long burstSeq;

   public Trails() {
      super("Trails", "Оставляет след за вами (свечение или энергетические осколки).", Category.VISUALS, "Эффекты");
   }

   @Override
   protected void onEnable() {
      synchronized (this.points) {
         this.points.clear();
         this.bursts.clear();
      }

      this.lastAdded = null;
      this.lastBurstPos = null;
      this.lastBurstMs = 0L;
      this.spirits.reset();
   }

   @Override
   protected void onDisable() {
      synchronized (this.points) {
         this.points.clear();
         this.bursts.clear();
      }

      this.lastAdded = null;
      this.lastBurstPos = null;
      this.lastBurstMs = 0L;
      this.spirits.reset();
   }

   @Override
   public void onAttack(Entity target) {
      if (this.mode.is("Spirits")) {
         this.spirits.onAttack(target);
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.mode.is("Spirits")
         && packet instanceof net.minecraft.network.protocol.game.ClientboundEntityEventPacket event
         && event.getEventId() == 35
         && Minecraft.getInstance().level != null
         && event.getEntity(Minecraft.getInstance().level) == Minecraft.getInstance().player) {
         this.spirits.onTotemPop(Minecraft.getInstance().player);
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         if (this.mode.is("Spirits")) {
            this.spirits.onTick();
         } else if (this.mode.is("Обычный")) {
            this.addPoint(now());
         } else if (this.mode.is("Осколки")) {
            this.spawnBurst(player, now());
         }
      } else {
         this.points.clear();
         this.bursts.clear();
         this.lastAdded = null;
         this.lastBurstPos = null;
         this.spirits.reset();
      }
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   private void addPoint(long now) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         Vec3 pos = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
         if (Double.isFinite(pos.x) && Double.isFinite(pos.y) && Double.isFinite(pos.z)) {
            if (this.lastAdded == null || !(this.lastAdded.distanceToSqr(pos) < 0.01)) {
               synchronized (this.points) {
                  this.points.add(new Trails.TailPoint(pos, now));
                  this.lastAdded = pos;
                  int excess = this.points.size() - 512;
                  if (excess > 0) {
                     this.points.subList(0, excess).clear();
                  }
               }
            }
         }
      }
   }

   private void spawnBurst(LocalPlayer player, long now) {
      Vec3 pos = player.position();
      if (Double.isFinite(pos.x) && Double.isFinite(pos.y) && Double.isFinite(pos.z)) {
         boolean moved = this.lastBurstPos == null || this.lastBurstPos.distanceTo(pos) >= 0.2;
         long minInterval = Math.max(12L, (long)(200.0F / Math.max(1.0F, this.dupDensity.get().floatValue())));
         if (moved && now - this.lastBurstMs >= minInterval) {
            this.lastBurstMs = now;
            double dx;
            double dy;
            double dz;
            if (this.lastBurstPos != null) {
               dx = pos.x - this.lastBurstPos.x;
               dy = pos.y - this.lastBurstPos.y;
               dz = pos.z - this.lastBurstPos.z;
            } else {
               Vec3 delta = player.getDeltaMovement();
               dx = delta.x;
               dy = delta.y;
               dz = delta.z;
            }

            double horizontalDist = Math.sqrt(dx * dx + dz * dz);
            float dirX = horizontalDist > 1.0E-4 ? (float)(dx / horizontalDist) : 1.0F;
            float dirZ = horizontalDist > 1.0E-4 ? (float)(dz / horizontalDist) : 0.0F;
            float dirY = (float)Mth.clamp(dy / Math.max(horizontalDist, 0.05), -0.6, 0.6);
            float speed = (float)horizontalDist;
            synchronized (this.bursts) {
               this.bursts.add(new Trails.ScarBurst(pos.x, pos.y, pos.z, now, this.burstSeq++, dirX, dirY, dirZ, player.yBodyRot, speed));
               this.lastBurstPos = pos;
               int excess = this.bursts.size() - 64;
               if (excess > 0) {
                  this.bursts.subList(0, excess).clear();
               }
            }
         }
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (this.mode.is("Spirits")) {
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            this.syncSpiritsConfig();
            this.spirits.onRender(poseStack, collector, tickDelta);
            return;
         }

         if (!mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) {
            if (this.mode.is("Обычный")) {
               this.renderNormalTrail(poseStack, collector);
            } else if (this.mode.is("Осколки")) {
               this.renderScarBursts3D(poseStack, collector);
            }
         }
      } else {
         synchronized (this.points) {
            this.points.clear();
            this.bursts.clear();
         }

         this.lastAdded = null;
         this.lastBurstPos = null;
      }
   }

   private void syncSpiritsConfig() {
      SpiritsFX.Config c = this.spirits.config;
      c.count = Math.round(this.spiritCount.get().floatValue());
      if (this.spiritPalette.is("Тема")) {
         c.palette = "Тема";
      } else {
         c.palette = this.spiritPalette.get();
      }

      c.color1 = this.spiritColor1.get();
      c.color2 = this.spiritColor2.get();
      c.size = this.spiritSize.get().floatValue();
      c.speed = this.spiritSpeed.get().floatValue();
      c.radius = this.spiritRadius.get().floatValue();
      c.trailLength = this.spiritTrailLength.get().floatValue();
      c.trailWidth = this.spiritTrailWidth.get().floatValue();
      c.brightness = this.spiritBrightness.get().floatValue();
      c.sparkDensity = this.spiritSparkDensity.get().floatValue();
   }

   private void renderNormalTrail(PoseStack poseStack, SubmitNodeCollector collector) {
      long now = System.currentTimeMillis();
      long maxLifeMs = Math.max(1L, Math.round(this.length.get() * 80.0));
      synchronized (this.points) {
         int removeCount = 0;
         int size = this.points.size();

         for (int i = 0; i < size && now - this.points.get(i).spawnMs > maxLifeMs; i++) {
            removeCount++;
         }

         if (removeCount > 0) {
            this.points.subList(0, removeCount).clear();
         }

         if (this.points.isEmpty()) {
            return;
         }
      }

      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 camPos = camera.position();
      Quaternionf camRot = camera.rotation();
      float halfSize = this.size.get().floatValue() * 0.5F;
      Vector3f rightVec = camRot.transform(new Vector3f(1.0F, 0.0F, 0.0F));
      Vector3f upVec = camRot.transform(new Vector3f(0.0F, 1.0F, 0.0F));
      float rx = rightVec.x() * halfSize;
      float ry = rightVec.y() * halfSize;
      float rz = rightVec.z() * halfSize;
      float ux = upVec.x() * halfSize;
      float uy = upVec.y() * halfSize;
      float uz = upVec.z() * halfSize;
      collector.submitCustomGeometry(poseStack, GLOW_TYPE, (pose, consumer) -> {
         synchronized (this.points) {
            int n = 0;

            for (int i = 0; i < this.points.size(); i++) {
               Trails.TailPoint pt = this.points.get(i);
               long age = now - pt.spawnMs;
               if (age <= maxLifeMs) {
                  float progress = Mth.clamp((float)age / (float)maxLifeMs, 0.0F, 1.0F);
                  float fadeIn = Math.min((float)age / 80.0F, 1.0F);
                  float fade = fadeIn * (1.0F - progress);
                  if (fade > 0.0039F) {
                     int col = this.getColor(n, fade);
                     float px = (float)(pt.pos.x - camPos.x);
                     float py = (float)(pt.pos.y - camPos.y);
                     float pz = (float)(pt.pos.z - camPos.z);
                     quad(consumer, pose.pose(), px, py, pz, rx, ry, rz, ux, uy, uz, col);
                  }

                  n++;
               }
            }
         }
      });
   }

   private void renderScarBursts3D(PoseStack poseStack, SubmitNodeCollector collector) {
      long now = System.currentTimeMillis();
      long maxLifeMs = (long)(this.length.get() * 50.0);
      synchronized (this.bursts) {
         int removeCount = 0;
         int size = this.bursts.size();

         for (int i = 0; i < size && now - this.bursts.get(i).spawnMs > maxLifeMs; i++) {
            removeCount++;
         }

         if (removeCount > 0) {
            this.bursts.subList(0, removeCount).clear();
         }

         if (this.bursts.isEmpty()) {
            return;
         }
      }

      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 camPos = camera.position();
      this.colorCtx.update(now);
      float alphaMult = this.dupAlpha.get().floatValue();
      float blurVal = 0.5F + this.dupBlur.get().floatValue() * 0.03F;
      boolean sparksEnabled = this.dupSparks.get();
      float curSec = (float)(now % 100000L / 1000.0);
      float timeTau = curSec * (float) (Math.PI * 2);
      boolean spawnShards = this.dupSpawn.is("Осколки") || this.dupSpawn.is("Оба");
      boolean spawnRibbons = this.dupSpawn.is("Линии") || this.dupSpawn.is("Оба");
      int shardCount = spawnShards ? 8 : 0;
      int ribbonCount = spawnRibbons ? 4 : 0;
      collector.submitCustomGeometry(
         poseStack,
         GLOW_TYPE,
         (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            float m00 = matrix.m00();
            float m10 = matrix.m10();
            float m20 = matrix.m20();
            float m01 = matrix.m01();
            float m11 = matrix.m11();
            float m21 = matrix.m21();
            synchronized (this.bursts) {
               for (int burstIdx = 0; burstIdx < this.bursts.size(); burstIdx++) {
                  Trails.ScarBurst burst = this.bursts.get(burstIdx);
                  float normAge = (float)(now - burst.spawnMs) / (float)maxLifeMs;
                  float burstAlpha = Mth.clamp(normAge / 0.15F, 0.0F, 1.0F) * (1.0F - Mth.clamp((normAge - 0.55F) / 0.45F, 0.0F, 1.0F));
                  if (!(burstAlpha <= 0.01F)) {
                     burst.build();
                     float dirX = burst.dirX;
                     float dirZ = burst.dirZ;
                     float motionDecay = normAge * normAge * 0.5F;
                     float bx = (float)(burst.x - camPos.x) - dirX * motionDecay;
                     float by = (float)(burst.y - camPos.y);
                     float bz = (float)(burst.z - camPos.z) - dirZ * motionDecay;
                     if (spawnShards) {
                        Trails.Shard[] shardArr = burst.ensureShards(shardCount);

                        for (int j = 0; j < shardCount; j++) {
                           Trails.Shard sh = shardArr[j];
                           float sx = bx + sh.ox;
                           float sy = by + sh.oy;
                           float sz = bz + sh.oz;
                           float dist = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
                           float distFade = Mth.clamp((dist - blurVal - 0.2F) / 1.0F, 0.0F, 1.0F);
                           if (!(distFade <= 0.0F)) {
                              float sizeScaled = blurVal * sh.sizeMul;
                              float finalAlpha = Mth.clamp(burstAlpha * alphaMult * distFade * sh.heroMul, 0.0F, 1.0F);
                              int col = this.colorCtx.color(sh.colorIndex, finalAlpha);
                              emitBeam(consumer, matrix, sh, sx, sy, sz, sizeScaled, col);
                              if (sparksEnabled) {
                                 int nSparks = Math.max(1, Math.round(5.0F * sh.sparkNBase));
                                 Trails.Spark[] sparkArr = burst.ensureSparks(sh, nSparks);

                                 for (int k = 0; k < nSparks; k++) {
                                    this.emitSpark(
                                       consumer,
                                       matrix,
                                       sparkArr[k],
                                       this.colorCtx,
                                       burst.baseHue,
                                       m00,
                                       m10,
                                       m20,
                                       m01,
                                       m11,
                                       m21,
                                       sx,
                                       sy,
                                       sz,
                                       dirX,
                                       dirZ,
                                       normAge,
                                       curSec,
                                       timeTau,
                                       alphaMult,
                                       burstAlpha * distFade
                                    );
                                 }
                              }
                           }
                        }
                     }

                     if (spawnRibbons) {
                        Trails.Ribbon[] ribbonArr = burst.ensureRibbons(ribbonCount);
                        float ribbonGrow = Mth.clamp(normAge / 0.3F, 0.0F, 1.0F);

                        for (int j = 0; j < ribbonCount; j++) {
                           Trails.Ribbon rib = ribbonArr[j];
                           float ry = by + rib.royOff;
                           float lengthScaled = blurVal * rib.lenFactor * rib.speedScale * ribbonGrow;
                           float widthScaled = rib.halfWBase * (0.5F + 0.5F * ribbonGrow);
                           float dist = (float)Math.sqrt(bx * bx + ry * ry + bz * bz);
                           float distFade = Mth.clamp((dist - lengthScaled - 0.3F) / 1.0F, 0.0F, 1.0F);
                           if (!(distFade <= 0.0F)) {
                              float finalAlpha = Mth.clamp(burstAlpha * alphaMult * 0.5F * distFade, 0.0F, 1.0F);
                              int col = applyTint(this.colorCtx.color(rib.colorIndex, finalAlpha), 0.85F);
                              emitRibbon(consumer, matrix, rib, bx, ry, bz, lengthScaled, widthScaled, col);
                           }
                        }
                     }
                  }
               }
            }
         }
      );
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, float u, float v, int col) {
      int a = col >>> 24 & 0xFF;
      int r = col >> 16 & 0xFF;
      int g = col >> 8 & 0xFF;
      int b = col & 0xFF;
      consumer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
   }

   private static void quad(
      VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, float rx, float ry, float rz, float ux, float uy, float uz, int col
   ) {
      vertex(consumer, matrix, x - rx - ux, y - ry - uy, z - rz - uz, 0.0F, 0.0F, col);
      vertex(consumer, matrix, x - rx + ux, y - ry + uy, z - rz + uz, 0.0F, 1.0F, col);
      vertex(consumer, matrix, x + rx + ux, y + ry + uy, z + rz + uz, 1.0F, 1.0F, col);
      vertex(consumer, matrix, x + rx - ux, y + ry - uy, z + rz - uz, 1.0F, 0.0F, col);
   }

   private int getColor(int index, float fade) {
      int base = this.getColorBase(index, fade);
      if (this.mode.is("Осколки")) {
         base = applyTint(base, Mth.clamp(this.dupTint.get().floatValue() / 100.0F, 0.0F, 1.0F));
      }

      return base;
   }

   private static int applyTint(int color, float factor) {
      if (factor >= 0.999F) {
         return color;
      }

      int a = color >>> 24 & 0xFF;
      int r = color >>> 16 & 0xFF;
      int g = color >>> 8 & 0xFF;
      int b = color & 0xFF;
      float inv = 1.0F - factor;
      r = Math.round(r + (255 - r) * inv);
      g = Math.round(g + (255 - g) * inv);
      b = Math.round(b + (255 - b) * inv);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private int getColorBase(int index, float alpha) {
      if (this.colorMode.is("Радуга")) {
         return rainbow(8, index, 1.0F, 1.0F, alpha);
      }

      int col1;
      int col2;
      if (this.colorMode.is("Клиент")) {
         col1 = Theme.ACCENT;
         col2 = Theme.GRADIENT_END;
      } else {
         col1 = this.customColor.get();
         col2 = this.useSecondColor.get() ? this.customSecondColor.get() : col1;
      }

      return col1 == col2 ? ColorUtil.multiplyAlpha(col1, alpha) : ColorUtil.multiplyAlpha(fade(8, index, col1, col2), alpha);
   }

   private static int rainbow(int speed, int offset, float sat, float bri, float alpha) {
      int deg = (int)((System.currentTimeMillis() / Math.max(1, speed) + offset) % 360L);
      int rgb = Color.HSBtoRGB(deg / 360.0F, sat, bri);
      int a = Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F);
      return a << 24 | rgb & 16777215;
   }

   private static int fade(int speed, int offset, int col1, int col2) {
      int deg = (int)((System.currentTimeMillis() / Math.max(1, speed) + offset) % 360L);
      deg = deg >= 180 ? 360 - deg : deg;
      return ColorUtil.lerp(col1, col2, deg / 180.0F);
   }

   private static void emitBeam(VertexConsumer consumer, Matrix4f matrix, Trails.Shard shard, float x, float y, float z, float len, int col) {
      float e1x = shard.beamE1x;
      float e1z = shard.beamE1z;
      float bdx = shard.bdx;
      float bdy = shard.bdy;
      float bdz = shard.bdz;
      float curveX = shard.curveX;
      float curveY = shard.curveY;
      float curveZ = shard.curveZ;
      float wd = shard.wd;
      float prevX = 0.0F;
      float prevY = 0.0F;
      float prevZ = 0.0F;

      for (int i = 0; i <= 3; i++) {
         float progress = i / 3.0F;
         float t = (progress - 0.5F) * 2.0F * len;
         float bow = BEAM_BOW[i];
         float cx = x + bdx * t + curveX * bow;
         float cy = y + bdy * t + curveY * bow;
         float cz = z + bdz * t + curveZ * bow;
         if (i > 0) {
            float midX = (prevX + cx) * 0.5F;
            float midY = (prevY + cy) * 0.5F;
            float midZ = (prevZ + cz) * 0.5F;
            float halfDx = (cx - prevX) * 0.5F;
            float halfDy = (cy - prevY) * 0.5F;
            float halfDz = (cz - prevZ) * 0.5F;
            float u0 = (i - 1) / 3.0F;
            float u1 = i / 3.0F;
            emitBeamUv(consumer, matrix, midX, midY, midZ, halfDx, halfDy, halfDz, e1x * wd, 0.0F, e1z * wd, u0, u1, col);
            emitBeamUv(consumer, matrix, midX, midY, midZ, halfDx, halfDy, halfDz, 0.0F, wd, 0.0F, u0, u1, col);
         }

         prevX = cx;
         prevY = cy;
         prevZ = cz;
      }
   }

   private static void emitBeamUv(
      VertexConsumer consumer,
      Matrix4f matrix,
      float cx,
      float cy,
      float cz,
      float dx,
      float dy,
      float dz,
      float wx,
      float wy,
      float wz,
      float u0,
      float u1,
      int col
   ) {
      vertex(consumer, matrix, cx - dx - wx, cy - dy - wy, cz - dz - wz, u0, 0.0F, col);
      vertex(consumer, matrix, cx - dx + wx, cy - dy + wy, cz - dz + wz, u0, 1.0F, col);
      vertex(consumer, matrix, cx + dx + wx, cy + dy + wy, cz + dz + wz, u1, 1.0F, col);
      vertex(consumer, matrix, cx + dx - wx, cy + dy - wy, cz + dz - wz, u1, 0.0F, col);
   }

   private static void emitRibbon(VertexConsumer consumer, Matrix4f matrix, Trails.Ribbon ribbon, float bx, float by, float bz, float len, float width, int col) {
      float bdx = ribbon.bdx;
      float bdy = ribbon.bdy;
      float bdz = ribbon.bdz;
      float e1x = ribbon.e1x;
      float e1z = ribbon.e1z;
      float[] sVals = ribbon.sVals;
      float[] swayOff = ribbon.swayOff;
      float[] liftOff = ribbon.liftOff;
      float[] taper = ribbon.taper;
      float prevX = 0.0F;
      float prevY = 0.0F;
      float prevZ = 0.0F;
      float prevTaper = 0.0F;
      boolean hasPrev = false;

      for (int i = 0; i <= 14; i++) {
         float s = sVals[i] * len;
         float sway = swayOff[i];
         float lift = liftOff[i];
         float curX = bx + bdx * s + e1x * sway;
         float curY = by + bdy * s + lift;
         float curZ = bz + bdz * s + e1z * sway;
         float curTaper = taper[i];
         if (hasPrev) {
            float midX = (prevX + curX) * 0.5F;
            float midY = (prevY + curY) * 0.5F;
            float midZ = (prevZ + curZ) * 0.5F;
            float tx = curX - prevX;
            float ty = curY - prevY;
            float tz = curZ - prevZ;
            float tLen = (float)Math.sqrt(tx * tx + ty * ty + tz * tz);
            tLen = tLen > 1.0E-5F ? tLen : 1.0F;
            tx /= tLen;
            ty /= tLen;
            tz /= tLen;
            float cDist = (float)Math.sqrt(midX * midX + midY * midY + midZ * midZ);
            cDist = cDist > 1.0E-5F ? cDist : 1.0F;
            float cx = midX / cDist;
            float cy = midY / cDist;
            float cz = midZ / cDist;
            float crossX = ty * cz - tz * cy;
            float crossY = tz * cx - tx * cz;
            float crossZ = tx * cy - ty * cx;
            float crossLen = (float)Math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ);
            crossLen = crossLen > 1.0E-5F ? crossLen : 1.0F;
            float w0 = width * Math.max(0.05F, prevTaper) / crossLen;
            float w1 = width * Math.max(0.05F, curTaper) / crossLen;
            float off0x = crossX * w0;
            float off0y = crossY * w0;
            float off0z = crossZ * w0;
            float off1x = crossX * w1;
            float off1y = crossY * w1;
            float off1z = crossZ * w1;
            float u0 = (i - 1) / 14.0F;
            float u1 = i / 14.0F;
            vertex(consumer, matrix, prevX - off0x, prevY - off0y, prevZ - off0z, u0, 0.0F, col);
            vertex(consumer, matrix, prevX + off0x, prevY + off0y, prevZ + off0z, u0, 1.0F, col);
            vertex(consumer, matrix, curX + off1x, curY + off1y, curZ + off1z, u1, 1.0F, col);
            vertex(consumer, matrix, curX - off1x, curY - off1y, curZ - off1z, u1, 0.0F, col);
         }

         prevX = curX;
         prevY = curY;
         prevZ = curZ;
         prevTaper = curTaper;
         hasPrev = true;
      }
   }

   private void emitSpark(
      VertexConsumer consumer,
      Matrix4f matrix,
      Trails.Spark spark,
      Trails.ColorCtx ctx,
      int baseHue,
      float m00,
      float m10,
      float m20,
      float m01,
      float m11,
      float m21,
      float sx,
      float sy,
      float sz,
      float dirX,
      float dirZ,
      float normAge,
      float curSec,
      float timeTau,
      float alphaMult,
      float burstAlpha
   ) {
      float orbRadius = spark.orbRBase * (0.85F + normAge * 0.25F);
      float orbAngle = curSec * spark.speed + spark.phase;
      float cosA = fcos(orbAngle);
      float sinA = fsin(orbAngle);
      float ox = (spark.px0 * cosA + spark.qx * sinA) * orbRadius;
      float oy = (spark.py0 * cosA + spark.qy * sinA) * orbRadius;
      float oz = (spark.pz0 * cosA + spark.qz * sinA) * orbRadius;
      float posX = sx + ox + fsin(timeTau * spark.hf + spark.phx) * spark.hAmp;
      float posY = sy + oy + fsin(timeTau * spark.hf * 1.3F + spark.phy) * spark.hAmp;
      float posZ = sz + oz + fcos(timeTau * spark.hf * 0.85F + spark.phz) * spark.hAmp;
      float motionDecay = normAge * normAge * 0.55F;
      posX -= dirX * motionDecay;
      posZ -= dirZ * motionDecay;
      float bornFade = Mth.clamp((normAge - spark.born) / 0.1F, 0.0F, 1.0F);
      float dieFade = 1.0F - Mth.clamp((normAge - (spark.lifeEnd - 0.2F)) / 0.2F, 0.0F, 1.0F);
      float shimmer = 0.82F + 0.18F * fsin(timeTau * spark.shimFreq + spark.shimPhase);
      float finalAlpha = Mth.clamp(burstAlpha * alphaMult * bornFade * dieFade * shimmer, 0.0F, 1.0F);
      if (!(finalAlpha <= 0.02F)) {
         int coreCol = ctx.color(baseHue + spark.hueOff, finalAlpha);
         int glowCol = ColorUtil.multiplyAlpha(applyTint(coreCol, 0.55F), 0.36F);
         int flareCol = ColorUtil.multiplyAlpha(coreCol, 0.5F);
         float spSize = spark.size;
         sparkQuad(consumer, matrix, m00, m10, m20, m01, m11, m21, posX, posY, posZ, spSize * 3.4F, spSize * 3.4F, glowCol);
         sparkQuad(consumer, matrix, m00, m10, m20, m01, m11, m21, posX, posY, posZ, spSize * 1.9F, spSize * 1.9F, glowCol);
         sparkQuad(consumer, matrix, m00, m10, m20, m01, m11, m21, posX, posY, posZ, spSize, spSize, coreCol);
         float cr = spark.cr;
         float sr = spark.sr;
         float rx = m00 * cr + m01 * sr;
         float ry = m10 * cr + m11 * sr;
         float rz = m20 * cr + m21 * sr;
         float ux = -m00 * sr + m01 * cr;
         float uy = -m10 * sr + m11 * cr;
         float uz = -m20 * sr + m21 * cr;
         sparkQuad(consumer, matrix, rx, ry, rz, ux, uy, uz, posX, posY, posZ, spSize * 1.5F, spSize * 0.2F, flareCol);
         sparkQuad(consumer, matrix, rx, ry, rz, ux, uy, uz, posX, posY, posZ, spSize * 0.2F, spSize * 1.5F, flareCol);
      }
   }

   private static void sparkQuad(
      VertexConsumer consumer,
      Matrix4f matrix,
      float rx,
      float ry,
      float rz,
      float ux,
      float uy,
      float uz,
      float posX,
      float posY,
      float posZ,
      float halfW,
      float halfH,
      int col
   ) {
      float ex = rx * halfW;
      float ey = ry * halfW;
      float ez = rz * halfW;
      float fx = ux * halfH;
      float fy = uy * halfH;
      float fz = uz * halfH;
      vertex(consumer, matrix, posX - ex - fx, posY - ey - fy, posZ - ez - fz, 0.0F, 0.0F, col);
      vertex(consumer, matrix, posX - ex + fx, posY - ey + fy, posZ - ez + fz, 0.0F, 1.0F, col);
      vertex(consumer, matrix, posX + ex + fx, posY + ey + fy, posZ + ez + fz, 1.0F, 1.0F, col);
      vertex(consumer, matrix, posX + ex - fx, posY + ey - fy, posZ + ez - fz, 1.0F, 0.0F, col);
   }

   private static float[] shardFace(float x, float y, float z, float e1x, float e1y, float e1z, float e2x, float e2y, float e2z, float nx, float ny, float nz) {
      float cx = e1y * e2z - e1z * e2y;
      float cy = e1z * e2x - e1x * e2z;
      float cz = e1x * e2y - e1y * e2x;
      float area = (float)Math.sqrt(cx * cx + cy * cy + cz * cz);
      return new float[]{x, y, z, e1x, e1y, e1z, e2x, e2y, e2z, nx, ny, nz, area};
   }

   private static float fsin(float f) {
      return SIN_LUT[(int)Math.floor(f * 1303.7972F) & 8191];
   }

   private static float fcos(float f) {
      return SIN_LUT[(int)Math.floor(f * 1303.7972F) + 2048 & 8191];
   }

   private static float hashf(long seed) {
      seed = (seed ^ seed >>> 33) * -49064778989728563L;
      seed ^= seed >>> 33;
      return (float)(seed >>> 8 & 16777215L) / 1.6777216E7F;
   }

   private static RenderType type(String name, Identifier texture) {
      RenderType t = RenderType.create(
         name, RenderSetup.builder(PIPELINE).withTexture("Sampler0", texture).withTexture("Sampler2", texture).createRenderSetup()
      );
      AfterTerrainTypes.register(t);
      return t;
   }

   static {
      List<float[]> faceList = new ArrayList<>();

      for (double[] box : BODY_CUBOIDS) {
         float x0 = (float)box[0];
         float y0 = (float)box[1];
         float z0 = (float)box[2];
         float x1 = (float)box[3];
         float y1 = (float)box[4];
         float z1 = (float)box[5];
         float dx = x1 - x0;
         float dy = y1 - y0;
         float dz = z1 - z0;
         faceList.add(shardFace(x0, y0, z0, 0.0F, dy, 0.0F, 0.0F, 0.0F, dz, -1.0F, 0.0F, 0.0F));
         faceList.add(shardFace(x1, y0, z0, 0.0F, dy, 0.0F, 0.0F, 0.0F, dz, 1.0F, 0.0F, 0.0F));
         faceList.add(shardFace(x0, y0, z0, dx, 0.0F, 0.0F, 0.0F, 0.0F, dz, 0.0F, -1.0F, 0.0F));
         faceList.add(shardFace(x0, y1, z0, dx, 0.0F, 0.0F, 0.0F, 0.0F, dz, 0.0F, 1.0F, 0.0F));
         faceList.add(shardFace(x0, y0, z0, dx, 0.0F, 0.0F, 0.0F, dy, 0.0F, 0.0F, 0.0F, -1.0F));
         faceList.add(shardFace(x0, y0, z1, dx, 0.0F, 0.0F, 0.0F, dy, 0.0F, 0.0F, 0.0F, 1.0F));
      }

      SHARD_FACES = faceList.toArray(new float[0][]);
      float totalArea = 0.0F;

      for (float[] face : SHARD_FACES) {
         totalArea += face[12];
      }

      SHARD_TOTAL_AREA = totalArea;
      SIN_LUT = new float[8192];

      for (int i = 0; i < 8192; i++) {
         SIN_LUT[i] = (float)Math.sin(i * (Math.PI * 2) / 8192.0);
      }

      BEAM_BOW = new float[4];

      for (int i = 0; i <= 3; i++) {
         BEAM_BOW[i] = (float)Math.sin(i / 3.0F * Math.PI);
      }

      EMPTY_SHARDS = new Trails.Shard[0];
      EMPTY_RIBBONS = new Trails.Ribbon[0];
      EMPTY_SPARKS = new Trails.Spark[0];
   }

   private final class ColorCtx {
      private int colMode;
      private int first;
      private int second;
      private int wrapOff;
      private float tintFactor;
      private boolean tintEnabled;

      void update(long now) {
         this.tintFactor = Mth.clamp(Trails.this.dupTint.get().floatValue() / 100.0F, 0.0F, 1.0F);
         this.tintEnabled = this.tintFactor < 0.999F;
         this.wrapOff = (int)(now / 8L % 360L);
         if (Trails.this.colorMode.is("Радуга")) {
            this.colMode = 0;
         } else if (Trails.this.colorMode.is("Клиент")) {
            this.first = Theme.ACCENT;
            this.second = Theme.GRADIENT_END;
            this.colMode = 1;
         } else {
            this.first = Trails.this.customColor.get();
            this.second = Trails.this.useSecondColor.get() ? Trails.this.customSecondColor.get() : this.first;
            this.colMode = 2;
         }
      }

      private int base(int offset) {
         int deg = Math.floorMod(this.wrapOff + offset, 360);
         if (this.colMode == 0) {
            int rgb = Color.HSBtoRGB(deg / 360.0F, 1.0F, 1.0F);
            return rgb & 16777215 | 0xFF000000;
         }

         if (this.first == this.second) {
            return this.first;
         }

         int d = deg >= 180 ? 360 - deg : deg;
         return ColorUtil.lerp(this.first, this.second, d / 180.0F);
      }

      int color(int offset, float alpha) {
         int col = ColorUtil.multiplyAlpha(this.base(offset), alpha);
         if (this.tintEnabled) {
            col = Trails.applyTint(col, this.tintFactor);
         }

         return col;
      }
   }

   private static final class Ribbon {
      float royOff;
      float lenFactor;
      float speedScale;
      float halfWBase;
      float bdx;
      float bdy;
      float bdz;
      float e1x;
      float e1z;
      int colorIndex;
      float[] sVals;
      float[] swayOff;
      float[] liftOff;
      float[] taper;
   }

   private static final class ScarBurst {
      final double x;
      final double y;
      final double z;
      final long spawnMs;
      final long seq;
      final float dirX;
      final float dirY;
      final float dirZ;
      final float yaw;
      final float speed;
      final int baseHue;
      Trails.Shard[] shards = Trails.EMPTY_SHARDS;
      Trails.Ribbon[] ribbons = Trails.EMPTY_RIBBONS;
      boolean built = false;

      ScarBurst(double x, double y, double z, long spawnMs, long seq, float dirX, float dirY, float dirZ, float yaw, float speed) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.spawnMs = spawnMs;
         this.seq = seq;
         this.dirX = dirX;
         this.dirY = dirY;
         this.dirZ = dirZ;
         this.yaw = yaw;
         this.speed = speed;
         this.baseHue = (int)(seq * 47L % 360L);
      }

      void build() {
         if (!this.built) {
            this.built = true;
         }
      }

      Trails.Shard[] ensureShards(int count) {
         if (this.shards.length >= count) {
            return this.shards;
         }

         this.shards = new Trails.Shard[count];
         float radYaw = -this.yaw * (float) (Math.PI / 180.0);
         float cosY = (float)Math.cos(radYaw);
         float sinY = (float)Math.sin(radYaw);

         for (int i = 0; i < count; i++) {
            Trails.Shard sh = new Trails.Shard();
            long seed = this.seq * 31L + i;
            float r1 = Trails.hashf(seed);
            float r2 = Trails.hashf(seed + 1L);
            float r3 = Trails.hashf(seed + 2L);
            float r4 = Trails.hashf(seed + 3L);
            float r5 = Trails.hashf(seed + 4L);
            int faceIdx = (int)(r1 * Trails.SHARD_FACES.length) % Trails.SHARD_FACES.length;
            float[] f = Trails.SHARD_FACES[faceIdx];
            float u = r2;
            float v = r3;
            float px = f[0] + f[3] * u + f[6] * v;
            float py = f[1] + f[4] * u + f[7] * v;
            float pz = f[2] + f[5] * u + f[8] * v;
            sh.ox = px * cosY - pz * sinY;
            sh.oy = py;
            sh.oz = px * sinY + pz * cosY;
            float fnx = f[9] * cosY - f[11] * sinY;
            float fny = f[10];
            float fnz = f[9] * sinY + f[11] * cosY;
            sh.bdx = fnx * 0.7F + this.dirX * 0.3F + (r4 - 0.5F) * 0.3F;
            sh.bdy = fny * 0.7F + this.dirY * 0.3F + (r5 - 0.5F) * 0.3F;
            sh.bdz = fnz * 0.7F + this.dirZ * 0.3F + (r1 - 0.5F) * 0.3F;
            float bLen = (float)Math.sqrt(sh.bdx * sh.bdx + sh.bdy * sh.bdy + sh.bdz * sh.bdz);
            if (bLen > 1.0E-5F) {
               sh.bdx /= bLen;
               sh.bdy /= bLen;
               sh.bdz /= bLen;
            } else {
               sh.bdx = 0.0F;
               sh.bdy = 1.0F;
               sh.bdz = 0.0F;
            }

            sh.beamE1x = -sh.bdz;
            sh.beamE1z = sh.bdx;
            float eLen = (float)Math.sqrt(sh.beamE1x * sh.beamE1x + sh.beamE1z * sh.beamE1z);
            if (eLen > 1.0E-5F) {
               sh.beamE1x /= eLen;
               sh.beamE1z /= eLen;
            } else {
               sh.beamE1x = 1.0F;
               sh.beamE1z = 0.0F;
            }

            sh.curveX = (r2 - 0.5F) * 0.25F;
            sh.curveY = (r3 - 0.5F) * 0.25F;
            sh.curveZ = (r4 - 0.5F) * 0.25F;
            sh.wd = 0.04F + 0.03F * r5;
            sh.sizeMul = 0.7F + 0.6F * r1;
            sh.heroMul = 0.8F + 0.4F * r2;
            sh.colorIndex = (this.baseHue + i * 20) % 360;
            sh.sparkSeed = seed * 101L;
            sh.sparkNBase = 1.0F + 0.5F * r3;
            this.shards[i] = sh;
         }

         return this.shards;
      }

      Trails.Ribbon[] ensureRibbons(int count) {
         if (this.ribbons.length >= count) {
            return this.ribbons;
         }

         this.ribbons = new Trails.Ribbon[count];
         float radYaw = -this.yaw * (float) (Math.PI / 180.0);

         for (int i = 0; i < count; i++) {
            Trails.Ribbon rib = new Trails.Ribbon();
            long seed = this.seq * 67L + i;
            float r1 = Trails.hashf(seed);
            float r2 = Trails.hashf(seed + 1L);
            float r3 = Trails.hashf(seed + 2L);
            float r4 = Trails.hashf(seed + 3L);
            rib.royOff = 0.2F + 0.8F * r1;
            rib.lenFactor = 1.0F + 0.5F * r2;
            rib.speedScale = 0.8F + 0.4F * r3;
            rib.halfWBase = 0.06F + 0.04F * r4;
            rib.colorIndex = (this.baseHue + i * 30) % 360;
            float angle = radYaw + (r1 - 0.5F) * 1.5F;
            rib.bdx = (float)Math.cos(angle);
            rib.bdy = (r2 - 0.5F) * 0.4F;
            rib.bdz = (float)Math.sin(angle);
            rib.e1x = -rib.bdz;
            rib.e1z = rib.bdx;
            rib.sVals = new float[15];
            rib.swayOff = new float[15];
            rib.liftOff = new float[15];
            rib.taper = new float[15];

            for (int k = 0; k <= 14; k++) {
               float prog = k / 14.0F;
               rib.sVals[k] = (prog - 0.5F) * 2.0F;
               rib.swayOff[k] = (float)Math.sin(prog * Math.PI * 2.0 + r3 * 6.28F) * 0.15F;
               rib.liftOff[k] = (float)Math.sin(prog * Math.PI + r4 * 3.14F) * 0.1F;
               rib.taper[k] = (float)Math.sin(prog * Math.PI);
            }

            this.ribbons[i] = rib;
         }

         return this.ribbons;
      }

      Trails.Spark[] ensureSparks(Trails.Shard shard, int count) {
         if (shard.sparks.length >= count) {
            return shard.sparks;
         }

         shard.sparks = new Trails.Spark[count];
         shard.sparkCount = count;

         for (int i = 0; i < count; i++) {
            Trails.Spark sp = new Trails.Spark();
            long seed = shard.sparkSeed + i * 37L;
            float r1 = Trails.hashf(seed);
            float r2 = Trails.hashf(seed + 1L);
            float r3 = Trails.hashf(seed + 2L);
            float r4 = Trails.hashf(seed + 3L);
            float r5 = Trails.hashf(seed + 4L);
            float r6 = Trails.hashf(seed + 5L);
            float theta = r1 * (float) (Math.PI * 2);
            float phi = (r2 - 0.5F) * (float) Math.PI;
            sp.px0 = (float)(Math.cos(phi) * Math.cos(theta));
            sp.py0 = (float)Math.sin(phi);
            sp.pz0 = (float)(Math.cos(phi) * Math.sin(theta));
            sp.qx = -sp.pz0;
            sp.qy = 0.0F;
            sp.qz = sp.px0;
            float qLen = (float)Math.sqrt(sp.qx * sp.qx + sp.qz * sp.qz);
            if (qLen > 1.0E-5F) {
               sp.qx /= qLen;
               sp.qz /= qLen;
            } else {
               sp.qx = 1.0F;
               sp.qz = 0.0F;
            }

            sp.orbRBase = 0.15F + 0.25F * r3;
            sp.speed = 1.5F + 2.0F * r4;
            sp.phase = r5 * (float) (Math.PI * 2);
            sp.hf = 3.0F + 4.0F * r6;
            sp.hAmp = 0.04F + 0.05F * r1;
            sp.phx = r2 * (float) (Math.PI * 2);
            sp.phy = r3 * (float) (Math.PI * 2);
            sp.phz = r4 * (float) (Math.PI * 2);
            sp.born = 0.0F + 0.1F * r5;
            sp.lifeEnd = 0.8F + 0.2F * r6;
            sp.shimFreq = 6.0F + 8.0F * r1;
            sp.shimPhase = r2 * (float) (Math.PI * 2);
            sp.size = 0.035F + 0.025F * r3;
            sp.hueOff = (int)((r4 - 0.5F) * 40.0F);
            float rot = r5 * (float) Math.PI;
            sp.cr = (float)Math.cos(rot);
            sp.sr = (float)Math.sin(rot);
            shard.sparks[i] = sp;
         }

         return shard.sparks;
      }
   }

   private static final class Shard {
      float ox;
      float oy;
      float oz;
      float bdx;
      float bdy;
      float bdz;
      float beamE1x;
      float beamE1z;
      float curveX;
      float curveY;
      float curveZ;
      float wd;
      float sizeMul;
      float heroMul;
      int colorIndex;
      long sparkSeed;
      float sparkNBase;
      Trails.Spark[] sparks = Trails.EMPTY_SPARKS;
      int sparkCount = 0;
   }

   private static final class Spark {
      float px0;
      float py0;
      float pz0;
      float qx;
      float qy;
      float qz;
      float orbRBase;
      float speed;
      float phase;
      float hf;
      float hAmp;
      float phx;
      float phy;
      float phz;
      float born;
      float lifeEnd;
      float shimFreq;
      float shimPhase;
      float size;
      int hueOff;
      float cr;
      float sr;
   }

   private record TailPoint(Vec3 pos, long spawnMs) {
      private TailPoint {
      }
   }
}
