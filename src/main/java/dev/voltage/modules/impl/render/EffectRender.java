package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.WorldGlow;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class EffectRender {
   static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/effect_geometry"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   static final RenderType GLOW = WorldGlow.type("effect_glow");
   private static final int[] PENTAGRAM_ORDER = new int[]{0, 2, 4, 1, 3, 0};

   private EffectRender() {
   }

   static void billboard(Matrix4f m, VertexConsumer c, double x, double y, double z, float s, Vector3f right, Vector3f up, int color) {
      float rx = right.x * s;
      float ry = right.y * s;
      float rz = right.z * s;
      float ux = up.x * s;
      float uy = up.y * s;
      float uz = up.z * s;
      vertex(m, c, (float)(x - rx + ux), (float)(y - ry + uy), (float)(z - rz + uz), color, 0.0F, 0.0F);
      vertex(m, c, (float)(x + rx + ux), (float)(y + ry + uy), (float)(z + rz + uz), color, 1.0F, 0.0F);
      vertex(m, c, (float)(x + rx - ux), (float)(y + ry - uy), (float)(z + rz - uz), color, 1.0F, 1.0F);
      vertex(m, c, (float)(x - rx - ux), (float)(y - ry - uy), (float)(z - rz - uz), color, 0.0F, 1.0F);
   }

   static void horizontalLine(Matrix4f m, VertexConsumer c, float x0, float y, float z0, float x1, float z1, float width, int color) {
      float dx = x1 - x0;
      float dz = z1 - z0;
      float len = (float)Math.sqrt(dx * dx + dz * dz);
      if (!(len < 1.0E-4F)) {
         float nx = -dz / len * width;
         float nz = dx / len * width;
         vertex(m, c, x0 + nx, y, z0 + nz, color, 0.0F, 0.0F);
         vertex(m, c, x1 + nx, y, z1 + nz, color, 1.0F, 0.0F);
         vertex(m, c, x1 - nx, y, z1 - nz, color, 1.0F, 1.0F);
         vertex(m, c, x0 - nx, y, z0 - nz, color, 0.0F, 1.0F);
      }
   }

   static void pentagram(Matrix4f m, VertexConsumer c, float y, float radius, float rotation, float width, int color) {
      float x0 = 0.0F;
      float x1 = 0.0F;
      float x2 = 0.0F;
      float x3 = 0.0F;
      float x4 = 0.0F;
      float z0 = 0.0F;
      float z1 = 0.0F;
      float z2 = 0.0F;
      float z3 = 0.0F;
      float z4 = 0.0F;

      for (int i = 0; i < 5; i++) {
         double a = Math.toRadians(rotation - 90.0F + i * 72);
         float cos = (float)Math.cos(a) * radius;
         float sin = (float)Math.sin(a) * radius;
         switch (i) {
            case 0:
               x0 = cos;
               z0 = sin;
               break;
            case 1:
               x1 = cos;
               z1 = sin;
               break;
            case 2:
               x2 = cos;
               z2 = sin;
               break;
            case 3:
               x3 = cos;
               z3 = sin;
               break;
            case 4:
               x4 = cos;
               z4 = sin;
         }
      }

      horizontalLine(m, c, x0, y, z0, x2, z2, width, color);
      horizontalLine(m, c, x2, y, z2, x4, z4, width, color);
      horizontalLine(m, c, x4, y, z4, x1, z1, width, color);
      horizontalLine(m, c, x1, y, z1, x3, z3, width, color);
      horizontalLine(m, c, x3, y, z3, x0, z0, width, color);
   }

   private static void vertex(Matrix4f m, VertexConsumer c, float x, float y, float z, int col, float u, float v) {
      c.addVertex(m, x, y, z)
         .setColor(col >> 16 & 0xFF, col >> 8 & 0xFF, col & 0xFF, col >>> 24 & 0xFF)
         .setUv(u, v)
         .setOverlay(0)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
