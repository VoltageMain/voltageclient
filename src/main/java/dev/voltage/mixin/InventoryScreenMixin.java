package dev.voltage.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.inventory.AbstractContainerMenu;

@Mixin(AbstractContainerScreen.class)
public abstract class InventoryScreenMixin extends Screen {
   protected InventoryScreenMixin() {
      super(null);
   }
   private static final int BUTTON_HEIGHT = 20;
   private static final int BUTTON_MARGIN = 4;

   @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL"))
   private void voltage$extractDropAllButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (((Object)this) instanceof InventoryScreen) {
         InventoryScreenGeometryAccessor geometry = (InventoryScreenGeometryAccessor)this;
         int x = geometry.voltage$getLeftPos();
         int y = this.voltage$buttonY(geometry);
         int width = geometry.voltage$getImageWidth();
         boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 20;
         graphics.fill(x, y, x + width, y + 20, hovered ? -8421505 : -10790053);
         graphics.outline(x, y, width, 20, hovered ? -1 : -16777216);
         graphics.centeredText(Minecraft.getInstance().font, Component.literal("Выбросить всё"), x + width / 2, y + 6, -1);
      }
   }

   @Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z", at = @At("HEAD"), cancellable = true)
   private void voltage$dropAllInventory(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
      if (((Object)this) instanceof InventoryScreen) {
         InventoryScreenGeometryAccessor geometry = (InventoryScreenGeometryAccessor)this;
         int x = geometry.voltage$getLeftPos();
         int y = this.voltage$buttonY(geometry);
         int width = geometry.voltage$getImageWidth();
         if (event.button() == 0 && !(event.x() < x) && !(event.x() >= x + width) && !(event.y() < y) && !(event.y() >= y + 20)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.gameMode != null) {
               for (Slot slot : ((AbstractContainerScreen)(Object)this).getMenu().slots) {
                  if (slot.container == minecraft.player.getInventory() && slot.hasItem() && slot.mayPickup(minecraft.player)) {
                     minecraft.gameMode
                        .handleContainerInput(((AbstractContainerScreen)(Object)this).getMenu().containerId, slot.index, 1, ContainerInput.THROW, minecraft.player);
                  }
               }
            }

            cir.setReturnValue(true);
         }
      }
   }

   private int voltage$buttonY(InventoryScreenGeometryAccessor geometry) {
      int preferred = geometry.voltage$getTopPos() + geometry.voltage$getImageHeight() + 4;
      return Math.min(preferred, Minecraft.getInstance().getWindow().getGuiScaledHeight() - 20 - 2);
   }
}
