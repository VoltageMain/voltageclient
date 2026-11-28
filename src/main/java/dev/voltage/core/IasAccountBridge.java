package dev.voltage.core;

import dev.voltage.mixin.MinecraftAccessor;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;

final class IasAccountBridge {
   private static final String STORAGE = "ru.vidtu.ias.config.IASStorage";
   private static final String IAS = "ru.vidtu.ias.IAS";
   private static final String OFFLINE_ACCOUNT = "ru.vidtu.ias.account.OfflineAccount";
   private static final String LOGIN_HANDLER = "ru.vidtu.ias.auth.handlers.LoginHandler";

   private IasAccountBridge() {
   }

   static boolean openMicrosoftLogin(Screen parent) {
      if (!available()) {
         return false;
      }

      try {
         Class<?> type = Class.forName("ru.vidtu.ias.screen.MicrosoftCryptPopupScreen");
         Constructor<?> constructor = type.getDeclaredConstructor(Screen.class, Consumer.class);
         constructor.setAccessible(true);
         Consumer<Object> handler = account -> {
            try {
               List<Object> stored = (List<Object>)Class.forName("ru.vidtu.ias.config.IASStorage").getField("ACCOUNTS").get(null);
               String name = accountName(account);
               stored.removeIf(existing -> accountName(existing).equalsIgnoreCase(name));
               stored.add(account);
               save();
               AccountManager.INSTANCE.synchronizeWithIas();
            } catch (Throwable t) {
               log(t);
            }
         };
         Screen screen = (Screen)constructor.newInstance(parent, handler);
         Minecraft.getInstance().setScreenAndShow(screen);
         return true;
      } catch (Throwable t) {
         log(t);
         return false;
      }
   }

   static boolean available() {
      try {
         Class.forName("ru.vidtu.ias.config.IASStorage", false, IasAccountBridge.class.getClassLoader());
         return true;
      } catch (Throwable ignored) {
         return false;
      }
   }

   static List<IasAccountBridge.Entry> accounts() {
      List<IasAccountBridge.Entry> result = new ArrayList<>();

      try {
         Field field = Class.forName("ru.vidtu.ias.config.IASStorage").getField("ACCOUNTS");
         List<?> accounts = (List<?>)field.get(null);

         for (Object account : List.copyOf(accounts)) {
            String name = (String)account.getClass().getMethod("name").invoke(account);
            String type = (String)account.getClass().getMethod("type").invoke(account);
            if (name != null && !name.isBlank()) {
               result.add(new IasAccountBridge.Entry(name, type, account));
            }
         }
      } catch (Throwable t) {
         log(t);
      }

      return result;
   }

   static boolean addOffline(String name) {
      if (available() && find(name) == null) {
         try {
            Class<?> storage = Class.forName("ru.vidtu.ias.config.IASStorage");
            List<Object> accounts = (List<Object>)storage.getField("ACCOUNTS").get(null);
            Class<?> offline = Class.forName("ru.vidtu.ias.account.OfflineAccount");
            UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
            accounts.add(offline.getConstructor(String.class, UUID.class).newInstance(name, uuid));
            save();
            return true;
         } catch (Throwable t) {
            log(t);
            return false;
         }
      } else {
         return false;
      }
   }

   static void remove(String name) {
      if (available()) {
         try {
            Class<?> storage = Class.forName("ru.vidtu.ias.config.IASStorage");
            List<Object> accounts = (List<Object>)storage.getField("ACCOUNTS").get(null);
            boolean changed = accounts.removeIf(account -> name.equalsIgnoreCase(accountName(account)));
            if (changed) {
               save();
            }
         } catch (Throwable t) {
            log(t);
         }
      }
   }

   static boolean login(String name) {
      if (!available()) {
         return false;
      }

      IasAccountBridge.Entry entry = find(name);
      if (entry != null && !entry.handle().getClass().getName().equals("ru.vidtu.ias.account.OfflineAccount")) {
         try {
            Class<?> handlerType = Class.forName("ru.vidtu.ias.auth.handlers.LoginHandler");
            Object handler = Proxy.newProxyInstance(
               handlerType.getClassLoader(), new Class[]{handlerType}, (proxy, method, args) -> handleLoginCallback(method, args)
            );
            Method login = entry.handle().getClass().getMethod("login", handlerType, Runnable.class);
            login.invoke(entry.handle(), new Object[]{handler, (Runnable)IasAccountBridge::save});
            return true;
         } catch (Throwable t) {
            log(t);
            return false;
         }
      } else {
         return false;
      }
   }

   private static Object handleLoginCallback(Method method, Object[] args) {
      switch (method.getName()) {
         case "cancelled":
            return Boolean.FALSE;
         case "stage":
            return null;
         case "password":
            return CompletableFuture.completedFuture(null);
         case "success":
            if (args != null && args.length > 0 && args[0] != null) {
               applyLoginData(args[0]);
            }
            return null;
         case "error":
            if (args != null && args.length > 0) {
               Object detail = args[0];
               if (detail instanceof Throwable) {
                  log((Throwable)detail);
               }
            }
            return null;
         case "toString":
            return "VoltageIASLoginHandler";
         case "hashCode":
            return Integer.valueOf(System.identityHashCode(method));
         case "equals":
            return Boolean.FALSE;
         default:
            return null;
      }
   }

   private static void applyLoginData(Object data) {
      try {
         Class<?> type = data.getClass();
         String name = (String)type.getMethod("name").invoke(data);
         UUID uuid = (UUID)type.getMethod("uuid").invoke(data);
         String token = (String)type.getMethod("token").invoke(data);
         User user = new User(name, uuid, token == null ? "" : token, Optional.empty(), Optional.empty());
         Minecraft mc = Minecraft.getInstance();
         mc.execute(() -> {
            if (mc instanceof MinecraftAccessor accessor) {
               accessor.setUser(user);
            }
         });
      } catch (Throwable t) {
         log(t);
      }
   }

   private static IasAccountBridge.Entry find(String name) {
      for (IasAccountBridge.Entry entry : accounts()) {
         if (entry.name().equalsIgnoreCase(name)) {
            return entry;
         }
      }

      return null;
   }

   private static String accountName(Object account) {
      try {
         return (String)account.getClass().getMethod("name").invoke(account);
      } catch (Throwable ignored) {
         return "";
      }
   }

   private static void save() {
      try {
         Class.forName("ru.vidtu.ias.IAS").getMethod("saveStorage").invoke(null);
      } catch (Throwable t) {
         log(t);
      }
   }

   private static void log(Throwable t) {
      System.err.println("[Voltage/IAS] " + t);
   }

   record Entry(String name, String type, Object handle) {
      Entry {
      }
   }
}
