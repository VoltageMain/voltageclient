package dev.voltage.mixin;

import dev.voltage.gui.PauseButtonStyle;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Checkbox;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.AbstractButton;

@Mixin(Checkbox.class)
public abstract class VanillaCheckboxMixin extends AbstractButton {
   protected VanillaCheckboxMixin() {
      super(0, 0, 0, 0, null);
   }
   @Shadow
   private boolean selected;

   @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
   private void voltage$drawCheckbox(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (!PauseButtonStyle.shouldUseVanillaWidgets()) {
         Checkbox checkbox = (Checkbox)(Object)this;
         PauseButtonStyle.Visual visual = PauseButtonStyle.draw(graphics, checkbox);
         float boxSize = Math.min(13.0F, visual.height() - 5.0F);
         float boxX = visual.x() + 4.0F;
         float boxY = visual.y() + (visual.height() - boxSize) * 0.5F;
         int boxColor = this.selected
            ? ColorUtil.lerp(ColorUtil.withAlpha(Theme.ACCENT, 195), Theme.ACCENT, visual.hover())
            : ColorUtil.rgba(225, 227, 238, Math.round(35.0F + visual.hover() * 25.0F));
         visual.renderer().rounded(boxX, boxY, boxSize, boxSize, 3.5F, boxColor);
         visual.renderer()
            .roundedOutline(
               boxX, boxY, boxSize, boxSize, 3.5F, 0.65F, this.selected ? ColorUtil.withAlpha(Theme.ACCENT, 235) : ColorUtil.rgba(225, 227, 238, 80)
            );
         if (this.selected) {
            Matrix3x2fStack pose = visual.renderer().poseStack();
            pose.pushMatrix();
            pose.translate(boxX + 3.0F, boxY + 7.0F);
            pose.rotate(0.72F);
            visual.renderer().rounded(0.0F, 0.0F, 3.8F, 1.5F, 0.75F, -1);
            pose.popMatrix();
            pose.pushMatrix();
            pose.translate(boxX + 5.6F, boxY + 9.4F);
            pose.rotate(-0.86F);
            visual.renderer().rounded(0.0F, 0.0F, 6.2F, 1.5F, 0.75F, -1);
            pose.popMatrix();
         }

         if (checkbox.getMessage() != null) {
            String text = checkbox.getMessage().getString();
            if (text != null && !text.isEmpty()) {
               float size = PauseButtonStyle.fitTextSize(text, 9.0F, visual.width() - boxSize - 16.0F);
               FontAlign.drawAtMid(Fonts.MEDIUM, visual.renderer(), text, boxX + boxSize + 6.0F, visual.y() + visual.height() * 0.5F, size, visual.textColor());
            }
         }

         ci.cancel();
      }
   }
}
