package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class AutoTool extends Module {
   public static AutoTool INSTANCE;
   private final BooleanSetting packet = this.setting(new BooleanSetting("Пакетный", "Основное", false));
   private final BooleanSetting silent = this.setting(new BooleanSetting("Видно только для других людей", "Основное", false));
   private int previousSlot = -1;

   public AutoTool() {
      super("AutoTool", "При копании берет лучший предмет", Category.PLAYER, "Инвентарь");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null && !mc.player.isCreative()) {
         if (mc.gameMode.isDestroying()) {
            if (this.previousSlot == -1) {
               this.previousSlot = mc.player.getInventory().getSelectedSlot();
            }

            int toolSlot = this.findOptimalTool();
            if (toolSlot != -1) {
               this.switchToSlot(toolSlot);
            }
         } else if (this.previousSlot != -1) {
            this.switchToSlot(this.previousSlot);
            this.previousSlot = -1;
         }
      } else {
         this.previousSlot = -1;
      }
   }

   private void switchToSlot(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (slot >= 0 && slot <= 8) {
         if (mc.player.getInventory().getSelectedSlot() != slot) {
            if (this.silent.get()) {
               if (mc.getConnection() != null) {
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
               }
            } else if (this.packet.get()) {
               mc.player.getInventory().setSelectedSlot(slot);
               if (mc.getConnection() != null) {
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
               }
            } else {
               mc.player.getInventory().setSelectedSlot(slot);
            }
         }
      }
   }

   private int findOptimalTool() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.hitResult instanceof BlockHitResult blockHitResult) {
         BlockState blockState = mc.level.getBlockState(blockHitResult.getBlockPos());
         return this.findBestToolSlot(blockState);
      } else {
         return -1;
      }
   }

   private int findBestToolSlot(BlockState blockState) {
      Minecraft mc = Minecraft.getInstance();
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int i = 0; i < 9; i++) {
         float speed = mc.player.getInventory().getItem(i).getDestroySpeed(blockState);
         if (speed > bestSpeed) {
            bestSpeed = speed;
            bestSlot = i;
         }
      }

      return bestSlot;
   }

   @Override
   public void onDisable() {
      this.previousSlot = -1;
      super.onDisable();
   }
}
