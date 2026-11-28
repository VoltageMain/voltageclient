package dev.voltage.api.storages;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class FriendStorage {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final List<String> friends = new ArrayList<>();

   public FriendStorage() {
      this.load();
   }

   public List<String> getFriends() {
      return this.friends;
   }

   public synchronized void add(String friend) {
      if (!friend.isEmpty() && !this.friends.contains(friend)) {
         this.friends.add(friend);
         this.save();
      }
   }

   public synchronized void remove(String friend) {
      if (this.friends.remove(friend)) {
         this.save();
      }
   }

   public synchronized void clear() {
      if (!this.friends.isEmpty()) {
         this.friends.clear();
         this.save();
      }
   }

   public boolean isFriend(String friend) {
      return this.friends.contains(friend);
   }

   public boolean isEmpty() {
      return this.friends.isEmpty();
   }

   private Path file() {
      return Minecraft.getInstance().gameDirectory.toPath().resolve("voltage").resolve("friends.json");
   }

   private synchronized void load() {
      try {
         Path file = this.file();
         if (Files.isRegularFile(file)) {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("friends") && root.get("friends").isJsonArray()) {
               for (JsonElement entry : root.getAsJsonArray("friends")) {
                  this.addLoaded(entry.getAsString());
               }
            }

            return;
         }

         Path legacyFile = file.resolveSibling("friends.txt");
         if (Files.isRegularFile(legacyFile)) {
            Files.readAllLines(legacyFile, StandardCharsets.UTF_8).forEach(this::addLoaded);
            if (!this.friends.isEmpty()) {
               this.save();
            }
         }
      } catch (IOException var5) {
      }
   }

   private void addLoaded(String name) {
      String friend = name.trim();
      if (!friend.isEmpty() && !this.friends.contains(friend)) {
         this.friends.add(friend);
      }
   }

   private void save() {
      try {
         Path file = this.file();
         Files.createDirectories(file.getParent());
         Path temp = file.resolveSibling(file.getFileName() + ".tmp");
         JsonObject root = new JsonObject();
         JsonArray entries = new JsonArray();
         this.friends.forEach(entries::add);
         root.add("friends", entries);
         Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);

         try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (IOException ignored) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException var7) {
      }
   }
}
