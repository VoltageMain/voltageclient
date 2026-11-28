package dev.voltage.modules.impl.movement;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.player.MoveUtils;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class InventoryWalk extends Module {
   public static InventoryWalk INSTANCE;
   public final ModeSetting mode = this.setting(
      new ModeSetting("Обход", "Основное", "Обычный", "Обычный", "Grim", "Lony/Cake", "HW&RW", "FunTime", "SpookyTime")
   );
   public final Setting<String> grimVersion = this.setting(
      new ModeSetting("Версия свапа", "Основное", "1.21.4", "1.21.4", "1.16.5").visibleWhen(() -> this.mode.get().equals("Grim"))
   );
   public int tick = 0;
   private final List<ServerboundContainerClickPacket> pendingPackets = new ArrayList<>();
   private ServerboundContainerClosePacket pendingClosePacket = null;
   private boolean sprintPaused = false;
   private boolean waitingToClose = false;
   private int delayedFlushTicks = -1;
   private boolean flushingPackets = false;
   private long profileFlushAt = -1L;
   private int profileFlushTicks;
   private boolean profileWaitForStop;
   private boolean suppressNextInventoryUpdate;
   private long suppressInventoryUpdatesUntil;

   public InventoryWalk() {
      super("Gui Move", "Ходьба с открытым инвентарём", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;
   }

   public static void runWithPacketPassThrough(Runnable action) {
      InventoryWalk instance = INSTANCE;
      if (instance == null) {
         action.run();
      } else {
         boolean previous = instance.flushingPackets;
         instance.flushingPackets = true;

         try {
            action.run();
         } finally {
            instance.flushingPackets = previous;
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (this.isRstarProfileMode() && this.profileFlushAt >= 0L) {
            if (this.profileFlushTicks > 0) {
               this.profileFlushTicks--;
            }

            if (this.profileFlushTicks == 0 && System.currentTimeMillis() >= this.profileFlushAt && (!this.profileWaitForStop || !MoveUtils.isMoving())) {
               this.flushQueuedPackets(this.pendingClosePacket != null);
               this.profileFlushAt = -1L;
               this.profileWaitForStop = false;
               this.waitingToClose = false;
            }
         }

         KeyMapping[] pressedKeys = new KeyMapping[]{
            mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keySprint
         };
         if (this.mode.get().equals("Grim") && this.grimVersion.get().equals("1.21.4") && this.waitingToClose && !MoveUtils.isMoving()) {
            this.flushQueuedPackets(true);
            this.waitingToClose = false;
            this.tick = 3;
         }

         if (this.mode.get().equals("Grim") && this.grimVersion.get().equals("1.16.5") && this.delayedFlushTicks >= 0) {
            if (this.delayedFlushTicks == 0) {
               this.flushQueuedPackets(true);
               this.delayedFlushTicks = -1;
               this.tick = 1;
            } else {
               this.delayedFlushTicks--;
            }
         }

         if (this.tick == 0 && !this.pendingPackets.isEmpty() && !this.waitingToClose) {
            this.sendPendingPackets();
         }

         if (this.tick != 0) {
            for (KeyMapping keyMapping : pressedKeys) {
               keyMapping.setDown(false);
            }

            this.tick--;
            if (this.tick == 0 && this.sprintPaused) {
               this.sprintPaused = false;
               Sprint.popPause();
            }
         } else if (!(mc.gui.screen() instanceof ChatScreen)
            && !(mc.gui.screen() instanceof SignEditScreen)
            && !(mc.gui.screen() instanceof AnvilScreen)
            && !(mc.gui.screen() instanceof CreativeModeInventoryScreen)) {
            if (!this.mode.get().equals("Grim") || !(mc.gui.screen() instanceof AbstractContainerScreen) || mc.gui.screen() instanceof InventoryScreen) {
               if (this.waitingToClose) {
                  for (KeyMapping keyMapping : pressedKeys) {
                     keyMapping.setDown(false);
                  }
               } else {
                  for (KeyMapping keyMapping : pressedKeys) {
                     boolean isKeyPressed = InputConstants.isKeyDown(mc.getWindow(), getBoundKey(keyMapping).getValue());
                     keyMapping.setDown(isKeyPressed);
                  }
               }
            }
         }
      }
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.flushingPackets) {
         Minecraft mc = Minecraft.getInstance();
         if (this.isRstarProfileMode() && mc.player != null) {
            boolean moving = MoveUtils.isMoving();
            boolean inventoryScreen = mc.gui.screen() instanceof InventoryScreen;
            if (packet instanceof ServerboundContainerClickPacket clickPacket) {
               boolean clickedWhileClosed = mc.gui.screen() == null;
               boolean movingInInventory = inventoryScreen && moving;
               boolean spookyClick = this.mode.get().equals("SpookyTime") && movingInInventory && clickPacket.slotNum() != -1;
               if (clickedWhileClosed || movingInInventory) {
                  this.pendingPackets.add(clickPacket);
                  this.waitingToClose = true;
                  if (spookyClick) {
                     int spookyDelay = clickPacket.containerInput() == ContainerInput.PICKUP ? 2 : 4;
                     this.tick = Math.max(this.tick, spookyDelay);
                     this.suppressNextInventoryUpdate = true;
                     this.suppressInventoryUpdatesUntil = System.currentTimeMillis() + 2000L;
                  }

                  if (clickedWhileClosed) {
                     this.scheduleProfileFlush(this.mode.get().equals("SpookyTime") && moving);
                  }

                  ci.cancel();
                  return;
               }
            }

            if (packet instanceof ServerboundContainerClosePacket closePacket && !this.pendingPackets.isEmpty() && (inventoryScreen || mc.gui.screen() == null)
               )
             {
               this.pendingClosePacket = closePacket;
               this.scheduleProfileFlush(this.mode.get().equals("SpookyTime") && moving);
               ci.cancel();
               return;
            }
         }

         if (this.mode.get().equals("Grim") && MoveUtils.isMoving() && mc.gui.screen() instanceof InventoryScreen) {
            if (packet instanceof ServerboundContainerClickPacket clickPacket) {
               this.pendingPackets.add(clickPacket);
               this.tick = 2;
               ci.cancel();
            } else {
               if (packet instanceof ServerboundContainerClosePacket closePacket) {
                  this.pendingClosePacket = closePacket;
                  if (this.grimVersion.get().equals("1.16.5")) {
                     this.delayedFlushTicks = 1;
                     this.waitingToClose = false;
                  } else {
                     this.waitingToClose = true;
                  }

                  this.pauseSprint();
                  ci.cancel();
               }
            }
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.mode.get().equals("SpookyTime") && this.suppressNextInventoryUpdate) {
         if (System.currentTimeMillis() > this.suppressInventoryUpdatesUntil) {
            this.suppressNextInventoryUpdate = false;
         } else {
            if (packet instanceof ClientboundContainerSetSlotPacket || packet instanceof ClientboundContainerSetContentPacket) {
               this.suppressNextInventoryUpdate = false;
               ci.cancel();
            }
         }
      }
   }

   private boolean isRstarProfileMode() {
      String selected = this.mode.get();
      return selected.equals("Lony/Cake") || selected.equals("HW&RW") || selected.equals("FunTime") || selected.equals("SpookyTime");
   }

   private void scheduleProfileFlush(boolean waitForStop) {
      long delay = this.mode.get().equals("Lony/Cake") ? 100L : (this.mode.get().equals("FunTime") ? 120L : 99L);
      this.profileFlushAt = System.currentTimeMillis() + delay;
      this.profileFlushTicks = !this.mode.get().equals("HW&RW") && !this.mode.get().equals("FunTime") ? 0 : 2;
      this.profileWaitForStop = waitForStop;
      this.waitingToClose = true;
   }

   private void pauseSprint() {
      if (!this.sprintPaused) {
         Sprint.pushPause(0L);
         this.sprintPaused = true;
      }
   }

   private void sendPendingPackets() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         this.flushingPackets = true;

         try {
            for (ServerboundContainerClickPacket packet : this.pendingPackets) {
               mc.getConnection().send(packet);
            }
         } finally {
            this.flushingPackets = false;
         }

         this.pendingPackets.clear();
      } else {
         this.pendingPackets.clear();
      }
   }

   private void flushQueuedPackets(boolean includeClose) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         this.sendPendingPackets();
         if (includeClose && this.pendingClosePacket != null) {
            this.flushingPackets = true;

            try {
               mc.getConnection().send(this.pendingClosePacket);
            } finally {
               this.flushingPackets = false;
            }

            this.pendingClosePacket = null;
         }
      } else {
         this.pendingPackets.clear();
         this.pendingClosePacket = null;
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.flushQueuedPackets(true);
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }

      this.waitingToClose = false;
      this.delayedFlushTicks = -1;
      this.profileFlushAt = -1L;
      this.profileFlushTicks = 0;
      this.profileWaitForStop = false;
      this.suppressNextInventoryUpdate = false;
      this.flushingPackets = false;
      this.tick = 0;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (this.tick != 0) {
         MovingUtil.setMoveVector(input, Vec2.ZERO);
         if (input.keyPresses != null) {
            input.keyPresses = new Input(false, false, false, false, false, input.keyPresses.shift(), false);
         }
      }
   }

   private static Key getBoundKey(KeyMapping mapping) {
      for (Field field : KeyMapping.class.getDeclaredFields()) {
         if (field.getType() == Key.class) {
            try {
               field.setAccessible(true);
               return (Key)field.get(mapping);
            } catch (Exception var6) {
            }
         }
      }

      return mapping.getDefaultKey();
   }
}
