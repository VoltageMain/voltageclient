package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.GuiBackdrop;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.blur.DualKawaseBlur;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fc;

public final class BladeBlurRectElement implements GuiElementRenderState {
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
   private final int tint;
   private final float strength;
   private final GpuSampler sampler;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public BladeBlurRectElement(
      Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float blurRadius, int tint, @Nullable ScreenRectangle scissor
   ) {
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
      this.radius = radius;
      this.tint = tint;
      this.bounds = ElementBounds.of(pose, x0, y0, x1, y1, scissor);
      this.scissor = scissor == null ? this.bounds : this.bounds.intersection(scissor);
      this.strength = blurRadius;
      this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
   }

   public void buildVertices(VertexConsumer c) {
      float hw = (this.x1 - this.x0) * 0.5F;
      float hh = (this.y1 - this.y0) * 0.5F;
      int sx = Math.clamp(Math.round(hw * 2.0F * 8.0F), 0, 32767);
      int sy = Math.clamp(Math.round(hh * 2.0F * 8.0F), 0, 32767);
      int r = Math.clamp(Math.round(this.radius * 16.0F), 0, 32767);
      this.vertex(c, this.x0, this.y0, -hw, -hh, sx, sy, r);
      this.vertex(c, this.x0, this.y1, -hw, hh, sx, sy, r);
      this.vertex(c, this.x1, this.y1, hw, hh, sx, sy, r);
      this.vertex(c, this.x1, this.y0, hw, -hh, sx, sy, r);
   }

   private void vertex(VertexConsumer c, float x, float y, float lx, float ly, int sx, int sy, int r) {
      c.addVertex(this.m00 * x + this.m10 * y + this.m20, this.m01 * x + this.m11 * y + this.m21, 0.0F)
         .setColor(this.tint)
         .setUv(lx, ly)
         .setUv1(sx, sy)
         .setUv2(r, 255)
         .setNormal(0.0F, 0.0F, 1.0F)
         .setLineWidth(0.0F);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.BLADE_BLUR_RECT;
   }

   public TextureSetup textureSetup() {
      GpuTextureView backdrop = GuiBackdrop.isUnavailable() ? null : GuiBackdrop.acquireView();
      return TextureSetup.singleTexture(backdrop != null ? backdrop : DualKawaseBlur.request(this.strength), this.sampler);
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
