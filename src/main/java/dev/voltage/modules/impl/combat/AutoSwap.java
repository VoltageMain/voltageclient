package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.InventoryWalk;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class AutoSwap extends Module {
   public static AutoSwap INSTANCE;
   private final BindSetting bind = this.setting(new BindSetting("Item use key", "Main", -1));
   private final BindSetting cerberusBind = this.setting(new BindSetting("Cerberus sphere key", "Main", -1));
   private final ModeSetting firstItem = this.setting(
      new ModeSetting("First item", "Main", "Totem of Undying", "Totem of Undying", "Player Head", "Golden Apple", "Shield")
   );
   private final ModeSetting secondItem = this.setting(
      new ModeSetting("Second item", "Main", "Totem of Undying", "Totem of Undying", "Player Head", "Golden Apple", "Shield")
   );

   public AutoSwap() {
      super("AutoSwap", "Автоматическая смена предметов", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gui.screen() == null) {
         int target = -1;
         if (this.cerberusBind.get() != -1 && key == this.cerberusBind.get()) {
            target = this.findCerberusSlot();
         } else if (key == this.bind.get()) {
            boolean cerberusHasDedicatedBind = this.cerberusBind.get() != -1;
            int first = this.findItemSlot(this.getItem(this.firstItem.get()), cerberusHasDedicatedBind);
            int second = this.findItemSlot(this.getItem(this.secondItem.get()), cerberusHasDedicatedBind);
            target = first;
            if (first != -1 && mc.player.getOffhandItem().is(this.getItem(this.firstItem.get()))) {
               target = second;
            }
         }

         if (target != -1) {
            this.swapHand(target);
         }
      }
   }

   private int findItemSlot(Item item, boolean ignoreCerberus) {
      Minecraft mc = Minecraft.getInstance();
      int enchanted = -1;

      for (int i = 9; i < 46; i++) {
         if (i != 45 && i != 46) {
            ItemStack stack = mc.player.containerMenu.getSlot(i).getItem();
            if (stack.is(item) && (!ignoreCerberus || !AutoCerberus.isCerberus(stack))) {
               if (!stack.isEnchanted()) {
                  return i;
               }

               if (enchanted == -1) {
                  enchanted = i;
               }
            }
         }
      }

      return enchanted;
   }

   private int findCerberusSlot() {
      Minecraft mc = Minecraft.getInstance();

      for (int i = 9; i < 45; i++) {
         if (AutoCerberus.isCerberus(mc.player.containerMenu.getSlot(i).getItem())) {
            return i;
         }
      }

      return -1;
   }

   private void swapHand(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         int containerId = mc.player.containerMenu.containerId;
         InventoryWalk.runWithPacketPassThrough(() -> {
            mc.gameMode.handleContainerInput(containerId, slot, 40, ContainerInput.SWAP, mc.player);
            mc.getConnection().send(new ServerboundContainerClosePacket(containerId));
         });
      }
   }

   public static boolean withMainHandInventorySlot(int inventorySlot, Runnable action) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null && action != null && inventorySlot >= 9 && inventorySlot <= 35) {
         int containerId = mc.player.containerMenu.containerId;
         int hotbarSlot = mc.player.getInventory().getSelectedSlot();
         InventoryWalk.runWithPacketPassThrough(() -> {
            mc.gameMode.handleContainerInput(containerId, inventorySlot, hotbarSlot, ContainerInput.SWAP, mc.player);

            try {
               action.run();
            } finally {
               mc.gameMode.handleContainerInput(containerId, inventorySlot, hotbarSlot, ContainerInput.SWAP, mc.player);
            }
         });
         return true;
      } else {
         return false;
      }
   }

   private Item getItem(String name) {
      return switch (name) {
         case "Totem of Undying" -> Items.TOTEM_OF_UNDYING;
         case "Player Head" -> Items.PLAYER_HEAD;
         case "Golden Apple" -> Items.GOLDEN_APPLE;
         case "Shield" -> Items.SHIELD;
         default -> Items.AIR;
      };
   }
}
