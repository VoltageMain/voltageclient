package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.gui.ClientSettings;
import dev.voltage.render.UiPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class ShadowElement implements GuiElementRenderState {
   private final Matrix3x2fc pose;
   private final float x0;
   private final float y0;
   private final float x1;
   private final float y1;
   private final int radius;
   private final int spread;
   private final int color;
   private final boolean glassShadow;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public ShadowElement(Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float spread, int color, @Nullable ScreenRectangle scissor) {
      this(pose, x0, y0, x1, y1, radius, spread, color, scissor, false);
   }

   public ShadowElement(
      Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float spread, int color, @Nullable ScreenRectangle scissor, boolean glassShadow
   ) {
      this.pose = new Matrix3x2f(pose);
      this.x0 = x0 - spread;
      this.y0 = y0 - spread;
      this.x1 = x1 + spread;
      this.y1 = y1 + spread;
      float windowScale = Minecraft.getInstance().getWindow().getGuiScale();
      float guiScale = (float)Math.sqrt(this.pose.m00() * this.pose.m00() + this.pose.m01() * this.pose.m01());
      this.radius = Math.max(0, Math.round(radius * guiScale * windowScale));
      this.spread = Math.max(0, Math.round(spread * guiScale * windowScale));
      this.color = color;
      this.scissor = scissor;
      this.glassShadow = glassShadow;
      this.bounds = ElementBounds.of(this.pose, this.x0, this.y0, this.x1, this.y1, scissor);
   }

   public void buildVertices(VertexConsumer consumer) {
      if (!ClientSettings.fpsBoost()) {
         this.vertex(consumer, this.x0, this.y0, 0.0F, 0.0F);
         this.vertex(consumer, this.x0, this.y1, 0.0F, 1.0F);
         this.vertex(consumer, this.x1, this.y1, 1.0F, 1.0F);
         this.vertex(consumer, this.x1, this.y0, 1.0F, 0.0F);
      }
   }

   private void vertex(VertexConsumer consumer, float x, float y, float u, float v) {
      consumer.addVertexWith2DPose(this.pose, x, y)
         .setColor(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, this.color >>> 24 & 0xFF)
         .setUv(u, v)
         .setUv2(this.radius, this.spread);
   }

   public RenderPipeline pipeline() {
      return this.glassShadow ? UiPipelines.GLASS_SHADOW : UiPipelines.SHADOW;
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
