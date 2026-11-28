package dev.voltage.gui.hud;

import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class FpsOverlay implements HudElement {
   private final Animation pulse = new Animation(1.0F);
   private final Animation appear = new Animation(0.0F);
   private int lastFps = 0;
   private boolean firstFrame = true;

   public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
      int fps = Minecraft.getInstance().getFps();
      if (fps != this.lastFps && !this.firstFrame) {
         this.pulse.set(1.18F);
      }

      this.firstFrame = false;
      this.lastFps = fps;
      float scale = Easing.outExpo(this.pulse.update(1.0F, 14.0F));
      float reveal = Easing.outBack(this.appear.update(1.0F, 8.5F));
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      String label = "FPS: ";
      String value = String.valueOf(fps);
      float labelSize = 14.0F;
      float valueSize = labelSize * scale;
      float x = 10.0F + (1.0F - Math.min(1.0F, reveal)) * 22.0F;
      float y = 10.0F;
      float labelWidth = Fonts.MEDIUM.width(label, labelSize);
      float midY = y + Fonts.MEDIUM.ascent(labelSize) * 0.5F;
      int color = 16777215 | Math.round(Math.min(1.0F, reveal) * 255.0F) << 24;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, label, x, midY, labelSize, color);
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, value, x + labelWidth + 2.0F, midY, valueSize, color);
   }
}
