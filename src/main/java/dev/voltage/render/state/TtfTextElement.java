package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.render.UiPipelines;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class TtfTextElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final GpuTextureView atlas;
   private final GpuSampler sampler;
   private final List<MsdfTextElement.Glyph> glyphs;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public TtfTextElement(
      Matrix3x2fc pose,
      GpuTextureView atlas,
      GpuSampler sampler,
      List<MsdfTextElement.Glyph> glyphs,
      float x0,
      float y0,
      float x1,
      float y1,
      @Nullable ScreenRectangle scissor
   ) {
      this.pose = new Matrix3x2f(pose);
      this.atlas = atlas;
      this.sampler = sampler;
      this.glyphs = glyphs;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      for (MsdfTextElement.Glyph glyph : this.glyphs) {
         this.vertex(consumer, glyph.x0(), glyph.y0(), glyph.u0(), glyph.v0(), glyph.color());
         this.vertex(consumer, glyph.x0(), glyph.y1(), glyph.u0(), glyph.v1(), glyph.color());
         this.vertex(consumer, glyph.x1(), glyph.y1(), glyph.u1(), glyph.v1(), glyph.color());
         this.vertex(consumer, glyph.x1(), glyph.y0(), glyph.u1(), glyph.v0(), glyph.color());
      }
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int argb) {
      consumer.addVertexWith2DPose(this.pose, x, y).setColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF).setUv(u, v).setUv2(0, 0);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.TTF;
   }

   public TextureSetup textureSetup() {
      return TextureSetup.singleTexture(this.atlas, this.sampler);
   }

   @Nullable
   public ScreenRectangle scissorArea() {
      return this.scissor;
   }

   public ScreenRectangle bounds() {
      return this.bounds;
   }
}
