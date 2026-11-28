package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.GuiBackdrop;
import dev.voltage.render.UiPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class BlurElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final float radius;
   private final float softness;
   private final int color;
   private final int softnessValue;
   private final GpuTextureView blurredTexture;
   private final GpuSampler sampler;
   private final boolean worldTexture;
   private final boolean liquid;
   private final boolean liveCapture;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public BlurElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      float strength,
      int color,
      GpuTextureView blurredTexture,
      GpuSampler sampler,
      @Nullable ScreenRectangle scissor
   ) {
      this(pose, x0, y0, x1, y1, radius, softness, strength, color, blurredTexture, sampler, scissor, false, false, false);
   }

   public BlurElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      float strength,
      int color,
      GpuTextureView blurredTexture,
      GpuSampler sampler,
      @Nullable ScreenRectangle scissor,
      boolean worldTexture
   ) {
      this(pose, x0, y0, x1, y1, radius, softness, strength, color, blurredTexture, sampler, scissor, worldTexture, false, false);
   }

   public BlurElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      float strength,
      int color,
      GpuTextureView blurredTexture,
      GpuSampler sampler,
      @Nullable ScreenRectangle scissor,
      boolean worldTexture,
      boolean liquid
   ) {
      this(pose, x0, y0, x1, y1, radius, softness, strength, color, blurredTexture, sampler, scissor, worldTexture, liquid, false);
   }

   public BlurElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float softness,
      float strength,
      int color,
      GpuTextureView blurredTexture,
      GpuSampler sampler,
      @Nullable ScreenRectangle scissor,
      boolean worldTexture,
      boolean liquid,
      boolean liveCapture
   ) {
      this.pose = new Matrix3x2f(pose);
      this.x0 = x0;
      this.y0 = y0;
      this.x1 = x1;
      this.y1 = y1;
      this.radius = Math.max(0.0F, radius);
      this.softness = softness;
      this.softnessValue = Math.round(softness * 16.0F);
      this.color = color;
      this.blurredTexture = blurredTexture;
      this.sampler = sampler;
      this.worldTexture = worldTexture;
      this.liquid = liquid;
      this.liveCapture = liveCapture;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
      this.scissor = scissor;
   }

   public void buildVertices(VertexConsumer consumer) {
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      int scaledRadius = Math.max(0, Math.round(this.radius * guiScale * windowScale));
      this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F, scaledRadius);
      this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F, scaledRadius);
      this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F, scaledRadius);
      this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F, scaledRadius);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int scaledRadius) {
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, this.color >>> 24 & 0xFF)
         .setUv(u, v)
         .setUv2(scaledRadius, this.softnessValue);
   }

   public RenderPipeline pipeline() {
      if (this.liquid) {
         return this.worldTexture ? UiPipelines.WORLD_ROUNDED_LIQUID_BLUR : UiPipelines.ROUNDED_LIQUID_BLUR;
      } else {
         return this.worldTexture ? UiPipelines.WORLD_ROUNDED_BLUR : UiPipelines.ROUNDED_BLUR;
      }
   }

   public TextureSetup textureSetup() {
      if (this.liveCapture && !GuiBackdrop.isUnavailable()) {
         GpuTextureView live = GuiBackdrop.acquireView();
         if (live != null) {
            return TextureSetup.singleTexture(live, this.sampler);
         }
      }

      return TextureSetup.singleTexture(this.blurredTexture, this.sampler);
   }

   public boolean liveCapture() {
      return this.liveCapture;
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
