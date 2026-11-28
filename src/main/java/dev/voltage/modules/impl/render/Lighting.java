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
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class Lighting extends Module {
   public static Lighting INSTANCE;
   private static final Identifier WHITE_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline LIGHTNING_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/lighting_ribbons"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType RENDER_TYPE = RenderType.create(
      "voltage_lighting_ribbons",
      RenderSetup.builder(LIGHTNING_PIPELINE).withTexture("Sampler0", WHITE_TEXTURE).withTexture("Sampler2", WHITE_TEXTURE).sortOnUpload().createRenderSetup()
   );
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы", "Цвета", true));
   private final ColorSetting customColor = this.setting(
      new ColorSetting("Цвет молнии", "Цвета", ColorUtil.rgb(186, 85, 211)).visibleWhen(() -> !this.theme.get())
   );
   private final ColorSetting customGlow = this.setting(
      new ColorSetting("Цвет свечения", "Цвета", ColorUtil.rgb(153, 50, 204)).visibleWhen(() -> !this.theme.get())
   );
   private final SliderSetting bolts = this.setting(new SliderSetting("Количество", "Спавн", 1.0, 1.0, 5.0, 1.0));
   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Спавн", 25.0, 10.0, 50.0, 1.0));
   private final SliderSetting height = this.setting(new SliderSetting("Высота", "Форма", 38.0, 20.0, 60.0, 1.0));
   private final SliderSetting width = this.setting(new SliderSetting("Толщина", "Форма", 1.0, 0.4, 2.5, 0.05));
   private final SliderSetting glowWidth = this.setting(new SliderSetting("Свечение", "Форма", 1.0, 0.4, 2.5, 0.05));
   private final SliderSetting branchesCount = this.setting(new SliderSetting("Ветвление", "Форма", 2.0, 0.0, 4.0, 1.0));
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Анимация", 1.0, 0.45, 2.8, 0.05));
   private final BooleanSetting onlyRaining = this.setting(new BooleanSetting("Только в дождь", "Спавн", false));
   private final BooleanSetting onHit = this.setting(new BooleanSetting("При ударе", "Триггеры", false));
   private final BooleanSetting onKill = this.setting(new BooleanSetting("При убийстве", "Триггеры", true));
   private final BooleanSetting onTotem = this.setting(new BooleanSetting("При попе тотема", "Триггеры", false));
   private final Random random = new Random();
   private final List<Lighting.Bolt> activeBolts = new ArrayList<>();
   private final Map<Integer, Lighting.TrackedEntity> tracked = new ConcurrentHashMap<>();
   private long nextSpawnMs;

   public Lighting() {
      super("Lighting", "Красивые 3D молнии с реалистичной анимацией и ветвлением.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      synchronized (this.activeBolts) {
         this.activeBolts.clear();
      }

      this.tracked.clear();
      this.nextSpawnMs = 0L;
   }

   @Override
   public void onDisable() {
      synchronized (this.activeBolts) {
         this.activeBolts.clear();
      }

      this.tracked.clear();
   }

   @Override
   public void onAttack(Entity entity) {
      if (this.isEnabled()) {
         if (entity instanceof LivingEntity living) {
            long now = System.currentTimeMillis();
            this.tracked.put(living.getId(), new Lighting.TrackedEntity(living, now));
            if (this.onHit.get()) {
               Vec3 targetPos = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0);
               this.spawnTargetedBolt(targetPos, now);
            }
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.isEnabled() && this.onTotem.get()) {
         if (packet instanceof ClientboundEntityEventPacket event && event.getEventId() == 35) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               Entity entity = event.getEntity(mc.level);
               if (entity != null) {
                  this.spawnTargetedBolt(entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0), System.currentTimeMillis());
               }
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         long now = System.currentTimeMillis();
         if (this.onKill.get() && !this.tracked.isEmpty()) {
            Iterator<Lighting.TrackedEntity> it = this.tracked.values().iterator();

            while (it.hasNext()) {
               Lighting.TrackedEntity t = it.next();
               if (!t.entity.isRemoved()) {
                  t.lastPosition = t.entity.position().add(0.0, t.entity.getBbHeight() * 0.5, 0.0);
               }

               if (t.entity.isDeadOrDying() || t.entity.getHealth() <= 0.0F || t.entity.isRemoved()) {
                  this.spawnTargetedBolt(t.lastPosition, now);
                  it.remove();
               } else if (now - t.attackedAt > 4000L) {
                  it.remove();
               }
            }
         }

         synchronized (this.activeBolts) {
            this.activeBolts.removeIf(boltx -> boltx.isDead(now));
            boolean rainCheck = !this.onlyRaining.get() || mc.level.isRaining() && mc.level.getRainLevel(1.0F) > 0.05F;
            if (rainCheck) {
               int target = Math.max(1, (int)Math.round(this.bolts.get()));

               while (this.activeBolts.size() > target) {
                  this.activeBolts.remove(0);
               }

               if (this.activeBolts.size() < target && now >= this.nextSpawnMs) {
                  Lighting.Bolt bolt = this.createAmbientBolt(now);
                  if (bolt != null) {
                     this.activeBolts.add(bolt);
                  }

                  this.nextSpawnMs = now + Math.max(80, Math.round(220.0F / Math.max(0.2F, this.speed.get().floatValue())));
               }
            }
         }
      } else {
         this.activeBolts.clear();
         this.tracked.clear();
      }
   }

   public void spawnTargetedBolt(Vec3 targetPos, long now) {
      double impactX = targetPos.x;
      double impactZ = targetPos.z;
      double impactY = targetPos.y;
      double h = this.height.get() * this.randomDouble(0.9, 1.15);
      double topX = impactX + this.randomDouble(-2.0, 2.0);
      double topZ = impactZ + this.randomDouble(-2.0, 2.0);
      double topY = impactY + h;
      Vec3 start = new Vec3(topX, topY, topZ);
      Vec3 end = new Vec3(impactX, impactY, impactZ);
      Lighting.Bolt bolt = this.buildFractalBolt(start, end, now);
      this.activeBolts.add(bolt);
   }

   private Lighting.Bolt createAmbientBolt(long now) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return null;
      }

      Vec3 playerPos = mc.player.position();
      double maxDist = this.range.get();
      double minDist = Math.min(14.0, maxDist * 0.5);
      double distance = this.randomDouble(minDist, maxDist);
      double yaw = Math.toRadians(mc.player.getYRot() + this.randomDouble(-150.0, 150.0));
      double impactX = playerPos.x - Math.sin(yaw) * distance;
      double impactZ = playerPos.z + Math.cos(yaw) * distance;
      double impactY = this.findGroundY(impactX, impactZ, playerPos.y);
      double h = this.height.get() * this.randomDouble(0.9, 1.15);
      double topX = impactX + this.randomDouble(-2.5, 2.5);
      double topZ = impactZ + this.randomDouble(-2.5, 2.5);
      double topY = impactY + h;
      Vec3 start = new Vec3(topX, topY, topZ);
      Vec3 end = new Vec3(impactX, impactY, impactZ);
      return this.buildFractalBolt(start, end, now);
   }

   private Lighting.Bolt buildFractalBolt(Vec3 start, Vec3 end, long now) {
      List<Vec3> spine = generateFractalPolyline(start, end, 4, 0.16, this.random);
      List<Lighting.Branch> branchList = new ArrayList<>();
      int numBranches = (int)Math.round(this.branchesCount.get());
      int spineSize = spine.size();
      if (numBranches > 0 && spineSize > 4) {
         int step = Math.max(1, spineSize / (numBranches + 1));

         for (int b = 1; b <= numBranches; b++) {
            int index = Math.min(spineSize - 2, b * step + this.randomInt(0, Math.max(1, step / 2)));
            Vec3 p0 = spine.get(index);
            Vec3 p1 = spine.get(index + 1);
            Vec3 parentDir = p1.subtract(p0).normalize();
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 side = new Vec3(Math.cos(angle), this.randomDouble(-0.25, 0.1), Math.sin(angle)).normalize();
            Vec3 branchDir = parentDir.scale(0.35).add(side.scale(0.75)).normalize();
            double remainingDist = p0.distanceTo(end);
            double branchLen = Math.max(3.5, remainingDist * this.randomDouble(0.28, 0.48));
            Vec3 branchEnd = p0.add(branchDir.scale(branchLen));
            List<Vec3> branchPoints = generateFractalPolyline(p0, branchEnd, 3, 0.15, this.random);
            float trigger = (float)index / (spineSize - 1);
            branchList.add(new Lighting.Branch(branchPoints, trigger, (float)this.randomDouble(0.65, 0.8), (float)this.randomDouble(0.7, 0.9)));
         }
      }

      long duration = (long)(this.randomDouble(420.0, 600.0) / Math.max(0.25F, this.speed.get().floatValue()));
      return new Lighting.Bolt(spine, branchList, end, now, duration, this.random.nextFloat() * 10000.0F);
   }

   private static List<Vec3> generateFractalPolyline(Vec3 start, Vec3 end, int depth, double maxDisplacementFactor, Random rand) {
      List<Vec3> points = new ArrayList<>();
      points.add(start);
      points.add(end);
      double totalDist = start.distanceTo(end);
      double baseDisp = totalDist * maxDisplacementFactor;

      for (int d = 0; d < depth; d++) {
         List<Vec3> next = new ArrayList<>(points.size() * 2);
         double currentScale = baseDisp * Math.pow(0.5, d);

         for (int i = 0; i < points.size() - 1; i++) {
            Vec3 p0 = points.get(i);
            Vec3 p1 = points.get(i + 1);
            next.add(p0);
            Vec3 mid = p0.add(p1).scale(0.5);
            Vec3 seg = p1.subtract(p0);
            double segLen = seg.length();
            if (segLen > 0.001) {
               Vec3 dir = seg.scale(1.0 / segLen);
               Vec3 up = Math.abs(dir.y) < 0.92 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
               Vec3 perp1 = dir.cross(up).normalize();
               Vec3 perp2 = dir.cross(perp1).normalize();
               double ang = rand.nextDouble() * Math.PI * 2.0;
               double r = (rand.nextDouble() - 0.5) * 2.0 * currentScale;
               Vec3 offset = perp1.scale(Math.cos(ang) * r).add(perp2.scale(Math.sin(ang) * r));
               next.add(mid.add(offset));
            } else {
               next.add(mid);
            }
         }

         next.add(points.get(points.size() - 1));
         points = next;
      }

      return points;
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      if (!this.activeBolts.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
            Vec3 cameraPos = mc.gameRenderer.mainCamera().position();
            long now = System.currentTimeMillis();
            int accentColor = this.theme.get() ? Theme.ACCENT : this.customColor.get();
            int glowColorVal = this.theme.get() ? Theme.ACCENT_DARK : this.customGlow.get();
            float widthSetting = this.width.get().floatValue();
            float glowSetting = this.glowWidth.get().floatValue();
            float coreWidth = 0.022F * widthSetting;
            float innerHaloWidth = 0.065F * widthSetting * glowSetting;
            float outerHaloWidth = 0.14F * widthSetting * glowSetting;
            stack.pushPose();
            stack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            collector.submitCustomGeometry(
               stack,
               RENDER_TYPE,
               (pose, consumer) -> {
                  Matrix4f matrix = pose.pose();
                  synchronized (this.activeBolts) {
                     for (Lighting.Bolt bolt : this.activeBolts) {
                        float progress = bolt.progress(now);
                        float alpha = this.boltAlpha(bolt, now, progress);
                        if (!(alpha <= 0.01F)) {
                           float reveal = Mth.clamp(progress * 6.0F, 0.0F, 1.0F);
                           List<Vec3> visible = getRevealedPoints(bolt.spine, reveal);
                           if (visible.size() >= 2) {
                              renderSmoothGlowRibbon(consumer, matrix, visible, cameraPos, glowColorVal, alpha * 0.45F, outerHaloWidth);
                              renderSmoothGlowRibbon(consumer, matrix, visible, cameraPos, accentColor, alpha * 0.85F, innerHaloWidth);
                              renderSolidCoreRibbon(consumer, matrix, visible, cameraPos, ColorUtil.rgba(255, 255, 255, Math.round(alpha * 255.0F)), coreWidth);

                              for (Lighting.Branch branch : bolt.branches) {
                                 float branchReveal = Mth.clamp((reveal - branch.trigger) * 5.5F, 0.0F, 1.0F);
                                 if (!(branchReveal <= 0.0F)) {
                                    List<Vec3> branchVisible = getRevealedPoints(branch.points, branchReveal);
                                    if (branchVisible.size() >= 2) {
                                       float bAlpha = alpha * branch.alphaMul * (1.0F - branch.trigger * 0.25F);
                                       float bScale = branch.widthMul;
                                       renderSmoothGlowRibbon(consumer, matrix, branchVisible, cameraPos, glowColorVal, bAlpha * 0.45F, outerHaloWidth * bScale);
                                       renderSmoothGlowRibbon(consumer, matrix, branchVisible, cameraPos, accentColor, bAlpha * 0.8F, innerHaloWidth * bScale);
                                       renderSolidCoreRibbon(
                                          consumer,
                                          matrix,
                                          branchVisible,
                                          cameraPos,
                                          ColorUtil.rgba(255, 255, 255, Math.round(bAlpha * 255.0F)),
                                          coreWidth * bScale
                                       );
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            );
            stack.popPose();
         }
      }
   }

   private static void renderSmoothGlowRibbon(
      VertexConsumer consumer, Matrix4f matrix, List<Vec3> points, Vec3 camPos, int color, float alphaMul, float halfWidth
   ) {
      int n = points.size();
      if (n >= 2) {
         int aCenter = Math.round((color >>> 24 & 0xFF) * Mth.clamp(alphaMul, 0.0F, 1.0F));
         if (aCenter > 0) {
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int b = color & 0xFF;
            Vec3[] normals = computeContinuousNormals(points, camPos);

            for (int i = 0; i < n - 1; i++) {
               Vec3 p0 = points.get(i);
               Vec3 p1 = points.get(i + 1);
               Vec3 n0 = normals[i].scale(halfWidth);
               Vec3 n1 = normals[i + 1].scale(halfWidth);
               Vec3 l0 = p0.subtract(n0);
               Vec3 l1 = p1.subtract(n1);
               Vec3 r0 = p0.add(n0);
               Vec3 r1 = p1.add(n1);
               addVertex(consumer, matrix, l0, r, g, b, 0);
               addVertex(consumer, matrix, l1, r, g, b, 0);
               addVertex(consumer, matrix, p1, r, g, b, aCenter);
               addVertex(consumer, matrix, p0, r, g, b, aCenter);
               addVertex(consumer, matrix, p0, r, g, b, aCenter);
               addVertex(consumer, matrix, p1, r, g, b, aCenter);
               addVertex(consumer, matrix, r1, r, g, b, 0);
               addVertex(consumer, matrix, r0, r, g, b, 0);
            }
         }
      }
   }

   private static void renderSolidCoreRibbon(VertexConsumer consumer, Matrix4f matrix, List<Vec3> points, Vec3 camPos, int color, float halfWidth) {
      int n = points.size();
      if (n >= 2) {
         int a = color >>> 24 & 0xFF;
         if (a > 0) {
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int b = color & 0xFF;
            Vec3[] normals = computeContinuousNormals(points, camPos);

            for (int i = 0; i < n - 1; i++) {
               Vec3 p0 = points.get(i);
               Vec3 p1 = points.get(i + 1);
               Vec3 n0 = normals[i].scale(halfWidth);
               Vec3 n1 = normals[i + 1].scale(halfWidth);
               Vec3 l0 = p0.subtract(n0);
               Vec3 l1 = p1.subtract(n1);
               Vec3 r1 = p1.add(n1);
               Vec3 r0 = p0.add(n0);
               addVertex(consumer, matrix, l0, r, g, b, a);
               addVertex(consumer, matrix, l1, r, g, b, a);
               addVertex(consumer, matrix, r1, r, g, b, a);
               addVertex(consumer, matrix, r0, r, g, b, a);
            }
         }
      }
   }

   private static Vec3[] computeContinuousNormals(List<Vec3> points, Vec3 camPos) {
      int n = points.size();
      Vec3[] normals = new Vec3[n];

      for (int i = 0; i < n; i++) {
         Vec3 p = points.get(i);
         Vec3 toCam = camPos.subtract(p);
         double distSq = toCam.lengthSqr();
         Vec3 view = distSq > 1.0E-6 ? toCam.scale(1.0 / Math.sqrt(distSq)) : new Vec3(0.0, 0.0, 1.0);
         Vec3 tangent;
         if (i == 0) {
            tangent = points.get(1).subtract(p).normalize();
         } else if (i == n - 1) {
            tangent = p.subtract(points.get(n - 2)).normalize();
         } else {
            Vec3 dIn = p.subtract(points.get(i - 1)).normalize();
            Vec3 dOut = points.get(i + 1).subtract(p).normalize();
            Vec3 sum = dIn.add(dOut);
            tangent = sum.lengthSqr() > 1.0E-5 ? sum.normalize() : dIn;
         }

         Vec3 norm = tangent.cross(view);
         double normLen = norm.length();
         if (normLen < 1.0E-5) {
            norm = new Vec3(0.0, 1.0, 0.0).cross(view);
            normLen = norm.length();
            if (normLen < 1.0E-5) {
               norm = new Vec3(1.0, 0.0, 0.0);
               normLen = 1.0;
            }
         }

         normals[i] = norm.scale(1.0 / normLen);
      }

      return normals;
   }

   private static void addVertex(VertexConsumer consumer, Matrix4f matrix, Vec3 pos, int r, int g, int b, int a) {
      consumer.addVertex(matrix, (float)pos.x, (float)pos.y, (float)pos.z)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static List<Vec3> getRevealedPoints(List<Vec3> source, float reveal) {
      List<Vec3> out = new ArrayList<>();
      if (source.isEmpty()) {
         return out;
      }

      float clamped = Mth.clamp(reveal, 0.0F, 1.0F);
      int totalSegments = source.size() - 1;
      if (totalSegments > 0 && !(clamped <= 0.001F)) {
         float scaled = clamped * totalSegments;
         int fullIndex = Mth.clamp((int)scaled, 0, totalSegments);

         for (int i = 0; i <= fullIndex; i++) {
            out.add(source.get(i));
         }

         if (fullIndex < totalSegments) {
            float local = scaled - fullIndex;
            if (local > 0.001F) {
               out.add(source.get(fullIndex).lerp(source.get(fullIndex + 1), local));
            }
         }

         return out;
      } else {
         out.add(source.get(0));
         return out;
      }
   }

   private float boltAlpha(Lighting.Bolt bolt, long now, float progress) {
      float attack = progress < 0.04F ? progress / 0.04F : 1.0F;
      float fade = 1.0F - smoothStep(0.28F, 1.0F, progress);
      float flickerA = (float)Math.sin(((float)now + bolt.seed * 19.0F) * 0.07F);
      float flicker = 0.88F + flickerA * 0.12F;
      return Mth.clamp(attack * fade * flicker, 0.0F, 1.0F);
   }

   private double findGroundY(double x, double z, double fallbackY) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return fallbackY + 0.02;
      }

      int startY = Mth.floor(fallbackY + 8.0);
      int bottomY = Math.max(mc.level.getMinY(), Mth.floor(fallbackY - 24.0));
      MutableBlockPos pos = new MutableBlockPos();

      for (int y = startY; y >= bottomY; y--) {
         pos.set(x, y, z);
         if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
            return y + 1.02;
         }
      }

      return fallbackY + 0.02;
   }

   private static float smoothStep(float edge0, float edge1, float value) {
      float t = Mth.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private double randomDouble(double min, double max) {
      return max <= min ? min : min + this.random.nextDouble() * (max - min);
   }

   private int randomInt(int minInclusive, int maxExclusive) {
      return maxExclusive <= minInclusive ? minInclusive : minInclusive + this.random.nextInt(maxExclusive - minInclusive);
   }

   private static final class Bolt {
      private final List<Vec3> spine;
      private final List<Lighting.Branch> branches;
      private final Vec3 impact;
      private final long startMs;
      private final long durationMs;
      private final float seed;

      private Bolt(List<Vec3> spine, List<Lighting.Branch> branches, Vec3 impact, long startMs, long durationMs, float seed) {
         this.spine = spine;
         this.branches = branches;
         this.impact = impact;
         this.startMs = startMs;
         this.durationMs = durationMs;
         this.seed = seed;
      }

      float progress(long now) {
         return Mth.clamp((float)(now - this.startMs) / (float)this.durationMs, 0.0F, 1.0F);
      }

      boolean isDead(long now) {
         return now - this.startMs > this.durationMs;
      }
   }

   private static final class Branch {
      private final List<Vec3> points;
      private final float trigger;
      private final float widthMul;
      private final float alphaMul;

      private Branch(List<Vec3> points, float trigger, float widthMul, float alphaMul) {
         this.points = points;
         this.trigger = trigger;
         this.widthMul = widthMul;
         this.alphaMul = alphaMul;
      }
   }

   private static final class TrackedEntity {
      private final LivingEntity entity;
      private final long attackedAt;
      private Vec3 lastPosition;

      private TrackedEntity(LivingEntity entity, long attackedAt) {
         this.entity = entity;
         this.attackedAt = attackedAt;
         this.lastPosition = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
      }
   }
}
