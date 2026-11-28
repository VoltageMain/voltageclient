package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.utils.input.MovingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;

public class AutoCerberus extends Module {
   public static AutoCerberus INSTANCE;
   private static final String CERBERUS_NAME = "сфера цербера";
   private final BooleanSetting bypassGrim = this.setting(new BooleanSetting("Обходить Grim", "Основное", true));
   private final BooleanSetting onlyWithHead = this.setting(new BooleanSetting("Только с головой в оффхенде", "Основное", true));
   private boolean swapping;
   private int swapSlot = -1;
   private boolean sprintPaused;

   public AutoCerberus() {
      super("AutoCerberus", "Свап на Сферу Цербера в момент удара и обратно", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      this.resetState();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      if (this.swapping && this.swapSlot != -1) {
         this.swapHand(this.swapSlot);
      }

      this.restoreSprint();
      this.resetState();
      super.onDisable();
   }

   private void resetState() {
      this.swapping = false;
      this.swapSlot = -1;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (this.bypassGrim.get() && this.swapping) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.setSprinting(false);
            MovingUtil.setMoveVector(input, Vec2.ZERO);
            if (input.keyPresses != null) {
               input.keyPresses = new Input(false, false, false, false, false, input.keyPresses.shift(), false);
            }
         }
      }
   }

   @Override
   public void onAttack(Entity target) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         if (mc.gui.screen() == null) {
            if (!this.swapping) {
               if (target != null && target.isAlive()) {
                  if (!holdsSword(target)) {
                     if (mc.player.containerMenu.containerId == 0) {
                        ItemStack offhand = mc.player.getOffhandItem();
                        if (!isCerberus(offhand)) {
                           if (!this.onlyWithHead.get() || offhand.is(Items.PLAYER_HEAD)) {
                              int cerberusSlot = this.findCerberusSlot();
                              if (cerberusSlot != -1) {
                                 this.swapSlot = cerberusSlot;
                                 if (this.bypassGrim.get()) {
                                    this.disableSprint();
                                    mc.player.setSprinting(false);
                                 }

                                 this.swapHand(this.swapSlot);
                                 this.swapping = true;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      if (this.swapping) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null || mc.level == null) {
            this.restoreSprint();
            this.resetState();
         } else if (!isCerberus(mc.player.getOffhandItem())) {
            this.restoreSprint();
            this.resetState();
         } else {
            this.swapHand(this.swapSlot);
            this.restoreSprint();
            this.resetState();
         }
      }
   }

   private void swapHand(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         int syncId = mc.player.containerMenu.containerId;
         if (slot >= 36 && slot <= 44) {
            mc.gameMode.handleContainerInput(syncId, 45, slot - 36, ContainerInput.SWAP, mc.player);
         } else {
            mc.gameMode.handleContainerInput(syncId, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(syncId, 45, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(syncId, slot, 0, ContainerInput.SWAP, mc.player);
         }

         mc.getConnection().send(new ServerboundContainerClosePacket(syncId));
      }
   }

   private static boolean holdsSword(Entity target) {
      if (!(target instanceof LivingEntity living)) {
         return false;
      } else {
         ItemStack held = living.getMainHandItem();
         return held.is(Items.WOODEN_SWORD)
            || held.is(Items.STONE_SWORD)
            || held.is(Items.IRON_SWORD)
            || held.is(Items.GOLDEN_SWORD)
            || held.is(Items.DIAMOND_SWORD)
            || held.is(Items.NETHERITE_SWORD);
      }
   }

   private int findCerberusSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      for (int i = 9; i < 45; i++) {
         ItemStack stack = mc.player.containerMenu.getSlot(i).getItem();
         if (isCerberus(stack)) {
            return i;
         }
      }

      return -1;
   }

   static boolean isCerberus(ItemStack stack) {
      if (stack != null && !stack.isEmpty() && stack.is(Items.PLAYER_HEAD)) {
         String name = stripColors(stack.getHoverName().getString()).toLowerCase().trim();
         return name.contains("сфера цербера") || name.contains("цербер");
      } else {
         return false;
      }
   }

   private static String stripColors(String text) {
      return text != null && !text.isEmpty() ? text.replaceAll("§.", "") : "";
   }

   private void disableSprint() {
      if (!this.sprintPaused) {
         Sprint.pushPause(1000L);
         this.sprintPaused = true;
      }
   }

   private void restoreSprint() {
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }
   }
}
