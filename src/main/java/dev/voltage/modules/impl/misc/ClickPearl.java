package dev.voltage.modules.impl.misc;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.player.InventoryUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;

public class ClickPearl extends Module {
   public static ClickPearl INSTANCE;
   private final BindSetting keyToPearl = this.setting(new BindSetting("Кнопка", "Основное", -1));
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Legit", "Legit", "HvH"));
   private final BooleanSetting bypassgrim = this.setting(new BooleanSetting("Обходить Grim", "Основное", true));
   private ClickPearl.Step step = ClickPearl.Step.IDLE;
   private int waitEnds;
   private int stopTicks;
   private long sequenceStartedAt;
   private boolean useQueued;
   private int sourceInv = -1;
   private InteractionHand useHand = InteractionHand.MAIN_HAND;
   private boolean swappedToOffhand;
   private boolean sprintPaused;
   private int swapCooldown;
   private int sequence;

   public ClickPearl() {
      super("ClickPearl", "Кидает перку по внутреннему бинду", Category.MISCELLANEOUS, "Управление");
      INSTANCE = this;
   }

   private boolean isLegit() {
      return this.mode.get().equals("Legit");
   }

   private int stepDelay() {
      return this.isLegit() ? 1 : 0;
   }

   private boolean busy() {
      return this.step != ClickPearl.Step.IDLE;
   }

   @Override
   public void onEnable() {
      this.hardReset(false);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.hardReset(true);
      super.onDisable();
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui.screen() == null) {
         if (key == this.keyToPearl.get() && !this.busy() && this.swapCooldown == 0) {
            this.useQueued = true;
         }
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (this.isLegit() && this.bypassgrim.get() && this.step != ClickPearl.Step.IDLE && this.sourceInv >= 0) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.setSprinting(false);
         }

         MovingUtil.setMoveVector(input, Vec2.ZERO);
         if (input.keyPresses != null) {
            input.keyPresses = new Input(false, false, false, false, input.keyPresses.jump(), input.keyPresses.shift(), false);
         }
      }
   }

   @Override
   public void onClientTickStart() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         if (this.step != ClickPearl.Step.IDLE && this.step != ClickPearl.Step.STOP) {
            if (this.waitEnds <= 0) {
               switch (this.step) {
                  case TO_OFFHAND:
                     if (this.sourceInv >= 0) {
                        this.swapWithOffhand(this.sourceInv);
                        this.swappedToOffhand = true;
                        this.useHand = InteractionHand.OFF_HAND;
                     }

                     this.goTo(ClickPearl.Step.USE);
                     break;
                  case USE:
                     if (mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
                        this.useHand = InteractionHand.OFF_HAND;
                     } else if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
                        this.useHand = InteractionHand.MAIN_HAND;
                     }

                     InventoryUtils.useItemServerRot(this.useHand);
                     if (this.swappedToOffhand && this.sourceInv >= 0) {
                        this.goTo(ClickPearl.Step.FROM_OFFHAND);
                     } else {
                        this.finishSequence();
                     }
                     break;
                  case FROM_OFFHAND:
                     if (this.sourceInv >= 0) {
                        this.swapWithOffhand(this.sourceInv);
                     }

                     this.swappedToOffhand = false;
                     this.finishSequence();
               }
            }
         }
      }
   }

   private boolean throwHvH(Minecraft mc) {
      this.swapCooldown = 6;

      if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
         this.sendUse(mc, InteractionHand.MAIN_HAND);
         return true;
      }

      if (mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
         this.sendUse(mc, InteractionHand.OFF_HAND);
         return true;
      }

      int savedSlot = mc.player.getInventory().getSelectedSlot();
      int hotbarSlot = this.findPearl(0, 8);
      if (hotbarSlot != -1) {
         mc.getConnection().send(new ServerboundSetCarriedItemPacket(hotbarSlot));
         this.sendUse(mc, InteractionHand.MAIN_HAND);
         mc.getConnection().send(new ServerboundSetCarriedItemPacket(savedSlot));
         return true;
      }

      int inventorySlot = this.findPearl(9, 35);
      if (inventorySlot == -1) {
         return false;
      }

      int targetSlot = this.findHotbarTarget(mc, savedSlot);
      mc.gameMode.handleContainerInput(0, inventorySlot, targetSlot, ContainerInput.SWAP, mc.player);
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(targetSlot));
      this.sendUse(mc, InteractionHand.MAIN_HAND);
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(savedSlot));
      mc.gameMode.handleContainerInput(0, inventorySlot, targetSlot, ContainerInput.SWAP, mc.player);
      return true;
   }

   private void sendUse(Minecraft mc, InteractionHand hand) {
      mc.getConnection().send(new ServerboundUseItemPacket(hand, this.sequence++, mc.player.getYRot(), mc.player.getXRot()));
   }

   private int findHotbarTarget(Minecraft mc, int savedSlot) {
      for (int i = 0; i < 9; i++) {
         if (i != savedSlot && mc.player.getInventory().getItem(i).isEmpty()) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (i != savedSlot && !mc.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      return savedSlot;
   }

   private void swapWithOffhand(int invIndex) {
      Minecraft mc = Minecraft.getInstance();
      int menuSlot = invIndex < 9 ? 36 + invIndex : invIndex;
      if (this.bypassgrim.get()) {
         mc.player.setSprinting(false);
      }

      mc.gameMode.handleContainerInput(0, menuSlot, 40, ContainerInput.SWAP, mc.player);
   }

   private void goTo(ClickPearl.Step next) {
      this.step = next;
      this.waitEnds = this.stepDelay();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (this.swapCooldown > 0) {
            this.swapCooldown--;
         }

         if (this.step != ClickPearl.Step.IDLE && this.sequenceStartedAt != 0L && System.currentTimeMillis() - this.sequenceStartedAt > 1500L) {
            this.finishSequence();
         } else if (this.waitEnds > 0 && this.step != ClickPearl.Step.IDLE && this.step != ClickPearl.Step.STOP) {
            this.waitEnds--;
         } else if (this.step == ClickPearl.Step.STOP) {
            if (this.bypassgrim.get()) {
               mc.player.setSprinting(false);
            }

            if (this.stopTicks > 0) {
               this.stopTicks--;
            } else {
               this.step = this.firstStep();
               this.waitEnds = 0;
            }
         } else if (this.step == ClickPearl.Step.IDLE) {
            if (this.useQueued) {
               this.useQueued = false;
               if (mc.gameMode != null && mc.player.containerMenu.containerId == 0) {
                  if (this.isLegit()) {
                     if (!this.resolvePearl()) {
                        NotificationManager.fail("Нет эндер-перок!");
                     } else {
                        this.startSequence();
                     }
                  } else if (!this.throwHvH(mc)) {
                     NotificationManager.fail("Нет эндер-перок!");
                  }
               }
            }
         }
      } else {
         this.hardReset(false);
      }
   }

   private void startSequence() {
      this.sequenceStartedAt = System.currentTimeMillis();
      boolean needWindow = this.sourceInv >= 0;
      if (this.isLegit() && this.bypassgrim.get() && needWindow) {
         this.disableSprint();
         this.step = ClickPearl.Step.STOP;
         this.stopTicks = 2;
         this.swapCooldown = 10;
      } else {
         if (this.isLegit() && this.bypassgrim.get()) {
            this.disableSprint();
         }

         this.step = this.firstStep();
         this.waitEnds = 0;
         this.swapCooldown = this.isLegit() ? 6 : 3;
      }
   }

   private ClickPearl.Step firstStep() {
      return this.sourceInv >= 0 ? ClickPearl.Step.TO_OFFHAND : ClickPearl.Step.USE;
   }

   private boolean resolvePearl() {
      Minecraft mc = Minecraft.getInstance();
      this.sourceInv = -1;
      this.swappedToOffhand = false;
      this.useHand = InteractionHand.MAIN_HAND;
      if (mc.player.getMainHandItem().is(Items.ENDER_PEARL)) {
         this.useHand = InteractionHand.MAIN_HAND;
         return true;
      } else if (mc.player.getOffhandItem().is(Items.ENDER_PEARL)) {
         this.useHand = InteractionHand.OFF_HAND;
         return true;
      } else {
         int hot = this.findPearl(0, 8);
         if (hot != -1) {
            this.sourceInv = hot;
            this.useHand = InteractionHand.OFF_HAND;
            return true;
         } else {
            int inv = this.findPearl(9, 35);
            if (inv != -1) {
               this.sourceInv = inv;
               this.useHand = InteractionHand.OFF_HAND;
               return true;
            } else {
               return false;
            }
         }
      }
   }

   private int findPearl(int start, int end) {
      Minecraft mc = Minecraft.getInstance();

      for (int i = start; i <= end; i++) {
         if (mc.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      return -1;
   }

   private void finishSequence() {
      this.step = ClickPearl.Step.IDLE;
      this.waitEnds = 0;
      this.stopTicks = 0;
      this.sourceInv = -1;
      this.swappedToOffhand = false;
      this.useHand = InteractionHand.MAIN_HAND;
      this.sequenceStartedAt = 0L;
      this.restoreSprint();
   }

   private void hardReset(boolean restore) {
      Minecraft mc = Minecraft.getInstance();
      if (restore && this.swappedToOffhand && this.sourceInv >= 0 && mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         try {
            this.swapWithOffhand(this.sourceInv);
         } catch (Exception var4) {
         }
      }

      this.useQueued = false;
      this.swapCooldown = 0;
      this.finishSequence();
   }

   private void disableSprint() {
      if (!this.sprintPaused) {
         Sprint.pushPause(2500L);
         this.sprintPaused = true;
      }
   }

   private void restoreSprint() {
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }
   }

   private enum Step {
      IDLE,
      STOP,
      TO_OFFHAND,
      USE,
      FROM_OFFHAND;
   }
}
