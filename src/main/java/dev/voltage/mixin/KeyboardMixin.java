package dev.voltage.mixin;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.AutoCollector;
import dev.voltage.modules.impl.render.AfkCamera;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardMixin extends Object {
   @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), cancellable = true)
   private void onKeyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gui != null && mc.gui.screen() == null) {
         int key = event.key();
         if (action == 1 && AfkCamera.INSTANCE != null) {
            AfkCamera.INSTANCE.markActivity();
         }

         if (action == 1) {
            for (Module module : ClientCore.INSTANCE.modules().modules()) {
               if (module.bind() == key) {
                  module.toggle();
               }

               if (module.isEnabled()) {
                  module.onKeyPress(key);
               } else if (module instanceof AutoCollector collector) {
                  collector.onKeyPress(key);
               }
            }
         }
      }
   }
}
