package dev.voltage.render.winter;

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
import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class WinterAtmosphereRenderer {
   private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("voltage", "textures/particles/glow.png");
   private static final DepthStencilState DEPTH_TEST_ATMOS = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline BREATH_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/winter_breath"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(DEPTH_TEST_ATMOS)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE_BREATH = RenderType.create(
      "winter_breath",
      RenderSetup.builder(BREATH_PIPELINE).withTexture("Sampler0", TEX_GLOW).withTexture("Sampler2", TEX_GLOW).sortOnUpload().createRenderSetup()
   );
   private static final int MAX_BREATH_PUFFS = 120;
   private static final RandomSource RANDOM = RandomSource.create();
   private final List<WinterAtmosphereRenderer.BreathPuff> breathPuffs = new ArrayList<>();
   private final Object breathLock = new Object();
   private final Map<UUID, Long> lastBreathTimes = new HashMap<>();

   public void clear() {
      synchronized (this.breathLock) {
         this.breathPuffs.clear();
         this.lastBreathTimes.clear();
      }
   }

   public void tick(Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         long now = System.currentTimeMillis();
         if (amb.winterAtmosphere.get()) {
            this.tickBreath(mc.player, now);

            for (Entity entity : mc.level.entitiesForRendering()) {
               if (entity instanceof LivingEntity living && entity != mc.player && entity.isAlive() && entity.distanceToSqr(mc.player) < 400.0) {
                  this.tickBreath(living, now);
               }
            }
         }

         synchronized (this.breathLock) {
            for (WinterAtmosphereRenderer.BreathPuff puff : this.breathPuffs) {
               puff.tick();
            }

            this.breathPuffs.removeIf(p -> p.isDead(now));

            while (this.breathPuffs.size() > 120) {
               this.breathPuffs.remove(0);
            }
         }
      } else {
         this.clear();
      }
   }

   private void tickBreath(LivingEntity entity, long now) {
      long lastTime = this.lastBreathTimes.getOrDefault(entity.getUUID(), 0L);
      long breathInterval = 3200L + entity.getId() % 800;
      if (now - lastTime >= breathInterval) {
         this.lastBreathTimes.put(entity.getUUID(), now);
         Vec3 eyePos = entity.getEyePosition();
         Vec3 look = entity.getLookAngle();
         Vec3 mouthPos = eyePos.add(look.scale(0.32)).subtract(0.0, 0.15, 0.0);
         int count = 2 + RANDOM.nextInt(2);
         synchronized (this.breathLock) {
            for (int i = 0; i < count && this.breathPuffs.size() < 120; i++) {
               double spread = 0.015;
               Vec3 vel = look.scale(0.03 + RANDOM.nextDouble() * 0.02)
                  .add((RANDOM.nextDouble() - 0.5) * spread, 0.012 + RANDOM.nextDouble() * 0.015, (RANDOM.nextDouble() - 0.5) * spread);
               float initialSize = 0.08F + RANDOM.nextFloat() * 0.04F;
               int lifetime = 1100 + RANDOM.nextInt(400);
               this.breathPuffs.add(new WinterAtmosphereRenderer.BreathPuff(mouthPos, vel, initialSize, now, lifetime));
            }
         }
      }
   }

   public void renderWorld(PoseStack poseStack, SubmitNodeCollector collector, Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 camPos = camera.position();
         float camYaw = camera.yRot();
         float camPitch = camera.xRot();
         long now = System.currentTimeMillis();
         if (amb.winterAtmosphere.get()) {
            synchronized (this.breathLock) {
               if (!this.breathPuffs.isEmpty()) {
                  poseStack.pushPose();
                  poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                  collector.submitCustomGeometry(poseStack, TYPE_BREATH, (pose, consumer) -> {
                     Matrix4f mat = pose.pose();

                     for (WinterAtmosphereRenderer.BreathPuff puff : this.breathPuffs) {
                        float lifeFrac = (float)(now - puff.birthMs) / puff.lifetimeMs;
                        if (!(lifeFrac >= 1.0F)) {
                           float alphaFactor = (float)Math.sin(lifeFrac * Math.PI);
                           float currentSize = puff.size * (1.0F + lifeFrac * 2.2F);
                           int a = Math.round(95.0F * alphaFactor);
                           int col = ColorUtil.rgba(215, 230, 245, a);
                           renderBillboard(mat, consumer, puff.pos, currentSize, col, camYaw, camPitch);
                        }
                     }
                  });
                  poseStack.popPose();
               }
            }
         }
      }
   }

   public void render2D(Renderer2D renderer, DeltaTracker deltaTracker, Ambience amb) {
      if (amb.winterAtmosphere.get()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() != null) {
            float screenW = mc.getWindow().getGuiScaledWidth();
            float screenH = mc.getWindow().getGuiScaledHeight();
            int frostCorner = ColorUtil.rgba(20, 35, 55, 90);
            int transparent = ColorUtil.rgba(0, 0, 0, 0);
            float edgeThickness = 60.0F;
            renderer.verticalGradient(0.0F, 0.0F, screenW, edgeThickness, 0.0F, frostCorner, transparent);
            renderer.verticalGradient(0.0F, screenH - edgeThickness, screenW, edgeThickness, 0.0F, transparent, frostCorner);
            renderer.horizontalGradient(0.0F, 0.0F, edgeThickness, screenH, 0.0F, frostCorner, transparent);
            renderer.horizontalGradient(screenW - edgeThickness, 0.0F, edgeThickness, screenH, 0.0F, transparent, frostCorner);
         }
      }
   }

   private static void renderBillboard(Matrix4f mat, VertexConsumer consumer, Vec3 pos, float size, int col, float camYaw, float camPitch) {
      float hs = size * 0.5F;
      float yawRad = (float)Math.toRadians(camYaw);
      float pitchRad = (float)Math.toRadians(camPitch);
      Vector3f right = new Vector3f((float)Math.cos(yawRad), 0.0F, (float)Math.sin(yawRad));
      Vector3f up = new Vector3f(-((float)(Math.sin(pitchRad) * Math.sin(yawRad))), (float)Math.cos(pitchRad), (float)(Math.sin(pitchRad) * Math.cos(yawRad)));
      float x = (float)pos.x;
      float y = (float)pos.y;
      float z = (float)pos.z;
      float p0x = x - right.x() * hs - up.x() * hs;
      float p0y = y - right.y() * hs - up.y() * hs;
      float p0z = z - right.z() * hs - up.z() * hs;
      float p1x = x - right.x() * hs + up.x() * hs;
      float p1y = y - right.y() * hs + up.y() * hs;
      float p1z = z - right.z() * hs + up.z() * hs;
      float p2x = x + right.x() * hs + up.x() * hs;
      float p2y = y + right.y() * hs + up.y() * hs;
      float p2z = z + right.z() * hs + up.z() * hs;
      float p3x = x + right.x() * hs - up.x() * hs;
      float p3y = y + right.y() * hs - up.y() * hs;
      float p3z = z + right.z() * hs - up.z() * hs;
      int cr = col >> 16 & 0xFF;
      int cg = col >> 8 & 0xFF;
      int cb = col & 0xFF;
      int ca = col >>> 24 & 0xFF;
      consumer.addVertex(mat, p0x, p0y, p0z)
         .setColor(cr, cg, cb, ca)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(mat, p1x, p1y, p1z)
         .setColor(cr, cg, cb, ca)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(mat, p2x, p2y, p2z)
         .setColor(cr, cg, cb, ca)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(mat, p3x, p3y, p3z)
         .setColor(cr, cg, cb, ca)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   static {
      AfterTerrainTypes.register(TYPE_BREATH);
   }

   private static final class BreathPuff {
      Vec3 pos;
      Vec3 vel;
      final float size;
      final long birthMs;
      final int lifetimeMs;

      BreathPuff(Vec3 pos, Vec3 vel, float size, long birthMs, int lifetimeMs) {
         this.pos = pos;
         this.vel = vel;
         this.size = size;
         this.birthMs = birthMs;
         this.lifetimeMs = lifetimeMs;
      }

      void tick() {
         this.pos = this.pos.add(this.vel);
         this.vel = this.vel.scale(0.95);
      }

      boolean isDead(long now) {
         return now - this.birthMs >= this.lifetimeMs;
      }
   }
}
