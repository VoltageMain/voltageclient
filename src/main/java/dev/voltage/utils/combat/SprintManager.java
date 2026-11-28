package dev.voltage.utils.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

public final class SprintManager {
   private static int dropTicksRemaining;
   private static LocalPlayer resetPlayer;
   private static final List<Runnable> resetActions = new ArrayList<>();
   private static boolean runActionsImmediately;
   private static List<Runnable> deferredActions = List.of();
   private static LocalPlayer deferredPlayer;
   private static int pendingTicks;

   private SprintManager() {
   }

   public static void tick() {
      if (dropTicksRemaining > 0) {
         dropTicksRemaining--;
      }

      Minecraft mc = Minecraft.getInstance();
      if (resetPlayer != null && mc.player != resetPlayer) {
         clearPendingReset();
      } else if (resetPlayer != null && pendingTicks > 0 && --pendingTicks == 0) {
         if (!ServerSprintTracker.isServerSprinting()) {
            finishPendingReset();
         } else {
            clearPendingReset();
         }
      }

      if (!deferredActions.isEmpty()) {
         List<Runnable> actions = deferredActions;
         boolean samePlayer = deferredPlayer == mc.player;
         deferredActions = List.of();
         deferredPlayer = null;
         if (samePlayer) {
            runActions(actions);
         }
      }
   }

   public static void armPreHitReset() {
      LocalPlayer player = Minecraft.getInstance().player;
      if (isMovingForReset(player) && player.isSprinting()) {
         if (dropTicksRemaining < 1) {
            dropTicksRemaining = 1;
         }
      }
   }

   public static boolean isMovingForReset(LocalPlayer player) {
      if (player != null && player.input != null && player.input.keyPresses != null) {
         Input keys = player.input.keyPresses;
         boolean hasMoveInput = keys.forward() || keys.backward() || keys.left() || keys.right();
         return hasMoveInput && player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4;
      } else {
         return false;
      }
   }

   public static boolean requestReset(LocalPlayer player, Runnable afterReset, boolean packetMode) {
      if (player != null && player.isSprinting() && isMovingForReset(player)) {
         if (resetPlayer != null && resetPlayer != player) {
            clearPendingReset();
         }

         if (resetPlayer == null) {
            resetPlayer = player;
            pendingTicks = 2;
            runActionsImmediately = packetMode;
         } else {
            runActionsImmediately |= packetMode;
         }

         if (afterReset != null) {
            resetActions.add(afterReset);
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean isResetPending(LocalPlayer player) {
      return player != null && resetPlayer == player;
   }

   public static void prepareSprintPacket(LocalPlayer player) {
      if (isResetPending(player)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.options != null) {
            mc.options.keySprint.setDown(false);
         }

         if (player.isSprinting()) {
            player.setSprinting(false);
         }
      }
   }

   public static void onSprintPacketSent(LocalPlayer player) {
      if (isResetPending(player) && !player.isSprinting() && !ServerSprintTracker.isServerSprinting()) {
         finishPendingReset();
      }
   }

   public static boolean shouldDropForwardImpulse() {
      return dropTicksRemaining > 0;
   }

   public static boolean isActive() {
      return dropTicksRemaining > 0 || resetPlayer != null;
   }

   public static void reset() {
      dropTicksRemaining = 0;
      clearPendingReset();
      deferredActions = List.of();
      deferredPlayer = null;
   }

   private static void finishPendingReset() {
      LocalPlayer completedPlayer = resetPlayer;
      List<Runnable> actions = List.copyOf(resetActions);
      boolean immediate = runActionsImmediately;
      clearPendingReset();
      if (immediate) {
         runActions(actions);
      } else if (!actions.isEmpty()) {
         deferredActions = actions;
         deferredPlayer = completedPlayer;
      }
   }

   private static void clearPendingReset() {
      resetPlayer = null;
      resetActions.clear();
      runActionsImmediately = false;
      pendingTicks = 0;
   }

   private static void runActions(List<Runnable> actions) {
      for (Runnable action : actions) {
         try {
            action.run();
         } catch (RuntimeException exception) {
            exception.printStackTrace();
         }
      }
   }
}
