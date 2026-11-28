package dev.voltage.mixin;

import dev.voltage.gui.PauseButtonStyle;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button.Plain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.Button;

@Mixin(Plain.class)
public abstract class PauseButtonLabelMixin extends Button {
   protected PauseButtonLabelMixin() {
      super(0, 0, 0, 0, null, null, null);
   }
   @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
   private void voltage$drawCustomLabel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (!PauseButtonStyle.shouldUseVanillaWidgets()) {
         AbstractButton button = (AbstractButton)this;
         PauseButtonStyle.Visual visual = PauseButtonStyle.draw(graphics, button);
         if (button.getMessage() != null) {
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
}
