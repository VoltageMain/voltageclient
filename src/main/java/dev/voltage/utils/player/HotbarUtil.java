package dev.voltage.utils.player;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemAttributeModifiers.Entry;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

public class HotbarUtil {
   private static int cachedSlot = -1;

   public static int getItemCount(Item item) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0;
      }

      int counter = 0;

      for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(item)) {
            counter += stack.getCount();
         }
      }

      return counter;
   }

   public static SlotSearchResult getAxe() {
      return findBest(itemStack -> itemStack.is(ItemTags.AXES), false);
   }

   public static SlotSearchResult getAxeHotBar() {
      return findBest(itemStack -> itemStack.is(ItemTags.AXES), true);
   }

   public static SlotSearchResult getPickAxe() {
      return findBest(itemStack -> itemStack.is(ItemTags.PICKAXES), false);
   }

   public static SlotSearchResult getPickAxeHotbar() {
      return getPickAxeHotBar();
   }

   public static SlotSearchResult getPickAxeHotBar() {
      return findBest(itemStack -> itemStack.is(ItemTags.PICKAXES), true);
   }

   public static SlotSearchResult getSword() {
      return findBest(itemStack -> itemStack.is(ItemTags.SWORDS), false);
   }

   public static SlotSearchResult getSwordHotBar() {
      return findBest(itemStack -> itemStack.is(ItemTags.SWORDS), true);
   }

   public static SlotSearchResult getSkull() {
      return findInHotBar(
         stack -> stack.is(Items.SKELETON_SKULL)
            || stack.is(Items.WITHER_SKELETON_SKULL)
            || stack.is(Items.CREEPER_HEAD)
            || stack.is(Items.PLAYER_HEAD)
            || stack.is(Items.ZOMBIE_HEAD)
      );
   }

   public static int getElytra() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      ItemStack elytraStack = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      if (elytraStack.is(Items.ELYTRA) && elytraStack.getDamageValue() < elytraStack.getMaxDamage() - 1) {
         return -2;
      }

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.ELYTRA) && stack.getDamageValue() < stack.getMaxDamage() - 1) {
            return i < 9 ? i + 36 : i;
         }
      }

      return -1;
   }

   public static SlotSearchResult findInHotBar(HotbarUtil.Searcher searcher) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (searcher.isValid(mc.player.getOffhandItem())) {
            return SlotSearchResult.inOffhand(mc.player.getOffhandItem());
         }

         for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (searcher.isValid(stack)) {
               return new SlotSearchResult(i, true, stack);
            }
         }
      }

      return SlotSearchResult.notFound();
   }

   public static SlotSearchResult findItemInHotBar(List<Item> items) {
      return findInHotBar(stack -> items.contains(stack.getItem()));
   }

   public static SlotSearchResult findItemInHotBar(Item... items) {
      return findItemInHotBar(Arrays.asList(items));
   }

   public static SlotSearchResult findInInventory(HotbarUtil.Searcher searcher) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         for (int i = 35; i >= 0; i--) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (searcher.isValid(stack)) {
               return new SlotSearchResult(i, true, stack);
            }
         }
      }

      return SlotSearchResult.notFound();
   }

   public static SlotSearchResult findItemInInventory(List<Item> items) {
      return findInInventory(stack -> items.contains(stack.getItem()));
   }

   public static SlotSearchResult findItemInInventory(Item... items) {
      return findItemInInventory(Arrays.asList(items));
   }

   public static SlotSearchResult findBlockInHotBar(@NotNull List<Block> blocks) {
      return findItemInHotBar(blocks.stream().<Item>map(Block::asItem).toList());
   }

   public static SlotSearchResult findBlockInHotBar(Block... blocks) {
      return findItemInHotBar(Arrays.stream(blocks).<Item>map(Block::asItem).toList());
   }

   public static SlotSearchResult findBlockInInventory(@NotNull List<Block> blocks) {
      return findItemInInventory(blocks.stream().<Item>map(Block::asItem).toList());
   }

   public static SlotSearchResult findBlockInInventory(Block... blocks) {
      return findItemInInventory(Arrays.stream(blocks).<Item>map(Block::asItem).toList());
   }

   public static void saveSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         cachedSlot = mc.player.getInventory().getSelectedSlot();
      }
   }

   public static void returnSlot() {
      if (cachedSlot != -1) {
         switchTo(cachedSlot);
      }

      cachedSlot = -1;
   }

   public static void saveAndSwitchTo(int slot) {
      saveSlot();
      switchTo(slot);
   }

   public static void switchTo(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null && slot >= 0 && slot <= 8) {
         if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
         }
      }
   }

   public static void switchToSilent(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null && slot >= 0 && slot <= 8) {
         mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
      }
   }

   public static SlotSearchResult getAntiWeaknessItem() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return SlotSearchResult.notFound();
      }

      ItemStack mainItemStack = mc.player.getMainHandItem();
      return !mainItemStack.is(ItemTags.SWORDS)
            && !mainItemStack.is(ItemTags.PICKAXES)
            && !mainItemStack.is(ItemTags.AXES)
            && !mainItemStack.is(ItemTags.SHOVELS)
            && !mainItemStack.is(ItemTags.HOES)
         ? findInHotBar(
            stack -> stack.is(ItemTags.SWORDS)
               || stack.is(ItemTags.PICKAXES)
               || stack.is(ItemTags.AXES)
               || stack.is(ItemTags.SHOVELS)
               || stack.is(ItemTags.HOES)
         )
         : new SlotSearchResult(mc.player.getInventory().getSelectedSlot(), true, mainItemStack);
   }

   public static float getHitDamage(@NotNull ItemStack weapon, Player entity) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         float baseDamage = getBaseAttackDamage(weapon);
         if (mc.player.fallDistance > 0.0) {
            baseDamage += baseDamage / 2.0F;
         }

         if (mc.player.hasEffect(MobEffects.STRENGTH)) {
            int strength = Objects.requireNonNull(mc.player.getEffect(MobEffects.STRENGTH)).getAmplifier() + 1;
            baseDamage += 3.0F * strength;
         }

         float armor = entity.getArmorValue();
         float toughness = (float)entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
         float f = 2.0F + toughness / 4.0F;
         float f1 = Math.max(armor * 0.2F, Math.min(20.0F, armor - baseDamage / f));
         return baseDamage * (1.0F - f1 / 25.0F);
      } else {
         return 0.0F;
      }
   }

   public static SlotSearchResult findBedInHotBar() {
      return findInHotBar(stack -> stack.getItem() instanceof BedItem);
   }

   public static SlotSearchResult findBed() {
      return findInInventory(stack -> stack.getItem() instanceof BedItem);
   }

   public static Item getItem(String name) {
      if (name == null) {
         return Items.AIR;
      }

      String normalized = name.toLowerCase();

      for (Block block : BuiltInRegistries.BLOCK) {
         if (block.getDescriptionId().replace("block.minecraft.", "").equals(normalized)) {
            return Item.byBlock(block);
         }
      }

      for (Item item : BuiltInRegistries.ITEM) {
         if (item.getDescriptionId().replace("item.minecraft.", "").equals(normalized)) {
            return item;
         }
      }

      return Items.DIRT;
   }

   public static int getBedsCount() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0;
      }

      int counter = 0;

      for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.getItem() instanceof BedItem) {
            counter += stack.getCount();
         }
      }

      return counter;
   }

   private static SlotSearchResult findBest(HotbarUtil.Searcher searcher, boolean hotbarOnly) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return SlotSearchResult.notFound();
      }

      int bestSlot = -1;
      float bestDamage = 0.0F;
      int end = hotbarOnly ? 8 : 35;

      for (int i = 0; i <= end; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (searcher.isValid(stack)) {
            float damage = getBaseAttackDamage(stack);
            if (damage > bestDamage) {
               bestDamage = damage;
               bestSlot = i;
            }
         }
      }

      return bestSlot == -1 ? SlotSearchResult.notFound() : new SlotSearchResult(bestSlot, true, mc.player.getInventory().getItem(bestSlot));
   }

   private static float getBaseAttackDamage(ItemStack stack) {
      ItemAttributeModifiers component = (ItemAttributeModifiers)stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
      double damage = 1.0;

      for (Entry entry : component.modifiers()) {
         if (entry.attribute().is(Attributes.ATTACK_DAMAGE)) {
            damage += entry.modifier().amount();
         }
      }

      return (float)damage;
   }

   public static boolean isHolding(Item item) {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && (mc.player.getMainHandItem().is(item) || mc.player.getOffhandItem().is(item));
   }

   public static InteractionHand getHand(Item item) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return null;
      } else if (mc.player.getOffhandItem().is(item)) {
         return InteractionHand.OFF_HAND;
      } else {
         return mc.player.getMainHandItem().is(item) ? InteractionHand.MAIN_HAND : null;
      }
   }

   public interface Searcher {
      boolean isValid(ItemStack var1);
   }
}
