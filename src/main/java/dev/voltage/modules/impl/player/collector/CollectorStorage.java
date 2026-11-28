package dev.voltage.modules.impl.player.collector;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voltage.Voltage;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class CollectorStorage {
   public static final CollectorStorage INSTANCE = new CollectorStorage();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final List<CollectorPreset> presets = new ArrayList<>();
   private int selectedIndex = -1;

   private CollectorStorage() {
      this.load();
   }

   public List<CollectorPreset> getPresets() {
      return this.presets;
   }

   public int getSelectedIndex() {
      if (this.presets.isEmpty()) {
         this.selectedIndex = -1;
         return -1;
      }

      if (this.selectedIndex < 0 || this.selectedIndex >= this.presets.size()) {
         this.selectedIndex = 0;
      }

      return this.selectedIndex;
   }

   public void setSelectedIndex(int index) {
      if (index >= 0 && index < this.presets.size()) {
         this.selectedIndex = index;
      } else if (this.presets.isEmpty()) {
         this.selectedIndex = -1;
      }
   }

   public CollectorPreset getActivePreset() {
      int idx = this.getSelectedIndex();
      return idx >= 0 && idx < this.presets.size() ? this.presets.get(idx) : null;
   }

   public CollectorPreset createNewPreset(String name) {
      if (name == null || name.trim().isEmpty()) {
         name = "Пресет " + (this.presets.size() + 1);
      }

      CollectorPreset preset = new CollectorPreset(name.trim());
      this.presets.add(preset);
      this.selectedIndex = this.presets.size() - 1;
      this.save();
      return preset;
   }

   public void deletePreset(int index) {
      if (index >= 0 && index < this.presets.size()) {
         this.presets.remove(index);
         if (this.presets.isEmpty()) {
            this.selectedIndex = -1;
         } else if (this.selectedIndex >= this.presets.size()) {
            this.selectedIndex = this.presets.size() - 1;
         }

         this.save();
      }
   }

   private File getFile() {
      File dir = new File(Minecraft.getInstance().gameDirectory, "voltage");
      if (!dir.exists()) {
         dir.mkdirs();
      }

      return new File(dir, "autocollector_presets.json");
   }

   public void save() {
      try {
         File file = this.getFile();
         JsonObject root = new JsonObject();
         root.addProperty("selected", this.selectedIndex);
         JsonArray array = new JsonArray();

         for (CollectorPreset preset : this.presets) {
            array.add(preset.toJson());
         }

         root.add("presets", array);

         try (FileWriter writer = new FileWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
         }
      } catch (Exception e) {
         Voltage.LOGGER.error("Failed to save AutoCollector presets", e);
      }
   }

   public void load() {
      this.presets.clear();
      this.selectedIndex = -1;
      File file = this.getFile();
      if (file.exists()) {
         try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.has("selected")) {
               this.selectedIndex = root.get("selected").getAsInt();
            }

            if (root.has("presets") && root.get("presets").isJsonArray()) {
               JsonArray array = root.getAsJsonArray("presets");

               for (int i = 0; i < array.size(); i++) {
                  this.presets.add(CollectorPreset.fromJson(array.get(i).getAsJsonObject()));
               }
            }
         } catch (Exception e) {
            Voltage.LOGGER.error("Failed to load AutoCollector presets", e);
         }

         if (this.presets.isEmpty()) {
            this.selectedIndex = -1;
         } else if (this.selectedIndex < 0 || this.selectedIndex >= this.presets.size()) {
            this.selectedIndex = 0;
         }
      }
   }
}
