package dev.voltage.modules.impl.player.autobuy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voltage.utils.client.NotificationManager;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class AutoBuyStorage {
   public static final AutoBuyStorage INSTANCE = new AutoBuyStorage();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final File configFile;
   private final List<AutoBuyItem> items = new CopyOnWriteArrayList<>();
   private final List<AutoBuyHistoryEntry> buyHistory = new CopyOnWriteArrayList<>();

   private AutoBuyStorage() {
      File dir = new File(Minecraft.getInstance().gameDirectory, "voltage");
      if (!dir.exists()) {
         dir.mkdirs();
      }

      this.configFile = new File(dir, "autobuy.json");
      this.loadDefaultItems();
      this.loadUserConfig();
   }

   public List<AutoBuyItem> getItems() {
      return this.items;
   }

   public List<AutoBuyItem> getEnabledItems() {
      List<AutoBuyItem> enabled = new ArrayList<>();

      for (AutoBuyItem item : this.items) {
         if (item.isEnabled()) {
            enabled.add(item);
         }
      }

      return enabled;
   }

   public List<AutoBuyHistoryEntry> getHistory() {
      return this.buyHistory;
   }

   public List<AutoBuyHistoryEntry> getBuyHistory() {
      return this.buyHistory;
   }

   public void addHistory(ItemStack stack, String name, int count, long price, int ping) {
      this.buyHistory.add(0, new AutoBuyHistoryEntry(stack, name, count, price, ping));
      if (this.buyHistory.size() > 50) {
         this.buyHistory.remove(this.buyHistory.size() - 1);
      }
   }

   public AutoBuyItem findMatchingItem(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         for (AutoBuyItem item : this.items) {
            if (item.isEnabled() && item.matches(stack)) {
               return item;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public void addCustomItem(ItemStack stack, double maxPrice, double minDiscount) {
      if (stack != null && !stack.isEmpty()) {
         String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
         String name = stack.getHoverName().getString().replaceAll("§.", "").trim();
         String key = normalizeItemKey(name);
         AutoBuyItem existing = this.items.stream().filter(i -> normalizeItemKey(i.getName()).equals(key)).findFirst().orElse(null);
         if (existing != null) {
            existing.setEnabled(true);
            if (maxPrice > 0.0) {
               existing.setMaxPrice(maxPrice);
            }

            if (minDiscount > 0.0) {
               existing.setMinDiscount(minDiscount);
            }

            NotificationManager.success("Обновлен предмет в AutoBuy: " + name);
         } else {
            AutoBuyItem newItem = new AutoBuyItem(id, name, "Кастомные", name, "", true, true, maxPrice, minDiscount > 0.0 ? minDiscount : 30.0, "", "");
            ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
            if (lore != null) {
               List<String> keywords = new ArrayList<>();
               lore.lines().forEach(c -> {
                  String str = c.getString().replaceAll("§.", "").trim();
                  if (!str.isEmpty() && str.length() > 3) {
                     keywords.add(str);
                  }
               });
               newItem.setLoreKeywords(keywords);
            }

            this.items.add(0, newItem);
            NotificationManager.success("Добавлен предмет в AutoBuy: " + name);
         }

         this.save();
      }
   }

   public void loadDefaultItems() {
      this.items.clear();
      this.loadHolyWorldDonateItems();
      this.loadInfinityEternityGear();
      this.deduplicateItems();
   }

   private void loadHolyWorldDonateItems() {
      try (InputStream in = this.getClass().getResourceAsStream("/assets/voltage/donate_items.json")) {
         if (in != null) {
            InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.has("holy")) {
               JsonObject holy = root.getAsJsonObject("holy");
               if (holy.has("sphere")) {
                  for (JsonElement el : holy.getAsJsonArray("sphere")) {
                     JsonObject obj = el.getAsJsonObject();
                     String id = obj.get("item").getAsString();
                     String rawName = obj.get("name").getAsString();
                     String name = rawName;
                     if (!name.toLowerCase(Locale.ROOT).contains("сфера")) {
                        name = "Сфера " + rawName;
                     }

                     String query = rawName.replace("сфера", "").replace("Сфера", "").trim();
                     if (query.isEmpty()) {
                        query = "сфера";
                     }

                     String match = query;
                     String nbtKey = obj.has("nbtKey") ? obj.get("nbtKey").getAsString() : "";
                     String texture = obj.has("texture") ? obj.get("texture").getAsString() : "";
                     AutoBuyItem item = new AutoBuyItem(id, name, "Сферы", query, match, false, false, 0.0, 30.0, texture, nbtKey);
                     this.items.add(item);
                  }
               }

               if (holy.has("talisman")) {
                  for (JsonElement el : holy.getAsJsonArray("talisman")) {
                     JsonObject obj = el.getAsJsonObject();
                     String id = obj.get("item").getAsString();
                     String rawName = obj.get("name").getAsString();
                     String name = rawName;
                     if (!name.toLowerCase(Locale.ROOT).contains("талисман")) {
                        name = "Талисман " + rawName;
                     }

                     String query = rawName.replace("талисман", "").replace("Талисман", "").trim();
                     if (query.isEmpty()) {
                        query = "талисман";
                     }

                     String match = query;
                     String nbtKey = obj.has("nbtKey") ? obj.get("nbtKey").getAsString() : "";
                     String texture = obj.has("texture") ? obj.get("texture").getAsString() : "";
                     AutoBuyItem item = new AutoBuyItem(id, name, "Талисманы", query, match, false, false, 0.0, 30.0, texture, nbtKey);
                     this.items.add(item);
                  }
               }

               if (holy.has("consumable")) {
                  for (JsonElement el : holy.getAsJsonArray("consumable")) {
                     JsonObject obj = el.getAsJsonObject();
                     String id = obj.get("item").getAsString();
                     String name = obj.get("name").getAsString();
                     String nbtKey = obj.has("nbtKey") ? obj.get("nbtKey").getAsString() : "";
                     AutoBuyItem item = new AutoBuyItem(id, name, "Расходники", name, name, true, false, 0.0, 30.0, "", nbtKey);
                     this.items.add(item);
                  }
               }
            }
         }
      } catch (Exception var18) {
      }
   }

   private void loadInfinityEternityGear() {
      String[] prefixes = new String[]{"Infinity", "Eternity"};
      String[][] armorTypes = new String[][]{
         {"Шлем", "minecraft:netherite_helmet"},
         {"Нагрудник", "minecraft:netherite_chestplate"},
         {"Поножи", "minecraft:netherite_leggings"},
         {"Ботинки", "minecraft:netherite_boots"},
         {"Меч", "minecraft:netherite_sword"},
         {"Кирка", "minecraft:netherite_pickaxe"},
         {"Топор", "minecraft:netherite_axe"},
         {"Лук", "minecraft:bow"},
         {"Арбалет", "minecraft:crossbow"}
      };

      for (String prefix : prefixes) {
         for (String[] gear : armorTypes) {
            String name = gear[0] + " " + prefix;
            String id = gear[1];
            AutoBuyItem item = new AutoBuyItem(id, name, "Infinity / Eternity", name, prefix, false, false, 0.0, 30.0, "", "");
            this.items.add(item);
         }
      }

      this.items
         .add(new AutoBuyItem("minecraft:golden_helmet", "Шлем солнца", "Infinity / Eternity", "Шлем солнца", "солнца", false, false, 0.0, 30.0, "", ""));
   }

   public void deduplicateItems() {
      Map<String, AutoBuyItem> uniqueMap = new LinkedHashMap<>();

      for (AutoBuyItem item : this.items) {
         String key = normalizeItemKey(item.getName());
         if (!uniqueMap.containsKey(key)) {
            uniqueMap.put(key, item);
         }
      }

      this.items.clear();
      this.items.addAll(uniqueMap.values());
   }

   public void loadUserConfig() {
      if (this.configFile.exists()) {
         try (FileReader reader = new FileReader(this.configFile, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.has("items")) {
               for (JsonElement el : root.getAsJsonArray("items")) {
                  if (el.isJsonObject()) {
                     JsonObject obj = el.getAsJsonObject();
                     String name = obj.has("name") ? obj.get("name").getAsString() : "";
                     if (!name.isEmpty()) {
                        String lowerName = name.toLowerCase(Locale.ROOT);
                        if (!lowerName.contains("взрывчатое")
                           && !lowerName.contains("победителя")
                           && !lowerName.contains("бутылек")
                           && !lowerName.contains("зелье")
                           && !lowerName.contains("жемчуг")
                           && !lowerName.contains("стрела")
                           && !lowerName.contains("талисман flash")
                           && !lowerName.contains("талисман флеш")
                           && !lowerName.contains("талисман cerber")
                           && !lowerName.contains("талисман цербер")
                           && !lowerName.contains("талисман immortal")
                           && !lowerName.contains("талисман иммортал")
                           && !lowerName.contains("талисман armortality")
                           && !lowerName.contains("талисман арморталити")
                           && !lowerName.contains("сфера infinity")
                           && !lowerName.contains("сфера инфинити")
                           && !lowerName.contains("сфера cerber")
                           && !lowerName.contains("сфера цербер")) {
                           String normName = normalizeItemKey(name);
                           AutoBuyItem target = this.items.stream().filter(i -> normalizeItemKey(i.getName()).equals(normName)).findFirst().orElse(null);
                           if (target == null && obj.has("id") && obj.has("category") && obj.get("category").getAsString().equals("Кастомные")) {
                              target = new AutoBuyItem();
                              target.setId(obj.get("id").getAsString());
                              target.setName(name);
                              target.setCategory("Кастомные");
                              target.setQuery(obj.has("query") ? obj.get("query").getAsString() : name);
                              target.setMatch(obj.has("match") ? obj.get("match").getAsString() : "");
                              target.setTexture(obj.has("texture") ? obj.get("texture").getAsString() : "");
                              target.setNbtKey(obj.has("nbtKey") ? obj.get("nbtKey").getAsString() : "");
                              target.setEnabled(false);
                              this.items.add(target);
                           }

                           if (target != null) {
                              if (obj.has("enabled")) {
                                 target.setEnabled(obj.get("enabled").getAsBoolean());
                              }

                              if (obj.has("maxPrice")) {
                                 target.setMaxPrice(obj.get("maxPrice").getAsDouble());
                              }

                              if (obj.has("minDiscount")) {
                                 target.setMinDiscount(obj.get("minDiscount").getAsDouble());
                              }

                              if (obj.has("marketPrice")) {
                                 target.setMarketPrice(obj.get("marketPrice").getAsDouble());
                              }
                           }
                        }
                     }
                  }
               }
            }
         } catch (Exception var13) {
         }
      }
   }

   public void save() {
      try {
         JsonObject root = new JsonObject();
         JsonArray arr = new JsonArray();

         for (AutoBuyItem item : this.items) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", item.getId());
            obj.addProperty("name", item.getName());
            obj.addProperty("category", item.getCategory());
            obj.addProperty("query", item.getQuery());
            obj.addProperty("match", item.getMatch());
            obj.addProperty("enabled", item.isEnabled());
            obj.addProperty("maxPrice", item.getMaxPrice());
            obj.addProperty("minDiscount", item.getMinDiscount());
            obj.addProperty("marketPrice", item.getMarketPrice());
            if (!item.getTexture().isEmpty()) {
               obj.addProperty("texture", item.getTexture());
            }

            if (!item.getNbtKey().isEmpty()) {
               obj.addProperty("nbtKey", item.getNbtKey());
            }

            arr.add(obj);
         }

         root.add("items", arr);

         try (FileWriter writer = new FileWriter(this.configFile, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
         }
      } catch (Exception var8) {
      }
   }

   public static String normalizeItemKey(String text) {
      if (text == null) {
         return "";
      }

      String s = text.replaceAll("(?i)[§&][0-9a-fk-orx]", "")
         .replace("Iɴғɪɴɪᴛʏ", "infinity")
         .replace("ɪɴғɪɴɪᴛʏ", "infinity")
         .replace("ᴇᴛᴇʀɴɪᴛʏ", "eternity")
         .replace("sᴛɪɴɢᴇʀ", "stinger")
         .replace("ᴀʀᴍᴏʀᴛᴀʟɪᴛʏ", "armortality")
         .replace("ɪᴍᴍᴏʀᴛᴀʟ", "immortal")
         .replace("ғʟᴀsʜ", "flash")
         .replace("ᴄᴇʀʙᴇʀ", "cerber")
         .replace("Ё", "е")
         .replace("ё", "е")
         .replace("инфинити", "infinity")
         .replace("этернити", "eternity")
         .replace("стингер", "stinger")
         .replace("арморталити", "armortality")
         .replace("имморталити", "immortal")
         .replace("иммортал", "immortal")
         .replace("флеша", "flash")
         .replace("флеш", "flash")
         .replace("цербера", "cerber")
         .replace("цербер", "cerber")
         .replaceAll("\\s+", " ")
         .trim()
         .toLowerCase(Locale.ROOT);
      String[] parts = s.split(" ");
      Arrays.sort(parts);
      return String.join(" ", parts);
   }
}
