package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class PlayerHeadElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final GpuTextureView textureView;
   private final GpuSampler sampler;
   private final float x;
   private final float y;
   private final float size;
   private final float radius;
   private final float alpha;
   private final float hurtPercent;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public PlayerHeadElement(
      Matrix3x2fc pose,
      GpuTextureView textureView,
      GpuSampler sampler,
      float x,
      float y,
      float size,
      float radius,
      float alpha,
      float hurtPercent,
      @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.textureView = textureView;
      this.sampler = sampler;
      this.x = x;
      this.y = y;
      this.size = size;
      this.radius = radius;
      this.alpha = alpha;
      this.hurtPercent = hurtPercent;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, x, y, x + size, y + size, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      float hurt = Math.max(0.0F, Math.min(1.0F, this.hurtPercent));
      float r = 1.0F;
      float g = 1.0F - hurt;
      float b = 1.0F - hurt;
      float a = this.alpha;
      float x0 = this.x;
      float y0 = this.y;
      float x1 = this.x + this.size;
      float y1 = this.y + this.size;
      this.vertex(consumer, x0, y0, 0.125F, 0.125F, r, g, b, a);
      this.vertex(consumer, x0, y1, 0.125F, 0.25F, r, g, b, a);
      this.vertex(consumer, x1, y1, 0.25F, 0.25F, r, g, b, a);
      this.vertex(consumer, x1, y0, 0.25F, 0.125F, r, g, b, a);
      this.vertex(consumer, x0, y0, 0.625F, 0.125F, r, g, b, a);
      this.vertex(consumer, x0, y1, 0.625F, 0.25F, r, g, b, a);
      this.vertex(consumer, x1, y1, 0.75F, 0.25F, r, g, b, a);
      this.vertex(consumer, x1, y0, 0.75F, 0.125F, r, g, b, a);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, float r, float g, float b, float a) {
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      int scaledRadius = Math.max(0, Math.round(this.radius * guiScale * windowScale));
      consumer.addVertexWith2DPose(this.pose, x, y).setColor(r, g, b, a).setUv(u, v).setUv2(scaledRadius, 0);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.ROUNDED_IMAGE;
   }

   public TextureSetup textureSetup() {
      return TextureSetup.singleTexture(this.textureView, this.sampler);
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
