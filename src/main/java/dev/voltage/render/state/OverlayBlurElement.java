package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.blur.DualKawaseBlur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class OverlayBlurElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final float radius;
   private final int color;
   private final GpuSampler sampler;
   private final float softness;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public OverlayBlurElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      float strength,
      int color,
      GpuSampler sampler,
      @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.x0 = x0;
      this.y0 = y0;
      this.x1 = x1;
      this.y1 = y1;
      this.radius = Math.max(0.0F, radius);
      this.softness = softness;
      this.color = color;
      this.sampler = sampler;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
      this.scissor = scissor;
   }

   public void buildVertices(VertexConsumer consumer) {
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      int scaledRadius = Math.max(0, Math.round(this.radius * guiScale * windowScale));
      int mode = Math.round(this.softness * 16.0F);
      this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F, scaledRadius, mode);
      this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F, scaledRadius, mode);
      this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F, scaledRadius, mode);
      this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F, scaledRadius, mode);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int scaledRadius, int mode) {
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, this.color >>> 24 & 0xFF)
         .setUv(u, v)
         .setUv2(scaledRadius, mode);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.ROUNDED_BLUR;
   }

   public TextureSetup textureSetup() {
      GpuTextureView blurredTexture = DualKawaseBlur.requestOverlay();
      return TextureSetup.singleTexture(blurredTexture, this.sampler);
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
