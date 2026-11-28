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

/**
 * Квадратная картинка с закруглёнными углами.
 * <p>
 * UV0 передаёт локальные координаты квада (0..1), а видимая часть текстуры
 * кодируется в UV2: это позволяет обрезать неквадратные обложки по центру,
 * не заводя отдельный сэмплер и не трогая саму текстуру.
 */
public final class RoundedImageElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final GpuTextureView texture;
   private final GpuSampler sampler;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final float radius;
   private final int crop;
   private final int tint;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public RoundedImageElement(
      Matrix3x2fc pose,
      GpuTextureView texture,
      GpuSampler sampler,
      float x0,
      float y0,
      float x1,
      float y1,
      float radius,
      float spanX,
      float spanY,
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
      this.radius = radius;
      this.crop = packCrop(spanX, spanY);
      this.tint = tint;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(this.pose, x0, y0, x1, y1, scissor);
   }

   private static int packCrop(float spanX, float spanY) {
      if (spanX < 0.999F) {
         return Math.clamp(Math.round(spanX * 1000.0F), 1, 1000);
      } else if (spanY < 0.999F) {
         return 1000 + Math.clamp(Math.round(spanY * 1000.0F), 1, 1000);
      } else {
         return 0;
      }
   }

   public void buildVertices(VertexConsumer consumer) {
      this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F);
      this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F);
      this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F);
      this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F);
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v) {
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      int scaledRadius = Math.max(0, Math.round(this.radius * guiScale * windowScale));
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(this.tint >> 16 & 0xFF, this.tint >> 8 & 0xFF, this.tint & 0xFF, this.tint >>> 24 & 0xFF)
         .setUv(u, v)
         .setUv2(scaledRadius, this.crop);
   }

   public RenderPipeline pipeline() {
      return UiPipelines.ROUNDED_TEXTURE;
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
