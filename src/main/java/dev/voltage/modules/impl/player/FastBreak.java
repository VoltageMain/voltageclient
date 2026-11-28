package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class FastBreak extends Module {
   public static FastBreak INSTANCE;
   public final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Легит", "Легит", "Пакетный"));
   public final SliderSetting speed = this.setting(
      new SliderSetting("Ускорение", "Основное", 0.5, 0.3, 1.0, 0.1).visibleWhen(() -> "Пакетный".equalsIgnoreCase(this.mode.get()))
   );
   public final BooleanSetting noDelay = this.setting(new BooleanSetting("Без задержки", "Основное", true));

   public FastBreak() {
      super("FastBreak", "Ускоряет ломание блоков", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      if (!"Легит".equalsIgnoreCase(this.mode.get())) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && mc.gameMode != null) {
            if (mc.hitResult instanceof BlockHitResult hit) {
               if (mc.options.keyAttack.isDown()) {
                  accelerateClientBreak(mc.gameMode, mc.player, mc.level, hit.getBlockPos(), hit.getDirection(), this.speed.get().floatValue(), true);
               }
            }
         }
      }
   }

   public float getSpeed() {
      return this.speed.get().floatValue();
   }

   public static int getExtraTicks(float speed) {
      return Math.max(1, Math.round(Math.max(0.3F, speed) / 0.35F));
   }

   public static boolean accelerateClientBreak(
      MultiPlayerGameMode gameMode, LocalPlayer player, ClientLevel level, BlockPos pos, Direction side, float speed, boolean swing
   ) {
      if (gameMode != null && player != null && level != null && pos != null) {
         BlockState state = level.getBlockState(pos);
         if (state != null && !state.isAir()) {
            Direction breakSide = side == null ? Direction.UP : side;
            int extraTicks = getExtraTicks(speed);

            for (int i = 0; i < extraTicks; i++) {
               gameMode.continueDestroyBlock(pos, breakSide);
            }

            if (swing) {
               player.swing(InteractionHand.MAIN_HAND);
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean packetBreak(ClientPacketListener handler, LocalPlayer player, BlockPos pos, Direction side, boolean swing) {
      if (handler != null && player != null && pos != null) {
         Direction breakSide = side == null ? Direction.UP : side;
         handler.send(new ServerboundPlayerActionPacket(Action.START_DESTROY_BLOCK, pos, breakSide));
         handler.send(new ServerboundPlayerActionPacket(Action.STOP_DESTROY_BLOCK, pos, breakSide));
         if (swing) {
            handler.send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
         }

         return true;
      } else {
         return false;
      }
   }
}
