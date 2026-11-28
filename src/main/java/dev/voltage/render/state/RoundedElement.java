package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class RoundedElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final int radius;
   private final int softness;
   private final int topLeft;
   private final int topRight;
   private final int bottomRight;
   private final int bottomLeft;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public RoundedElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      int topLeft,
      int topRight,
      int bottomRight,
      int bottomLeft,
      @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.x0 = x0;
      this.y0 = y0;
      this.x1 = x1;
      this.y1 = y1;
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      this.radius = Math.max(0, Math.round(radius * guiScale * windowScale));
      if (softness < 0.0F) {
         float scaledThickness = Math.max(-softness * guiScale * windowScale, 1.0F);
         this.softness = -Math.round(scaledThickness * 16.0F);
      } else {
         this.softness = Math.round(softness * 16.0F);
      }

      this.topLeft = topLeft;
      this.topRight = topRight;
      this.bottomRight = bottomRight;
      this.bottomLeft = bottomLeft;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
   }

   public static RoundedElement outline(
      Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float thickness, int color, @Nullable ScreenRectangle scissor
   ) {
      return new RoundedElement(pose, x0, y0, x1, y1, radius, -Math.max(thickness, 0.0625F), color, color, color, color, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F, this.topLeft);
      this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F, this.bottomLeft);
      this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F, this.bottomRight);
      this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F, this.topRight);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int argb) {
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF)
         .setUv(u, v)
         .setUv2(this.radius, this.softness);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.ROUNDED;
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
