package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Beautifully;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;

@Mixin(Screen.class)
public abstract class ScreenInventoryAnimMixin extends AbstractContainerEventHandler {
   @Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
   private void voltage$skipInventoryDim(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      if (this.voltage$shouldSkipBackgroundDim()) {
         ci.cancel();
      }
   }

   @Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("HEAD"), cancellable = true)
   private void voltage$skipInventoryMenuBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      if (this.voltage$shouldSkipBackgroundDim()) {
         ci.cancel();
      }
   }

   @Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true)
   private void voltage$skipInventoryMenuBackgroundCoords(GuiGraphicsExtractor graphics, int x, int y, int width, int height, CallbackInfo ci) {
      if (this.voltage$shouldSkipBackgroundDim()) {
         ci.cancel();
      }
   }

   private boolean voltage$shouldSkipBackgroundDim() {
      return !(((Object)this) instanceof Screen current)
         ? false
         : current instanceof ChatScreen || current.isInGameUi() || current instanceof AbstractContainerScreen && Beautifully.shouldSkipInventoryDim();
   }
}
