package dev.voltage.render.font.msdf;

import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.state.MsdfTextElement;
import java.util.ArrayList;
import java.util.List;

public final class MsdfFontRenderer implements FontRenderer {
   private final MsdfFont[] fonts;

   public MsdfFontRenderer(MsdfFont font) {
      this(new MsdfFont[]{font});
   }

   public MsdfFontRenderer(MsdfFont... fonts) {
      if (fonts != null && fonts.length != 0) {
         this.fonts = fonts;
      } else {
         throw new IllegalArgumentException("At least one MsdfFont required");
      }
   }

   public MsdfFont primary() {
      return this.fonts[0];
   }

   public boolean hasGlyph(int codePoint) {
      return this.resolve(codePoint) != null;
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
      if (text != null && text.length() != 0 && !(size <= 0.0F)) {
         this.ensureAllLoaded();
         MsdfFont primary = this.fonts[0];
         float baseline = y + primary.ascender() * size;
         float total = this.width(text, size);
         float pen = x;
         MsdfFont batchFont = null;
         List<MsdfTextElement.Glyph> batch = new ArrayList<>();
         float batchStartX = pen;
         int i = 0;

         while (i < text.length()) {
            int cp = Character.codePointAt(text, i);
            i += Character.charCount(cp);
            MsdfFontRenderer.Resolved resolved = this.resolve(cp);
            if (resolved == null) {
               pen += size * 0.35F;
            } else {
               MsdfFont.Glyph glyph = resolved.glyph;
               MsdfFont atlasFont = resolved.font;
               if (!glyph.drawable()) {
                  this.flush(renderer, batchFont, batch, batchStartX, y, pen, size, primary);
                  batchFont = null;
                  pen += glyph.advance() * size;
               } else {
                  if (batchFont != null && batchFont != atlasFont) {
                     this.flush(renderer, batchFont, batch, batchStartX, y, pen, size, primary);
                     batchFont = null;
                  }

                  if (batchFont == null) {
                     batchFont = atlasFont;
                     batchStartX = pen;
                  }

                  float gx0 = pen + glyph.planeLeft() * size;
                  float gx1 = pen + glyph.planeRight() * size;
                  float gy0 = baseline - glyph.planeTop() * size;
                  float gy1 = baseline - glyph.planeBottom() * size;
                  float u0 = glyph.atlasLeft() / atlasFont.atlasWidth();
                  float u1 = glyph.atlasRight() / atlasFont.atlasWidth();
                  float v0 = 1.0F - glyph.atlasTop() / atlasFont.atlasHeight();
                  float v1 = 1.0F - glyph.atlasBottom() / atlasFont.atlasHeight();
                  int color = gradient ? ColorUtil.lerp(left, right, total <= 0.0F ? 0.0F : (pen - x) / total) : left;
                  batch.add(new MsdfTextElement.Glyph(gx0, gy0, gx1, gy1, u0, v0, u1, v1, color));
                  pen += glyph.advance() * size;
               }
            }
         }

         this.flush(renderer, batchFont, batch, batchStartX, y, pen, size, primary);
         return pen - x;
      } else {
         return 0.0F;
      }
   }

   private void flush(
      Renderer2D renderer, MsdfFont batchFont, List<MsdfTextElement.Glyph> batch, float batchStartX, float y, float pen, float size, MsdfFont primary
   ) {
      if (batchFont != null && !batch.isEmpty()) {
         renderer.submit(
            new MsdfTextElement(
               renderer.pose(),
               batchFont.atlas(),
               batchFont.sampler(),
               batchFont.distanceRange(),
               new ArrayList<>(batch),
               batchStartX,
               y,
               pen,
               y + primary.lineHeight() * size,
               renderer.scissor()
            )
         );
         batch.clear();
      }
   }

   private MsdfFontRenderer.Resolved resolve(int codePoint) {
      for (MsdfFont font : this.fonts) {
         font.ensureLoaded();
         MsdfFont.Glyph glyph = font.glyph(codePoint);
         if (glyph != null) {
            return new MsdfFontRenderer.Resolved(font, glyph);
         }
      }

      return null;
   }

   private void ensureAllLoaded() {
      for (MsdfFont font : this.fonts) {
         font.ensureLoaded();
      }
   }

   @Override
   public float width(CharSequence text, float size) {
      if (text != null && text.length() != 0 && !(size <= 0.0F)) {
         this.ensureAllLoaded();
         float total = 0.0F;
         int i = 0;

         while (i < text.length()) {
            int cp = Character.codePointAt(text, i);
            i += Character.charCount(cp);
            MsdfFontRenderer.Resolved resolved = this.resolve(cp);
            if (resolved != null) {
               total += resolved.glyph.advance() * size;
            } else {
               total += size * 0.35F;
            }
         }

         return total;
      } else {
         return 0.0F;
      }
   }

   @Override
   public float lineHeight(float size) {
      this.fonts[0].ensureLoaded();
      return this.fonts[0].lineHeight() * size;
   }

   @Override
   public float ascent(float size) {
      this.fonts[0].ensureLoaded();
      return this.fonts[0].ascender() * size;
   }

   private record Resolved(MsdfFont font, MsdfFont.Glyph glyph) {
      private Resolved {
      }
   }
}
