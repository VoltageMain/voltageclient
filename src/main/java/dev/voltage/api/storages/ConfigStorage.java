package dev.voltage.api.storages;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.ClientSettings;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ConfigStorage {
   private static final Logger LOGGER = LoggerFactory.getLogger("Voltage/Configs");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String DEFAULT_CONFIG = "autocfg";
   private final File dir;
   private final File stateFile;
   private String activeConfig = "";
   private boolean loading = false;
   private volatile boolean dirty;
   private volatile long lastDirtyMs;

   public ConfigStorage() {
      this.dir = new File(Minecraft.getInstance().gameDirectory, "voltage/configs");
      if (!this.dir.exists()) {
         this.dir.mkdirs();
      }

      this.stateFile = new File(this.dir.getParentFile(), "state.properties");
      this.activeConfig = this.readActiveConfig();
   }

   public File getDir() {
      return this.dir;
   }

   public String getActiveConfig() {
      return this.activeConfig;
   }

   public void setActiveConfig(String activeConfig) {
      this.activeConfig = activeConfig == null ? "" : activeConfig;
      this.writeState();
   }

   private String readActiveConfig() {
      if (!this.stateFile.isFile()) {
         return "";
      }

      Properties properties = new Properties();
      try (FileReader reader = new FileReader(this.stateFile, StandardCharsets.UTF_8)) {
         properties.load(reader);
         return properties.getProperty("active", "").trim();
      } catch (Exception ignored) {
         return "";
      }
   }

   private void writeState() {
      try {
         File parent = this.stateFile.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }

         Properties properties = new Properties();
         properties.setProperty("active", this.activeConfig);
         try (FileWriter writer = new FileWriter(this.stateFile, StandardCharsets.UTF_8)) {
            properties.store(writer, "Voltage config state");
         }
      } catch (Exception ignored) {
      }
   }

   public List<ConfigStorage.Config> listConfigs() {
      List<ConfigStorage.Config> list = new ArrayList<>();
      File[] files = this.dir.listFiles((d, namex) -> namex.toLowerCase(Locale.ROOT).endsWith(".voltage"));
      if (files != null) {
         SimpleDateFormat df = new SimpleDateFormat("HH:mm dd.MM.yy", Locale.ROOT);

         for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 10);
            String lastUpdated = df.format(new Date(file.lastModified()));
            list.add(new ConfigStorage.Config(name, lastUpdated));
         }
      }

      list.sort((c1, c2) -> c1.name().compareToIgnoreCase(c2.name()));
      return list;
   }

   public void saveConfig(String name) throws Exception {
      this.write(name);
      this.activeConfig = name;
      this.writeState();
   }

   /**
    * Сохраняет текущее состояние в активный конфиг, не меняя его имя.
    * Именно это вызывает автосейв: раньше он писал в "autocfg" и затирал
    * выбранный пользователем конфиг, поэтому после перезапуска грузился старый.
    */
   public static void saveActive() {
      ConfigStorage storage = ClientCore.INSTANCE != null ? ClientCore.INSTANCE.configStorage() : null;
      if (storage == null || storage.loading) {
         return;
      }

      try {
         storage.write(storage.activeConfig.isBlank() ? DEFAULT_CONFIG : storage.activeConfig);
      } catch (Exception ignored) {
      }
   }

   private void write(String name) throws Exception {
      JsonObject json = new JsonObject();
      JsonObject modulesJson = new JsonObject();

      for (Module module : ClientCore.INSTANCE.modules().modules()) {
         JsonObject moduleJson = new JsonObject();
         moduleJson.addProperty("enabled", module.isEnabled());
         moduleJson.addProperty("bind", module.bind());
         JsonObject settingsJson = new JsonObject();

         for (Setting<?> setting : module.settings()) {
            String key = settingKey(setting);
            if (setting instanceof BooleanSetting booleanSetting) {
               settingsJson.addProperty(key, booleanSetting.get());
            } else if (setting instanceof SliderSetting sliderSetting) {
               settingsJson.addProperty(key, sliderSetting.get());
            } else if (setting instanceof ModeSetting modeSetting) {
               settingsJson.addProperty(key, modeSetting.get());
            } else if (setting instanceof ColorSetting colorSetting) {
               settingsJson.addProperty(key, colorSetting.get());
            } else if (setting instanceof BindSetting bindSetting) {
               settingsJson.addProperty(key, bindSetting.get());
            } else if (setting instanceof TextSetting textSetting) {
               settingsJson.addProperty(key, textSetting.get());
            } else if (setting instanceof MultiSetting multiSetting) {
               JsonArray arr = new JsonArray();

               for (String val : multiSetting.get()) {
                  arr.add(val);
               }

               settingsJson.add(key, arr);
            }
         }

         moduleJson.add("settings", settingsJson);
         modulesJson.add(module.name(), moduleJson);
      }

      json.add("modules", modulesJson);
      if (Theme.currentTheme != null) {
         json.addProperty("theme", Theme.currentTheme.name());
      }

      // Свой акцент (пипетка в настройках UI) не входит в пресет, поэтому
      // храним его отдельно — иначе после перезапуска цвет сбрасывался на тему.
      json.addProperty("accent", Theme.ACCENT);

      File file = new File(this.dir, name + ".voltage");
      File tmp = new File(this.dir, name + ".voltage.tmp");

      try (FileWriter writer = new FileWriter(tmp, StandardCharsets.UTF_8)) {
         GSON.toJson(json, writer);
      }

      try {
         Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         tmp.delete();
         throw e;
      }
   }

   public boolean isLoading() {
      return this.loading;
   }

   /**
    * Любое изменение настройки помечает конфиг грязным; tick() через дебаунс
    * сохраняет активный конфиг. Так автосохранение не зависит от точечных хуков в GUI.
    */
   public static void markDirty() {
      ConfigStorage storage = ClientCore.INSTANCE != null ? ClientCore.INSTANCE.configStorage() : null;
      if (storage != null && !storage.loading) {
         storage.dirty = true;
         storage.lastDirtyMs = System.currentTimeMillis();
      }
   }

   public void tick() {
      if (this.dirty && !this.loading && System.currentTimeMillis() - this.lastDirtyMs >= 3000L) {
         this.dirty = false;
         try {
            this.write(this.activeConfig.isBlank() ? DEFAULT_CONFIG : this.activeConfig);
         } catch (Exception e) {
            this.dirty = true;
         }
      }
   }

   public void loadConfig(String name) throws Exception {
      this.loading = true;

      try {
         File file = new File(this.dir, name + ".voltage");
         if (!file.exists()) {
            throw new IllegalArgumentException("Config file does not exist: " + name);
         }

         JsonObject json;
         try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
         }

         if (json == null || !json.has("modules")) {
            throw new IllegalStateException("Config has no module data: " + name);
         }

         this.applyTheme(json);
         JsonObject modulesJson = json.getAsJsonObject("modules");
         List<Module> modules = ClientCore.INSTANCE.modules().modules();

         // Сначала настройки, потом enabled: onEnable должен видеть финальные значения.
         for (Module module : modules) {
            JsonObject moduleJson = resolveModuleJson(modulesJson, module);
            if (moduleJson != null && moduleJson.has("settings")) {
               try {
                  this.applySettings(module, moduleJson.getAsJsonObject("settings"));
               } catch (Throwable t) {
                  LOGGER.warn("Failed to apply settings of module '{}' from config '{}'", module.name(), name, t);
               }
            }
         }

         for (Module module : modules) {
            JsonObject moduleJson = resolveModuleJson(modulesJson, module);
            if (moduleJson == null) {
               continue;
            }

            try {
               if (moduleJson.has("bind")) {
                  module.setBind(moduleJson.get("bind").getAsInt());
               }
            } catch (Throwable t) {
               LOGGER.warn("Failed to apply bind of module '{}' from config '{}'", module.name(), name, t);
            }

            try {
               if (moduleJson.has("enabled")) {
                  module.setEnabled(moduleJson.get("enabled").getAsBoolean());
               }
            } catch (Throwable t) {
               // onEnable/onDisable может обращаться к ещё не готовому клиенту (mc.gui, mc.player).
               // Это не должно ронять загрузку остальных модулей.
               LOGGER.warn("Failed to toggle module '{}' while loading config '{}'", module.name(), name, t);
            }
         }

         this.activeConfig = name;
         this.writeState();
      } finally {
         this.loading = false;
      }
   }

   private void applyTheme(JsonObject json) {
      try {
         if (json.has("theme")) {
            String themeName = json.get("theme").getAsString();

            for (Theme.ThemePreset preset : Theme.ThemePreset.values()) {
               if (preset.name().equalsIgnoreCase(themeName) || preset.name.equalsIgnoreCase(themeName)) {
                  Theme.applyTheme(preset);
                  break;
               }
            }
         }

         if (json.has("accent")) {
            ClientSettings.setClientColor(json.get("accent").getAsInt());
         }
      } catch (Exception ignored) {
      }
   }

   private static JsonObject resolveModuleJson(JsonObject modulesJson, Module module) {
      try {
         if (modulesJson.has(module.name()) && modulesJson.get(module.name()).isJsonObject()) {
            return modulesJson.getAsJsonObject(module.name());
         }

         if ("WetWorld".equals(module.name()) && modulesJson.has("RayTrace") && modulesJson.get("RayTrace").isJsonObject()) {
            return modulesJson.getAsJsonObject("RayTrace");
         }
      } catch (Throwable ignored) {
      }

      return null;
   }

   private static String settingKey(Setting<?> setting) {
      return setting.section() + "/" + setting.name();
   }

   private void applySettings(Module module, JsonObject settingsJson) {
      for (Setting<?> setting : module.settings()) {
         // Ключ = секция + имя, иначе настройки с одинаковым именем в разных
         // секциях (например Speed «Скорость» в Entity и Polar) перезатирают
         // друг друга. Для старых конфигов падаем обратно на голое имя.
         JsonElement valElement = settingsJson.get(settingKey(setting));
         if (valElement == null) {
            valElement = settingsJson.get(setting.name());
         }

         if (valElement == null
            && ("Глянец".equals(setting.name()) || "Сила отсвета".equals(setting.name()) || "Отражение неба".equals(setting.name()))) {
            valElement = settingsJson.get("Глянец");
            if (valElement == null) {
               valElement = settingsJson.get("Сила отсвета");
            }

            if (valElement == null) {
               valElement = settingsJson.get("Отражение неба");
            }

            if (valElement == null) {
               valElement = settingsJson.get("Отражения");
            }
         }

         if (valElement == null && "Блик света".equals(setting.name())) {
            valElement = settingsJson.get("Блик солнца");
         }

         if (valElement == null && "Кастомный туман".equals(setting.name())) {
            valElement = settingsJson.get("Объемный туман");
         }

         if (valElement == null || valElement.isJsonNull()) {
            continue;
         }

         try {
            if (setting instanceof BooleanSetting booleanSetting) {
               booleanSetting.set(valElement.getAsBoolean());
            } else if (setting instanceof SliderSetting sliderSetting) {
               sliderSetting.set(valElement.getAsDouble());
            } else if (setting instanceof ModeSetting modeSetting) {
               String targetMode = valElement.getAsString();
               if (modeSetting.containsMode(targetMode)) {
                  modeSetting.set(targetMode);
               }
            } else if (setting instanceof ColorSetting colorSetting) {
               colorSetting.set(valElement.getAsInt());
            } else if (setting instanceof BindSetting bindSetting) {
               bindSetting.set(valElement.getAsInt());
            } else if (setting instanceof TextSetting textSetting) {
               textSetting.set(repairUtf8(valElement.getAsString()));
            } else if (setting instanceof MultiSetting multiSetting) {
               JsonArray arr = valElement.getAsJsonArray();
               List<String> targetList = new ArrayList<>();

               for (JsonElement el : arr) {
                  targetList.add(repairUtf8(el.getAsString()));
               }

               for (String option : multiSetting.options()) {
                  boolean shouldBeSelected = targetList.contains(option);
                  boolean isSelected = multiSetting.isSelected(option);
                  if (shouldBeSelected != isSelected) {
                     multiSetting.toggle(option);
                  }
               }
            }
         } catch (Throwable t) {
            LOGGER.warn("Failed to apply setting '{}' of module '{}'", setting.name(), module.name(), t);
         }
      }
   }

   private static String repairUtf8(String value) {
      // Чиним только настоящую кракозябру (UTF-8, прочитанный как ISO-8859-1):
      // она содержит "Ð"/"Ñ". Раньше проверялись буквы "Р"/"С", из-за чего
      // обычная кириллица («Сила», «Скорость») портилась и настройки сбрасывались.
      if (value == null || value.isEmpty() || !(value.contains("Ð") || value.contains("Ñ"))) {
         return value;
      }

      try {
         String repaired = new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
         return repaired.indexOf(65533) >= 0 ? value : repaired;
      } catch (Throwable ignored) {
         return value;
      }
   }

   public boolean deleteConfig(String name) {
      File file = new File(this.dir, name + ".voltage");
      if (file.exists()) {
         boolean deleted = file.delete();
         if (deleted && this.activeConfig.equalsIgnoreCase(name)) {
            this.setActiveConfig("");
         }

         return deleted;
      } else {
         return false;
      }
   }

   /**
    * Конфиг, который нужно загрузить при старте: последний активный,
    * иначе autocfg, иначе null (тогда будет создан новый autocfg).
    */
   public String resolveStartupConfig() {
      String active = this.activeConfig;
      if (!active.isBlank() && new File(this.dir, active + ".voltage").isFile()) {
         return active;
      }

      return new File(this.dir, DEFAULT_CONFIG + ".voltage").isFile() ? DEFAULT_CONFIG : null;
   }

   public record Config(String name, String lastUpdated) {
      public Config {
      }
   }
}
