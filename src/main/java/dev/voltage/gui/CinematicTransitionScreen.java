package dev.voltage.gui;

import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CinematicTransitionScreen extends Screen {
   private static final long DURATION_MS = 520L;
   private final Screen source;
   private final Screen destination;
   private final long started = System.currentTimeMillis();

   public CinematicTransitionScreen(Screen source, Screen destination) {
      super(Component.literal("Cinematic transition"));
      this.source = source;
      this.destination = destination;
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      float timeline = Math.min(1.0F, (float)(System.currentTimeMillis() - this.started) / 520.0F);
      boolean revealDestination = timeline >= 0.5F;
      if (revealDestination) {
         if (this.destination != null) {
            this.destination.extractRenderState(graphics, mouseX, mouseY, partialTick);
         }
      } else if (this.source != null) {
         this.source.extractRenderState(graphics, mouseX, mouseY, partialTick);
      }

      float halfProgress = revealDestination ? (1.0F - timeline) * 2.0F : timeline * 2.0F;
      float progress = halfProgress * halfProgress * (3.0F - 2.0F * halfProgress);
      new Renderer2D(graphics, 1.0F).rect(0.0F, 0.0F, this.width, this.height, ColorUtil.rgba(0, 0, 0, Math.round(255.0F * progress)));
      if (timeline >= 1.0F) {
         Minecraft.getInstance().gui.setScreen(this.destination);
      }
   }
}
