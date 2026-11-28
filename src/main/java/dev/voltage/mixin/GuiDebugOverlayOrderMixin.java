package dev.voltage.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Gui.class)
public abstract class GuiDebugOverlayOrderMixin extends Object {
   @Redirect(
      method = "extractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/Hud;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"
      )
   )
   private void voltage$extractHudAndDeferredSubtitles(Hud hud, GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
      hud.extractRenderState(graphics, deltaTracker);
      hud.extractDeferredSubtitles();
   }

   @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractDeferredSubtitles()V"))
   private void voltage$skipDuplicateDeferredSubtitles(Hud hud) {
   }
}
