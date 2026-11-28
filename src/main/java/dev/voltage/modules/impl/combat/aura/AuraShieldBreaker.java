package dev.voltage.modules.impl.combat.aura;

import dev.voltage.utils.player.HotbarUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class AuraShieldBreaker {
   private AuraShieldBreaker() {
   }

   public static int prepareSlot(Minecraft mc, LivingEntity attackTarget, boolean enabled) {
      if (mc.player != null && shouldUseShieldBreaker(attackTarget, enabled)) {
         int axeSlot = findAxeSlotInHotbar(mc);
         if (axeSlot == -1) {
            return -1;
         }

         int originalSlot = mc.player.getInventory().getSelectedSlot();
         if (axeSlot == originalSlot) {
            return -1;
         }

         HotbarUtil.switchTo(axeSlot);
         return originalSlot;
      } else {
         return -1;
      }
   }

   public static void restoreSlot(Minecraft mc, int slot) {
      if (slot != -1) {
         HotbarUtil.switchTo(slot);
      }
   }

   public static boolean isUsingShield(Minecraft mc) {
      return mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().is(Items.SHIELD);
   }

   public static void releaseShieldForAttack(Minecraft mc) {
      if (mc.player != null && mc.gameMode != null && isUsingShield(mc)) {
         mc.gameMode.releaseUsingItem(mc.player);
      }
   }

   private static boolean shouldUseShieldBreaker(LivingEntity attackTarget, boolean enabled) {
      if (!enabled) {
         return false;
      } else {
         return attackTarget instanceof Player player && player.isBlocking()
            ? player.getUseItem().is(Items.SHIELD) || player.getMainHandItem().is(Items.SHIELD) || player.getOffhandItem().is(Items.SHIELD)
            : false;
      }
   }

   private static int findAxeSlotInHotbar(Minecraft mc) {
      if (mc.player == null) {
         return -1;
      }

      int bestSlot = -1;
      int bestPriority = -1;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         int priority = axePriority(stack);
         if (priority > bestPriority) {
            bestPriority = priority;
            bestSlot = slot;
         }
      }

      return bestSlot;
   }

   private static int axePriority(ItemStack stack) {
      if (stack.getItem() instanceof AxeItem) {
         if (stack.is(Items.NETHERITE_AXE)) {
            return 6;
         } else if (stack.is(Items.DIAMOND_AXE)) {
            return 5;
         } else if (stack.is(Items.IRON_AXE)) {
            return 4;
         } else if (stack.is(Items.STONE_AXE)) {
            return 3;
         } else if (stack.is(Items.GOLDEN_AXE)) {
            return 2;
         } else {
            return stack.is(Items.WOODEN_AXE) ? 1 : 0;
         }
      } else {
         return -1;
      }
   }
}
