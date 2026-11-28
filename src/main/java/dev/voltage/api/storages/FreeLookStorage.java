package dev.voltage.api.storages;

import net.minecraft.client.Minecraft;

public class FreeLookStorage {
   private static boolean active;
   private static float freeYaw;
   private static float freePitch;

   public static boolean isActive() {
      return active;
   }

   public static void setActive(boolean activeVal) {
      active = activeVal;
   }

   public static float getFreeYaw() {
      Minecraft mc = Minecraft.getInstance();
      if (!active && mc.player != null) {
         freeYaw = mc.player.getYRot();
      }

      return freeYaw;
   }

   public static void setFreeYaw(float yaw) {
      freeYaw = yaw;
   }

   public static float getFreePitch() {
      Minecraft mc = Minecraft.getInstance();
      if (!active && mc.player != null) {
         freePitch = mc.player.getXRot();
      }

      return freePitch;
   }

   public static void setFreePitch(float pitch) {
      freePitch = pitch;
   }
}
