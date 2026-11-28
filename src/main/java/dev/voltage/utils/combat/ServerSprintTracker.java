package dev.voltage.utils.combat;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;

public final class ServerSprintTracker {
   public static final ServerSprintTracker INSTANCE = new ServerSprintTracker();
   private volatile boolean sprinting;

   private ServerSprintTracker() {
   }

   public static boolean isServerSprinting() {
      return INSTANCE.sprinting;
   }

   public void onSendPacket(Packet<?> packet) {
      if (packet instanceof ServerboundPlayerCommandPacket p) {
         if (p.getAction() == Action.START_SPRINTING) {
            this.sprinting = true;
         } else if (p.getAction() == Action.STOP_SPRINTING) {
            this.sprinting = false;
         }
      }
   }

   public void reset() {
      this.sprinting = false;
   }
}
