package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class RingArcElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final float cx;
   private final float cy;
   private final float radius;
   private final float thickness;
   private final float startAngleDeg;
   private final float endAngleDeg;
   private final int color;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public RingArcElement(
      Matrix3x2fc pose, float cx, float cy, float radius, float thickness, float startAngleDeg, float endAngleDeg, int color, @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.cx = cx;
      this.cy = cy;
      this.radius = radius;
      this.thickness = thickness;
      this.startAngleDeg = startAngleDeg;
      this.endAngleDeg = endAngleDeg;
      this.color = color;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, cx - radius, cy - radius, cx + radius, cy + radius, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      float r = (this.color >> 16 & 0xFF) / 255.0F;
      float g = (this.color >> 8 & 0xFF) / 255.0F;
      float b = (this.color & 0xFF) / 255.0F;
      float a = (this.color >>> 24 & 0xFF) / 255.0F;
      float x0 = this.cx - this.radius;
      float y0 = this.cy - this.radius;
      float x1 = this.cx + this.radius;
      float y1 = this.cy + this.radius;
      int u2x = Math.round(this.startAngleDeg + 180.0F) + Math.round(this.thickness) * 1000;
      int u2y = Math.round((this.endAngleDeg + 180.0F) * 16.0F);
      this.vertex(consumer, x0, y0, 0.0F, 0.0F, r, g, b, a, u2x, u2y);
      this.vertex(consumer, x0, y1, 0.0F, 1.0F, r, g, b, a, u2x, u2y);
      this.vertex(consumer, x1, y1, 1.0F, 1.0F, r, g, b, a, u2x, u2y);
      this.vertex(consumer, x1, y0, 1.0F, 0.0F, r, g, b, a, u2x, u2y);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, float r, float g, float b, float a, int u2x, int u2y) {
      consumer.addVertexWith2DPose(this.pose, x, y).setColor(r, g, b, a).setUv(u, v).setUv2(u2x, u2y);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.RING_ARC;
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
