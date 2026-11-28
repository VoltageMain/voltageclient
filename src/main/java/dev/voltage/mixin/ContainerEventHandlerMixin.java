package dev.voltage.mixin;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.impl.render.ViewModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ContainerEventHandler.class)
public interface ContainerEventHandlerMixin {
   @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
   private void voltage$editViewModel(MouseButtonEvent event, double dragX, double dragY, CallbackInfoReturnable<Boolean> cir) {
      if (this instanceof ChatScreen && controlHeld()) {
         ViewModel viewModel = ViewModel.INSTANCE;
         if (viewModel != null && viewModel.shouldApplyOffsets()) {
            if (event.button() == 0) {
               viewModel.editFromChatDrag(shiftHeld(), dragX, dragY);
               saveAutocfg();
               cir.setReturnValue(true);
            } else if (event.button() == 1) {
               viewModel.editFromChatRotate(shiftHeld(), dragX, dragY);
               saveAutocfg();
               cir.setReturnValue(true);
            }
         }
      }
   }

   private static boolean controlHeld() {
      return keyDown(341) || keyDown(345);
   }

   private static boolean shiftHeld() {
      return keyDown(340) || keyDown(344);
   }

   private static boolean keyDown(int key) {
      return GLFW.glfwGetKey(Minecraft.getInstance().getWindow().handle(), key) == 1;
   }

   private static void saveAutocfg() {
      try {
         ConfigStorage.saveActive();
      } catch (Exception var1) {
      }
   }
}
