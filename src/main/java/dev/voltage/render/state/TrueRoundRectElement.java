package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.UiVertexPacking;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fc;

public final class TrueRoundRectElement implements GuiElementRenderState {
   private final float m00;
   private final float m01;
   private final float m10;
   private final float m11;
   private final float m20;
   private final float m21;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final float radius;
   private final int color;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public TrueRoundRectElement(Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, int color, @Nullable ScreenRectangle scissor) {
      this.m00 = pose.m00();
      this.m01 = pose.m01();
      this.m10 = pose.m10();
      this.m11 = pose.m11();
      this.m20 = pose.m20();
      this.m21 = pose.m21();
      this.x0 = x0;
      this.y0 = y0;
      this.x1 = x1;
      this.y1 = y1;
      this.radius = Math.clamp(radius, 0.0F, 255.9375F);
      this.color = color;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(pose, x0, y0, x1, y1, scissor);
   }

   public void buildVertices(VertexConsumer c) {
      float hw = (this.x1 - this.x0) * 0.5F;
      float hh = (this.y1 - this.y0) * 0.5F;
      float z = UiVertexPacking.packZ(0.0F, this.color >>> 24 & 0xFF, false);
      int sx = UiVertexPacking.packSize(hw * 2.0F);
      int sy = UiVertexPacking.packSize(hh * 2.0F);
      int r = UiVertexPacking.packRadius(this.radius);
      float bottom = UiVertexPacking.packDual12(this.radius, this.radius);
      float er = UiVertexPacking.snormChannel(0);
      this.add(c, this.x0, this.y0, -hw, -hh, z, sx, sy, r, bottom, er, this.color);
      this.add(c, this.x0, this.y1, -hw, hh, z, sx, sy, r, bottom, er, this.color);
      this.add(c, this.x1, this.y1, hw, hh, z, sx, sy, r, bottom, er, this.color);
      this.add(c, this.x1, this.y0, hw, -hh, z, sx, sy, r, bottom, er, this.color);
   }

   private void add(VertexConsumer c, float x, float y, float lx, float ly, float z, int sx, int sy, int radius, float bottom, float er, int color) {
      c.addVertex(this.m00 * x + this.m10 * y + this.m20, this.m01 * x + this.m11 * y + this.m21, z)
         .setColor(color)
         .setUv(lx, ly)
         .setUv1(sx, sy)
         .setUv2(radius, radius)
         .setNormal(er, er, er)
         .setLineWidth(bottom);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.TRUE_ROUND_RECT;
   }

   public TextureSetup textureSetup() {
      return TextureSetup.noTexture();
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
