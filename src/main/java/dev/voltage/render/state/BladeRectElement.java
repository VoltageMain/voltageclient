package dev.voltage.render.state;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.gui.ClientSettings;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.UiVertexPacking;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fc;

public final class BladeRectElement implements GuiElementRenderState {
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
   private final float tl;
   private final float tr;
   private final float br;
   private final float bl;
   private final float effectValue;
   private final int topLeft;
   private final int bottomLeft;
   private final int bottomRight;
   private final int topRight;
   private final int effectColor;
   private final boolean shadow;
   private final boolean glassShadow;
   private final boolean circularShadow;
   @Nullable
   private final ScreenRectangle scissor;
   private final ScreenRectangle bounds;

   public BladeRectElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      int topLeft,
      int bottomLeft,
      int bottomRight,
      int topRight,
      float tl,
      float tr,
      float br,
      float bl,
      float borderThickness,
      int borderColor,
      @Nullable ScreenRectangle scissor
   ) {
      this(pose, x0, y0, x1, y1, topLeft, bottomLeft, bottomRight, topRight, tl, tr, br, bl, borderThickness, borderColor, false, false, false, scissor);
   }

   private BladeRectElement(
      Matrix3x2fc pose,
      float x0,
      float y0,
      float x1,
      float y1,
      int topLeft,
      int bottomLeft,
      int bottomRight,
      int topRight,
      float tl,
      float tr,
      float br,
      float bl,
      float effectValue,
      int effectColor,
      boolean shadow,
      boolean glassShadow,
      boolean circularShadow,
      @Nullable ScreenRectangle scissor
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
      this.topLeft = topLeft;
      this.bottomLeft = bottomLeft;
      this.bottomRight = bottomRight;
      this.topRight = topRight;
      this.tl = clampRadius(tl);
      this.tr = clampRadius(tr);
      this.br = clampRadius(br);
      this.bl = clampRadius(bl);
      this.effectValue = effectValue;
      this.effectColor = effectColor;
      this.shadow = shadow;
      this.glassShadow = glassShadow;
      this.circularShadow = circularShadow;
      float spread = shadow ? Math.max(effectValue, 1.0F) : 0.0F;
      this.scissor = scissor;
      this.bounds = ElementBounds.of(pose, x0 - spread, y0 - spread, x1 + spread, y1 + spread, scissor);
   }

   public static BladeRectElement shadow(
      Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float blur, int color, @Nullable ScreenRectangle scissor, boolean glassShadow
   ) {
      return new BladeRectElement(
         pose, x0, y0, x1, y1, 0, 0, 0, 0, radius, radius, radius, radius, Math.max(blur, 1.0F), color, true, glassShadow, false, scissor
      );
   }

   public static BladeRectElement circularShadow(
      Matrix3x2fc pose, float x0, float y0, float x1, float y1, float radius, float blur, int color, @Nullable ScreenRectangle scissor
   ) {
      return new BladeRectElement(pose, x0, y0, x1, y1, 0, 0, 0, 0, radius, radius, radius, radius, Math.max(blur, 1.0F), color, true, false, true, scissor);
   }

   public void buildVertices(VertexConsumer c) {
      if (!ClientSettings.fpsBoost() || !this.shadow && !this.glassShadow) {
         float hw = (this.x1 - this.x0) * 0.5F;
         float hh = (this.y1 - this.y0) * 0.5F;
         float spread = this.shadow ? Math.max(this.effectValue, 1.0F) : 0.0F;
         int mode = this.shadow ? (this.circularShadow ? 2 : 1) : 0;
         float z = UiVertexPacking.packZ(this.effectValue, this.effectColor >>> 24 & 0xFF, mode);
         int sx = UiVertexPacking.packSize(hw * 2.0F);
         int sy = UiVertexPacking.packSize(hh * 2.0F);
         int ptl = UiVertexPacking.packRadius(this.tl);
         int ptr = UiVertexPacking.packRadius(this.tr);
         float pbottom = UiVertexPacking.packDual12(this.br, this.bl);
         float er = UiVertexPacking.snormChannel(this.effectColor >> 16 & 0xFF);
         float eg = UiVertexPacking.snormChannel(this.effectColor >> 8 & 0xFF);
         float eb = UiVertexPacking.snormChannel(this.effectColor & 0xFF);
         this.add(c, this.x0 - spread, this.y0 - spread, -hw - spread, -hh - spread, z, sx, sy, ptl, ptr, pbottom, er, eg, eb, this.topLeft);
         this.add(c, this.x0 - spread, this.y1 + spread, -hw - spread, hh + spread, z, sx, sy, ptl, ptr, pbottom, er, eg, eb, this.bottomLeft);
         this.add(c, this.x1 + spread, this.y1 + spread, hw + spread, hh + spread, z, sx, sy, ptl, ptr, pbottom, er, eg, eb, this.bottomRight);
         this.add(c, this.x1 + spread, this.y0 - spread, hw + spread, -hh - spread, z, sx, sy, ptl, ptr, pbottom, er, eg, eb, this.topRight);
      }
   }

   private void add(
      VertexConsumer c, float x, float y, float lx, float ly, float z, int sx, int sy, int tl, int tr, float bottom, float er, float eg, float eb, int color
   ) {
      c.addVertex(this.m00 * x + this.m10 * y + this.m20, this.m01 * x + this.m11 * y + this.m21, z)
         .setColor(color)
         .setUv(lx, ly)
         .setUv1(sx, sy)
         .setUv2(tl, tr)
         .setNormal(er, eg, eb)
         .setLineWidth(bottom);
   }

   private static float clampRadius(float value) {
      return Math.clamp(value, 0.0F, 255.9375F);
   }

   public RenderPipeline pipeline() {
      return this.glassShadow ? UiPipelines.GLASS_SHADOW : UiPipelines.RECT;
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
