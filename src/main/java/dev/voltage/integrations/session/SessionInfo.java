package dev.voltage.integrations.session;

import net.minecraft.client.Minecraft;

// Заглушка вместо удалённой лицензионной сессии протектора.
// Никаких нативных библиотек, никакой сети, никакого удалённого доступа.
// Никнейм для вотермарки/Discord RPC берётся из локального ника игры.
public final class SessionInfo {
   public static final String FALLBACK_USERNAME = "Leaked by @endware and @Glimca";

   private SessionInfo() {
   }

   public static void init() {
   }

   public static void refresh() {
   }

   public static String usernameOr(String fallback) {
      return fallback != null && !fallback.isBlank() ? fallback : FALLBACK_USERNAME;
   }

   public static String displayUsername() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getUser() != null) {
            String name = mc.getUser().getName();
            if (name != null && !name.isBlank()) {
               return name;
            }
         }
      } catch (Throwable ignored) {
      }
      return FALLBACK_USERNAME;
   }

   public static long uid() {
      return -1L;
   }

   public static int daysLeft() {
      return -1;
   }
}
