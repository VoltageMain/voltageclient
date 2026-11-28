package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class AutoArmor extends Module {
   public static AutoArmor INSTANCE;
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
   private final SliderSetting delay = this.setting(new SliderSetting("Задержка", "Основное", 25.0, 1.0, 1000.0, 1.0));
   private long lastEquipTime = 0L;

   public AutoArmor() {
      super("AutoArmor", "Автоматически одевает броню", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         if (!this.isMoving()) {
            long currentTime = System.currentTimeMillis();
            if (!((float)(currentTime - this.lastEquipTime) < this.delay.get().floatValue())) {
               for (int i = 0; i < 4; i++) {
                  ItemStack currentArmor = mc.player.getItemBySlot(ARMOR_SLOTS[i]);
                  if (currentArmor.isEmpty()) {
                     for (int j = 0; j < 36; j++) {
                        ItemStack stack = mc.player.getInventory().getItem(j);
                        if (!stack.isEmpty() && this.getArmorSlotIndex(stack) == i) {
                           int slotToEquip = j;
                           if (j < 9) {
                              slotToEquip = j + 36;
                           }

                           mc.gameMode.handleContainerInput(0, slotToEquip, 0, ContainerInput.QUICK_MOVE, mc.player);
                           this.lastEquipTime = currentTime;
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isMoving() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player.input.getMoveVector().y != 0.0F || mc.player.input.getMoveVector().x != 0.0F;
   }

   private int getArmorSlotIndex(ItemStack stack) {
      if (stack.is(ItemTags.HEAD_ARMOR)) {
         return 3;
      } else if (stack.is(ItemTags.CHEST_ARMOR)) {
         return 2;
      } else if (stack.is(ItemTags.LEG_ARMOR)) {
         return 1;
      } else {
         return stack.is(ItemTags.FOOT_ARMOR) ? 0 : -1;
      }
   }
}
