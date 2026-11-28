package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class ImageElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final GpuTextureView texture;
   private final GpuSampler sampler;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final float u0;
   private final float v0;
   private final float u1;
   private final float v1;
   private final int tint;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public ImageElement(
      Matrix3x2fc pose,
      GpuTextureView texture,
      GpuSampler sampler,
      float x0,
      float y0,
      float x1,
      float y1,
      float u0,
      float v0,
      float u1,
      float v1,
      int tint,
      @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.texture = texture;
      this.sampler = sampler;
      this.x0 = x0;
      this.y0 = y0;
      this.x1 = x1;
      this.y1 = y1;
      this.u0 = u0;
      this.v0 = v0;
      this.u1 = u1;
      this.v1 = v1;
      this.tint = tint;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      this.vertex(consumer, this.x0, this.y0, this.u0, this.v0);
      this.vertex(consumer, this.x0, this.y1, this.u0, this.v1);
      this.vertex(consumer, this.x1, this.y1, this.u1, this.v1);
      this.vertex(consumer, this.x1, this.y0, this.u1, this.v0);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v) {
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(this.tint >> 16 & 0xFF, this.tint >> 8 & 0xFF, this.tint & 0xFF, this.tint >>> 24 & 0xFF)
         .setUv(u, v);
   }

   public RenderPipeline pipeline() {
      return RenderPipelines.GUI_TEXTURED;
   }

   public TextureSetup textureSetup() {
      return TextureSetup.singleTexture(this.texture, this.sampler);
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
