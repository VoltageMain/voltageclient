package dev.voltage.mixin;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.voltage.gui.PauseButtonStyle;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.AbstractWidget;

@Mixin(AbstractSliderButton.class)
public abstract class VanillaSliderMixin extends AbstractWidget.WithInactiveMessage {
   protected VanillaSliderMixin() {
      super(0, 0, 0, 0, null);
   }
   @Shadow
   protected double value;

   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
   private void voltage$drawSlider(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (!PauseButtonStyle.shouldUseVanillaWidgets()) {
         AbstractSliderButton slider = (AbstractSliderButton)(Object)this;
         PauseButtonStyle.Visual visual = PauseButtonStyle.draw(graphics, slider);
         float handleW = 6.0F;
         float handleH = Math.max(10.0F, visual.height() - 5.0F);
         float handleX = visual.x() + 2.0F + (float)this.value * Math.max(0.0F, visual.width() - handleW - 4.0F);
         float handleY = visual.y() + (visual.height() - handleH) * 0.5F;
         visual.renderer().shadow(handleX, handleY, handleW, handleH, 3.0F, 3.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.25F + visual.hover() * 0.18F));
         visual.renderer().rounded(handleX, handleY, handleW, handleH, 3.0F, ColorUtil.lerp(ColorUtil.rgba(192, 195, 207, 215), Theme.ACCENT, visual.hover()));
         if (slider.getMessage() != null) {
            String text = slider.getMessage().getString();
            if (text != null && !text.isEmpty()) {
               float size = PauseButtonStyle.fitTextSize(text, 9.5F, visual.width() - 18.0F);
               float textX = visual.x() + (visual.width() - Fonts.MEDIUM.width(text, size)) * 0.5F;
               FontAlign.drawAtMid(Fonts.MEDIUM, visual.renderer(), text, textX, visual.y() + visual.height() * 0.5F, size, visual.textColor());
            }
         }

         if (slider.isHovered()) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
         }

         ci.cancel();
      }
   }
}
