package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

public class AutoEat extends Module {
   public static AutoEat INSTANCE;
   private static final String BARITONE_API_CLASS = "baritone.api.BaritoneAPI";
   private final SliderSetting hungerBars = this.setting(new SliderSetting("Плашки голода", "Основное", 6.0, 1.0, 10.0, 1.0));
   private boolean eating;
   private boolean sprintPaused;
   private boolean swappedFromInventory;
   private int originalSlot = -1;
   private int swappedInventorySlot = -1;

   public AutoEat() {
      super("AutoEat", "Автоматически ест при низком голоде", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   public static boolean shouldSuppressCombat() {
      return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.eating;
   }

   @Override
   public void onDisable() {
      this.stopEating();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         this.stopEating();
      } else if (mc.gui.screen() != null) {
         this.stopEating();
      } else if (!mc.player.getAbilities().instabuild && !mc.player.isSpectator()) {
         if (!this.eating) {
            if (!this.shouldStartEating()) {
               return;
            }

            this.eating = true;
            this.originalSlot = mc.player.getInventory().getSelectedSlot();
         }

         this.tickEating();
      } else {
         this.stopEating();
      }
   }

   private void tickEating() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         this.stopEating();
      } else {
         this.pauseBaritone();
         if (!this.sprintPaused) {
            Sprint.pushPause(0L);
            this.sprintPaused = true;
         }

         mc.options.keyAttack.setDown(false);
         if (!this.needsFood()) {
            if (!player.isUsingItem()) {
               this.stopEating();
            }
         } else if (!this.ensureFoodReady()) {
            this.stopEating();
         } else {
            InteractionHand eatingHand = this.getEatingHand(player);
            if (eatingHand == null) {
               this.stopEating();
            } else {
               mc.options.keyUse.setDown(true);
               if (!player.isUsingItem() || player.getUsedItemHand() != eatingHand) {
                  mc.gameMode.useItem(player, eatingHand);
               }
            }
         }
      }
   }

   private boolean shouldStartEating() {
      Minecraft mc = Minecraft.getInstance();
      return this.needsFood() && !mc.player.isUsingItem() && (this.isValidFood(mc.player.getOffhandItem()) || this.findFoodSlot() != -1);
   }

   private boolean needsFood() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && mc.player.getFoodData().getFoodLevel() < 20 && mc.player.getFoodData().getFoodLevel() <= this.getFoodThreshold();
   }

   private int getFoodThreshold() {
      return Math.round(this.hungerBars.get().floatValue()) * 2;
   }

   private boolean ensureFoodReady() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         return false;
      } else if (this.isValidFood(player.getOffhandItem())) {
         return true;
      } else if (this.isValidFood(player.getMainHandItem())) {
         return true;
      } else {
         int foodSlot = this.findFoodSlot();
         if (foodSlot == -1) {
            return false;
         } else if (foodSlot < 9) {
            this.swappedFromInventory = false;
            this.swappedInventorySlot = -1;
            this.selectHotbarSlot(foodSlot);
            return this.isValidFood(player.getMainHandItem());
         } else {
            this.selectHotbarSlot(this.originalSlot == -1 ? player.getInventory().getSelectedSlot() : this.originalSlot);
            this.swapInventorySlotWithHotbar(foodSlot, player.getInventory().getSelectedSlot());
            this.swappedFromInventory = true;
            this.swappedInventorySlot = foodSlot;
            return this.isValidFood(player.getMainHandItem());
         }
      }
   }

   private InteractionHand getEatingHand(LocalPlayer player) {
      if (player == null) {
         return null;
      } else if (this.isValidFood(player.getOffhandItem())) {
         return InteractionHand.OFF_HAND;
      } else {
         return this.isValidFood(player.getMainHandItem()) ? InteractionHand.MAIN_HAND : null;
      }
   }

   private int findFoodSlot() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         return -1;
      }

      int selected = player.getInventory().getSelectedSlot();
      if (this.isValidFood(player.getInventory().getItem(selected))) {
         return selected;
      }

      for (int slot = 0; slot < 9; slot++) {
         if (slot != selected && this.isValidFood(player.getInventory().getItem(slot))) {
            return slot;
         }
      }

      for (int slot = 9; slot < 36; slot++) {
         if (this.isValidFood(player.getInventory().getItem(slot))) {
            return slot;
         }
      }

      return -1;
   }

   private boolean isValidFood(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      } else {
         return !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE) && !stack.is(Items.CHORUS_FRUIT)
            ? stack.getUseAnimation() == ItemUseAnimation.EAT
            : false;
      }
   }

   private void selectHotbarSlot(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
         }
      }
   }

   private void swapInventorySlotWithHotbar(int inventorySlot, int hotbarSlot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && inventorySlot >= 9 && inventorySlot <= 35 && hotbarSlot >= 0 && hotbarSlot <= 8) {
         mc.gameMode.handleContainerInput(0, inventorySlot, hotbarSlot, ContainerInput.SWAP, mc.player);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundContainerClosePacket(0));
         }
      }
   }

   private void stopEating() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.keyUse.setDown(false);
      }

      if (this.sprintPaused) {
         Sprint.popPause();
         this.sprintPaused = false;
      }

      this.restoreHeldItem();
      this.eating = false;
   }

   private void restoreHeldItem() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         if (this.swappedFromInventory && this.swappedInventorySlot != -1) {
            int hotbarSlot = this.originalSlot == -1 ? mc.player.getInventory().getSelectedSlot() : this.originalSlot;
            this.selectHotbarSlot(hotbarSlot);
            this.swapInventorySlotWithHotbar(this.swappedInventorySlot, hotbarSlot);
         }

         if (this.originalSlot != -1) {
            this.selectHotbarSlot(this.originalSlot);
         }

         this.resetSwapState();
      } else {
         this.resetSwapState();
      }
   }

   private void resetSwapState() {
      this.swappedFromInventory = false;
      this.swappedInventorySlot = -1;
      this.originalSlot = -1;
   }

   private void pauseBaritone() {
      try {
         Object baritone = getPrimaryBaritone();
         if (baritone == null) {
            this.cancelVanillaBreaking();
            return;
         }

         Object pathing = invoke(baritone, "getPathingBehavior");
         if (pathing == null || !Boolean.TRUE.equals(invoke(pathing, "hasPath"))) {
            this.cancelVanillaBreaking();
            return;
         }

         Object input = invoke(baritone, "getInputOverrideHandler");
         if (input != null) {
            input.getClass().getMethod("clearAllKeys").invoke(input);
            Object blockBreakHelper = input.getClass().getMethod("getBlockBreakHelper").invoke(input);
            if (blockBreakHelper != null) {
               blockBreakHelper.getClass().getMethod("stopBreakingBlock").invoke(blockBreakHelper);
            }
         }

         pathing.getClass().getMethod("requestPause").invoke(pathing);
         this.cancelVanillaBreaking();
      } catch (Throwable ignored) {
         this.cancelVanillaBreaking();
      }
   }

   private void cancelVanillaBreaking() {
      Minecraft mc = Minecraft.getInstance();

      try {
         if (mc.gameMode != null) {
            mc.gameMode.stopDestroyBlock();
         }
      } catch (Throwable var3) {
      }
   }

   private static Object getPrimaryBaritone() throws ReflectiveOperationException {
      Class<?> apiClass = Class.forName("baritone.api.BaritoneAPI");
      Object provider = apiClass.getMethod("getProvider").invoke(null);
      return provider == null ? null : provider.getClass().getMethod("getPrimaryBaritone").invoke(provider);
   }

   private static Object invoke(Object target, String methodName) throws ReflectiveOperationException {
      return target.getClass().getMethod(methodName).invoke(target);
   }
}
