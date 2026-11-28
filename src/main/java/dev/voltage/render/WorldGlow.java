package dev.voltage.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.gui.ClientSettings;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

public final class WorldGlow {
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState DEPTH_TEST = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world_glow"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(DEPTH_TEST)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderPipeline SURFACE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world_surface_glow"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(DEPTH_TEST)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   public static final RenderType SURFACE_TYPE = RenderType.create(
      "world_surface_glow",
      RenderSetup.builder(SURFACE_PIPELINE).withTexture("Sampler0", DUMMY_TEXTURE).withTexture("Sampler2", DUMMY_TEXTURE).createRenderSetup()
   );
   private static final float EPSILON = 0.008F;

   private WorldGlow() {
   }

   public static RenderType type(String name) {
      RenderType t = RenderType.create(
         name, RenderSetup.builder(PIPELINE).withTexture("Sampler0", DUMMY_TEXTURE).withTexture("Sampler2", DUMMY_TEXTURE).createRenderSetup()
      );
      AfterTerrainTypes.register(t);
      return t;
   }

   public static RenderType surfaceType(String name) {
      RenderType t = RenderType.create(
         name, RenderSetup.builder(SURFACE_PIPELINE).withTexture("Sampler0", DUMMY_TEXTURE).withTexture("Sampler2", DUMMY_TEXTURE).createRenderSetup()
      );
      AfterTerrainTypes.register(t);
      return t;
   }

   public static int boostNeonCoreColor(int color, float alpha, boolean isCore) {
      int rawA = color >>> 24 & 0xFF;
      if (rawA > 0 && !(alpha <= 0.002F)) {
         int rawR = color >> 16 & 0xFF;
         int rawG = color >> 8 & 0xFF;
         int rawB = color & 0xFF;
         float finalA = Math.min(1.0F, rawA / 255.0F * alpha);
         if (finalA <= 0.002F) {
            return 0;
         }

         int outA = Math.min(255, Math.max(0, Math.round(finalA * 255.0F)));
         return outA << 24 | rawR << 16 | rawG << 8 | rawB;
      } else {
         return 0;
      }
   }

   public static void emitFloorGlow(Matrix4f matrix, VertexConsumer consumer, double px, double groundY, double pz, float radius, int color, float intensity) {
      if (!ClientSettings.fpsBoost() && !(radius <= 0.01F) && !(intensity <= 0.005F)) {
         float y = (float)(groundY + 0.018);
         int col = boostNeonCoreColor(color, intensity, false);
         emitUVQuad(matrix, consumer, px, y, pz, radius, col);
      }
   }

   private static void emitUVQuad(Matrix4f matrix, VertexConsumer consumer, double px, float y, double pz, float r, int color) {
      int a = color >>> 24 & 0xFF;
      if (a > 0) {
         int cr = color >> 16 & 0xFF;
         int cg = color >> 8 & 0xFF;
         int cb = color & 0xFF;
         float x0 = (float)(px - r);
         float z0 = (float)(pz - r);
         float x1 = (float)(px + r);
         float z1 = (float)(pz + r);
         consumer.addVertex(matrix, x0, y, z0)
            .setColor(cr, cg, cb, a)
            .setUv(0.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x1, y, z0)
            .setColor(cr, cg, cb, a)
            .setUv(1.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x1, y, z1)
            .setColor(cr, cg, cb, a)
            .setUv(1.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x0, y, z1)
            .setColor(cr, cg, cb, a)
            .setUv(0.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
      }
   }

   public static void emitSurfaceGlow(Matrix4f matrix, VertexConsumer consumer, Level level, Vec3 lightPos, float radius, int color, float intensity) {
      emitSurfaceGlow(matrix, consumer, level, lightPos, radius, color, intensity, 1.0F);
   }

   public static void emitSurfaceGlow(
      Matrix4f matrix, VertexConsumer consumer, Level level, Vec3 lightPos, float radius, int color, float intensity, float wallWeight
   ) {
      if (!ClientSettings.fpsBoost() && level != null && !(radius <= 0.05F) && !(intensity <= 0.005F)) {
         int a = color >>> 24 & 0xFF;
         if (a > 0) {
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int b = color & 0xFF;
            float baseAlpha = a / 255.0F * intensity;
            float wallAlpha = baseAlpha * Math.max(0.0F, wallWeight);
            double lx = lightPos.x;
            double ly = lightPos.y;
            double lz = lightPos.z;
            float radSq = radius * radius;
            int minBx = (int)Math.floor(lx - radius);
            int maxBx = (int)Math.floor(lx + radius);
            int minBy = Math.max(level.getMinY(), (int)Math.floor(ly - radius));
            int maxBy = Math.min(level.getMaxY(), (int)Math.floor(ly + radius));
            int minBz = (int)Math.floor(lz - radius);
            int maxBz = (int)Math.floor(lz + radius);
            MutableBlockPos pos = new MutableBlockPos();
            MutableBlockPos adjPos = new MutableBlockPos();
            float boundRad = radius + 0.86F;
            float boundRadSq = boundRad * boundRad;

            for (int by = minBy; by <= maxBy; by++) {
               double cdy = by + 0.5 - ly;
               double cdySq = cdy * cdy;
               if (!(cdySq > boundRadSq)) {
                  for (int bx = minBx; bx <= maxBx; bx++) {
                     double cdx = bx + 0.5 - lx;
                     double cdxdySq = cdx * cdx + cdySq;
                     if (!(cdxdySq > boundRadSq)) {
                        for (int bz = minBz; bz <= maxBz; bz++) {
                           double cdz = bz + 0.5 - lz;
                           if (!(cdxdySq + cdz * cdz > boundRadSq)) {
                              pos.set(bx, by, bz);
                              BlockState state = level.getBlockState(pos);
                              if (!state.isAir()) {
                                 if (!state.getFluidState().isEmpty()) {
                                    adjPos.set(bx, by + 1, bz);
                                    if (level.getFluidState(adjPos).isEmpty()) {
                                       float topY = by + 0.88F + 0.008F;
                                       emitFloorFace(matrix, consumer, bx, bz, 0.0, 1.0, 0.0, 1.0, topY, lx, ly, lz, radius, radSq, r, g, b, baseAlpha);
                                    }
                                 } else {
                                    VoxelShape shape = state.getShape(level, pos);
                                    if (!shape.isEmpty()) {
                                       double minShapeY = shape.min(Axis.Y);
                                       double maxShapeY = shape.max(Axis.Y);
                                       double minShapeX = shape.min(Axis.X);
                                       double maxShapeX = shape.max(Axis.X);
                                       double minShapeZ = shape.min(Axis.Z);
                                       double maxShapeZ = shape.max(Axis.Z);
                                       adjPos.set(bx, by + 1, bz);
                                       BlockState upState = level.getBlockState(adjPos);
                                       if (maxShapeY < 1.0
                                          || upState.isAir()
                                          || !upState.getFluidState().isEmpty()
                                          || upState.getShape(level, adjPos).isEmpty()) {
                                          float topY = (float)(by + maxShapeY + 0.008F);
                                          emitFloorFace(
                                             matrix,
                                             consumer,
                                             bx,
                                             bz,
                                             minShapeX,
                                             maxShapeX,
                                             minShapeZ,
                                             maxShapeZ,
                                             topY,
                                             lx,
                                             ly,
                                             lz,
                                             radius,
                                             radSq,
                                             r,
                                             g,
                                             b,
                                             baseAlpha
                                          );
                                       }

                                       adjPos.set(bx, by, bz - 1);
                                       BlockState nState = level.getBlockState(adjPos);
                                       if (nState.isAir() || !nState.getFluidState().isEmpty() || nState.getShape(level, adjPos).isEmpty()) {
                                          float wallZ = (float)(bz + minShapeZ - 0.008F);
                                          emitNorthFace(
                                             matrix,
                                             consumer,
                                             bx,
                                             by,
                                             minShapeX,
                                             maxShapeX,
                                             minShapeY,
                                             maxShapeY,
                                             wallZ,
                                             lx,
                                             ly,
                                             lz,
                                             radius,
                                             radSq,
                                             r,
                                             g,
                                             b,
                                             wallAlpha
                                          );
                                       }

                                       adjPos.set(bx, by + 1, bz);
                                       BlockState sState = level.getBlockState(adjPos.set(bx, by, bz + 1));
                                       if (sState.isAir() || !sState.getFluidState().isEmpty() || sState.getShape(level, adjPos).isEmpty()) {
                                          float wallZ = (float)(bz + maxShapeZ + 0.008F);
                                          emitSouthFace(
                                             matrix,
                                             consumer,
                                             bx,
                                             by,
                                             minShapeX,
                                             maxShapeX,
                                             minShapeY,
                                             maxShapeY,
                                             wallZ,
                                             lx,
                                             ly,
                                             lz,
                                             radius,
                                             radSq,
                                             r,
                                             g,
                                             b,
                                             wallAlpha
                                          );
                                       }

                                       BlockState wState = level.getBlockState(adjPos.set(bx - 1, by, bz));
                                       if (wState.isAir() || !wState.getFluidState().isEmpty() || wState.getShape(level, adjPos).isEmpty()) {
                                          float wallX = (float)(bx + minShapeX - 0.008F);
                                          emitWestFace(
                                             matrix,
                                             consumer,
                                             by,
                                             bz,
                                             minShapeY,
                                             maxShapeY,
                                             minShapeZ,
                                             maxShapeZ,
                                             wallX,
                                             lx,
                                             ly,
                                             lz,
                                             radius,
                                             radSq,
                                             r,
                                             g,
                                             b,
                                             wallAlpha
                                          );
                                       }

                                       BlockState eState = level.getBlockState(adjPos.set(bx + 1, by, bz));
                                       if (eState.isAir() || !eState.getFluidState().isEmpty() || eState.getShape(level, adjPos).isEmpty()) {
                                          float wallX = (float)(bx + maxShapeX + 0.008F);
                                          emitEastFace(
                                             matrix,
                                             consumer,
                                             by,
                                             bz,
                                             minShapeY,
                                             maxShapeY,
                                             minShapeZ,
                                             maxShapeZ,
                                             wallX,
                                             lx,
                                             ly,
                                             lz,
                                             radius,
                                             radSq,
                                             r,
                                             g,
                                             b,
                                             wallAlpha
                                          );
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
      }
   }

   private static void emitFloorFace(
      Matrix4f matrix,
      VertexConsumer consumer,
      int bx,
      int bz,
      double minX,
      double maxX,
      double minZ,
      double maxZ,
      float y,
      double lx,
      double ly,
      double lz,
      float rad,
      float radSq,
      int r,
      int g,
      int b,
      float baseAlpha
   ) {
      float x0 = (float)(bx + minX);
      float x1 = (float)(bx + maxX);
      float z0 = (float)(bz + minZ);
      float z1 = (float)(bz + maxZ);
      int c0 = getVertexLightColor(x0, y, z0, 0.0F, 1.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c1 = getVertexLightColor(x0, y, z1, 0.0F, 1.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c2 = getVertexLightColor(x1, y, z1, 0.0F, 1.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c3 = getVertexLightColor(x1, y, z0, 0.0F, 1.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      if ((c0 | c1 | c2 | c3) != 0) {
         emitQuad(matrix, consumer, x0, y, z0, c0, x0, y, z1, c1, x1, y, z1, c2, x1, y, z0, c3, 0.0F, 1.0F, 0.0F);
      }
   }

   private static void emitNorthFace(
      Matrix4f matrix,
      VertexConsumer consumer,
      int bx,
      int by,
      double minX,
      double maxX,
      double minY,
      double maxY,
      float z,
      double lx,
      double ly,
      double lz,
      float rad,
      float radSq,
      int r,
      int g,
      int b,
      float baseAlpha
   ) {
      float x0 = (float)(bx + minX);
      float x1 = (float)(bx + maxX);
      float y0 = (float)(by + minY);
      float y1 = (float)(by + maxY);
      int c0 = getVertexLightColor(x0, y0, z, 0.0F, 0.0F, -1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c1 = getVertexLightColor(x1, y0, z, 0.0F, 0.0F, -1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c2 = getVertexLightColor(x1, y1, z, 0.0F, 0.0F, -1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c3 = getVertexLightColor(x0, y1, z, 0.0F, 0.0F, -1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      if ((c0 | c1 | c2 | c3) != 0) {
         emitQuad(matrix, consumer, x0, y0, z, c0, x1, y0, z, c1, x1, y1, z, c2, x0, y1, z, c3, 0.0F, 0.0F, -1.0F);
      }
   }

   private static void emitSouthFace(
      Matrix4f matrix,
      VertexConsumer consumer,
      int bx,
      int by,
      double minX,
      double maxX,
      double minY,
      double maxY,
      float z,
      double lx,
      double ly,
      double lz,
      float rad,
      float radSq,
      int r,
      int g,
      int b,
      float baseAlpha
   ) {
      float x0 = (float)(bx + minX);
      float x1 = (float)(bx + maxX);
      float y0 = (float)(by + minY);
      float y1 = (float)(by + maxY);
      int c0 = getVertexLightColor(x0, y0, z, 0.0F, 0.0F, 1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c1 = getVertexLightColor(x0, y1, z, 0.0F, 0.0F, 1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c2 = getVertexLightColor(x1, y1, z, 0.0F, 0.0F, 1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c3 = getVertexLightColor(x1, y0, z, 0.0F, 0.0F, 1.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      if ((c0 | c1 | c2 | c3) != 0) {
         emitQuad(matrix, consumer, x0, y0, z, c0, x0, y1, z, c1, x1, y1, z, c2, x1, y0, z, c3, 0.0F, 0.0F, 1.0F);
      }
   }

   private static void emitWestFace(
      Matrix4f matrix,
      VertexConsumer consumer,
      int by,
      int bz,
      double minY,
      double maxY,
      double minZ,
      double maxZ,
      float x,
      double lx,
      double ly,
      double lz,
      float rad,
      float radSq,
      int r,
      int g,
      int b,
      float baseAlpha
   ) {
      float z0 = (float)(bz + minZ);
      float z1 = (float)(bz + maxZ);
      float y0 = (float)(by + minY);
      float y1 = (float)(by + maxY);
      int c0 = getVertexLightColor(x, y0, z0, -1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c1 = getVertexLightColor(x, y1, z0, -1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c2 = getVertexLightColor(x, y1, z1, -1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c3 = getVertexLightColor(x, y0, z1, -1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      if ((c0 | c1 | c2 | c3) != 0) {
         emitQuad(matrix, consumer, x, y0, z0, c0, x, y1, z0, c1, x, y1, z1, c2, x, y0, z1, c3, -1.0F, 0.0F, 0.0F);
      }
   }

   private static void emitEastFace(
      Matrix4f matrix,
      VertexConsumer consumer,
      int by,
      int bz,
      double minY,
      double maxY,
      double minZ,
      double maxZ,
      float x,
      double lx,
      double ly,
      double lz,
      float rad,
      float radSq,
      int r,
      int g,
      int b,
      float baseAlpha
   ) {
      float z0 = (float)(bz + minZ);
      float z1 = (float)(bz + maxZ);
      float y0 = (float)(by + minY);
      float y1 = (float)(by + maxY);
      int c0 = getVertexLightColor(x, y0, z0, 1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c1 = getVertexLightColor(x, y0, z1, 1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c2 = getVertexLightColor(x, y1, z1, 1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      int c3 = getVertexLightColor(x, y1, z0, 1.0F, 0.0F, 0.0F, lx, ly, lz, rad, radSq, r, g, b, baseAlpha);
      if ((c0 | c1 | c2 | c3) != 0) {
         emitQuad(matrix, consumer, x, y0, z0, c0, x, y0, z1, c1, x, y1, z1, c2, x, y1, z0, c3, 1.0F, 0.0F, 0.0F);
      }
   }

   private static int getVertexLightColor(
      float vx, float vy, float vz, float nx, float ny, float nz, double lx, double ly, double lz, float rad, float radSq, int r, int g, int b, float baseAlpha
   ) {
      float dx = (float)(lx - vx);
      float dy = (float)(ly - vy);
      float dz = (float)(lz - vz);
      float distSq = dx * dx + dy * dy + dz * dz;
      if (distSq >= radSq) {
         return 0;
      }

      float dist = (float)Math.sqrt(distSq);
      if (dist < 0.001F) {
         dist = 0.001F;
      }

      float dirDotNormal = (dx * nx + dy * ny + dz * nz) / dist;
      if (dirDotNormal <= -0.1F) {
         return 0;
      }

      float falloff = (float)Math.pow(Math.max(0.0F, 1.0F - dist / rad), 1.25);
      float normalFactor = 0.35F + 0.65F * Math.max(0.0F, dirDotNormal);
      float finalA = Math.min(1.0F, baseAlpha * falloff * normalFactor);
      int packedCol = 0xFF000000 | r << 16 | g << 8 | b;
      return boostNeonCoreColor(packedCol, finalA, false);
   }

   private static void emitQuad(
      Matrix4f matrix,
      VertexConsumer consumer,
      float x0,
      float y0,
      float z0,
      int c0,
      float x1,
      float y1,
      float z1,
      int c1,
      float x2,
      float y2,
      float z2,
      int c2,
      float x3,
      float y3,
      float z3,
      int c3,
      float nx,
      float ny,
      float nz
   ) {
      addVertex(matrix, consumer, x0, y0, z0, c0, 0.0F, 0.0F, nx, ny, nz);
      addVertex(matrix, consumer, x1, y1, z1, c1, 0.0F, 1.0F, nx, ny, nz);
      addVertex(matrix, consumer, x2, y2, z2, c2, 1.0F, 1.0F, nx, ny, nz);
      addVertex(matrix, consumer, x3, y3, z3, c3, 1.0F, 0.0F, nx, ny, nz);
   }

   private static void addVertex(Matrix4f matrix, VertexConsumer consumer, float x, float y, float z, int color, float u, float v, float nx, float ny, float nz) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      consumer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(nx, ny, nz);
   }

   static {
      AfterTerrainTypes.register(SURFACE_TYPE);
   }
}
