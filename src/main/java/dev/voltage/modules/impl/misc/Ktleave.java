package dev.voltage.modules.impl.misc;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class Ktleave extends Module {
   private static final byte[] CLOSE_HATCH = "KTLEAVE_CLOSE_HATCH".getBytes(StandardCharsets.US_ASCII);
   private static final double SEARCH_DISTANCE_SQUARED = 36.0;
   private static final int SEARCH_BLOCKS = 6;
   private final ModeSetting role = this.setting(new ModeSetting("Роль", "Связь", "Основной", "Основной", "Дополнительный"));
   private final BindSetting closeBind = this.setting(new BindSetting("Закрыть люк", "Связь", -1));
   private final SliderSetting port = this.setting(new SliderSetting("Порт", "Связь", 25590.0, 1024.0, 65535.0, 1.0));
   private volatile boolean closeQueued;
   private volatile DatagramSocket listener;
   private Thread listenerThread;
   private int listenerPort = -1;
   private long lastSendAt;
   private long lastCloseAt;

   public Ktleave() {
      super("Ktleave", "Закрывает люк на дополнительном клиенте по бинду", Category.MISCELLANEOUS, "Управление");
   }

   @Override
   protected void onEnable() {
      this.closeQueued = false;
      if (this.isHelper()) {
         this.startListener();
      }
   }

   @Override
   protected void onDisable() {
      this.closeQueued = false;
      this.stopListener();
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (this.isMain() && mc.gui.screen() == null && key == this.closeBind.get()) {
         long now = System.currentTimeMillis();
         if (now - this.lastSendAt >= 100L) {
            this.lastSendAt = now;
            this.sendCloseCommand();
         }
      }
   }

   @Override
   public void onClientTick() {
      if (!this.isHelper() || this.listener != null && !this.listener.isClosed() && this.listenerPort == this.port()) {
         if (!this.isHelper() && this.listener != null) {
            this.stopListener();
         }
      } else {
         this.stopListener();
         this.startListener();
      }

      if (this.isHelper() && this.closeQueued) {
         this.closeQueued = false;
         long now = System.currentTimeMillis();
         if (now - this.lastCloseAt >= 100L) {
            this.lastCloseAt = now;
            this.closeNearestOpenTrapdoor();
         }
      }
   }

   private boolean isMain() {
      return this.role.is("Основной");
   }

   private boolean isHelper() {
      return this.role.is("Дополнительный");
   }

   private int port() {
      return (int)Math.round(this.port.get());
   }

   private void sendCloseCommand() {
      try (DatagramSocket socket = new DatagramSocket()) {
         DatagramPacket packet = new DatagramPacket(CLOSE_HATCH, CLOSE_HATCH.length, InetAddress.getLoopbackAddress(), this.port());
         socket.send(packet);
      } catch (IOException var6) {
      }
   }

   private void startListener() {
      if (this.listenerThread == null || !this.listenerThread.isAlive()) {
         try {
            // Только loopback: пакеты из сети игнорируются, удалённое срабатывание невозможно.
            this.listener = new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), this.port()));
            this.listenerPort = this.port();
         } catch (IOException ignored) {
            return;
         }

         this.listenerThread = new Thread(() -> {
            byte[] buffer = new byte[64];

            while (!Thread.currentThread().isInterrupted()) {
               DatagramSocket socket = this.listener;
               if (socket == null || socket.isClosed()) {
                  return;
               }

               try {
                  DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                  socket.receive(packet);
                  if (packet.getLength() == CLOSE_HATCH.length && Arrays.equals(CLOSE_HATCH, Arrays.copyOf(packet.getData(), packet.getLength()))) {
                     this.closeQueued = true;
                  }
               } catch (SocketException ignored) {
                  return;
               } catch (IOException var5) {
               }
            }
         }, "Ktleave-Listener");
         this.listenerThread.setDaemon(true);
         this.listenerThread.start();
      }
   }

   private void stopListener() {
      DatagramSocket socket = this.listener;
      this.listener = null;
      this.listenerPort = -1;
      if (socket != null) {
         socket.close();
      }

      if (this.listenerThread != null) {
         this.listenerThread.interrupt();
      }

      this.listenerThread = null;
   }

   private void closeNearestOpenTrapdoor() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null && mc.gui.screen() == null) {
         BlockPos origin = mc.player.blockPosition();
         BlockPos nearest = null;
         double nearestDistance = Double.MAX_VALUE;

         for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-6, -6, -6), origin.offset(6, 6, 6))) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.getBlock() instanceof TrapDoorBlock && (Boolean)state.getValue(TrapDoorBlock.OPEN)) {
               double distance = mc.player.distanceToSqr(Vec3.atCenterOf(pos));
               if (distance <= 36.0 && distance < nearestDistance) {
                  nearest = pos.immutable();
                  nearestDistance = distance;
               }
            }
         }

         if (nearest != null) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(nearest), Direction.UP, nearest, false));
         }
      }
   }
}
