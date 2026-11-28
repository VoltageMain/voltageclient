package dev.voltage.render.font;

import dev.voltage.render.Renderer2D;

public final class FontAlign {
   public static final float TEXT_INTER = 0.42F;
   public static final float TEXT_SF = 0.36F;
   public static final float TEXT = 0.42F;
   public static final float ICON = 0.44F;
   public static final float VOLTAGE_ICON = 0.31F;
   public static final float LOGO = 0.29F;

   private FontAlign() {
   }

   public static float top(FontRenderer font, float size, float midY, float centerEm) {
      return midY + centerEm * size - font.ascent(size);
   }

   public static float top(FontRenderer font, float size, float midY) {
      return top(font, size, midY, centerEmFor(font));
   }

   public static float topInBox(FontRenderer font, float size, float boxY, float boxH, float centerEm) {
      return top(font, size, boxY + boxH * 0.5F, centerEm);
   }

   public static float topInBox(FontRenderer font, float size, float boxY, float boxH) {
      return topInBox(font, size, boxY, boxH, centerEmFor(font));
   }

   public static float matchBaseline(FontRenderer textFont, float textTop, float textSize, FontRenderer otherFont, float otherSize) {
      return textTop + textFont.ascent(textSize) - otherFont.ascent(otherSize);
   }

   public static float drawAtMid(FontRenderer font, Renderer2D renderer, CharSequence text, float x, float midY, float size, int color, float centerEm) {
      return font.draw(renderer, text, x, top(font, size, midY, centerEm), size, color);
   }

   public static float drawAtMid(FontRenderer font, Renderer2D renderer, CharSequence text, float x, float midY, float size, int color) {
      return drawAtMid(font, renderer, text, x, midY, size, color, centerEmFor(font));
   }

   public static float drawInBox(FontRenderer font, Renderer2D renderer, CharSequence text, float x, float boxY, float boxH, float size, int color) {
      return drawAtMid(font, renderer, text, x, boxY + boxH * 0.5F, size, color);
   }

   public static float centerEmFor(FontRenderer font) {
      if (font == null) {
         return 0.42F;
      } else if (font == Fonts.LOGO) {
         return 0.29F;
      } else if (font == Fonts.VOLTAGE_ICONS) {
         return 0.31F;
      } else if (font == Fonts.ICON
         || font == Fonts.ICON_NEW
         || font == Fonts.PRISMA_ICON
         || font == Fonts.DO
         || font == Fonts.DO2
         || font == Fonts.MAIN_MENU_ICONS
         || font == Fonts.WEXSIDE_MENU_ICONS
         || font == Fonts.POTION_ICON
         || font == Fonts.HUD_ICONS
         || font == Fonts.HEART_ICON
         || font == Fonts.ICON1) {
         return 0.44F;
      } else {
         return font != Fonts.SF_SEMIBOLD && font != Fonts.SF_BOLD && font != Fonts.MSDF && font != Fonts.SUISSE ? 0.42F : 0.36F;
      }
   }
}
