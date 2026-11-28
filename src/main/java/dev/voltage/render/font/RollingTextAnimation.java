package dev.voltage.render.font;

import dev.voltage.render.Renderer2D;
import net.minecraft.util.Mth;

public class RollingTextAnimation {
   private String previousText;
   private String currentText;
   private long changedAtNs;
   private final float durationSeconds;

   public RollingTextAnimation(float durationSeconds) {
      this.durationSeconds = durationSeconds;
   }

   public void update(String newText) {
      if (this.currentText == null) {
         this.previousText = newText;
         this.currentText = newText;
      } else {
         if (!newText.equals(this.currentText)) {
            this.previousText = this.currentText;
            this.currentText = newText;
            this.changedAtNs = System.nanoTime();
         }
      }
   }

   public String getCurrentText() {
      return this.currentText != null ? this.currentText : "";
   }

   public String getPreviousText() {
      return this.previousText != null ? this.previousText : "";
   }

   public float getProgress() {
      if (this.changedAtNs == 0L) {
         return 1.0F;
      }

      float elapsed = (float)(System.nanoTime() - this.changedAtNs) / 1.0E9F;
      float p = Mth.clamp(elapsed / this.durationSeconds, 0.0F, 1.0F);
      if (p >= 1.0F) {
         this.previousText = this.currentText;
      }

      return p;
   }

   public float getWidth(FontRenderer font, String text, float size) {
      this.update(text);
      float p = this.getProgress();
      float currentW = font.width(this.getCurrentText(), size);
      if (p >= 1.0F) {
         return currentW;
      }

      float prevW = font.width(this.getPreviousText(), size);
      return Math.max(prevW, currentW);
   }

   public float renderLeft(FontRenderer font, Renderer2D renderer, String text, float x, float top, float size, int color) {
      this.update(text);
      float progress = this.getProgress();
      String from = this.getPreviousText();
      String to = this.getCurrentText();
      float eased = progress * progress * (3.0F - 2.0F * progress);
      float lineHeight = font.lineHeight(size) > 0.0F ? font.lineHeight(size) : size + 2.0F;
      float clipWidth = this.getWidth(font, text, size) + 2.0F;
      renderer.pushScissor(x - 0.5F, top - 0.5F, clipWidth, lineHeight + 1.0F);
      if (from.length() == to.length() && !from.isEmpty()) {
         float cursorX = x;

         for (int i = 0; i < to.length(); i++) {
            String oldDigit = String.valueOf(from.charAt(i));
            String newDigit = String.valueOf(to.charAt(i));
            float digitWidth = font.width(newDigit, size);
            if (oldDigit.equals(newDigit)) {
               font.draw(renderer, newDigit, cursorX, top, size, color);
            } else {
               font.draw(renderer, oldDigit, cursorX, top - lineHeight * eased, size, color);
               font.draw(renderer, newDigit, cursorX, top + lineHeight * (1.0F - eased), size, color);
            }

            cursorX += digitWidth;
         }
      } else {
         font.draw(renderer, from, x, top - lineHeight * eased, size, color);
         font.draw(renderer, to, x, top + lineHeight * (1.0F - eased), size, color);
      }

      renderer.popScissor();
      return clipWidth - 2.0F;
   }

   public void renderCentered(FontRenderer font, Renderer2D renderer, String text, float centerX, float top, float size, int color) {
      this.update(text);
      float progress = this.getProgress();
      String from = this.getPreviousText();
      String to = this.getCurrentText();
      float eased = progress * progress * (3.0F - 2.0F * progress);
      float lineHeight = font.lineHeight(size) > 0.0F ? font.lineHeight(size) : size + 2.0F;
      float clipWidth = this.getWidth(font, text, size) + 2.0F;
      float clipX = centerX - clipWidth * 0.5F;
      renderer.pushScissor(clipX, top - 0.5F, clipWidth, lineHeight + 1.0F);
      if (from.length() == to.length() && !from.isEmpty()) {
         float startX = centerX - font.width(to, size) * 0.5F;

         for (int i = 0; i < to.length(); i++) {
            String oldDigit = String.valueOf(from.charAt(i));
            String newDigit = String.valueOf(to.charAt(i));
            float digitWidth = font.width(newDigit, size);
            if (oldDigit.equals(newDigit)) {
               font.draw(renderer, newDigit, startX, top, size, color);
            } else {
               font.draw(renderer, oldDigit, startX, top - lineHeight * eased, size, color);
               font.draw(renderer, newDigit, startX, top + lineHeight * (1.0F - eased), size, color);
            }

            startX += digitWidth;
         }
      } else {
         font.drawCentered(renderer, from, centerX, top - lineHeight * eased, size, color);
         font.drawCentered(renderer, to, centerX, top + lineHeight * (1.0F - eased), size, color);
      }

      renderer.popScissor();
   }
}
