package dev.voltage.gui;

import dev.voltage.api.storages.ConfigStorage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.anim.Animation;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import net.minecraft.client.Minecraft;

public final class ClientSettings {
   private static int clientColor = Theme.ACCENT;
   private static int customAccentColor = -1;
   private static ClientSettings.Language language = ClientSettings.Language.RUSSIAN;
   private static final Map<String, String> equippedCosmetics = new HashMap<>();
   private static float blurStrength = 12.0F;
   private static float glassDensity = 0.72F;
   private static float uiScale = 0.65F;
   private static boolean fpsBoost;
   private static boolean developerMode;
   private static float motionSpeed = 1.0F;
   private static String lastCategory = "VISUALS";
   private static final String SETTINGS_FILE = "ui-settings.properties";

   private ClientSettings() {
   }

   public static int clientColor() {
      return clientColor;
   }

   public static void setClientColor(int color) {
      clientColor = color | 0xFF000000;
      Theme.applyAccent(clientColor);
      ConfigStorage.markDirty();
   }

   public static int customAccentColor() {
      return customAccentColor;
   }

   public static void setCustomAccentColor(int color) {
      customAccentColor = color;
   }

   public static ClientSettings.Language language() {
      return language;
   }

   public static void setLanguage(ClientSettings.Language value) {
      language = value == null ? ClientSettings.Language.ENGLISH : value;
   }

   public static float blurStrength() {
      return blurStrength;
   }

   public static void setBlurStrength(float value) {
      blurStrength = Math.max(1.0F, Math.min(20.0F, value));
   }

   public static float glassDensity() {
      return glassDensity;
   }

   public static void setGlassDensity(float value) {
      glassDensity = Math.max(0.08F, Math.min(1.0F, value));
   }

   public static boolean fpsBoost() {
      return fpsBoost;
   }

   public static float motionSpeed() {
      return motionSpeed;
   }

   public static void setMotionSpeed(float value) {
      motionSpeed = Math.max(0.5F, Math.min(1.5F, value));
      Animation.setMotionScale(motionSpeed);
   }

   public static void setFpsBoost(boolean value) {
      fpsBoost = value;
   }

   public static boolean developerMode() {
      return developerMode;
   }

   public static void setDeveloperMode(boolean value) {
      developerMode = value;
   }

   public static float uiScale() {
      return uiScale;
   }

   public static String lastCategory() {
      return lastCategory;
   }

   public static void setLastCategory(String value) {
      lastCategory = value == null || value.isBlank() ? "VISUALS" : value;
   }

   public static void setUiScale(float value) {
      uiScale = Math.max(0.5F, Math.min(0.9F, value));
      ClickGuiScreen.SCALE = uiScale;
   }

   public static String equippedCosmetic(String category) {
      return equippedCosmetics.getOrDefault(category, "");
   }

   public static void setEquippedCosmetic(String category, String slug) {
      if (slug == null || slug.isBlank()) {
         equippedCosmetics.remove(category);
      } else {
         equippedCosmetics.put(category, slug);
      }
   }

   public static synchronized void load() {
      File file = settingsFile();
      if (file.isFile()) {
         Properties properties = new Properties();

         try (FileInputStream input = new FileInputStream(file)) {
            properties.load(input);
            applyThemeName(properties.getProperty("theme", Theme.currentTheme.name()));
            customAccentColor = readColor(properties, "customAccent", customAccentColor);
            setClientColor(readColor(properties, "lastAccent", clientColor));
            setBlurStrength(readFloat(properties, "blurStrength", blurStrength));
            setGlassDensity(readFloat(properties, "glassDensity", glassDensity));
            setUiScale(readFloat(properties, "uiScale", uiScale));
            setMotionSpeed(readFloat(properties, "motionSpeed", motionSpeed));
            setFpsBoost(readBoolean(properties, "fpsBoost", fpsBoost));
            developerMode = readBoolean(properties, "developerMode", developerMode);
            setLastCategory(properties.getProperty("lastCategory", lastCategory));
            equippedCosmetics.clear();

            for (String key : properties.stringPropertyNames()) {
               if (key.startsWith("cosmetic.")) {
                  String slug = properties.getProperty(key, "");
                  if (!slug.isBlank()) {
                     equippedCosmetics.put(key.substring("cosmetic.".length()), slug);
                  }
               }
            }
         } catch (Exception var7) {
         }
      }
   }

   private static void applyThemeName(String name) {
      if (name != null && !name.isBlank()) {
         for (Theme.ThemePreset preset : Theme.ThemePreset.values()) {
            if (preset.name().equalsIgnoreCase(name) || preset.name.equalsIgnoreCase(name)) {
               Theme.applyTheme(preset, false);
               return;
            }
         }
      }
   }

   public static synchronized void save() {
      try {
         File file = settingsFile();
         File parent = file.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }

         Properties properties = new Properties();
         properties.setProperty("theme", Theme.currentTheme.name());
         properties.setProperty("lastAccent", Integer.toUnsignedString(clientColor));
         properties.setProperty("customAccent", Integer.toUnsignedString(customAccentColor));
         properties.setProperty("blurStrength", Float.toString(blurStrength));
         properties.setProperty("glassDensity", Float.toString(glassDensity));
         properties.setProperty("uiScale", Float.toString(uiScale));
         properties.setProperty("motionSpeed", Float.toString(motionSpeed));
         properties.setProperty("fpsBoost", Boolean.toString(fpsBoost));
         properties.setProperty("developerMode", Boolean.toString(developerMode));
         properties.setProperty("lastCategory", lastCategory);

         for (Map.Entry<String, String> entry : equippedCosmetics.entrySet()) {
            properties.setProperty("cosmetic." + entry.getKey(), entry.getValue());
         }

         try (FileOutputStream output = new FileOutputStream(file)) {
            properties.store(output, "Voltage UI preferences");
         }
      } catch (Exception var8) {
      }
   }

   private static File settingsFile() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "voltage"), "ui-settings.properties");
   }

   private static int readColor(Properties properties, String key, int fallback) {
      try {
         return (int)Long.parseLong(properties.getProperty(key, Integer.toUnsignedString(fallback)));
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private static float readFloat(Properties properties, String key, float fallback) {
      try {
         return Float.parseFloat(properties.getProperty(key, Float.toString(fallback)));
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private static boolean readBoolean(Properties properties, String key, boolean fallback) {
      String raw = properties.getProperty(key);
      return raw != null && !raw.isBlank() ? Boolean.parseBoolean(raw.trim()) : fallback;
   }

   public enum Language {
      RUSSIAN,
      ENGLISH;
   }
}
