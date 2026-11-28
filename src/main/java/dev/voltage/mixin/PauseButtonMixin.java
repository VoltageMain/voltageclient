package dev.voltage.mixin;

import dev.voltage.gui.PauseButtonStyle;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.SpriteIconButton.CenteredIcon;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.AbstractWidget;

@Mixin(AbstractButton.class)
public abstract class PauseButtonMixin extends AbstractWidget.WithInactiveMessage {
   protected PauseButtonMixin(int x, int y, int width, int height, Component message) {
      super(x, y, width, height, message);
   }
   @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
   private void voltage$drawPauseButton(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      if (!PauseButtonStyle.shouldUseVanillaWidgets()) {
         AbstractButton button = (AbstractButton)(Object)this;
         PauseButtonStyle.Visual visual = PauseButtonStyle.draw(graphics, button);
         if (!(button instanceof CenteredIcon) && button.getMessage() != null) {
            String text = button.getMessage().getString();
            if (text != null && !text.isEmpty()) {
               float size = PauseButtonStyle.fitTextSize(text, 9.5F, visual.width() - 12.0F);
               float textX = visual.x() + (visual.width() - Fonts.MEDIUM.width(text, size)) * 0.5F;
               FontAlign.drawAtMid(Fonts.MEDIUM, visual.renderer(), text, textX, visual.y() + visual.height() * 0.5F, size, visual.textColor());
            }
         }

         ci.cancel();
      }
   }

   @Inject(method = "extractDefaultLabel", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelDefaultLabel(ActiveTextCollector textCollector, CallbackInfo ci) {
      if (!PauseButtonStyle.shouldUseVanillaWidgets()) {
         ci.cancel();
      }
   }
}
