package dev.voltage.modules.impl.misc;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.player.InventoryUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec2;

public final class ElytraHelper extends Module {
   public static ElytraHelper INSTANCE;
   private final BindSetting elytraBind = this.setting(new BindSetting("Бинд элитры", "Основное", -1));
   private final BindSetting fireworkBind = this.setting(new BindSetting("Бинд фейерверка", "Основное", -1));
   private final BooleanSetting autoTakeoff = this.setting(new BooleanSetting("Авто-взлет", "Основное", true));
   private final BooleanSetting sprintSetting = this.setting(new BooleanSetting("Спринт при взлете", "Основное", false).visibleWhen(this.autoTakeoff::get));
   private final BooleanSetting onlyHotbar = this.setting(new BooleanSetting("Только хотбар", "Основное", false));
   private final BooleanSetting antiWall = this.setting(new BooleanSetting("Стоп при ударе", "Основное", true));
   private int swapCooldown = 0;
   private boolean swapPending;
   private boolean swapStopping;
   private int stopTicks;
   private boolean sprintPaused;

   public ElytraHelper() {
      super("ElytraHelper", "Помощник для элитр", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.swapCooldown = 0;
      this.swapPending = false;
      this.swapStopping = false;
      this.stopTicks = 0;
      this.restoreSprint();
      NotificationManager.push(this.name(), "Помощник для элитр активен", true);
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.swapPending = false;
      this.swapStopping = false;
      this.stopTicks = 0;
      this.restoreSprint();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      if (this.swapCooldown > 0) {
         this.swapCooldown--;
      }

      if (this.swapStopping) {
         if (this.stopTicks > 0) {
            this.stopTicks--;
         } else {
            this.swapStopping = false;
            this.swapElytraOrChestplate();
            this.restoreSprint();
         }
      } else {
         if (this.swapPending) {
            this.swapPending = false;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.isAlive()) {
               this.swapStopping = true;
               this.stopTicks = 1;
               this.disableSprint();
            }
         }
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (this.swapStopping) {
         if (mc.player != null) {
            mc.player.setSprinting(false);
         }

         MovingUtil.setMoveVector(input, Vec2.ZERO);
         if (input.keyPresses != null) {
            input.keyPresses = new Input(false, false, false, false, false, input.keyPresses.shift(), false);
         }
      } else if (mc.player != null && mc.player.isAlive()) {
         if (mc.player.containerMenu == null || mc.player.containerMenu.containerId == 0) {
            if (this.isEnabled() && this.autoTakeoff.get()) {
               ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
               if (chest.is(Items.ELYTRA)) {
                  if (mc.player.onGround()) {
                     if (input.keyPresses != null) {
                        input.keyPresses = new Input(
                           input.keyPresses.forward(),
                           input.keyPresses.backward(),
                           input.keyPresses.left(),
                           input.keyPresses.right(),
                           true,
                           input.keyPresses.shift(),
                           input.keyPresses.sprint()
                        );
                     }
                  } else if (!mc.player.isFallFlying()) {
                     if (this.sprintSetting.get()
                        && (mc.player.getFoodData().getFoodLevel() > 6 || mc.player.getAbilities().mayfly)
                        && !mc.player.horizontalCollision
                        && !mc.player.hasEffect(MobEffects.BLINDNESS)
                        && !mc.player.isUsingItem()
                        && !mc.player.isInWater()) {
                        mc.player.setSprinting(true);
                     }

                     boolean lastJump = mc.player.input != null && mc.player.input.keyPresses != null && mc.player.input.keyPresses.jump();
                     if (input.keyPresses != null) {
                        input.keyPresses = new Input(
                           input.keyPresses.forward(),
                           input.keyPresses.backward(),
                           input.keyPresses.left(),
                           input.keyPresses.right(),
                           !lastJump,
                           input.keyPresses.shift(),
                           input.keyPresses.sprint()
                        );
                     }

                     if (mc.player.getDeltaMovement().y < 0.0 && !mc.player.isFallFlying()) {
                        mc.player.startFallFlying();
                        if (mc.getConnection() != null) {
                           mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
                        }
                     }
                  } else if (mc.player.isFallFlying() && mc.player.horizontalCollision && this.antiWall.get()) {
                     MovingUtil.setMoveVector(input, new Vec2(input.getMoveVector().x, 0.0F));
                     if (input.keyPresses != null) {
                        input.keyPresses = new Input(
                           false,
                           input.keyPresses.backward(),
                           input.keyPresses.left(),
                           input.keyPresses.right(),
                           input.keyPresses.jump(),
                           input.keyPresses.shift(),
                           input.keyPresses.sprint()
                        );
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (this.elytraBind.get() != -1 && key == this.elytraBind.get() && this.swapCooldown == 0) {
            if (this.canStartSwap()) {
               this.swapPending = true;
               this.disableSprint();
            }

            this.swapCooldown = 3;
         } else if (this.fireworkBind.get() != -1 && key == this.fireworkBind.get() && mc.player.isFallFlying() && this.swapCooldown == 0) {
            this.useFireworkRocket();
            this.swapCooldown = 3;
         }
      }
   }

   private void disableSprint() {
      if (!this.sprintPaused) {
         Sprint.pushPause(1500L);
         this.sprintPaused = true;
      }
   }

   private void restoreSprint() {
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }
   }

   public void swapElytraOrChestplate() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         if (mc.player.containerMenu == null || mc.player.containerMenu.containerId == 0) {
            int targetSlot = this.findTargetSlot();
            if (targetSlot != -1) {
               this.doChestSwap(targetSlot);
            }
         }
      }
   }

   private boolean canStartSwap() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gameMode == null || mc.getConnection() == null) {
         return false;
      } else {
         return mc.player.containerMenu != null && mc.player.containerMenu.containerId != 0 ? false : this.findTargetSlot() != -1;
      }
   }

   private int findTargetSlot() {
      Minecraft mc = Minecraft.getInstance();
      boolean wearingElytra = mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
      if (wearingElytra) {
         int chestSlot = this.findBestChestplateSlot(this.onlyHotbar.get());
         if (chestSlot == -1) {
            NotificationManager.fail("Нет нагрудника!");
         }

         return chestSlot;
      } else {
         int elytraSlot = this.findBestElytraSlot(this.onlyHotbar.get());
         if (elytraSlot == -1) {
            NotificationManager.fail("Нет элитры!");
         }

         return elytraSlot;
      }
   }

   private void doChestSwap(int invSlot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         int syncId = mc.player.containerMenu.containerId;
         if (invSlot >= 0 && invSlot < 9) {
            mc.gameMode.handleContainerInput(syncId, 6, invSlot, ContainerInput.SWAP, mc.player);
         } else {
            mc.gameMode.handleContainerInput(syncId, invSlot, 1, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(syncId, 6, 1, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(syncId, invSlot, 1, ContainerInput.SWAP, mc.player);
         }

         mc.getConnection().send(new ServerboundContainerClosePacket(syncId));
      }
   }

   private void useFireworkRocket() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         if (mc.player.getOffhandItem().is(Items.FIREWORK_ROCKET)) {
            InventoryUtils.useItemServerRot(InteractionHand.OFF_HAND);
         } else if (mc.player.getMainHandItem().is(Items.FIREWORK_ROCKET)) {
            InventoryUtils.useItemServerRot(InteractionHand.MAIN_HAND);
         } else {
            int hotbarSlot = this.findItem(Items.FIREWORK_ROCKET, 0, 8);
            int targetSlot = hotbarSlot != -1 ? hotbarSlot : (this.onlyHotbar.get() ? -1 : this.findItem(Items.FIREWORK_ROCKET, 9, 35));
            if (targetSlot == -1) {
               NotificationManager.fail("Нет фейерверков!");
            } else {
               int menuSlot = targetSlot < 9 ? 36 + targetSlot : targetSlot;
               mc.gameMode.handleContainerInput(0, menuSlot, 40, ContainerInput.SWAP, mc.player);
               mc.getConnection().send(new ServerboundContainerClosePacket(0));
               InventoryUtils.useItemServerRot(InteractionHand.OFF_HAND);
               mc.gameMode.handleContainerInput(0, menuSlot, 40, ContainerInput.SWAP, mc.player);
               mc.getConnection().send(new ServerboundContainerClosePacket(0));
            }
         }
      }
   }

   private int findItem(Item item, int start, int end) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      for (int i = start; i <= end; i++) {
         if (mc.player.getInventory().getItem(i).is(item)) {
            return i;
         }
      }

      return -1;
   }

   private int findBestChestplateSlot(boolean onlyHotbarSlot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int maxSlot = onlyHotbarSlot ? 8 : 35;
      int bestSlot = -1;
      double bestScore = -1.0;

      for (int slot = 0; slot <= maxSlot; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.is(ItemTags.CHEST_ARMOR) && !stack.is(Items.ELYTRA)) {
            int protection = InventoryUtils.getEnchantmentLevel(stack, Enchantments.PROTECTION);
            int unbreaking = InventoryUtils.getEnchantmentLevel(stack, Enchantments.UNBREAKING);
            int mending = InventoryUtils.getEnchantmentLevel(stack, Enchantments.MENDING);
            int priority = InventoryUtils.getChestplatePriority(stack.getItem());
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

   private int findBestElytraSlot(boolean onlyHotbarSlot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int maxSlot = onlyHotbarSlot ? 8 : 35;
      int bestSlot = -1;
      double bestScore = -1.0;

      for (int slot = 0; slot <= maxSlot; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.getItem() == Items.ELYTRA) {
            int unbreaking = InventoryUtils.getEnchantmentLevel(stack, Enchantments.UNBREAKING);
            int mending = InventoryUtils.getEnchantmentLevel(stack, Enchantments.MENDING);
            int maxDurability = stack.getMaxDamage();
            int currentDamage = stack.getDamageValue();
            double durabilityRatio = maxDurability == 0 ? 1.0 : (double)(maxDurability - currentDamage) / maxDurability;
            double score = unbreaking * 10.0 + (mending > 0 ? 1.0 : 0.0) + durabilityRatio * 10.0;
            if (score > bestScore) {
               bestScore = score;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }
}
