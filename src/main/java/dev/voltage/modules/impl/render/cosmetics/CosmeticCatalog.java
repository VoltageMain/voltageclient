package dev.voltage.modules.impl.render.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voltage.gui.ClientSettings;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class CosmeticCatalog {
   public static final CosmeticCatalog INSTANCE = new CosmeticCatalog();
   private final List<CosmeticEntry> all = new ArrayList<>();
   private final Map<CosmeticCategory, List<CosmeticEntry>> byCategory = new EnumMap<>(CosmeticCategory.class);
   private final Map<CosmeticCategory, CosmeticEntry> equipped = new EnumMap<>(CosmeticCategory.class);
   private boolean loaded;

   private CosmeticCatalog() {
      for (CosmeticCategory category : CosmeticCategory.values()) {
         this.byCategory.put(category, new ArrayList<>());
      }
   }

   public synchronized void load() {
      if (this.loaded) {
         return;
      }

      this.loaded = true;

      try (InputStream stream = CosmeticCatalog.class.getResourceAsStream("/assets/voltage/cosmetics/catalog.json")) {
         if (stream != null) {
            JsonArray array = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();

            for (JsonElement element : array) {
               if (!element.isJsonObject()) {
                  continue;
               }

               CosmeticEntry entry = parse(element.getAsJsonObject());
               if (entry != null) {
                  this.all.add(entry);
                  this.byCategory.get(entry.category()).add(entry);
               }
            }
         }
      } catch (Exception ignored) {
      }

      for (CosmeticCategory category : CosmeticCategory.values()) {
         String slug = ClientSettings.equippedCosmetic(category.name());
         if (slug != null && !slug.isBlank()) {
            for (CosmeticEntry entry : this.byCategory.get(category)) {
               if (entry.slug().equals(slug)) {
                  this.equipped.put(category, entry);
                  break;
               }
            }
         }
      }
   }

   private static CosmeticEntry parse(JsonObject object) {
      try {
         String slug = string(object, "slug", "");
         String name = string(object, "name", slug);
         CosmeticCategory category = CosmeticCategory.valueOf(string(object, "category", "WINGS"));
         String model = object.has("model") && !object.get("model").isJsonNull() ? object.get("model").getAsString() : null;
         String texture = string(object, "texture", null);
         String preview = string(object, "preview", null);
         String animation = object.has("animation") && !object.get("animation").isJsonNull() ? object.get("animation").getAsString() : null;
         CosmeticSlot slot = CosmeticSlot.fromName(string(object, "slot", "BODY"));
         float x = number(object, "x", 0.0F);
         float y = number(object, "y", 0.0F);
         float z = number(object, "z", 0.0F);
         float yaw = number(object, "yaw", 0.0F);
         float pitch = number(object, "pitch", 0.0F);
         float roll = number(object, "roll", 0.0F);
         float scaleX = number(object, "scaleX", 1.0F);
         float scaleY = number(object, "scaleY", 1.0F);
         float scaleZ = number(object, "scaleZ", 1.0F);
         return new CosmeticEntry(slug, name, category, model, texture, preview, animation, slot, x, y, z, yaw, pitch, roll, scaleX, scaleY, scaleZ);
      } catch (Exception exception) {
         return null;
      }
   }

   private static String string(JsonObject object, String key, String fallback) {
      return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : fallback;
   }

   private static float number(JsonObject object, String key, float fallback) {
      return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsFloat() : fallback;
   }

   public List<CosmeticEntry> all() {
      this.load();
      return Collections.unmodifiableList(this.all);
   }

   public List<CosmeticEntry> byCategory(CosmeticCategory category) {
      this.load();
      return Collections.unmodifiableList(this.byCategory.get(category));
   }

   public CosmeticEntry equipped(CosmeticCategory category) {
      this.load();
      return this.equipped.get(category);
   }

   public boolean isEquipped(CosmeticEntry entry) {
      return entry != null && this.equipped(entry.category()) == entry;
   }

   public void equip(CosmeticEntry entry) {
      if (entry != null) {
         this.load();
         this.equipped.put(entry.category(), entry);
         ClientSettings.setEquippedCosmetic(entry.category().name(), entry.slug());
         ClientSettings.save();
      }
   }

   public void unequip(CosmeticCategory category) {
      this.load();
      this.equipped.remove(category);
      ClientSettings.setEquippedCosmetic(category.name(), "");
      ClientSettings.save();
   }
}
