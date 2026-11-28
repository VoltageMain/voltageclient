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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirtPathBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class WinterGroundRenderer {
   private static final Identifier TEX_WORLD_SNOW = Identifier.fromNamespaceAndPath("voltage", "textures/world/snow.png");
   private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("voltage", "textures/particles/snow.png");
   private static final DepthStencilState DEPTH_TEST_SNOW = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline SNOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/winter_snow_ground"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(DEPTH_TEST_SNOW)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE_SNOW_GROUND = RenderType.create(
      "winter_snow_ground",
      RenderSetup.builder(SNOW_PIPELINE).withTexture("Sampler0", TEX_WORLD_SNOW).withTexture("Sampler2", TEX_WORLD_SNOW).sortOnUpload().createRenderSetup()
   );
   private static final RenderType TYPE_SNOW_PUFF = RenderType.create(
      "winter_snow_puff",
      RenderSetup.builder(SNOW_PIPELINE).withTexture("Sampler0", TEX_SNOW).withTexture("Sampler2", TEX_SNOW).sortOnUpload().createRenderSetup()
   );
   private static final int MAX_FOOTPRINTS = 256;
   private static final int MAX_PUFFS = 100;
   private static final RandomSource RANDOM = RandomSource.create();
   private final List<WinterGroundRenderer.Footprint> footprints = new ArrayList<>();
   private final List<WinterGroundRenderer.SnowPuff> puffs = new ArrayList<>();
   private final Object groundLock = new Object();
   private final Map<UUID, WinterGroundRenderer.EntityStepTracker> stepTrackers = new HashMap<>();
   private long lastLocalStepSound = 0L;

   public void clear() {
      synchronized (this.groundLock) {
         this.footprints.clear();
         this.puffs.clear();
         this.stepTrackers.clear();
      }
   }

   public void tick(Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         long now = System.currentTimeMillis();
         float fillDurationMs = 18000.0F;
         synchronized (this.groundLock) {
            this.footprints.removeIf(fp -> (float)(now - fp.creationTime) > fillDurationMs);

            for (WinterGroundRenderer.SnowPuff puff : this.puffs) {
               puff.tick();
            }

            this.puffs.removeIf(p -> p.isDead(now));

            while (this.puffs.size() > 100) {
               this.puffs.remove(0);
            }
         }

         if (amb.winterFootprints.get()) {
            this.trackEntity(mc.player, amb, now, true);

            for (Entity entity : mc.level.entitiesForRendering()) {
               if (entity instanceof LivingEntity living && entity != mc.player && entity.isAlive() && entity.distanceToSqr(mc.player) < 784.0) {
                  this.trackEntity(living, amb, now, false);
               }
            }
         }
      } else {
         this.clear();
      }
   }

   private void trackEntity(LivingEntity entity, Ambience amb, long now, boolean isLocalPlayer) {
      WinterGroundRenderer.EntityStepTracker tracker = this.stepTrackers.computeIfAbsent(entity.getUUID(), k -> new WinterGroundRenderer.EntityStepTracker());
      Vec3 currentPos = entity.position();
      if (tracker.lastPos == null) {
         tracker.lastPos = currentPos;
         tracker.wasOnGround = entity.onGround();
      } else {
         double dx = currentPos.x - tracker.lastPos.x;
         double dy = currentPos.y - tracker.lastPos.y;
         double dz = currentPos.z - tracker.lastPos.z;
         double horizDist = Math.sqrt(dx * dx + dz * dz);
         boolean justLanded = entity.onGround() && !tracker.wasOnGround && dy < -0.15;
         tracker.accumulatedDistance += horizDist;
         double stepThreshold = entity.isSprinting() ? 0.6 : 0.75;
         if (entity.onGround() && (tracker.accumulatedDistance >= stepThreshold || justLanded)) {
            tracker.accumulatedDistance = 0.0;
            tracker.isLeftFoot = !tracker.isLeftFoot;
            float yaw = entity.getYRot();
            float yawRad = (float)Math.toRadians(yaw);
            double rightX = Math.cos(yawRad);
            double rightZ = Math.sin(yawRad);
            double footSideOffset = tracker.isLeftFoot ? -0.13 : 0.13;
            double footX = currentPos.x + rightX * footSideOffset;
            double footZ = currentPos.z + rightZ * footSideOffset;
            double groundY = this.findGroundSurface(entity.level(), footX, currentPos.y, footZ);
            if (groundY > -999.0) {
               float depthSetting = 0.12F;
               float depth = depthSetting * (entity.isSprinting() ? 1.35F : 1.0F);
               if (justLanded) {
                  depth *= 1.5F;
               }

               float length = 0.32F;
               float width = 0.18F;
               this.addFootprint(footX, groundY, footZ, yaw, tracker.isLeftFoot, depth, length, width, now);
               if (justLanded) {
                  double otherX = currentPos.x - rightX * footSideOffset;
                  double otherZ = currentPos.z - rightZ * footSideOffset;
                  double otherGroundY = this.findGroundSurface(entity.level(), otherX, currentPos.y, otherZ);
                  if (otherGroundY > -999.0) {
                     this.addFootprint(otherX, otherGroundY, otherZ, yaw, !tracker.isLeftFoot, depth, length, width, now);
                  }
               }

               this.spawnPuffs(footX, groundY, footZ, depth, entity.isSprinting() || justLanded);
               if (isLocalPlayer && now - this.lastLocalStepSound > 220L) {
                  this.lastLocalStepSound = now;
                  this.playSnowStepSound(footX, groundY, footZ, entity.isSprinting());
               }
            }
         }

         tracker.lastPos = currentPos;
         tracker.wasOnGround = entity.onGround();
      }
   }

   private double findGroundSurface(Level level, double x, double entityY, double z) {
      BlockPos checkPos = BlockPos.containing(x, entityY + 0.5, z);

      for (int dy = 1; dy >= -2; dy--) {
         BlockPos bp = checkPos.offset(0, dy, 0);
         BlockState state = level.getBlockState(bp);
         if (!state.isAir() && state.getFluidState().isEmpty()) {
            VoxelShape shape = state.getShape(level, bp);
            if (!shape.isEmpty()) {
               double maxY = shape.max(Axis.Y);
               return bp.getY() + maxY;
            }
         }
      }

      return -1000.0;
   }

   private void addFootprint(double x, double y, double z, float yaw, boolean isLeft, float depth, float length, float width, long now) {
      synchronized (this.groundLock) {
         if (this.footprints.size() >= 256) {
            this.footprints.remove(0);
         }

         this.footprints.add(new WinterGroundRenderer.Footprint(x, y, z, yaw, isLeft, depth, length, width, now));
      }
   }

   private void spawnPuffs(double x, double y, double z, float depth, boolean heavy) {
   }

   private void playSnowStepSound(double x, double y, double z, boolean sprint) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getSoundManager() != null) {
         float pitch = 0.85F + RANDOM.nextFloat() * 0.25F;
         float volume = sprint ? 0.65F : 0.45F;
         mc.getSoundManager()
            .play(
               new SimpleSoundInstance(
                  SoundEvents.SNOW_STEP.location(), SoundSource.PLAYERS, volume, pitch, RandomSource.create(), false, 0, Attenuation.LINEAR, x, y, z, false
               )
            );
      }
   }

   public void render(PoseStack poseStack, SubmitNodeCollector collector, Ambience amb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 camPos = camera.position();
         long now = System.currentTimeMillis();
         float fillDurationMs = 18000.0F;
         if (amb.winterSnowCover.get()) {
            this.renderSnowCover(poseStack, collector, mc.level, camPos, amb);
         }

         if (amb.winterFootprints.get()) {
            synchronized (this.groundLock) {
               if (!this.footprints.isEmpty()) {
                  this.renderFootprints(poseStack, collector, camPos, now, fillDurationMs);
               }
            }
         }
      }
   }

   private void renderSnowCover(PoseStack poseStack, SubmitNodeCollector collector, Level level, Vec3 camPos, Ambience amb) {
      int cx = Mth.floor(camPos.x);
      int cy = Mth.floor(camPos.y);
      int cz = Mth.floor(camPos.z);
      int radius = 28;
      int radiusSq = radius * radius;
      boolean coverSides = amb.winterCoverSides.get();
      float opacity = amb.winterSnowOpacity.get().floatValue();
      int baseAlpha = Math.round(255.0F * opacity);
      poseStack.pushPose();
      poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
      collector.submitCustomGeometry(
         poseStack,
         TYPE_SNOW_GROUND,
         (pose, consumer) -> {
            Matrix4f mat = pose.pose();
            MutableBlockPos mpos = new MutableBlockPos();
            MutableBlockPos checkPos = new MutableBlockPos();
            new MutableBlockPos();

            for (int dx = -radius; dx <= radius; dx++) {
               int bx = cx + dx;

               for (int dz = -radius; dz <= radius; dz++) {
                  int bz = cz + dz;
                  float distSq = dx * dx + dz * dz;
                  if (!(distSq > radiusSq)) {
                     float dist = (float)Math.sqrt(distSq);
                     float edgeFade = Mth.clamp((radius - dist) / 5.0F, 0.0F, 1.0F);
                     int alpha = Math.round(baseAlpha * edgeFade);
                     if (alpha > 4) {
                        int colTop = ColorUtil.rgba(255, 255, 255, alpha);
                        int colNS = ColorUtil.rgba(235, 240, 248, alpha);
                        int colEW = ColorUtil.rgba(240, 245, 252, alpha);
                        int surfaceY = level.getHeight(Types.WORLD_SURFACE, bx, bz);
                        int startY = Math.min(surfaceY, cy + 4);
                        int minY = Math.max(cy - 24, level.getMinY());

                        for (int by = startY; by >= minY; by--) {
                           mpos.set(bx, by, bz);
                           BlockState state = level.getBlockState(mpos);
                           if (!state.isAir() && state.getFluidState().isEmpty()) {
                              if (state.is(Blocks.SNOW)
                                 || state.is(Blocks.SNOW_BLOCK)
                                 || state.is(Blocks.POWDER_SNOW)
                                 || state.getBlock() instanceof LeavesBlock
                                 || state.getBlock() instanceof GrassBlock
                                 || state.getBlock() instanceof DirtPathBlock
                                 || state.is(Blocks.FARMLAND)
                                 || state.is(Blocks.PODZOL)
                                 || state.is(Blocks.MYCELIUM)
                                 || state.is(Blocks.COARSE_DIRT)
                                 || state.is(Blocks.ROOTED_DIRT)) {
                                 break;
                              }

                              if (state.blocksMotion()) {
                                 VoxelShape shape = state.getShape(level, mpos);
                                 if (!shape.isEmpty()) {
                                    double maxY = shape.max(Axis.Y);
                                    if (!(maxY < 0.04)) {
                                       checkPos.set(bx, by + 1, bz);
                                       BlockState above = level.getBlockState(checkPos);
                                       boolean topExposed = above.isAir() || !above.blocksMotion() || above.getShape(level, checkPos).isEmpty();
                                       if (topExposed) {
                                          for (AABB box : shape.toAabbs()) {
                                             float qx0 = (float)(bx + box.minX);
                                             float qx1 = (float)(bx + box.maxX);
                                             float qz0 = (float)(bz + box.minZ);
                                             float qz1 = (float)(bz + box.maxZ);
                                             float quadY = (float)(by + box.maxY + 0.002);
                                             emitQuad(
                                                mat, consumer, qx0, quadY, qz0, qx0, quadY, qz1, qx1, quadY, qz1, qx1, quadY, qz0, colTop, 0.0F, 1.0F, 0.0F
                                             );
                                          }
                                          break;
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      );
      poseStack.popPose();
   }

   private void renderFootprints(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos, long now, float fillDurationMs) {
      poseStack.pushPose();
      poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
      collector.submitCustomGeometry(
         poseStack,
         TYPE_SNOW_GROUND,
         (pose, consumer) -> {
            Matrix4f mat = pose.pose();

            for (WinterGroundRenderer.Footprint fp : this.footprints) {
               float age = (float)(now - fp.creationTime);
               float fill = Mth.clamp(age / fillDurationMs, 0.0F, 1.0F);
               float currentDepth = fp.depth * (1.0F - fill);
               float alpha = 1.0F - fill * fill;
               if (!(alpha <= 0.01F) && !(currentDepth <= 0.002F)) {
                  double fx = fp.x;
                  double fy = fp.y;
                  double fz = fp.z;
                  float yawRad = (float)Math.toRadians(fp.yaw);
                  float cos = (float)Math.cos(yawRad);
                  float sin = (float)Math.sin(yawRad);
                  float hl = fp.length * 0.5F;
                  float hw = fp.width * 0.5F;
                  float[][] localCorners = new float[][]{{-hw, hl}, {hw, hl}, {hw * 0.85F, -hl}, {-hw * 0.85F, -hl}};
                  float[][] topWorld = new float[4][3];
                  float[][] botWorld = new float[4][3];

                  for (int i = 0; i < 4; i++) {
                     float lx = localCorners[i][0];
                     float lz = localCorners[i][1];
                     float wx = lx * cos - lz * sin;
                     float wz = lx * sin + lz * cos;
                     topWorld[i][0] = (float)(fx + wx);
                     topWorld[i][1] = (float)(fy + 0.012);
                     topWorld[i][2] = (float)(fz + wz);
                     botWorld[i][0] = (float)(fx + wx * 0.9F);
                     botWorld[i][1] = (float)(fy - currentDepth + 0.004);
                     botWorld[i][2] = (float)(fz + wz * 0.9F);
                  }

                  int floorA = Math.round(210.0F * alpha);
                  int floorCol = ColorUtil.rgba(180, 195, 215, floorA);
                  emitQuad(
                     mat,
                     consumer,
                     botWorld[0][0],
                     botWorld[0][1],
                     botWorld[0][2],
                     botWorld[1][0],
                     botWorld[1][1],
                     botWorld[1][2],
                     botWorld[2][0],
                     botWorld[2][1],
                     botWorld[2][2],
                     botWorld[3][0],
                     botWorld[3][1],
                     botWorld[3][2],
                     floorCol,
                     0.0F,
                     1.0F,
                     0.0F
                  );
                  int wallA = Math.round(180.0F * alpha);
                  int wallCol = ColorUtil.rgba(165, 185, 210, wallA);

                  for (int i = 0; i < 4; i++) {
                     int next = (i + 1) % 4;
                     emitQuad(
                        mat,
                        consumer,
                        topWorld[i][0],
                        topWorld[i][1],
                        topWorld[i][2],
                        botWorld[i][0],
                        botWorld[i][1],
                        botWorld[i][2],
                        botWorld[next][0],
                        botWorld[next][1],
                        botWorld[next][2],
                        topWorld[next][0],
                        topWorld[next][1],
                        topWorld[next][2],
                        wallCol,
                        0.0F,
                        1.0F,
                        0.0F
                     );
                  }
               }
            }
         }
      );
      poseStack.popPose();
   }

   private void renderPuffs(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos, long now) {
      poseStack.pushPose();
      poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
      collector.submitCustomGeometry(poseStack, TYPE_SNOW_PUFF, (pose, consumer) -> {
         Matrix4f mat = pose.pose();
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
            Camera camera = mc.gameRenderer.mainCamera();
            float camYaw = camera.yRot();
            float camPitch = camera.xRot();

            for (WinterGroundRenderer.SnowPuff puff : this.puffs) {
               float lifeFrac = (float)(now - puff.birthMs) / puff.lifetimeMs;
               if (!(lifeFrac >= 1.0F)) {
                  float alpha = (1.0F - lifeFrac) * (1.0F - lifeFrac);
                  int a = Math.round(180.0F * alpha);
                  int col = ColorUtil.rgba(245, 250, 255, a);
                  float curSize = puff.size * (1.0F + lifeFrac * 1.5F);
                  renderBillboard(mat, consumer, puff.pos, curSize, col, camYaw, camPitch);
               }
            }
         }
      });
      poseStack.popPose();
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
      float p3x = x - right.x() * hs - up.x() * hs;
      float p3y = y - right.y() * hs - up.y() * hs;
      float p3z = z - right.z() * hs - up.z() * hs;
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

   private static void emitQuad(
      Matrix4f mat,
      VertexConsumer consumer,
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      float x3,
      float y3,
      float z3,
      int color,
      float nx,
      float ny,
      float nz
   ) {
      addVertex(mat, consumer, x0, y0, z0, color, 0.0F, 0.0F, nx, ny, nz);
      addVertex(mat, consumer, x1, y1, z1, color, 0.0F, 1.0F, nx, ny, nz);
      addVertex(mat, consumer, x2, y2, z2, color, 1.0F, 1.0F, nx, ny, nz);
      addVertex(mat, consumer, x3, y3, z3, color, 1.0F, 0.0F, nx, ny, nz);
   }

   private static void addVertex(Matrix4f matrix, VertexConsumer consumer, float x, float y, float z, int color, float u, float v, float nx, float ny, float nz) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      consumer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(nx, ny, nz);
   }

   static {
      AfterTerrainTypes.register(TYPE_SNOW_GROUND);
      AfterTerrainTypes.register(TYPE_SNOW_PUFF);
   }

   private static final class EntityStepTracker {
      Vec3 lastPos;
      boolean wasOnGround = true;
      boolean isLeftFoot = false;
      double accumulatedDistance = 0.0;
   }

   private static final class Footprint {
      final double x;
      final double y;
      final double z;
      final float yaw;
      final boolean isLeft;
      final float depth;
      final float length;
      final float width;
      final long creationTime;

      Footprint(double x, double y, double z, float yaw, boolean isLeft, float depth, float length, float width, long creationTime) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.isLeft = isLeft;
         this.depth = depth;
         this.length = length;
         this.width = width;
         this.creationTime = creationTime;
      }
   }

   private static final class SnowPuff {
      Vec3 pos;
      Vec3 vel;
      final float size;
      final long birthMs;
      final int lifetimeMs;

      SnowPuff(Vec3 pos, Vec3 vel, float size, long birthMs, int lifetimeMs) {
         this.pos = pos;
         this.vel = vel;
         this.size = size;
         this.birthMs = birthMs;
         this.lifetimeMs = lifetimeMs;
      }

      void tick() {
         this.pos = this.pos.add(this.vel);
         this.vel = this.vel.scale(0.93);
      }

      boolean isDead(long now) {
         return now - this.birthMs >= this.lifetimeMs;
      }
   }
}
