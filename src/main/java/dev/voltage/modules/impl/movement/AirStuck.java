package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class AirStuck extends Module {
   public static AirStuck INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Мод", "Основное", "Обычный", "Обычный", "LonyGrief"));
   private final BooleanSetting cancelPackets = this.setting(new BooleanSetting("Отменять пакеты", "Основное", true));
   private final BooleanSetting swapElytra = this.setting(new BooleanSetting("Свапать элитру", "Основное", true));
   private Vec3 freezePosition = Vec3.ZERO;
   private boolean frozen = false;
   private boolean sendingSilent = false;

   public AirStuck() {
      super("AirStuck", "Зависает в воздухе", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;
   }

   public boolean isFrozen() {
      return this.isEnabled() && this.frozen;
   }

   @Override
   public void onEnable() {
      this.frozen = false;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.swapElytra.get()) {
         this.swapChestEquipment();
      }

      if (mc.player != null && this.mode.get().equals("Обычный")) {
         this.freezePosition = mc.player.position();
         this.frozen = true;
      }

      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.frozen = false;
      super.onDisable();
   }

   private void swapChestEquipment() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         ItemStack chestStack = mc.player.getItemBySlot(EquipmentSlot.CHEST);
         if (chestStack.is(Items.ELYTRA)) {
            int chestplateSlot = this.findBestChestplateSlot();
            if (chestplateSlot != -1) {
               this.doSwap(chestplateSlot);
            }
         }
      }
   }

   private int getChestplateDefense(ItemStack stack) {
      if (stack.is(Items.NETHERITE_CHESTPLATE)) {
         return 8;
      } else if (stack.is(Items.DIAMOND_CHESTPLATE)) {
         return 8;
      } else if (stack.is(Items.IRON_CHESTPLATE)) {
         return 6;
      } else if (stack.is(Items.CHAINMAIL_CHESTPLATE)) {
         return 5;
      } else if (stack.is(Items.GOLDEN_CHESTPLATE)) {
         return 5;
      } else {
         return stack.is(Items.LEATHER_CHESTPLATE) ? 3 : 0;
      }
   }

   private int findBestChestplateSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int bestSlot = -1;
      int bestValue = -1;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         int value = this.getChestplateDefense(stack);
         if (value > bestValue) {
            bestValue = value;
            bestSlot = i;
         }
      }

      return bestValue > 0 ? bestSlot : -1;
   }

   private void doSwap(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (slot >= 0 && slot < 9) {
            mc.gameMode.handleContainerInput(0, 6, slot, ContainerInput.SWAP, mc.player);
         } else {
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, 6, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(0, slot, 0, ContainerInput.SWAP, mc.player);
         }

         mc.getConnection().send(new ServerboundContainerClosePacket(0));
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (this.mode.get().equals("LonyGrief") && !this.frozen && mc.player.fallDistance > 0.0 && mc.player.getDeltaMovement().y < 0.0) {
            this.freezePosition = mc.player.position();
            this.frozen = true;
         }

         if (this.frozen) {
            mc.player.setPos(this.freezePosition.x, this.freezePosition.y, this.freezePosition.z);
            mc.player.setDeltaMovement(0.0, 0.0, 0.0);
         }
      }
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.controlsLocalPlayer()) {
         if (this.frozen && !this.sendingSilent) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               if (packet instanceof ServerboundMovePlayerPacket movePacket) {
                  ci.cancel();
                  if (!this.cancelPackets.get()) {
                     this.sendingSilent = true;

                     try {
                        mc.getConnection().send(this.createFrozenPacket(movePacket));
                     } finally {
                        this.sendingSilent = false;
                     }
                  }
               }
            }
         }
      }
   }

   private ServerboundMovePlayerPacket createFrozenPacket(ServerboundMovePlayerPacket packet) {
      Minecraft mc = Minecraft.getInstance();
      boolean onGround = packet.isOnGround();
      boolean horizontalCollision = packet.horizontalCollision();
      if (packet.hasPosition() && packet.hasRotation()) {
         return new PosRot(
            this.freezePosition.x,
            this.freezePosition.y,
            this.freezePosition.z,
            packet.getYRot(mc.player.getYRot()),
            packet.getXRot(mc.player.getXRot()),
            onGround,
            horizontalCollision
         );
      } else if (packet.hasPosition()) {
         return new Pos(this.freezePosition.x, this.freezePosition.y, this.freezePosition.z, onGround, horizontalCollision);
      } else {
         return (ServerboundMovePlayerPacket)(packet.hasRotation()
            ? new Rot(packet.getYRot(mc.player.getYRot()), packet.getXRot(mc.player.getXRot()), onGround, horizontalCollision)
            : new StatusOnly(onGround, horizontalCollision));
      }
   }
}
