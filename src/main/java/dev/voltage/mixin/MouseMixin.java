package dev.voltage.mixin;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.hud.AuctionOverlay;
import dev.voltage.gui.hud.BlurRectOverlay;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.render.AfkCamera;
import dev.voltage.modules.impl.render.FreeLook;
import dev.voltage.modules.impl.render.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseMixin extends Object {
   @Shadow
   private double accumulatedDX;
   @Shadow
   private double accumulatedDY;

   @Inject(method = "onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V", at = @At("HEAD"), cancellable = true)
   private void onButton(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null && mc.gui.screen() instanceof AbstractContainerScreen && action == 1) {
         double[] cursorX = new double[1];
         double[] cursorY = new double[1];
         GLFW.glfwGetCursorPos(window, cursorX, cursorY);
         double scaledX = cursorX[0] * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
         double scaledY = cursorY[0] * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
         if (AuctionOverlay.handleMouseClick(scaledX, scaledY, buttonInfo.button())) {
            ci.cancel();
            return;
         }
      }

      if (mc.player != null && mc.level != null && mc.gui != null && mc.gui.screen() == null) {
         int button = buttonInfo.button();
         if (button == 0 && action == 1) {
            double[] cursorX = new double[1];
            double[] cursorY = new double[1];
            GLFW.glfwGetCursorPos(window, cursorX, cursorY);
            BlurRectOverlay.beginDrag(
               (float)(cursorX[0] * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth()),
               (float)(cursorY[0] * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight())
            );
         }

         if (action == 1 && AfkCamera.INSTANCE != null) {
            AfkCamera.INSTANCE.markActivity();
         }

         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onMouseButton(button, action);
            }
         }

         if (action == 1) {
            for (Module module : ClientCore.INSTANCE.modules().modules()) {
               if (module.bind() == button) {
                  module.toggle();
               }

               if (module.isEnabled()) {
                  module.onKeyPress(button);
               }
            }
         }
      }
   }

   @Inject(method = "onScroll(JDD)V", at = @At("HEAD"), cancellable = true)
   private void voltage$onScroll(long window, double amountX, double amountY, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      Zoom zoom = Zoom.INSTANCE;
      if (zoom != null && zoom.shouldConsumeScroll() && mc.player != null && mc.level != null && mc.gui != null && mc.gui.screen() == null) {
         zoom.onScroll(amountY);
         ci.cancel();
      }
   }

   @Shadow
   private void turnPlayer(double accumulatedTime) {
      throw new AssertionError();
   }

   @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
   private void onTurnPlayer(double accumulatedTime, CallbackInfo ci) {
      if (AfkCamera.INSTANCE != null && (Math.abs(this.accumulatedDX) > 0.001 || Math.abs(this.accumulatedDY) > 0.001)) {
         AfkCamera.INSTANCE.markActivity();
      }

      if (FreeLook.INSTANCE != null && FreeLook.INSTANCE.isActive()) {
         FreeLook.INSTANCE.addRotation((float)this.accumulatedDX, (float)this.accumulatedDY);
         this.accumulatedDX = 0.0;
         this.accumulatedDY = 0.0;
         ci.cancel();
      } else {
         Zoom zoom = Zoom.INSTANCE;
         if (zoom != null && zoom.shouldScaleSensitivity()) {
            float sensMultiplier = zoom.getSensitivityMultiplier();
            this.accumulatedDX *= sensMultiplier;
            this.accumulatedDY *= sensMultiplier;
         }
      }
   }
}
