package dev.voltage.utils.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

public final class DisplayInfo {
   private static final int DEFAULT_REFRESH_RATE = 60;

   private DisplayInfo() {
   }

   private static boolean isWindowValid() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc == null) {
            return false;
         }

         Window window = mc.getWindow();
         return window != null && window.handle() != 0L;
      } catch (Throwable throwable) {
         return false;
      }
   }

   public static int getInt() {
      if (!isWindowValid()) {
         return 60;
      }

      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getWindow() != null) {
            int rate = mc.getWindow().getRefreshRate();
            if (rate > 0) {
               return rate;
            }
         }

         long monitor = GLFW.glfwGetPrimaryMonitor();
         if (monitor == 0L) {
            return 60;
         }

         GLFWVidMode vidMode = GLFW.glfwGetVideoMode(monitor);
         return vidMode != null && vidMode.refreshRate() > 0 ? vidMode.refreshRate() : 60;
      } catch (Throwable throwable) {
         return 60;
      }
   }

   public static int getRefreshRate() {
      return getInt();
   }
}
