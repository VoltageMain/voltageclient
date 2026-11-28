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
import dev.voltage.render.color.ColorUtil;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WinterSnowRenderer {
   private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("voltage", "textures/particles/snow.png");
   private static final DepthStencilState DEPTH_TEST_SNOW = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline FLAKE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/winter_snow_flake"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(DEPTH_TEST_SNOW)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE_FLAKE = RenderType.create(
      "winter_snow_flake",
      RenderSetup.builder(FLAKE_PIPELINE).withTexture("Sampler0", TEX_SNOW).withTexture("Sampler2", TEX_SNOW).sortOnUpload().createRenderSetup()
   );
   private static final RandomSource RANDOM = RandomSource.create();
   private final List<WinterSnowRenderer.Snowflake> flakes = new ArrayList<>();
   private final Object flakeLock = new Object();
   private double windAngle = 0.85;
   private double gustPhase = 0.0;

   public void clear() {
      synchronized (this.flakeLock) {
         this.flakes.clear();
      }
   }

   public void tick(Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         LocalPlayer player = mc.player;
         Vec3 playerPos = player.position();
         Vec3 playerVel = player.getDeltaMovement();
         double baseWind = amb.winterWindStrength.get();
         int targetCount = (int)Math.round(amb.winterSnowDensity.get());
         float baseFlakeSize = amb.winterFlakeScale.get().floatValue();
         double radius = 36.0;
         this.gustPhase += 0.024;
         this.windAngle = this.windAngle + (RANDOM.nextDouble() - 0.5) * 0.008;
         double gust = Math.sin(this.gustPhase) * 0.5 + Math.sin(this.gustPhase * 1.8) * 0.3;
         double driftMagnitude = Math.max(0.0, baseWind * 0.022 + gust * 0.012);
         double driftX = Math.cos(this.windAngle) * driftMagnitude;
         double driftZ = Math.sin(this.windAngle) * driftMagnitude;
         synchronized (this.flakeLock) {
            if (this.flakes.isEmpty()) {
               int initial = Math.min(targetCount, 15000);

               for (int i = 0; i < initial; i++) {
                  this.spawnFlake(playerPos, radius, baseFlakeSize, true);
               }
            }

            if (this.flakes.size() < targetCount) {
               int needed = targetCount - this.flakes.size();
               int spawnPerTick = Math.min(needed, Math.max(300, needed / 3));

               for (int i = 0; i < spawnPerTick; i++) {
                  this.spawnFlake(playerPos, radius, baseFlakeSize, false);
               }
            } else if (this.flakes.size() > targetCount) {
               this.flakes.subList(targetCount, this.flakes.size()).clear();
            }

            long now = System.currentTimeMillis();
            boolean avoidPlayer = playerVel.lengthSqr() > 0.005;
            int count = this.flakes.size();

            for (int i = 0; i < count; i++) {
               WinterSnowRenderer.Snowflake flake = this.flakes.get(i);
               flake.prevPos = flake.pos;
               flake.prevRoll = flake.roll;
               flake.prevPitch = flake.pitch;
               flake.prevYaw = flake.yaw;
               double microX = Math.sin(flake.phase + this.gustPhase * 1.5) * 0.01;
               double microY = Math.sin(flake.phase * 2.1 + this.gustPhase * 0.8) * 0.008;
               double microZ = Math.cos(flake.phase * 1.3 + this.gustPhase * 1.3) * 0.01;
               flake.vel = new Vec3(driftX + microX, -flake.baseFallSpeed + microY, driftZ + microZ);
               if (avoidPlayer) {
                  Vec3 toFlake = flake.pos.subtract(playerPos.add(0.0, 1.0, 0.0));
                  double distSq = toFlake.lengthSqr();
                  if (distSq < 10.240000000000002 && distSq > 0.01) {
                     double push = (3.2 - Math.sqrt(distSq)) * 0.08;
                     flake.vel = flake.vel.add(toFlake.normalize().scale(push));
                  }
               }

               flake.pos = flake.pos.add(flake.vel);
               flake.yaw = flake.yaw + flake.rotSpeedYaw;
               flake.pitch = flake.pitch + flake.rotSpeedPitch;
               flake.roll = flake.roll + flake.rotSpeedRoll;
               if (flake.pos.y <= playerPos.y + 1.2) {
                  int fx = Mth.floor(flake.pos.x);
                  int fz = Mth.floor(flake.pos.z);
                  if (mc.level.hasChunk(fx >> 4, fz >> 4)) {
                     int groundY = mc.level.getHeight(Types.MOTION_BLOCKING, fx, fz);
                     float halfSize = flake.size * 0.55F;
                     if (flake.pos.y <= groundY + halfSize) {
                        flake.reset(playerPos, radius, baseFlakeSize, false);
                        continue;
                     }

                     BlockPos bpos = BlockPos.containing(flake.pos.x, flake.pos.y - halfSize, flake.pos.z);
                     BlockState bs = mc.level.getBlockState(bpos);
                     if (!bs.isAir() && bs.getFluidState().isEmpty() && bs.blocksMotion()) {
                        flake.reset(playerPos, radius, baseFlakeSize, false);
                        continue;
                     }
                  }
               }

               double dx = flake.pos.x - playerPos.x;
               double dz = flake.pos.z - playerPos.z;
               double distHorizSq = dx * dx + dz * dz;
               boolean outOfBounds = distHorizSq > (radius + 6.0) * (radius + 6.0) || flake.pos.y < playerPos.y - 12.0 || flake.pos.y > playerPos.y + 32.0;
               if (outOfBounds || now - flake.spawnTime > flake.maxLifetimeMs) {
                  flake.reset(playerPos, radius, baseFlakeSize, false);
               }
            }
         }
      } else {
         this.clear();
      }
   }

   private void spawnFlake(Vec3 playerPos, double radius, float baseScale, boolean fullVolume) {
      WinterSnowRenderer.Snowflake flake = new WinterSnowRenderer.Snowflake();
      flake.reset(playerPos, radius, baseScale, fullVolume);
      this.flakes.add(flake);
   }

   public void render(PoseStack poseStack, SubmitNodeCollector collector, Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 camPos = camera.position();
         Quaternionf camRot = camera.rotation();
         float partialTick = mc.getDeltaTracker() != null ? mc.getDeltaTracker().getGameTimeDeltaPartialTick(false) : 1.0F;
         Vector3f camForward = new Vector3f(0.0F, 0.0F, -1.0F).rotate(camRot);
         Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
         Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);
         float fx = camForward.x();
         float fy = camForward.y();
         float fz = camForward.z();
         float rx = camRight.x();
         float ry = camRight.y();
         float rz = camRight.z();
         float ux = camUp.x();
         float uy = camUp.y();
         float uz = camUp.z();
         synchronized (this.flakeLock) {
            if (!this.flakes.isEmpty()) {
               poseStack.pushPose();
               poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
               collector.submitCustomGeometry(poseStack, TYPE_FLAKE, (pose, consumer) -> {
                  Matrix4f mat = pose.pose();
                  int count = this.flakes.size();

                  for (int i = 0; i < count; i++) {
                     WinterSnowRenderer.Snowflake flake = this.flakes.get(i);
                     this.renderSingleFlake(mat, consumer, flake, camPos, fx, fy, fz, rx, ry, rz, ux, uy, uz, partialTick);
                  }
               });
               poseStack.popPose();
            }
         }
      }
   }

   private void renderSingleFlake(
      Matrix4f mat,
      VertexConsumer consumer,
      WinterSnowRenderer.Snowflake flake,
      Vec3 camPos,
      float fx,
      float fy,
      float fz,
      float rx,
      float ry,
      float rz,
      float ux,
      float uy,
      float uz,
      float partialTick
   ) {
      float x = (float)Mth.lerp(partialTick, flake.prevPos.x, flake.pos.x);
      float y = (float)Mth.lerp(partialTick, flake.prevPos.y, flake.pos.y);
      float z = (float)Mth.lerp(partialTick, flake.prevPos.z, flake.pos.z);
      float dx = x - (float)camPos.x;
      float dy = y - (float)camPos.y;
      float dz = z - (float)camPos.z;
      float forwardDist = dx * fx + dy * fy + dz * fz;
      if (!(forwardDist < 0.2F) && !(forwardDist > 30.0F)) {
         float rightDist = dx * rx + dy * ry + dz * rz;
         if (!(Math.abs(rightDist) > forwardDist * 1.55F + 1.2F)) {
            float upDist = dx * ux + dy * uy + dz * uz;
            if (!(Math.abs(upDist) > forwardDist * 1.3F + 1.2F)) {
               float alphaFactor = 1.0F;
               if (forwardDist < 0.85F) {
                  alphaFactor = Mth.clamp((forwardDist - 0.2F) / 0.65F, 0.0F, 1.0F);
               } else if (forwardDist > 22.0F) {
                  alphaFactor = 1.0F - Mth.clamp((forwardDist - 22.0F) / 8.0F, 0.0F, 1.0F);
               }

               if (!(alphaFactor <= 0.01F)) {
                  int a = Math.round(245.0F * alphaFactor);
                  int col = ColorUtil.rgba(252, 254, 255, a);
                  float hs = flake.size * 0.5F;
                  float roll = Mth.lerp(partialTick, flake.prevRoll, flake.roll);
                  float rad = (float)Math.toRadians(roll);
                  float c = Mth.cos(rad);
                  float s = Mth.sin(rad);
                  float au = hs * (c + s);
                  float av = hs * (s - c);
                  float bu = hs * (c - s);
                  float bv = hs * (s + c);
                  float d0x = au * rx + av * ux;
                  float d0y = au * ry + av * uy;
                  float d0z = au * rz + av * uz;
                  float d1x = bu * rx + bv * ux;
                  float d1y = bu * ry + bv * uy;
                  float d1z = bu * rz + bv * uz;
                  float p0x = x + d0x;
                  float p0y = y + d0y;
                  float p0z = z + d0z;
                  float p1x = x + d1x;
                  float p1y = y + d1y;
                  float p1z = z + d1z;
                  float p2x = x - d0x;
                  float p2y = y - d0y;
                  float p2z = z - d0z;
                  float p3x = x - d1x;
                  float p3y = y - d1y;
                  float p3z = z - d1z;
                  int cr = col >> 16 & 0xFF;
                  int cg = col >> 8 & 0xFF;
                  int cb = col & 0xFF;
                  int ca = col >>> 24 & 0xFF;
                  consumer.addVertex(mat, p0x, p0y, p0z)
                     .setColor(cr, cg, cb, ca)
                     .setUv(1.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(mat, p1x, p1y, p1z)
                     .setColor(cr, cg, cb, ca)
                     .setUv(1.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(mat, p2x, p2y, p2z)
                     .setColor(cr, cg, cb, ca)
                     .setUv(0.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(mat, p3x, p3y, p3z)
                     .setColor(cr, cg, cb, ca)
                     .setUv(0.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
               }
            }
         }
      }
   }

   static {
      AfterTerrainTypes.register(TYPE_FLAKE);
   }

   private static final class Snowflake {
      Vec3 pos = Vec3.ZERO;
      Vec3 prevPos = Vec3.ZERO;
      Vec3 vel = Vec3.ZERO;
      float size;
      double baseFallSpeed;
      float yaw;
      float pitch;
      float roll;
      float prevYaw;
      float prevPitch;
      float prevRoll;
      float rotSpeedYaw;
      float rotSpeedPitch;
      float rotSpeedRoll;
      double phase;
      long spawnTime;
      int maxLifetimeMs;

      Snowflake() {
      }

      void reset(Vec3 playerPos, double radius, float baseScale, boolean fullVolume) {
         double angle = WinterSnowRenderer.RANDOM.nextDouble() * Math.PI * 2.0;
         double dist = Math.sqrt(WinterSnowRenderer.RANDOM.nextDouble()) * radius;
         double spawnX = playerPos.x + Math.cos(angle) * dist;
         double spawnZ = playerPos.z + Math.sin(angle) * dist;
         double spawnY = fullVolume
            ? playerPos.y - 2.0 + WinterSnowRenderer.RANDOM.nextDouble() * 32.0
            : playerPos.y + 10.0 + WinterSnowRenderer.RANDOM.nextDouble() * 18.0;
         this.pos = new Vec3(spawnX, spawnY, spawnZ);
         this.prevPos = this.pos;
         this.vel = Vec3.ZERO;
         float rollVal = WinterSnowRenderer.RANDOM.nextFloat();
         if (rollVal < 0.6F) {
            this.size = baseScale * (0.35F + WinterSnowRenderer.RANDOM.nextFloat() * 0.35F);
         } else if (rollVal < 0.88F) {
            this.size = baseScale * (0.75F + WinterSnowRenderer.RANDOM.nextFloat() * 0.4F);
         } else {
            this.size = baseScale * (1.1F + WinterSnowRenderer.RANDOM.nextFloat() * 0.45F);
         }

         this.baseFallSpeed = 0.11 + WinterSnowRenderer.RANDOM.nextDouble() * 0.1;
         this.yaw = WinterSnowRenderer.RANDOM.nextFloat() * 360.0F;
         this.pitch = WinterSnowRenderer.RANDOM.nextFloat() * 360.0F;
         this.roll = WinterSnowRenderer.RANDOM.nextFloat() * 360.0F;
         this.prevYaw = this.yaw;
         this.prevPitch = this.pitch;
         this.prevRoll = this.roll;
         this.rotSpeedYaw = (WinterSnowRenderer.RANDOM.nextFloat() - 0.5F) * 1.5F;
         this.rotSpeedPitch = (WinterSnowRenderer.RANDOM.nextFloat() - 0.5F) * 1.5F;
         this.rotSpeedRoll = (WinterSnowRenderer.RANDOM.nextFloat() - 0.5F) * 2.0F;
         this.phase = WinterSnowRenderer.RANDOM.nextDouble() * Math.PI * 2.0;
         this.spawnTime = System.currentTimeMillis();
         this.maxLifetimeMs = 8000 + WinterSnowRenderer.RANDOM.nextInt(6000);
      }
   }
}
