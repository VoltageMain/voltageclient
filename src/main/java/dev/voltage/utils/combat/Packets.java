package dev.voltage.utils.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Порт mio PacketSender: сырые пакеты без клиентской предикции, чтобы
 * последовательность "ротация → действие" уходила на сервер как есть.
 */
public final class Packets {
   private static int sequence;

   private Packets() {
   }

   public static void resetSequence() {
      sequence = 0;
   }

   public static int nextSequence() {
      return sequence++;
   }

   public static void send(Packet<?> packet) {
      Minecraft mc = Minecraft.getInstance();
      if (packet != null && mc.getConnection() != null) {
         mc.getConnection().send(packet);
      }
   }

   public static void useItemOn(InteractionHand hand, BlockHitResult hitResult) {
      send(new ServerboundUseItemOnPacket(hand, hitResult, nextSequence()));
   }

   public static void attack(int entityId) {
      send(new ServerboundAttackPacket(entityId));
   }

   public static void swing(InteractionHand hand) {
      send(new ServerboundSwingPacket(hand));
   }

   public static void selectSlot(int slot) {
      send(new ServerboundSetCarriedItemPacket(slot));
   }
}
