package dev.voltage.render.font.ttf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.state.MsdfTextElement;
import dev.voltage.render.state.TtfTextElement;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.DynamicTexture;

public final class TtfFontRenderer implements FontRenderer {
   private static final int ATLAS_WIDTH = 2048;
   private static final int PADDING = 2;
   private final String resourcePath;
   private final String key;
   private final float baseSize;
   private final Map<Integer, TtfFontRenderer.Glyph> glyphs = new HashMap<>();
   private boolean baked;
   private GpuTextureView atlas;
   private GpuSampler sampler;
   private float ascent;
   private float lineHeight;
   private float spaceAdvance;

   public TtfFontRenderer(String resourcePath, String key, float baseSize) {
      this.resourcePath = resourcePath;
      this.key = key;
      this.baseSize = baseSize;
   }

   @Override
   public float draw(Renderer2D renderer, CharSequence text, float x, float y, float size, int color) {
      return this.build(renderer, text, x, y, size, color, color, false);
   }

   @Override
   public float drawGradient(Renderer2D renderer, CharSequence text, float x, float y, float size, int left, int right) {
      return this.build(renderer, text, x, y, size, left, right, true);
   }

   @Override
   public float drawCentered(Renderer2D renderer, CharSequence text, float centerX, float y, float size, int color) {
      return this.draw(renderer, text, centerX - this.width(text, size) * 0.5F, y, size, color);
   }

   private float build(Renderer2D renderer, CharSequence text, float x, float y, float size, int left, int right, boolean gradient) {
      this.ensureBaked();
      if (this.atlas == null) {
         return 0.0F;
      }

      float scale = size / this.baseSize;
      float baseline = y + this.ascent * scale;
      float startX = x;
      float total = this.width(text, size);
      float pen = startX;
      List<MsdfTextElement.Glyph> quads = new ArrayList<>();
      int i = 0;

      while (i < text.length()) {
         int cp = Character.codePointAt(text, i);
         i += Character.charCount(cp);
         TtfFontRenderer.Glyph glyph = this.glyphs.get(cp);
         if (glyph == null) {
            glyph = this.glyphs.get(63);
         }

         if (glyph == null) {
            pen += this.spaceAdvance * scale;
         } else {
            if (glyph.width() > 0.0F) {
               float glyphX = pen + glyph.bearingX() * scale;
               float glyphY = baseline + glyph.bearingY() * scale;
               float glyphW = glyph.width() * scale;
               float glyphH = glyph.height() * scale;
               float gx1 = glyphX + glyphW;
               float gy1 = glyphY + glyphH;
               int color = gradient ? ColorUtil.lerp(left, right, total <= 0.0F ? 0.0F : (pen - startX) / total) : left;
               quads.add(new MsdfTextElement.Glyph(glyphX, glyphY, gx1, gy1, glyph.u0(), glyph.v0(), glyph.u1(), glyph.v1(), color));
            }

            pen += glyph.advance() * scale;
         }
      }

      renderer.submit(new TtfTextElement(renderer.pose(), this.atlas, this.sampler, quads, x, y, pen, y + this.lineHeight * scale, renderer.scissor()));
      return pen - startX;
   }

   @Override
   public float width(CharSequence text, float size) {
      this.ensureBaked();
      float scale = size / this.baseSize;
      float width = 0.0F;
      int i = 0;

      while (i < text.length()) {
         int cp = Character.codePointAt(text, i);
         i += Character.charCount(cp);
         TtfFontRenderer.Glyph glyph = this.glyphs.get(cp);
         width += (glyph == null ? this.spaceAdvance : glyph.advance()) * scale;
      }

      return width;
   }

   @Override
   public float lineHeight(float size) {
      this.ensureBaked();
      return this.lineHeight * (size / this.baseSize);
   }

   @Override
   public float ascent(float size) {
      this.ensureBaked();
      return this.ascent * (size / this.baseSize);
   }

   private void ensureBaked() {
      if (!this.baked) {
         this.baked = true;

         try {
            this.bake();
         } catch (Exception exception) {
            Voltage.LOGGER.error("Font bake failed: {}", this.resourcePath, exception);
         }
      }
   }

   private void bake() throws Exception {
      Font font;
      try (InputStream stream = TtfFontRenderer.class.getResourceAsStream("/assets/voltage/" + this.resourcePath)) {
         if (stream == null) {
            throw new IllegalStateException("Missing font: " + this.resourcePath);
         }

         font = Font.createFont(0, stream).deriveFont(this.baseSize);
      }

      FontRenderContext context = new FontRenderContext(null, true, true);
      List<int[]> ranges = List.of(
         new int[]{32, 126}, new int[]{160, 255}, new int[]{1024, 1279}, new int[]{8208, 8231}, new int[]{8592, 8601}, new int[]{127744, 129791}
      );
      List<TtfFontRenderer.Pending> pending = new ArrayList<>();
      int penX = 2;
      int penY = 2;
      int rowHeight = 0;

      for (int[] range : ranges) {
         for (int cp = range[0]; cp <= range[1]; cp++) {
            if (font.canDisplay(cp)) {
               GlyphVector vector = font.createGlyphVector(context, new String(Character.toChars(cp)));
               Rectangle bounds = vector.getPixelBounds(context, 0.0F, 0.0F);
               float advance = vector.getGlyphMetrics(0).getAdvanceX();
               if (cp == 32) {
                  this.spaceAdvance = advance;
               }

               if (bounds.width > 0 && bounds.height > 0) {
                  if (penX + bounds.width + 2 > 2048) {
                     penX = 2;
                     penY += rowHeight + 2;
                     rowHeight = 0;
                  }

                  pending.add(new TtfFontRenderer.Pending(cp, vector, bounds, advance, penX, penY));
                  penX += bounds.width + 2;
                  rowHeight = Math.max(rowHeight, bounds.height);
               } else {
                  this.glyphs.put(cp, new TtfFontRenderer.Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, advance));
               }
            }
         }
      }

      int atlasHeight = Math.max(64, penY + rowHeight + 2);
      BufferedImage image = new BufferedImage(2048, atlasHeight, 2);
      Graphics2D graphics = image.createGraphics();
      graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      graphics.setColor(Color.WHITE);
      graphics.setFont(font);

      for (TtfFontRenderer.Pending item : pending) {
         float baseX = item.x() - item.bounds().x;
         float baseY = item.y() - item.bounds().y;
         graphics.drawGlyphVector(item.vector(), baseX, baseY);
         this.glyphs
            .put(
               item.codePoint(),
               new TtfFontRenderer.Glyph(
                  item.x() / 2048.0F,
                  (float)item.y() / atlasHeight,
                  (item.x() + item.bounds().width) / 2048.0F,
                  (float)(item.y() + item.bounds().height) / atlasHeight,
                  item.bounds().width,
                  item.bounds().height,
                  item.bounds().x,
                  item.bounds().y,
                  item.advance()
               )
            );
      }

      graphics.dispose();
      LineMetrics metrics = font.getLineMetrics("Hg", context);
      this.ascent = metrics.getAscent();
      this.lineHeight = metrics.getHeight();
      if (this.spaceAdvance <= 0.0F) {
         this.spaceAdvance = this.baseSize * 0.32F;
      }

      int[] pixels = image.getRGB(0, 0, 2048, atlasHeight, null, 0, 2048);

      for (int i = 0; i < pixels.length; i++) {
         pixels[i] = pixels[i] & 0xFF000000 | 16777215;
      }

      image.setRGB(0, 0, 2048, atlasHeight, pixels, 0, 2048);
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      ImageIO.write(image, "png", output);
      NativeImage nativeImage = NativeImage.read(output.toByteArray());
      DynamicTexture texture = new DynamicTexture(() -> "voltage/font/" + this.key, nativeImage);
      this.atlas = texture.getTextureView();
      this.sampler = TextureCache.linearSampler();
   }

   private record Glyph(
      float u0,
      float v0,
      float u1,
      float v1,
      float width,
      float height,
      float bearingX,
      float bearingY,
      float advance
   ) {
      private Glyph {
      }
   }

   private record Pending(
      int codePoint,
      GlyphVector vector,
      Rectangle bounds,
      float advance,
      int x,
      int y
   ) {
      private Pending {
      }
   }
}
