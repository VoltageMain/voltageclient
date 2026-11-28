package dev.voltage.utils.player;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.impl.movement.Sprint;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public class InventoryUtils {
   public static void useItemServerRot(InteractionHand hand) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         float yaw = mc.player.getYRot();
         float pitch = mc.player.getXRot();
         boolean swapped = false;
         RotationStorage rot = RotationStorage.instance;
         if (rot != null && rot.isRotating() && !rot.clientRotation()) {
            mc.player.setYRot(rot.serverYaw());
            mc.player.setXRot(rot.serverPitch());
            swapped = true;
         }

         try {
            mc.gameMode.useItem(mc.player, hand);
         } finally {
            if (swapped) {
               mc.player.setYRot(yaw);
               mc.player.setXRot(pitch);
            }
         }
      }
   }

   public static int getItemSlot(Item input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      for (EquipmentSlot slotType : EquipmentSlot.values()) {
         if (slotType.isArmor() && mc.player.getItemBySlot(slotType).getItem() == input) {
            return -2;
         }
      }

      int slot = -1;

      for (int i = 0; i < 36; i++) {
         ItemStack s = mc.player.getInventory().getItem(i);
         if (s.getItem() == input) {
            slot = i;
            break;
         }
      }

      if (slot < 9 && slot != -1) {
         slot += 36;
      }

      return slot;
   }

   public static int getEnchantmentLevel(ItemStack stack, ResourceKey<Enchantment> key) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return 0;
      }

      Registry<Enchantment> lookup = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
      Optional<Reference<Enchantment>> holder = lookup.get(key);
      return holder.isEmpty() ? 0 : stack.getEnchantments().getLevel((Holder)holder.get());
   }

   /**
    * Порт mio InventoryUtils.getLowestArmorDurabilityPercent: самый изношенный
    * элемент брони в процентах (100, если брони нет).
    */
   public static float getLowestArmorDurabilityPercent(Player player) {
      float lowest = 100.0F;
      for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         ItemStack stack = player.getItemBySlot(slot);
         if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
            continue;
         }

         float percent = 100.0F * (float)(stack.getMaxDamage() - stack.getDamageValue()) / (float)stack.getMaxDamage();
         lowest = Math.min(lowest, percent);
      }

      return lowest;
   }

   public static int findBestElytraSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int bestSlot = -1;
      double bestScore = -1.0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.getItem() == Items.ELYTRA) {
            int protection = getEnchantmentLevel(stack, Enchantments.PROTECTION);
            int unbreaking = getEnchantmentLevel(stack, Enchantments.UNBREAKING);
            int mending = getEnchantmentLevel(stack, Enchantments.MENDING);
            int maxDurability = stack.getMaxDamage();
            int currentDamage = stack.getDamageValue();
            double durabilityRatio = maxDurability == 0 ? 1.0 : (double)(maxDurability - currentDamage) / maxDurability;
            double score = protection * 100 + unbreaking * 10 + (mending > 0 ? 1 : 0) + durabilityRatio * 10.0;
            if (score > bestScore) {
               bestScore = score;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }

   public static int findBestChestplateSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int bestSlot = -1;
      double bestScore = -1.0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.is(ItemTags.CHEST_ARMOR)) {
            int protection = getEnchantmentLevel(stack, Enchantments.PROTECTION);
            int unbreaking = getEnchantmentLevel(stack, Enchantments.UNBREAKING);
            int mending = getEnchantmentLevel(stack, Enchantments.MENDING);
            int priority = getChestplatePriority(stack.getItem());
            int maxDamage = stack.getMaxDamage();
            int damage = stack.getDamageValue();
            double durabilityRatio = maxDamage == 0 ? 1.0 : (double)(maxDamage - damage) / maxDamage;
            double score = priority * 10000.0 + protection * 100.0 + unbreaking * 10.0 + (mending > 0 ? 1 : 0) + durabilityRatio * 10.0;
            if (score > bestScore) {
               bestScore = score;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }

   public static int getChestplatePriority(Item item) {
      if (item == Items.NETHERITE_CHESTPLATE) {
         return 5;
      } else if (item == Items.DIAMOND_CHESTPLATE) {
         return 4;
      } else if (item == Items.IRON_CHESTPLATE) {
         return 3;
      } else if (item == Items.GOLDEN_CHESTPLATE) {
         return 2;
      } else if (item == Items.CHAINMAIL_CHESTPLATE) {
         return 2;
      } else {
         return item == Items.LEATHER_CHESTPLATE ? 1 : 0;
      }
   }

   public static int find(Item item, int start, int end) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         for (int i = end; i >= start; i--) {
            if (mc.player.containerMenu.containerId != 0 && mc.player.containerMenu.getSlot(i).getItem().getItem() == item) {
               return i;
            }

            if (mc.player.containerMenu.containerId == 0 && mc.player.getInventory().getItem(i).getItem() == item) {
               return i;
            }
         }
      }

      return -1;
   }

   public static boolean swapAndUseHvH(Item item) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         int slot = find(item, 9, 45);
         int slotHotbar = find(item, 0, 8);
         int previousSlot = mc.player.getInventory().getSelectedSlot();
         boolean isUsingItem = mc.player.isUsingItem();
         if (mc.player.getMainHandItem().getItem() == item) {
            if (!isUsingItem) {
               useItemServerRot(InteractionHand.MAIN_HAND);
            }

            return true;
         } else {
            if (mc.player.getOffhandItem().getItem() == item) {
               useItemServerRot(InteractionHand.OFF_HAND);
               return true;
            }

            if (isUsingItem) {
               if (slotHotbar != -1) {
                  mc.gameMode.handleContainerInput(0, 36 + slotHotbar, 40, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  useItemServerRot(InteractionHand.OFF_HAND);
                  mc.gameMode.handleContainerInput(0, 36 + slotHotbar, 40, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  return true;
               } else if (slot != -1) {
                  mc.gameMode.handleContainerInput(0, slot, 40, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  useItemServerRot(InteractionHand.OFF_HAND);
                  mc.gameMode.handleContainerInput(0, slot, 40, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  return true;
               } else {
                  return false;
               }
            } else {
               if (slotHotbar != -1) {
                  mc.player.getInventory().setSelectedSlot(slotHotbar);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(slotHotbar));
                  useItemServerRot(InteractionHand.MAIN_HAND);
                  mc.player.getInventory().setSelectedSlot(previousSlot);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(previousSlot));
                  return true;
               }

               if (slot == -1) {
                  return false;
               }

               int slotCorrectable = -1;

               for (int slotNone = 0; slotNone < 8; slotNone++) {
                  ItemStack stack = mc.player.getInventory().getItem(slotNone);
                  if (stack.isEmpty()) {
                     slotCorrectable = slotNone;
                     break;
                  }

                  ItemUseAnimation action = stack.getUseAnimation();
                  if (action == ItemUseAnimation.NONE) {
                     slotCorrectable = slotNone;
                  }
               }

               boolean wasSprinting = false;
               if (mc.player.isSprinting()) {
                  mc.getConnection().send(new ServerboundPlayerInputPacket(new Input(false, false, false, false, false, false, false)));
                  mc.player.setSprinting(false);
                  mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.STOP_SPRINTING));
                  if (Sprint.INSTANCE == null || !Sprint.INSTANCE.isEnabled()) {
                     mc.options.keySprint.setDown(false);
                  }

                  wasSprinting = true;
               }

               if (slotCorrectable == -1) {
                  mc.gameMode.handleContainerInput(0, slot, 8, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  mc.player.getInventory().setSelectedSlot(8);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(8));
                  useItemServerRot(InteractionHand.MAIN_HAND);
                  mc.player.getInventory().setSelectedSlot(previousSlot);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(previousSlot));
               } else {
                  mc.gameMode.handleContainerInput(0, slot, slotCorrectable, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
                  mc.player.getInventory().setSelectedSlot(slotCorrectable);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(slotCorrectable));
                  useItemServerRot(InteractionHand.MAIN_HAND);
                  mc.player.getInventory().setSelectedSlot(previousSlot);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(previousSlot));
                  mc.gameMode.handleContainerInput(0, slot, slotCorrectable, ContainerInput.SWAP, mc.player);
                  mc.getConnection().send(new ServerboundContainerClosePacket(0));
               }

               if (wasSprinting) {
                  mc.getConnection().send(new ServerboundPlayerInputPacket(mc.player.input.keyPresses));
               }

               return true;
            }
         }
      } else {
         return false;
      }
   }
}
