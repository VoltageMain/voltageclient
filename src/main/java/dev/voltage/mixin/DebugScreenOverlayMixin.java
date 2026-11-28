package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Beautifully;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin extends Object {
   @Unique
   private final Animation voltage$debugAnim = new Animation(0.0F);
   @Unique
   private boolean voltage$debugWasVisible;
   @Unique
   private boolean voltage$pushed;

   @Shadow
   public abstract boolean showDebugScreen();

   @Inject(method = "extractRenderState", at = @At("HEAD"))
   private void voltage$beginDebugAnim(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      this.voltage$pushed = false;
      if (Beautifully.shouldAnimateF3() && graphics != null) {
         boolean visible = this.showDebugScreen();
         if (visible && !this.voltage$debugWasVisible) {
            this.voltage$debugAnim.set(0.0F);
         }

         this.voltage$debugAnim.approach(visible ? 1.0F : 0.0F, visible ? 10.0F : 12.0F);
         this.voltage$debugWasVisible = visible;
         float raw = Easing.clamp01(this.voltage$debugAnim.value());
         if (visible && !(raw >= 0.995F)) {
            float progress = Easing.outExpo(raw);
            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            float scale = Beautifully.shouldSoftText() ? 0.92F + progress * 0.08F : 0.97F + progress * 0.03F;
            float yOffset = 10.0F * (1.0F - progress);
            float xNudge = -8.0F * (1.0F - progress);
            pose.translate(xNudge, yOffset);
            pose.scale(scale, scale);
            this.voltage$pushed = true;
         }
      } else {
         this.voltage$debugAnim.set(this.showDebugScreen() ? 1.0F : 0.0F);
         this.voltage$debugWasVisible = this.showDebugScreen();
      }
   }

   @Inject(method = "extractRenderState", at = @At("RETURN"))
   private void voltage$endDebugAnim(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      if (this.voltage$pushed && graphics != null) {
         graphics.pose().popMatrix();
         this.voltage$pushed = false;
      }
   }
}
