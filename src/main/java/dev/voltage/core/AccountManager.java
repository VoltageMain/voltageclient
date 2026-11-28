package dev.voltage.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.voltage.mixin.MinecraftAccessor;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;

public final class AccountManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static final AccountManager INSTANCE = new AccountManager();
   private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
   private final List<AccountManager.Account> accounts = new ArrayList<>();
   private String lastUsed = "";
   private long lastIasSync;

   private AccountManager() {
      try {
         this.load();
      } catch (Throwable t) {
         t.printStackTrace();
      }
   }

   public List<AccountManager.Account> accounts() {
      return Collections.unmodifiableList(new ArrayList<>(this.accounts));
   }

   public String lastUsed() {
      return this.lastUsed;
   }

   public void restoreLastUsed() {
      this.synchronizeWithIas();
      if (this.lastUsed != null && !this.lastUsed.isBlank() && this.get(this.lastUsed) != null) {
         String current = Minecraft.getInstance().getUser().getName();
         if (!this.lastUsed.equalsIgnoreCase(current)) {
            this.login(this.lastUsed);
         }
      }
   }

   public void add(String username) {
      username = normalizeName(username);
      if (username != null) {
         if (this.get(username) != null) {
            this.login(username);
         } else {
            AccountManager.Account acc = new AccountManager.Account(username, false, System.currentTimeMillis(), DATE_FORMAT.format(new Date()));
            this.accounts.add(acc);
            IasAccountBridge.addOffline(username);
            this.login(username);
            this.save();
         }
      }
   }

   public void addRandom() {
      String nick = this.generateRandomNick();
      this.add(nick);
   }

   public void remove(String username) {
      this.accounts.removeIf(a -> a.username().equalsIgnoreCase(username));
      IasAccountBridge.remove(username);
      if (this.lastUsed.equalsIgnoreCase(username)) {
         this.lastUsed = "";
      }

      this.save();
   }

   private static String normalizeName(String username) {
      if (username == null) {
         return null;
      }

      String value = username.trim();
      return value.length() >= 1 && value.length() <= 16 && value.matches("[A-Za-z0-9_]+") ? value : null;
   }

   public void toggleFavorite(String username) {
      for (int i = 0; i < this.accounts.size(); i++) {
         AccountManager.Account a = this.accounts.get(i);
         if (a.username().equalsIgnoreCase(username)) {
            this.accounts
               .set(
                  i,
                  new AccountManager.Account(
                     a.username(), !a.favorite(), a.lastUsed(), a.createdDate() != null ? a.createdDate() : DATE_FORMAT.format(new Date())
                  )
               );
            break;
         }
      }

      this.save();
   }

   public AccountManager.Account get(String username) {
      for (AccountManager.Account a : this.accounts) {
         if (a.username().equalsIgnoreCase(username)) {
            return a;
         }
      }

      return null;
   }

   public void login(String username) {
      username = normalizeName(username);
      if (username != null) {
         if (IasAccountBridge.login(username)) {
            this.markUsed(username);
         } else {
            try {
               Minecraft mc = Minecraft.getInstance();
               if (mc != null) {
                  Constructor<?>[] ctors = User.class.getDeclaredConstructors();
                  if (ctors.length > 0) {
                     Constructor<?> ctor = ctors[0];
                     ctor.setAccessible(true);
                     Class<?>[] params = ctor.getParameterTypes();
                     Object[] args = new Object[params.length];

                     for (int i = 0; i < params.length; i++) {
                        if (params[i] == String.class) {
                           args[i] = i == 0 ? username : "";
                        } else if (params[i] == UUID.class) {
                           args[i] = UUID.randomUUID();
                        } else if (params[i] == Optional.class) {
                           args[i] = Optional.empty();
                        } else if (params[i].isEnum()) {
                           Object[] constants = params[i].getEnumConstants();
                           args[i] = constants != null && constants.length > 0 ? constants[0] : null;
                        }
                     }

                     User user = (User)ctor.newInstance(args);
                     if (mc instanceof MinecraftAccessor accessor) {
                        accessor.setUser(user);
                     }
                  }
               }

               this.lastUsed = username;
            } catch (Throwable t) {
               t.printStackTrace();
            }

            this.markUsed(username);
         }
      }
   }

   private void markUsed(String username) {
      this.lastUsed = username;

      for (int i = 0; i < this.accounts.size(); i++) {
         AccountManager.Account a = this.accounts.get(i);
         if (a.username().equalsIgnoreCase(username)) {
            this.accounts
               .set(
                  i,
                  new AccountManager.Account(
                     a.username(), a.favorite(), System.currentTimeMillis(), a.createdDate() != null ? a.createdDate() : DATE_FORMAT.format(new Date())
                  )
               );
            break;
         }
      }

      this.save();
   }

   public boolean synchronizeWithIas() {
      if (!IasAccountBridge.available()) {
         return false;
      }

      long now = System.currentTimeMillis();
      if (now - this.lastIasSync < 500L) {
         return true;
      }

      this.lastIasSync = now;
      boolean changed = false;

      for (IasAccountBridge.Entry entry : IasAccountBridge.accounts()) {
         if (this.get(entry.name()) == null) {
            this.accounts.add(new AccountManager.Account(entry.name(), false, 0L, DATE_FORMAT.format(new Date())));
            changed = true;
         }
      }

      for (AccountManager.Account account : List.copyOf(this.accounts)) {
         IasAccountBridge.addOffline(account.username());
      }

      if (changed) {
         this.save();
      }

      return true;
   }

   public boolean iasAvailable() {
      return IasAccountBridge.available();
   }

   public boolean openMicrosoftLogin(Screen parent) {
      return MicrosoftAuth.start(parent);
   }

   private String generateRandomNick() {
      return NickGenerator.generate(name -> this.get(name) != null);
   }

   private void load() {
      File file = this.storageFile();
      if (!file.exists()) {
         File legacy = new File("voltage", "accounts.json");
         if (legacy.exists()) {
            file = legacy;
         }
      }

      if (file.exists()) {
         try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            Type type = (new TypeToken<Map<String, Object>>() {}).getType();
            Map<String, Object> map = (Map<String, Object>)GSON.fromJson(reader, type);
            if (map != null) {
               if (map.containsKey("lastUsed")) {
                  this.lastUsed = map.get("lastUsed") instanceof String value ? value : "";
               }

               if (map.containsKey("accounts")) {
                  Type listType = (new TypeToken<List<AccountManager.Account>>() {}).getType();
                  List<AccountManager.Account> loaded = (List<AccountManager.Account>)GSON.fromJson(GSON.toJson(map.get("accounts")), listType);
                  if (loaded != null) {
                     this.accounts.clear();

                     for (AccountManager.Account account : loaded) {
                        String name = normalizeName(account.username());
                        if (name != null && this.get(name) == null) {
                           this.accounts
                              .add(
                                 new AccountManager.Account(
                                    name,
                                    account.favorite(),
                                    account.lastUsed(),
                                    account.createdDate() == null ? DATE_FORMAT.format(new Date()) : account.createdDate()
                                 )
                              );
                        }
                     }
                  }
               }
            }
         } catch (Throwable e) {
            e.printStackTrace();
         }
      }
   }

   private void save() {
      try {
         File file = this.storageFile();
         File dir = file.getParentFile();
         if (dir != null && !dir.exists()) {
            dir.mkdirs();
         }

         Map<String, Object> map = new HashMap<>();
         map.put("lastUsed", this.lastUsed);
         map.put("accounts", this.accounts);
         File temporary = new File(file.getParentFile(), file.getName() + ".tmp");

         try (Writer writer = Files.newBufferedWriter(temporary.toPath(), StandardCharsets.UTF_8)) {
            GSON.toJson(map, writer);
         }

         try {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (IOException ignored) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   private File storageFile() {
      Minecraft minecraft = Minecraft.getInstance();
      File gameDirectory = minecraft != null ? minecraft.gameDirectory : new File(".");
      return new File(gameDirectory, "voltage/accounts.json");
   }

   public record Account(String username, boolean favorite, long lastUsed, String createdDate) {
      public Account {
      }
   }
}
