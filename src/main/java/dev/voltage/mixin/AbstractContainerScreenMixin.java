package dev.voltage.mixin;

import dev.voltage.gui.InventoryAnimController;
import dev.voltage.gui.hud.AuctionOverlay;
import dev.voltage.modules.impl.render.AuctionHelper;
import dev.voltage.modules.impl.render.Beautifully;
import dev.voltage.render.Renderer2D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.inventory.AbstractContainerMenu;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin extends Screen {
   protected AbstractContainerScreenMixin() {
      super(null);
   }
   @Shadow
   protected int leftPos;
   @Shadow
   protected int topPos;
   @Shadow
   protected int imageWidth;
   @Shadow
   protected int imageHeight;
   @Unique
   private boolean voltage$inventoryTransform;

   @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("HEAD"))
   private void voltage$animateContainerOpen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
      float progress = InventoryAnimController.updateAndGetProgress(screen);
      this.voltage$inventoryTransform = InventoryAnimController.pushTransform(
         graphics, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, progress
      );
   }

   @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At("TAIL"))
   private void onExtractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      if (Beautifully.shouldHighlightInventoryPotions()) {
         AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
         NonNullList<Slot> slots = screen.getMenu().slots;
         int count = slots.size();

         for (int i = 0; i < count && i < slots.size(); i++) {
            Slot slot = (Slot)slots.get(i);
            if (slot != null && slot.hasItem()) {
               ItemStack stack = slot.getItem();
               int color = Beautifully.getPotionHighlightColor(stack);
               if (color != 0) {
                  int slotX = this.leftPos + slot.x;
                  int slotY = this.topPos + slot.y;
                  renderer.rect(slotX, slotY, 16.0F, 16.0F, color);
               }
            }
         }
      }

      AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
      AuctionHelper auctionHelper = AuctionHelper.INSTANCE;
      if (auctionHelper != null) {
         auctionHelper.renderHighlights(screen, renderer, this.leftPos, this.topPos);
      }

      if (this.voltage$inventoryTransform) {
         InventoryAnimController.popTransform(graphics);
         this.voltage$inventoryTransform = false;
      }

      graphics.nextStratum();
      Renderer2D overlayRenderer = new Renderer2D(graphics, 1.0F);
      AuctionOverlay.render(overlayRenderer, screen, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, mouseX, mouseY, 1.0F);
   }
}

