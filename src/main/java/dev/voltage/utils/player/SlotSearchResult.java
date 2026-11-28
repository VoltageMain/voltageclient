package dev.voltage.utils.player;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public record SlotSearchResult(int slot, boolean found, ItemStack stack) {
   private static final SlotSearchResult NOT_FOUND_RESULT = new SlotSearchResult(-1, false, ItemStack.EMPTY);

   public SlotSearchResult {
   }

   public static SlotSearchResult notFound() {
      return NOT_FOUND_RESULT;
   }

   @NotNull
   public static SlotSearchResult inOffhand(ItemStack stack) {
      return new SlotSearchResult(999, true, stack);
   }

   public boolean isHolding() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null ? false : this.isOffhand() || mc.player.getInventory().getSelectedSlot() == this.slot;
   }

   public boolean isOffhand() {
      return this.slot == 999;
   }

   public boolean isInHotBar() {
      return this.slot >= 0 && this.slot < 9;
   }

   public void switchTo() {
      if (this.found && this.isInHotBar()) {
         HotbarUtil.switchTo(this.slot);
      }
   }

   public void switchToSilent() {
      if (this.found && this.isInHotBar()) {
         HotbarUtil.switchToSilent(this.slot);
      }
   }
}
