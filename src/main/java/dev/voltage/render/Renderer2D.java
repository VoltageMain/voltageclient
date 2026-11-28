package dev.voltage.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.ClientSettings;
import dev.voltage.render.blur.DualKawaseBlur;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.state.BladeRectElement;
import dev.voltage.render.state.BlurElement;
import dev.voltage.render.state.ImageElement;
import dev.voltage.render.state.OverlayBlurElement;
import dev.voltage.render.state.PlayerHeadElement;
import dev.voltage.render.state.RingArcElement;
import dev.voltage.render.state.RoundedElement;
import dev.voltage.render.state.RoundedImageElement;
import dev.voltage.render.state.TransformedImageElement;
import dev.voltage.render.state.TrueRoundRectElement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix3x2fc;

public final class Renderer2D {
   private static final float BLADE_STRONG_BLUR = 8.0F;
   private static final float[] CORNER_SIGN_X = new float[]{-1.0F, -1.0F, 1.0F, 1.0F};
   private static final float[] CORNER_SIGN_Y = new float[]{-1.0F, 1.0F, 1.0F, -1.0F};
   private static final ThreadLocal<Boolean> WORLD_TEXTURE_RENDER = ThreadLocal.withInitial(() -> false);
   private static final List<ScreenRectangle> FRAME_CONTENT_RECTS = new ArrayList<>();
   private static int unionLeft = Integer.MAX_VALUE;
   private static int unionTop = Integer.MAX_VALUE;
   private static int unionRight = Integer.MIN_VALUE;
   private static int unionBottom = Integer.MIN_VALUE;
   private final GuiGraphicsExtractor extractor;
   private final Deque<ScreenRectangle> scissors = new ArrayDeque<>();
   private final Deque<Boolean> emptyScissors = new ArrayDeque<>();
   private int emptyScissorDepth;
   private final float scale;
   private final boolean uniformCorners;
   private Matrix3x2f cachedScaledPose = null;
   private float lastM00;
   private float lastM01;
   private float lastM10;
   private float lastM11;
   private float lastM20;
   private float lastM21;

   public static void endFrameGlassTracking() {
      FRAME_CONTENT_RECTS.clear();
      unionLeft = Integer.MAX_VALUE;
      unionTop = Integer.MAX_VALUE;
      unionRight = Integer.MIN_VALUE;
      unionBottom = Integer.MIN_VALUE;
   }

   private static boolean screenBackdropPresent() {
      Minecraft mc = Minecraft.getInstance();
      return mc != null && mc.gui != null && mc.gui.screen() != null;
   }

   private static boolean shouldTrackLiveBackdrop(Minecraft mc) {
      if (mc != null && mc.gui != null && mc.gui.screen() != null) {
         Screen screen = mc.gui.screen();
         return screen instanceof ClickGuiScreen || !(screen instanceof ChatScreen) && !screen.isInGameUi();
      } else {
         return false;
      }
   }

   private boolean overlapsLiveContent(float x, float y, float width, float height) {
      Minecraft mcLive = Minecraft.getInstance();
      if (!shouldTrackLiveBackdrop(mcLive)) {
         return false;
      }

      int left = Math.round(x * this.scale);
      int top = Math.round(y * this.scale);
      ScreenRectangle rect = new ScreenRectangle(left, top, Math.max(1, Math.round(width * this.scale)), Math.max(1, Math.round(height * this.scale)));

      for (int i = 0; i < FRAME_CONTENT_RECTS.size(); i++) {
         ScreenRectangle other = FRAME_CONTENT_RECTS.get(i);
         if (other != null && other.intersects(rect)) {
            return true;
         }
      }

      return false;
   }

   public static void beginWorldTextureRender() {
      WORLD_TEXTURE_RENDER.set(true);
   }

   public static void endWorldTextureRender() {
      WORLD_TEXTURE_RENDER.set(false);
   }

   public static boolean isWorldTextureRender() {
      return WORLD_TEXTURE_RENDER.get();
   }

   public Renderer2D(GuiGraphicsExtractor extractor) {
      this(extractor, ClickGuiScreen.SCALE);
   }

   public Renderer2D(GuiGraphicsExtractor extractor, float scale) {
      this(extractor, scale, true);
   }

   public Renderer2D(GuiGraphicsExtractor extractor, float scale, boolean uniformCorners) {
      this.extractor = extractor;
      this.scale = scale;
      this.uniformCorners = uniformCorners;
   }

   public float scale() {
      return this.scale;
   }

   public Matrix3x2fc pose() {
      if (this.scale == 1.0F) {
         return this.extractor.pose();
      }

      Matrix3x2fc current = this.extractor.pose();
      if (this.cachedScaledPose == null
         || this.lastM00 != current.m00()
         || this.lastM01 != current.m01()
         || this.lastM10 != current.m10()
         || this.lastM11 != current.m11()
         || this.lastM20 != current.m20()
         || this.lastM21 != current.m21()) {
         this.lastM00 = current.m00();
         this.lastM01 = current.m01();
         this.lastM10 = current.m10();
         this.lastM11 = current.m11();
         this.lastM20 = current.m20();
         this.lastM21 = current.m21();
         this.cachedScaledPose = new Matrix3x2f(current).scale(this.scale);
      }

      return this.cachedScaledPose;
   }

   public Matrix3x2fStack poseStack() {
      return this.extractor.pose();
   }

   public void submit(GuiElementRenderState element) {
      if (this.emptyScissorDepth == 0) {
         Minecraft mc = Minecraft.getInstance();
         if (shouldTrackLiveBackdrop(mc)) {
            RenderPipeline pipeline = element.pipeline();
            if (pipeline != UiPipelines.SHADOW && pipeline != UiPipelines.GLASS_SHADOW) {
               ScreenRectangle bounds = element.bounds();
               if (bounds != null) {
                  FRAME_CONTENT_RECTS.add(bounds);
                  if (bounds.left() < unionLeft) {
                     unionLeft = bounds.left();
                  }

                  if (bounds.top() < unionTop) {
                     unionTop = bounds.top();
                  }

                  if (bounds.right() > unionRight) {
                     unionRight = bounds.right();
                  }

                  if (bounds.bottom() > unionBottom) {
                     unionBottom = bounds.bottom();
                  }
               }
            }
         }

         this.extractor.guiRenderState.addGuiElement(element);
      }
   }

   @Nullable
   public ScreenRectangle scissor() {
      return this.scissors.peek();
   }

   public void blurBeforeUi() {
   }

   public void pushScissor(float x, float y, float width, float height) {
      int left = Math.round(x * this.scale);
      int top = Math.round(y * this.scale);
      int right = Math.round((x + width) * this.scale);
      int bottom = Math.round((y + height) * this.scale);
      Minecraft minecraft = Minecraft.getInstance();
      int sw = minecraft.getWindow().getGuiScaledWidth();
      int sh = minecraft.getWindow().getGuiScaledHeight();
      left = Math.max(0, Math.min(left, sw));
      top = Math.max(0, Math.min(top, sh));
      right = Math.max(0, Math.min(right, sw));
      bottom = Math.max(0, Math.min(bottom, sh));
      boolean empty = right <= left || bottom <= top;
      ScreenRectangle next = empty ? new ScreenRectangle(0, 0, 1, 1) : new ScreenRectangle(left, top, right - left, bottom - top);
      ScreenRectangle current = this.scissors.peek();
      if (!empty && current != null) {
         ScreenRectangle clipped = next.intersection(current);
         if (clipped != null && clipped.width() > 0 && clipped.height() > 0) {
            next = clipped;
         } else {
            empty = true;
            next = new ScreenRectangle(0, 0, 1, 1);
         }
      }

      this.scissors.push(next);
      this.emptyScissors.push(empty);
      if (empty) {
         this.emptyScissorDepth++;
      }
   }

   public void popScissor() {
      this.scissors.pop();
      if (this.emptyScissors.pop()) {
         this.emptyScissorDepth--;
      }
   }

   public void rect(float x, float y, float width, float height, int color) {
      this.rounded(x, y, width, height, 0.0F, color);
   }

   public void rounded(float x, float y, float width, float height, float radius, int color) {
      this.gradient(x, y, width, height, radius, color, color, color, color);
   }

   public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int color) {
      this.submit(new BladeRectElement(this.pose(), x, y, x + width, y + height, 0, 0, 0, 0, radius, radius, radius, radius, thickness, color, this.scissor()));
   }

   public void superellipseOutline(float x, float y, float width, float height, float radius, float thickness, int color) {
      this.submit(new BladeRectElement(this.pose(), x, y, x + width, y + height, 0, 0, 0, 0, radius, radius, radius, radius, thickness, color, this.scissor()));
   }

   public void rouned(float x, float y, float width, float height, float radius, int fillColor, float borderThickness, int borderColor) {
      this.submit(
         new BladeRectElement(
            this.pose(),
            x,
            y,
            x + width,
            y + height,
            fillColor,
            fillColor,
            fillColor,
            fillColor,
            radius,
            radius,
            radius,
            radius,
            borderThickness,
            borderColor,
            this.scissor()
         )
      );
   }

   public void dottedLine(float x1, float y1, float x2, float y2, float step, float dotRadius, int color) {
      float dx = x2 - x1;
      float dy = y2 - y1;
      float dist = (float)Math.sqrt(dx * dx + dy * dy);
      if (!(dist <= 0.001F)) {
         int count = (int)(dist / step);

         for (int i = 0; i <= count; i++) {
            float t = i * step / dist;
            if (t > 1.0F) {
               break;
            }

            float px = x1 + dx * t;
            float py = y1 + dy * t;
            this.circle(px, py, dotRadius, color);
         }
      }
   }

   public void circle(float cx, float cy, float radius, int color) {
      this.rounded(cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, radius, color);
   }

   public void trueRounded(float x, float y, float width, float height, float radius, int color) {
      this.submit(new TrueRoundRectElement(this.pose(), x, y, x + width, y + height, radius, color, this.scissor()));
   }

   public void trueCircle(float cx, float cy, float radius, int color) {
      this.trueRounded(cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, radius, color);
   }

   public void circleOutline(float cx, float cy, float radius, float thickness, int color) {
      this.roundedOutline(cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, radius, thickness, color);
   }

   public void softRounded(float x, float y, float width, float height, float radius, float softness, int color) {
      this.submit(
         new RoundedElement(this.pose(), x, y, x + width, y + height, radius * this.scale, softness * this.scale, color, color, color, color, this.scissor())
      );
   }

   public void gradient(float x, float y, float width, float height, float radius, int topLeft, int topRight, int bottomRight, int bottomLeft) {
      this.submit(
         new BladeRectElement(
            this.pose(), x, y, x + width, y + height, topLeft, bottomLeft, bottomRight, topRight, radius, radius, radius, radius, 0.0F, 0, this.scissor()
         )
      );
   }

   public void horizontalGradient(float x, float y, float width, float height, float radius, int left, int right) {
      this.gradient(x, y, width, height, radius, left, right, right, left);
   }

   public void verticalGradient(float x, float y, float width, float height, float radius, int top, int bottom) {
      this.gradient(x, y, width, height, radius, top, top, bottom, bottom);
   }

   public void shadow(float x, float y, float width, float height, float radius, float spread, int color) {
      if (!ClientSettings.fpsBoost()) {
         this.submit(BladeRectElement.shadow(this.pose(), x, y, x + width, y + height, radius, spread, color, this.scissor(), false));
      }
   }

   public void circularShadow(float x, float y, float width, float height, float radius, float spread, int color) {
      if (!ClientSettings.fpsBoost()) {
         this.submit(BladeRectElement.circularShadow(this.pose(), x, y, x + width, y + height, radius, spread, color, this.scissor()));
      }
   }

   public void glassShadow(float x, float y, float width, float height, float radius, float spread, int color) {
      if (!ClientSettings.fpsBoost()) {
         this.submit(BladeRectElement.shadow(this.pose(), x, y, x + width, y + height, radius, spread, color, this.scissor(), true));
      }
   }

   public void image(TextureCache.TextureHandle texture, float x, float y, float width, float height, int tint) {
      if (texture == null || texture.view() == null) {
         return;
      }

      this.submit(new ImageElement(this.pose(), texture.view(), texture.sampler(), x, y, x + width, y + height, 0.0F, 0.0F, 1.0F, 1.0F, tint, this.scissor()));
   }

   public void imageRegion(TextureCache.TextureHandle texture, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int tint) {
      if (texture == null || texture.view() == null) {
         return;
      }

      this.submit(new ImageElement(this.pose(), texture.view(), texture.sampler(), x, y, x + width, y + height, u0, v0, u1, v1, tint, this.scissor()));
   }

   /** Картинка с закруглёнными углами; {@code u0..v1} задают видимую часть текстуры. */
   public void roundedImage(
      TextureCache.TextureHandle texture, float x, float y, float width, float height, float u0, float v0, float u1, float v1, float radius, int tint
   ) {
      if (texture == null || texture.view() == null) {
         return;
      }

      this.submit(
         new RoundedImageElement(
            this.pose(), texture.view(), texture.sampler(), x, y, x + width, y + height, radius, u1 - u0, v1 - v0, tint, this.scissor()
         )
      );
   }

   public void image(String assetPath, float x, float y, float width, float height, int tint) {
      TextureCache.TextureHandle texture = TextureCache.get(assetPath);
      this.submit(new ImageElement(this.pose(), texture.view(), texture.sampler(), x, y, x + width, y + height, 0.0F, 0.0F, 1.0F, 1.0F, tint, this.scissor()));
   }

   public void imageNearest(String assetPath, float x, float y, float width, float height, int tint) {
      TextureCache.TextureHandle texture = TextureCache.get(assetPath);
      this.submit(
         new ImageElement(this.pose(), texture.view(), TextureCache.nearestSampler(), x, y, x + width, y + height, 0.0F, 0.0F, 1.0F, 1.0F, tint, this.scissor())
      );
   }

   public void imageNearestRegion(String assetPath, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int tint) {
      TextureCache.TextureHandle texture = TextureCache.get(assetPath);
      this.submit(
         new ImageElement(this.pose(), texture.view(), TextureCache.nearestSampler(), x, y, x + width, y + height, u0, v0, u1, v1, tint, this.scissor())
      );
   }

   public void image(Identifier textureId, float x, float y, float width, float height, int tint) {
      AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(textureId);
      if (texture != null && texture.getTextureView() != null) {
         this.submit(
            new ImageElement(
               this.pose(), texture.getTextureView(), texture.getSampler(), x, y, x + width, y + height, 0.0F, 0.0F, 1.0F, 1.0F, tint, this.scissor()
            )
         );
      }
   }

   public void image3D(String assetPath, float cx, float cy, float size, float yawRad, float pitchRad, int tint) {
      float half = size * 0.5F;
      float cosY = (float)Math.cos(yawRad);
      float sinY = (float)Math.sin(yawRad);
      float cosP = (float)Math.cos(pitchRad);
      float sinP = (float)Math.sin(pitchRad);
      float focal = 200.0F;
      TextureCache.TextureHandle handle = TextureCache.get(assetPath);
      if (handle != null && handle.view() != null) {
         int layerCount = 5;
         float maxDepth = 3.2F;
         float step = maxDepth * 2.0F / (layerCount - 1);
         float startZ = cosY >= 0.0F ? -maxDepth : maxDepth;
         float dirZ = cosY >= 0.0F ? 1.0F : -1.0F;
         float[] outX = new float[4];
         float[] outY = new float[4];

         for (int l = 0; l < layerCount; l++) {
            float lz = startZ + l * step * dirZ;
            boolean isFront = l == layerCount - 1;
            boolean isBack = l == 0;

            for (int i = 0; i < 4; i++) {
               float lx = CORNER_SIGN_X[i] * half;
               float ly = CORNER_SIGN_Y[i] * half;
               float x1 = lx * cosY + lz * sinY;
               float z1 = -lx * sinY + lz * cosY;
               float y1 = ly;
               float y2 = y1 * cosP - z1 * sinP;
               float z2 = y1 * sinP + z1 * cosP;
               float x2 = x1;
               float dist = Math.max(30.0F, focal - z2);
               float factor = focal / dist;
               outX[i] = cx + x2 * factor;
               outY[i] = cy + y2 * factor;
            }

            float layerBrightness;
            if (isFront) {
               layerBrightness = 0.84F + 0.16F * Math.abs(cosY);
            } else if (isBack) {
               layerBrightness = 0.7F + 0.12F * Math.abs(cosY);
            } else {
               layerBrightness = 0.52F + 0.16F * Math.abs(sinY);
            }

            int layerTint = ColorUtil.multiplyAlpha(tint, layerBrightness);
            float u0 = cosY >= 0.0F ? 0.0F : 1.0F;
            float u1 = cosY >= 0.0F ? 1.0F : 0.0F;
            this.submit(
               new TransformedImageElement(
                  this.pose(),
                  handle.view(),
                  TextureCache.nearestSampler(),
                  outX[0],
                  outY[0],
                  outX[1],
                  outY[1],
                  outX[2],
                  outY[2],
                  outX[3],
                  outY[3],
                  u0,
                  0.0F,
                  u1,
                  1.0F,
                  layerTint,
                  this.scissor()
               )
            );
         }
      }
   }

   public void playerHead(Identifier skinTexture, float x, float y, float size, float alpha, float hurtPercent) {
      this.playerHead(skinTexture, x, y, size, 4.0F * this.scale, alpha, hurtPercent);
   }

   public void playerHead(Identifier skinTexture, float x, float y, float size, float radius, float alpha, float hurtPercent) {
      Identifier resolvedTexture = skinTexture;
      if (skinTexture.getPath().startsWith("entity/player/")) {
         resolvedTexture = Identifier.fromNamespaceAndPath(skinTexture.getNamespace(), "textures/" + skinTexture.getPath() + ".png");
      }

      AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(resolvedTexture);
      if (texture != null && texture.getTextureView() != null) {
         this.submit(new PlayerHeadElement(this.pose(), texture.getTextureView(), texture.getSampler(), x, y, size, radius, alpha, hurtPercent, this.scissor()));
      } else {
         this.image("textures/avatar/ava.png", x, y, size, size, (int)(alpha * 255.0F) << 24 | 16777215);
      }
   }

   public void superellipse(float x, float y, float width, float height, float radius, int color) {
      this.submit(new RoundedElement(this.pose(), x, y, x + width, y + height, radius, 4.0F, color, color, color, color, this.scissor()));
   }

   public void superellipseLeft(float x, float y, float width, float height, float radius, int color) {
      this.submit(new RoundedElement(this.pose(), x, y, x + width, y + height, radius, 8.0F, color, color, color, color, this.scissor()));
   }

   public void roundedLeft(float x, float y, float width, float height, float radius, int color) {
      this.superellipseLeft(x, y, width, height, radius, color);
   }

   public void roundedRight(float x, float y, float width, float height, float radius, int color) {
      this.rounded(x, y, width, height, radius, color);
   }

   public void roundedTop(float x, float y, float width, float height, float radius, int color) {
      this.rounded(x, y, width, height, radius, color);
   }

   public void roundedBottom(float x, float y, float width, float height, float radius, int color) {
      this.rounded(x, y, width, height, radius, color);
   }

   public void superellipseBlur(float x, float y, float width, float height, float radius, int color) {
      this.superellipseBlur(false, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void superellipseBlur(float x, float y, float width, float height, float radius, float strength, int color) {
      this.superellipseBlur(false, x, y, width, height, radius, strength, color);
   }

   public void superellipseBlur(boolean liquid, float x, float y, float width, float height, float radius, int color) {
      this.superellipseBlur(liquid, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void superellipseBlur(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(liquid, x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            float effectiveStrength = Math.min(strength, ClientSettings.blurStrength());
            if (!DualKawaseBlur.prepare(effectiveStrength)) {
               this.superellipse(x, y, width, height, radius, glassColor);
            } else {
               GpuTextureView backdrop = DualKawaseBlur.request(effectiveStrength);
               boolean live = !GuiBackdrop.isUnavailable() && this.overlapsLiveContent(x, y, width, height);
               if (live) {
                  GuiBackdrop.requestBlurRadius(effectiveStrength);
               }

               this.submit(
                  new BlurElement(
                     this.pose(),
                     x,
                     y,
                     x + width,
                     y + height,
                     radius,
                     4.0F,
                     effectiveStrength,
                     glassColor,
                     backdrop,
                     TextureCache.linearSampler(),
                     this.scissor(),
                     false,
                     liquid,
                     live
                  )
               );
            }
         }
      }
   }

   public void hudSuperellipseBlur(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(liquid, x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            float effectiveStrength = Math.min(strength, ClientSettings.blurStrength());
            if (!DualKawaseBlur.prepare(effectiveStrength)) {
               this.superellipse(x, y, width, height, radius, glassColor);
            } else {
               GpuTextureView backdrop = DualKawaseBlur.request(effectiveStrength);
               this.submit(
                  new BlurElement(
                     this.pose(),
                     x,
                     y,
                     x + width,
                     y + height,
                     radius,
                     4.0F,
                     effectiveStrength,
                     glassColor,
                     backdrop,
                     TextureCache.linearSampler(),
                     this.scissor(),
                     false,
                     liquid,
                     false
                  )
               );
            }
         }
      }
   }

   public void hudSuperellipseBlur(boolean liquid, float x, float y, float width, float height, float radius, int color) {
      this.hudSuperellipseBlur(liquid, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void blurRect(float x, float y, float width, float height, float radius, int color) {
      this.blurRect(false, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void blurRect(float x, float y, float width, float height, float radius, float strength, int color) {
      this.blurRect(false, x, y, width, height, radius, strength, color);
   }

   public void blurRect(boolean liquid, float x, float y, float width, float height, float radius, int color) {
      this.blurRect(liquid, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void blurRect(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(liquid, x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            float effectiveStrength = Math.min(strength, ClientSettings.blurStrength());
            if (!DualKawaseBlur.prepare(effectiveStrength)) {
               this.superellipse(x, y, width, height, radius, glassColor);
            } else {
               GpuTextureView backdrop = DualKawaseBlur.request(effectiveStrength);
               boolean live = !GuiBackdrop.isUnavailable() && this.overlapsLiveContent(x, y, width, height);
               if (live) {
                  GuiBackdrop.requestBlurRadius(effectiveStrength);
               }

               this.submit(
                  new BlurElement(
                     this.pose(),
                     x,
                     y,
                     x + width,
                     y + height,
                     radius,
                     4.0F,
                     effectiveStrength,
                     glassColor,
                     backdrop,
                     TextureCache.linearSampler(),
                     this.scissor(),
                     false,
                     liquid,
                     live
                  )
               );
            }
         }
      }
   }

   public void liquidBlurRect(float x, float y, float width, float height, float radius, int color) {
      this.blurRect(true, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void liquidBlurRect(float x, float y, float width, float height, float radius, float strength, int color) {
      this.blurRect(true, x, y, width, height, radius, strength, color);
   }

   public void capsuleBlurRect(float x, float y, float width, float height, float radius, int color) {
      this.capsuleBlurRect(false, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void capsuleBlurRect(boolean liquid, float x, float y, float width, float height, float radius, int color) {
      this.capsuleBlurRect(liquid, x, y, width, height, radius, ClientSettings.blurStrength(), color);
   }

   public void capsuleBlurRect(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldCapsuleBlur(liquid, x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.submit(
               new RoundedElement(this.pose(), x, y, x + width, y + height, radius, 0.0F, glassColor, glassColor, glassColor, glassColor, this.scissor())
            );
         } else {
            float effectiveStrength = Math.min(strength, ClientSettings.blurStrength());
            if (!DualKawaseBlur.prepare(effectiveStrength)) {
               this.submit(
                  new RoundedElement(this.pose(), x, y, x + width, y + height, radius, 0.0F, glassColor, glassColor, glassColor, glassColor, this.scissor())
               );
            } else {
               GpuTextureView backdrop = DualKawaseBlur.request(effectiveStrength);
               boolean live = !GuiBackdrop.isUnavailable() && this.overlapsLiveContent(x, y, width, height);
               if (live) {
                  GuiBackdrop.requestBlurRadius(effectiveStrength);
               }

               this.submit(
                  new BlurElement(
                     this.pose(),
                     x,
                     y,
                     x + width,
                     y + height,
                     radius,
                     0.0F,
                     effectiveStrength,
                     glassColor,
                     backdrop,
                     TextureCache.linearSampler(),
                     this.scissor(),
                     false,
                     liquid,
                     live
                  )
               );
            }
         }
      }
   }

   public void blurRectAlways(float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(x, y, width, height, radius, strength, color);
      } else {
         GpuTextureView backdrop = DualKawaseBlur.prepareImmediate(strength);
         this.submit(
            new BlurElement(this.pose(), x, y, x + width, y + height, radius, 4.0F, strength, color, backdrop, TextureCache.linearSampler(), this.scissor())
         );
      }
   }

   public void menuBlurRect(float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            GpuTextureView backdrop = DualKawaseBlur.requestMenuBackdrop(strength);
            this.submit(
               new BlurElement(
                  this.pose(), x, y, x + width, y + height, radius, 4.0F, strength, glassColor, backdrop, TextureCache.linearSampler(), this.scissor()
               )
            );
         }
      }
   }

   public void backgroundBlurRect(String blurredBackground, float x, float y, float width, float height, float radius, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(x, y, width, height, radius, ClientSettings.blurStrength(), color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            TextureCache.TextureHandle backdrop = TextureCache.get(blurredBackground);
            this.submit(
               new BlurElement(this.pose(), x, y, x + width, y + height, radius, 4.0F, 0.0F, glassColor, backdrop.view(), backdrop.sampler(), this.scissor())
            );
         }
      }
   }

   public void backgroundBlurRect(Identifier textureId, float x, float y, float width, float height, float radius, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(x, y, width, height, radius, ClientSettings.blurStrength(), color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         if (ClientSettings.fpsBoost()) {
            this.superellipse(x, y, width, height, radius, glassColor);
         } else {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(textureId);
            if (texture != null && texture.getTextureView() != null) {
               this.submit(
                  new BlurElement(
                     this.pose(), x, y, x + width, y + height, radius, 4.0F, 0.0F, glassColor, texture.getTextureView(), texture.getSampler(), this.scissor()
                  )
               );
            }
         }
      }
   }

   public void overlayBlurRect(float x, float y, float width, float height, float radius, float strength, int color) {
      if (isWorldTextureRender()) {
         this.worldBlur(x, y, width, height, radius, strength, color);
      } else {
         int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
         GpuTextureView overlay = DualKawaseBlur.requestOverlay();
         if (!ClientSettings.fpsBoost() && overlay != null) {
            float effectiveStrength = Math.min(strength, ClientSettings.blurStrength());
            this.submit(
               new OverlayBlurElement(
                  this.pose(), x, y, x + width, y + height, radius, 4.0F, effectiveStrength, glassColor, TextureCache.linearSampler(), this.scissor()
               )
            );
         } else {
            this.blurRect(x, y, width, height, radius, strength, color);
         }
      }
   }

   private void worldBlur(float x, float y, float width, float height, float radius, float strength, int color) {
      this.worldBlur(false, x, y, width, height, radius, strength, color);
   }

   private void worldBlur(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
      if (!ClientSettings.fpsBoost() && DualKawaseBlur.prepare(strength)) {
         this.submit(
            new BlurElement(
               this.pose(),
               x,
               y,
               x + width,
               y + height,
               radius,
               4.0F,
               strength,
               glassColor,
               DualKawaseBlur.request(strength),
               TextureCache.linearSampler(),
               this.scissor(),
               true,
               liquid
            )
         );
      } else {
         this.superellipse(x, y, width, height, radius, glassColor);
      }
   }

   private void worldCapsuleBlur(boolean liquid, float x, float y, float width, float height, float radius, float strength, int color) {
      int glassColor = ColorUtil.multiplyAlpha(color, ClientSettings.glassDensity());
      if (!ClientSettings.fpsBoost() && DualKawaseBlur.prepare(strength)) {
         this.submit(
            new BlurElement(
               this.pose(),
               x,
               y,
               x + width,
               y + height,
               radius,
               0.0F,
               strength,
               glassColor,
               DualKawaseBlur.request(strength),
               TextureCache.linearSampler(),
               this.scissor(),
               true,
               liquid
            )
         );
      } else {
         this.submit(new RoundedElement(this.pose(), x, y, x + width, y + height, radius, 0.0F, glassColor, glassColor, glassColor, glassColor, this.scissor()));
      }
   }

   public GuiGraphicsExtractor extractor() {
      return this.extractor;
   }

   public void ringArc(float cx, float cy, float radius, float thickness, float startAngleDeg, float endAngleDeg, int color) {
      this.submit(new RingArcElement(this.pose(), cx, cy, radius, thickness, startAngleDeg, endAngleDeg, color, this.scissor()));
   }

   public void itemOnly(ItemStack stack, float x, float y, float scale) {
      this.itemOnly(null, stack, x, y, scale);
   }

   public void itemOnly(LivingEntity entity, ItemStack stack, float x, float y, float scale) {
      this.extractor.pose().pushMatrix();
      this.extractor.pose().translate(x, y);
      if (scale != 1.0F) {
         this.extractor.pose().scale(scale);
      }

      if (entity != null) {
         this.extractor.item(entity, stack, 0, 0, entity.getId());
      } else {
         this.extractor.item(stack, 0, 0);
      }

      this.extractor.pose().popMatrix();
   }

   public void item(ItemStack stack, float x, float y, float scale) {
      this.item(null, stack, x, y, scale);
   }

   public void item(LivingEntity entity, ItemStack stack, float x, float y, float scale) {
      this.extractor.pose().pushMatrix();
      this.extractor.pose().translate(x, y);
      if (scale != 1.0F) {
         this.extractor.pose().scale(scale);
      }

      if (entity != null) {
         this.extractor.item(entity, stack, 0, 0, entity.getId());
      } else {
         this.extractor.item(stack, 0, 0);
      }

      this.extractor.itemDecorations(Minecraft.getInstance().font, stack, 0, 0);
      this.extractor.pose().popMatrix();
   }
}
