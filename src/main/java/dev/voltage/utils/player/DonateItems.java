package dev.voltage.utils.player;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.voltage.modules.impl.misc.NameProtect;
import dev.voltage.utils.client.ServerUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

public final class DonateItems {
   private static final Pattern TEXTURE_URL = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
   private static final Pattern TEXTURE_HASH = Pattern.compile("textures\\.minecraft\\.net/texture/([A-Za-z0-9]+)");
   private static volatile List<DonateItems.Entry> loaded;

   private DonateItems() {
   }

   public static List<DonateItems.Entry> entries() {
      List<DonateItems.Entry> list = loaded;
      if (list == null) {
         synchronized (DonateItems.class) {
            list = loaded;
            if (list == null) {
               list = load();
               loaded = list;
            }
         }
      }

      return list;
   }

   public static DonateItems.Entry match(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         List<DonateItems.Entry> all = entries();
         if (all.isEmpty()) {
            return null;
         }

         String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
         String hover = normalize(stack.getHoverName().getString());
         String customName = stack.has(DataComponents.CUSTOM_NAME) ? normalize(((Component)stack.get(DataComponents.CUSTOM_NAME)).getString()) : "";
         String itemName = stack.has(DataComponents.ITEM_NAME) ? normalize(((Component)stack.get(DataComponents.ITEM_NAME)).getString()) : "";
         String lore = normalize(collectLore(stack));
         String skinHash = skinHash(stack);
         String nbt = nbtDump(stack);
         String serverKey = currentServerKey();
         ResolvableProfile profile = (ResolvableProfile)stack.get(DataComponents.PROFILE);
         String profileName = profile != null && profile.name().isPresent() ? normalize((String)profile.name().get()) : "";
         String partialProfileName = profile != null && profile.partialProfile() != null && profile.partialProfile().name() != null
            ? normalize(profile.partialProfile().name())
            : "";
         DonateItems.Entry crossServer = null;

         for (DonateItems.Entry entry : all) {
            if (entry.item().equals(itemId) && matches(entry, hover, customName, itemName, profileName, partialProfileName, lore, skinHash, nbt)) {
               if (serverKey.isEmpty() || entry.server().equalsIgnoreCase(serverKey)) {
                  return entry;
               }

               if (crossServer == null) {
                  crossServer = entry;
               }
            }
         }

         return crossServer;
      } else {
         return null;
      }
   }

   private static boolean matches(
      DonateItems.Entry entry,
      String hover,
      String customName,
      String itemName,
      String profileName,
      String partialProfileName,
      String lore,
      String skinHash,
      String nbt
   ) {
      if (!entry.nbtKey().isEmpty() && !nbt.isEmpty() && nbt.contains(entry.nbtKey().toLowerCase(Locale.ROOT))) {
         return true;
      }

      if (skinHash != null && entry.skinHash() != null && entry.skinHash().equalsIgnoreCase(skinHash)) {
         return true;
      }

      String entryName = entry.name();
      String entryStem = stem(entryName);
      String entryId = entry.id().toLowerCase(Locale.ROOT);
      if (checkTextMatch(hover, entryName, entryStem, entryId)) {
         return true;
      }

      if (checkTextMatch(customName, entryName, entryStem, entryId)) {
         return true;
      }

      if (checkTextMatch(itemName, entryName, entryStem, entryId)) {
         return true;
      }

      if (checkTextMatch(profileName, entryName, entryStem, entryId)) {
         return true;
      }

      if (checkTextMatch(partialProfileName, entryName, entryStem, entryId)) {
         return true;
      }

      if (!entry.lore().isEmpty() && !lore.isEmpty()) {
         if (lore.contains(entry.lore())) {
            return true;
         }

         String loreStem = stem(entry.lore());
         if (loreStem != null && loreStem.length() >= 4 && lore.contains(loreStem)) {
            return true;
         }
      }

      return false;
   }

   private static boolean checkTextMatch(String source, String entryName, String entryStem, String entryId) {
      if (source == null || source.isEmpty()) {
         return false;
      } else if (!entryName.isEmpty() && source.contains(entryName)) {
         return true;
      } else {
         return entryStem != null && entryStem.length() >= 3 && source.contains(entryStem)
            ? true
            : entryId != null && entryId.length() >= 4 && source.contains(entryId);
      }
   }

   private static String stem(String text) {
      if (text != null && text.length() >= 3) {
         String s = text.toLowerCase(Locale.ROOT).trim();
         if (s.startsWith("сфера ")) {
            s = s.substring(6).trim();
         }

         if (s.startsWith("талисман ")) {
            s = s.substring(9).trim();
         }

         if (s.startsWith("тотем ")) {
            s = s.substring(6).trim();
         }

         if (s.endsWith(" сфера")) {
            s = s.substring(0, s.length() - 6).trim();
         }

         if (s.endsWith(" талисман")) {
            s = s.substring(0, s.length() - 9).trim();
         }

         String[] suffixes = new String[]{
            "ческая",
            "ческий",
            "ческое",
            "ческие",
            "ческой",
            "ческом",
            "дарная",
            "дарный",
            "дарное",
            "дарные",
            "дарной",
            "дарном",
            "ная",
            "ный",
            "ное",
            "ные",
            "ной",
            "ном",
            "ным",
            "ных",
            "теля",
            "телю",
            "телем",
            "теле",
            "тель",
            "стия",
            "стии",
            "стию",
            "стией",
            "ида",
            "иды",
            "иде",
            "иду",
            "идой",
            "ура",
            "уры",
            "уре",
            "уру",
            "урой",
            "ора",
            "ору",
            "ором",
            "оре",
            "ара",
            "ару",
            "аром",
            "аре",
            "ира",
            "иру",
            "иром",
            "ире",
            "ана",
            "ану",
            "аном",
            "ане",
            "оза",
            "озу",
            "озом",
            "озе",
            "ина",
            "ину",
            "ином",
            "ине",
            "ого",
            "его",
            "ому",
            "ему",
            "ыми",
            "ими",
            "ая",
            "яя",
            "ое",
            "ее",
            "ые",
            "ие",
            "ой",
            "ей",
            "ем",
            "ом",
            "ам",
            "ям",
            "а",
            "я",
            "ы",
            "и",
            "у",
            "ю",
            "е",
            "о"
         };

         for (String suffix : suffixes) {
            if (s.length() - suffix.length() >= 3 && s.endsWith(suffix)) {
               return s.substring(0, s.length() - suffix.length());
            }
         }

         return s;
      } else {
         return text;
      }
   }

   public static boolean isGenericName(String text) {
      if (text != null && !text.isBlank()) {
         String lower = text.toLowerCase(Locale.ROOT).trim();
         if (!lower.contains("{")
            && !lower.contains("extra")
            && !lower.contains("\"text\"")
            && !lower.contains("starikzako")
            && !lower.contains("aestheticdlc")
            && !lower.contains("t.me")) {
            String s = normalize(text);
            return !s.isEmpty() && !s.matches("^[0-9a-f]{16,64}$")
               ? s.equals("голова игрока")
                  || s.equals("player head")
                  || s.equals("голова")
                  || s.equals("head")
                  || s.equals("череп")
                  || s.equals("skull")
                  || s.equals("череп скелета")
                  || s.equals("череп визер-скелета")
                  || s.equals("голова зомби")
                  || s.equals("голова крипера")
                  || s.equals("голова пиглина")
                  || s.equals("голова дракона")
                  || s.equals("тотем бессмертия")
                  || s.equals("totem of undying")
                  || s.equals("totem")
                  || s.equals("тотем")
                  || s.equals("щит")
                  || s.equals("shield")
                  || s.equals("воздух")
                  || s.equals("air")
               : true;
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   private static String currentServerKey() {
      try {
         return switch (ServerUtil.getServer()) {
            case "HolyWorld", "ReallyWorld" -> "holy";
            case "FunTime", "CopyTime" -> "funtime";
            case "SpookyTime" -> "spooky";
            default -> "";
         };
      } catch (Throwable ignored) {
         return "";
      }
   }

   private static String nbtDump(ItemStack stack) {
      StringBuilder sb = new StringBuilder();

      try {
         CustomData customData = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
         if (customData != null && !customData.isEmpty()) {
            sb.append(customData.copyTag()).append(' ');
         }

         CustomModelData cmd = (CustomModelData)stack.get(DataComponents.CUSTOM_MODEL_DATA);
         if (cmd != null) {
            for (String value : cmd.strings()) {
               sb.append(value).append(' ');
            }
         }
      } catch (Throwable var6) {
      }

      return normalize(sb.toString());
   }

   public static String displayName(ItemStack stack) {
      DonateItems.Entry entry = match(stack);
      if (entry == null) {
         return null;
      }

      return switch (entry.category()) {
         case "sphere" -> entry.display().toLowerCase(Locale.ROOT).contains("сфера") ? entry.display() : "Сфера " + entry.display();
         case "talisman" -> entry.display().toLowerCase(Locale.ROOT).contains("талисман") ? entry.display() : "Талисман " + entry.display();
         default -> entry.display();
      };
   }

   public static String sanitizePromo(String text) {
      return text != null && !text.isEmpty()
         ? text.replaceAll("(?i)@?StarikZako", "@Voltage").replaceAll("(?i)t\\.me/StarikZako", "t.me/Voltage")
         : "";
   }

   public static Component parseJsonOrFormattedComponent(String raw) {
      if (raw != null && !raw.isBlank()) {
         String sanitized = sanitizePromo(raw);
         String trimmed = sanitized.trim();
         if (trimmed.contains("{") && trimmed.contains("}")) {
            int start = trimmed.indexOf(123);
            int end = trimmed.lastIndexOf(125);
            if (start != -1 && end > start) {
               String jsonSub = trimmed.substring(start, end + 1);

               try {
                  JsonElement json = JsonParser.parseString(jsonSub);
                  if (json.isJsonObject()) {
                     MutableComponent result = Component.empty();
                     extractJsonComponentText(json.getAsJsonObject(), result);
                     if (!result.getString().isEmpty()) {
                        return result;
                     }
                  }
               } catch (Throwable var8) {
               }
            }
         }

         return NameProtect.parseFormattedTextToComponent(trimmed);
      } else {
         return Component.empty();
      }
   }

   private static void extractJsonComponentText(JsonObject obj, MutableComponent parent) {
      Style style = Style.EMPTY;
      if (obj.has("color")) {
         String colorStr = obj.get("color").getAsString();
         TextColor color = parseColor(colorStr);
         if (color != null) {
            style = style.withColor(color);
         }
      }

      if (obj.has("bold") && obj.get("bold").getAsBoolean()) {
         style = style.withBold(true);
      }

      if (obj.has("italic") && obj.get("italic").getAsBoolean()) {
         style = style.withItalic(true);
      }

      if (obj.has("underlined") && obj.get("underlined").getAsBoolean()) {
         style = style.withUnderlined(true);
      }

      if (obj.has("strikethrough") && obj.get("strikethrough").getAsBoolean()) {
         style = style.withStrikethrough(true);
      }

      if (obj.has("obfuscated") && obj.get("obfuscated").getAsBoolean()) {
         style = style.withObfuscated(true);
      }

      if (obj.has("text")) {
         String text = obj.get("text").getAsString();
         if (!text.isEmpty()) {
            parent.append(Component.literal(sanitizePromo(text)).withStyle(style));
         }
      }

      if (obj.has("extra") && obj.get("extra").isJsonArray()) {
         for (JsonElement elem : obj.get("extra").getAsJsonArray()) {
            if (elem.isJsonObject()) {
               extractJsonComponentText(elem.getAsJsonObject(), parent);
            } else if (elem.isJsonPrimitive()) {
               parent.append(Component.literal(sanitizePromo(elem.getAsString())).withStyle(style));
            }
         }
      }
   }

   private static TextColor parseColor(String str) {
      if (str != null && !str.isEmpty()) {
         try {
            Optional<TextColor> res = TextColor.parseColor(str).result();
            if (res.isPresent()) {
               return res.get();
            }
         } catch (Throwable var3) {
         }
         return switch (str.toLowerCase(Locale.ROOT)) {
            case "black" -> TextColor.fromRgb(0);
            case "dark_blue" -> TextColor.fromRgb(170);
            case "dark_green" -> TextColor.fromRgb(43520);
            case "dark_aqua" -> TextColor.fromRgb(43690);
            case "dark_red" -> TextColor.fromRgb(11141120);
            case "dark_purple" -> TextColor.fromRgb(11141290);
            case "gold" -> TextColor.fromRgb(16755200);
            case "gray" -> TextColor.fromRgb(11184810);
            case "dark_gray" -> TextColor.fromRgb(5592405);
            case "blue" -> TextColor.fromRgb(5592575);
            case "green" -> TextColor.fromRgb(5635925);
            case "aqua" -> TextColor.fromRgb(5636095);
            case "red" -> TextColor.fromRgb(16733525);
            case "light_purple" -> TextColor.fromRgb(16733695);
            case "yellow" -> TextColor.fromRgb(16777045);
            case "white" -> TextColor.fromRgb(16777215);
            default -> null;
         };
      } else {
         return null;
      }
   }

   public static Component sanitizePromoComponent(Component component) {
      if (component == null) {
         return Component.empty();
      }

      MutableComponent result;
      if (component.getContents() instanceof PlainTextContents literal) {
         String text = literal.text();
         String cleanText = sanitizePromo(text);
         result = Component.literal(cleanText);
      } else {
         result = MutableComponent.create(component.getContents());
      }

      result.setStyle(component.getStyle());

      for (Component sibling : component.getSiblings()) {
         result.append(sanitizePromoComponent(sibling));
      }

      return result;
   }

   public static Component displayComponent(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         if (stack.has(DataComponents.CUSTOM_NAME)) {
            Component custom = (Component)stack.get(DataComponents.CUSTOM_NAME);
            if (custom != null) {
               String plain = custom.getString().trim();
               if (!plain.isEmpty() && !isGenericName(plain)) {
                  if (plain.contains("{") && (plain.contains("\"text\":") || plain.contains("\"extra\":"))) {
                     Component parsed = parseJsonOrFormattedComponent(plain);
                     if (!parsed.getString().isEmpty() && !isGenericName(parsed.getString())) {
                        return parsed;
                     }
                  }

                  return sanitizePromoComponent(custom);
               }
            }
         }

         if (stack.has(DataComponents.ITEM_NAME)) {
            Component itemName = (Component)stack.get(DataComponents.ITEM_NAME);
            if (itemName != null) {
               String plain = itemName.getString().trim();
               if (!plain.isEmpty() && !isGenericName(plain)) {
                  if (plain.contains("{") && (plain.contains("\"text\":") || plain.contains("\"extra\":"))) {
                     Component parsed = parseJsonOrFormattedComponent(plain);
                     if (!parsed.getString().isEmpty() && !isGenericName(parsed.getString())) {
                        return parsed;
                     }
                  }

                  return sanitizePromoComponent(itemName);
               }
            }
         }

         ResolvableProfile profile = (ResolvableProfile)stack.get(DataComponents.PROFILE);
         if (profile != null) {
            String pName = profile.name().orElse("");
            if (pName.isEmpty() && profile.partialProfile() != null && profile.partialProfile().name() != null) {
               pName = profile.partialProfile().name();
            }

            if (!pName.isEmpty()) {
               if (pName.contains("{") && (pName.contains("\"text\":") || pName.contains("\"extra\":"))) {
                  Component parsed = parseJsonOrFormattedComponent(pName);
                  if (!parsed.getString().isEmpty() && !isGenericName(parsed.getString())) {
                     return parsed;
                  }
               }

               String cleanName = pName.replaceAll("(?i)[§&][0-9a-fk-orx]", "").trim();
               if (!cleanName.isEmpty() && !isGenericName(cleanName)) {
                  if (pName.contains("§") || pName.contains("&") || pName.contains("#")) {
                     Component formatted = NameProtect.parseFormattedTextToComponent(pName);
                     if (!formatted.getString().isEmpty() && !isGenericName(formatted.getString())) {
                        return formatted;
                     }
                  }

                  String norm = normalize(cleanName);
                  String color = getTierColor(norm);
                  if (norm.startsWith("сфера")) {
                     return Component.literal(color + cleanName);
                  }

                  if (stack.is(Items.PLAYER_HEAD)) {
                     return Component.literal(color + "Сфера " + cleanName);
                  }
               }
            }
         }

         CustomData customData = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
         if (customData != null && !customData.isEmpty()) {
            CompoundTag tag = customData.copyTag();
            Optional<CompoundTag> displayOpt = tag.getCompound("display");
            if (displayOpt.isPresent()) {
               Optional<String> nameOpt = displayOpt.get().getString("Name");
               if (nameOpt.isPresent()) {
                  String rawName = nameOpt.get();
                  if (!rawName.isEmpty()) {
                     Component parsed = parseJsonOrFormattedComponent(rawName);
                     if (!parsed.getString().isEmpty() && !isGenericName(parsed.getString())) {
                        return parsed;
                     }
                  }
               }
            }
         }

         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null && !lore.lines().isEmpty()) {
            Component firstLine = (Component)lore.lines().get(0);
            String plain0 = firstLine.getString().trim();
            if (!plain0.isEmpty() && !isGenericName(plain0)) {
               String norm0 = normalize(plain0);
               if (norm0.contains("сфера")
                  || norm0.contains("талисман")
                  || norm0.contains("мифическ")
                  || norm0.contains("легендар")
                  || norm0.contains("эпическ")
                  || norm0.contains("цербер")
                  || norm0.contains("крушител")
                  || norm0.contains("карател")
                  || norm0.contains("инфинити")) {
                  return sanitizePromoComponent(firstLine);
               }
            }
         }

         if (stack.is(Items.PLAYER_HEAD)) {
            return resolveSphereName(stack);
         }

         if (stack.is(Items.TOTEM_OF_UNDYING)) {
            return resolveTalismanName(stack);
         }

         if (stack.is(Items.SHIELD)) {
            return Component.literal("§7Щит");
         }

         DonateItems.Entry entry = match(stack);
         if (entry != null) {
            String title = switch (entry.category()) {
               case "sphere" -> entry.display().toLowerCase(Locale.ROOT).contains("сфера") ? entry.display() : "Сфера " + entry.display();
               case "talisman" -> entry.display().toLowerCase(Locale.ROOT).contains("талисман") ? entry.display() : "Талисман " + entry.display();
               default -> entry.display();
            };
            return formatDonateComponent(entry.category(), title);
         } else {
            return stack.getItem().getName(stack);
         }
      } else {
         return Component.empty();
      }
   }

   private static String extractAllText(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         StringBuilder sb = new StringBuilder();

         try {
            sb.append(stack.getHoverName().getString()).append(' ');
         } catch (Throwable var12) {
         }

         if (stack.has(DataComponents.CUSTOM_NAME)) {
            try {
               Component c = (Component)stack.get(DataComponents.CUSTOM_NAME);
               if (c != null) {
                  sb.append(c.getString()).append(' ');
                  String raw = c.getString();
                  if (raw.contains("{")) {
                     Component p = parseJsonOrFormattedComponent(raw);
                     sb.append(p.getString()).append(' ');
                  }
               }
            } catch (Throwable var11) {
            }
         }

         if (stack.has(DataComponents.ITEM_NAME)) {
            try {
               Component c = (Component)stack.get(DataComponents.ITEM_NAME);
               if (c != null) {
                  sb.append(c.getString()).append(' ');
                  String raw = c.getString();
                  if (raw.contains("{")) {
                     Component p = parseJsonOrFormattedComponent(raw);
                     sb.append(p.getString()).append(' ');
                  }
               }
            } catch (Throwable var10) {
            }
         }

         ResolvableProfile profile = (ResolvableProfile)stack.get(DataComponents.PROFILE);
         if (profile != null) {
            try {
               profile.name().ifPresent(n -> {
                  sb.append(n).append(' ');
                  if (n.contains("{")) {
                     Component px = parseJsonOrFormattedComponent(n);
                     sb.append(px.getString()).append(' ');
                  }
               });
               if (profile.partialProfile() != null) {
                  String n = profile.partialProfile().name();
                  if (n != null) {
                     sb.append(n).append(' ');
                     if (n.contains("{")) {
                        Component p = parseJsonOrFormattedComponent(n);
                        sb.append(p.getString()).append(' ');
                     }
                  }
               }
            } catch (Throwable var9) {
            }
         }

         try {
            ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
            if (lore != null) {
               for (Component line : lore.lines()) {
                  sb.append(line.getString()).append(' ');
                  String raw = line.getString();
                  if (raw.contains("{")) {
                     Component p = parseJsonOrFormattedComponent(raw);
                     sb.append(p.getString()).append(' ');
                  }
               }
            }
         } catch (Throwable var14) {
         }

         try {
            CustomData cd = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
            if (cd != null && !cd.isEmpty()) {
               CompoundTag tag = cd.copyTag();
               sb.append(tag.toString()).append(' ');
            }
         } catch (Throwable var8) {
         }

         try {
            CustomModelData cmd = (CustomModelData)stack.get(DataComponents.CUSTOM_MODEL_DATA);
            if (cmd != null) {
               for (String s : cmd.strings()) {
                  sb.append(s).append(' ');
               }
            }
         } catch (Throwable var13) {
         }

         return sb.toString().toLowerCase(Locale.ROOT);
      } else {
         return "";
      }
   }

   public static String getTierColor(String text) {
      if (text == null) {
         return "§e";
      }

      String s = text.toLowerCase(Locale.ROOT);
      if (!s.contains("мифическ")
         && !s.contains("mythic")
         && !s.contains("цербер")
         && !s.contains("cerber")
         && !s.contains("стингер")
         && !s.contains("stinger")
         && !s.contains("арес")
         && !s.contains("ares")
         && !s.contains("бести")
         && !s.contains("besti")
         && !s.contains("демон")
         && !s.contains("demon")
         && !s.contains("крушител")
         && !s.contains("krush")
         && !s.contains("ярост")
         && !s.contains("rage")
         && !s.contains("карател")
         && !s.contains("тиран")
         && !s.contains("вампир")) {
         if (s.contains("легендар")
            || s.contains("legend")
            || s.contains("сатир")
            || s.contains("satir")
            || s.contains("раздор")
            || s.contains("razdor")
            || s.contains("аполлон")
            || s.contains("apollon")) {
            return "§6";
         }

         if (s.contains("эпическ")
            || s.contains("epic")
            || s.contains("хаос")
            || s.contains("chaos")
            || s.contains("пандор")
            || s.contains("pandor")
            || s.contains("дракон")
            || s.contains("dragon")
            || s.contains("владык")
            || s.contains("vladik")) {
            return "§5";
         }

         if (s.contains("этернити") || s.contains("eternity")) {
            return "§d";
         }

         if (!s.contains("инфинити")
            && !s.contains("infinity")
            && !s.contains("вихр")
            && !s.contains("vihr")
            && !s.contains("мороз")
            && !s.contains("moroz")
            && !s.contains("frost")
            && !s.contains("эрид")
            && !s.contains("erid")
            && !s.contains("икар")
            && !s.contains("хранител")
            && !s.contains("арморталити")) {
            if (s.contains("титан") || s.contains("titan")) {
               return "§9";
            } else if (s.contains("обычн")
               || s.contains("normal")
               || s.contains("гидр")
               || s.contains("gidr")
               || s.contains("hydra")
               || s.contains("афин")
               || s.contains("afin")
               || s.contains("athena")
               || s.contains("гринч")
               || s.contains("grinch")
               || s.contains("иммортал")
               || s.contains("immortal")
               || s.contains("кракен")
               || s.contains("kraken")) {
               return "§a";
            } else if (s.contains("флеш") || s.contains("flash") || s.contains("икар") || s.contains("ikar")) {
               return "§e";
            } else if (s.contains("мрак") || s.contains("mrak") || s.contains("визер") || s.contains("wither")) {
               return "§8";
            } else if (s.contains("гаст") || s.contains("ghast")) {
               return "§f";
            } else if (s.contains("сфера")) {
               return "§d";
            } else {
               return s.contains("талисман") ? "§6" : "§e";
            }
         } else {
            return s.contains("арморталити") ? "§9" : "§b";
         }
      } else {
         return !s.contains("цербер") && !s.contains("cerber") && !s.contains("карател") && !s.contains("тиран") && !s.contains("вампир") ? "§c" : "§4";
      }
   }

   private static Component resolveSphereName(ItemStack stack) {
      DonateItems.Entry entry = match(stack);
      if (entry != null && entry.category().equals("sphere")) {
         String name = entry.display();
         String title;
         if (name.toLowerCase(Locale.ROOT).contains("сфера")) {
            title = name;
         } else if (!name.equalsIgnoreCase("Обычная")
            && !name.equalsIgnoreCase("Эпическая")
            && !name.equalsIgnoreCase("Легендарная")
            && !name.equalsIgnoreCase("Мифическая")) {
            title = "Сфера " + name;
         } else {
            title = name + " Сфера";
         }

         return formatDonateComponent("sphere", title);
      } else {
         String all = extractAllText(stack);
         String clean = all.replaceAll("starikzako", "").replaceAll("aestheticdlc", "").replaceAll("t\\.me", "");
         if (clean.contains("цербер") || clean.contains("cerber")) {
            return Component.literal("§4Сфера Цербера");
         }

         if (clean.contains("легендар") || clean.contains("legend")) {
            return Component.literal("§6Легендарная Сфера");
         }

         if (clean.contains("мифическ") || clean.contains("mythic")) {
            return Component.literal("§cМифическая Сфера");
         }

         if (clean.contains("эпическ") || clean.contains("epic")) {
            return Component.literal("§5Эпическая Сфера");
         }

         if (clean.contains("обычн") || clean.contains("normal")) {
            return Component.literal("§aОбычная Сфера");
         }

         if (clean.contains("арес") || clean.contains("ares")) {
            return Component.literal("§cСфера Ареса");
         }

         if (clean.contains("гидр") || clean.contains("gidr") || clean.contains("hydra")) {
            return Component.literal("§aСфера Гидры");
         }

         if (clean.contains("титан") || clean.contains("titan")) {
            return Component.literal("§9Сфера Титана");
         }

         if (clean.contains("хаос") || clean.contains("haos") || clean.contains("chaos")) {
            return Component.literal("§5Сфера Хаоса");
         }

         if (clean.contains("сатир") || clean.contains("satir")) {
            return Component.literal("§6Сфера Сатира");
         }

         if (clean.contains("эрид") || clean.contains("erid")) {
            return Component.literal("§bСфера Эриды");
         }

         if (clean.contains("бести") || clean.contains("besti")) {
            return Component.literal("§cСфера Бестии");
         }

         if (clean.contains("икар") || clean.contains("ikar")) {
            return Component.literal("§eСфера Икара");
         }

         if (clean.contains("мороз") || clean.contains("moroz") || clean.contains("frost")) {
            return Component.literal("§bСфера Мороза");
         }

         if (clean.contains("афин") || clean.contains("afin") || clean.contains("athena")) {
            return Component.literal("§aСфера Афины");
         }

         if (clean.contains("пандор") || clean.contains("pandor")) {
            return Component.literal("§5Сфера Пандоры");
         }

         if (clean.contains("инфинити") || clean.contains("infinity")) {
            return Component.literal("§bСфера Infinity");
         }

         if (clean.contains("этернити") || clean.contains("eternity")) {
            return Component.literal("§dСфера Eternity");
         }

         if (clean.contains("стингер") || clean.contains("stinger")) {
            return Component.literal("§cСфера Stinger");
         }

         if (clean.contains("иммортал") || clean.contains("immortal")) {
            return Component.literal("§aСфера Immortal");
         }

         if (clean.contains("арморталити") || clean.contains("armortality")) {
            return Component.literal("§9Сфера Armortality");
         }

         if (clean.contains("флеш") || clean.contains("flash")) {
            return Component.literal("§eСфера Flash");
         }

         if (clean.contains("вампир") || clean.contains("vampir")) {
            return Component.literal("§4Сфера Вампира");
         }

         if (clean.contains("аполлон") || clean.contains("apollon")) {
            return Component.literal("§6Сфера Аполлона");
         }

         if (clean.contains("дракон") || clean.contains("dragon")) {
            return Component.literal("§5Сфера Дракона");
         }

         if (clean.contains("кракен") || clean.contains("kraken")) {
            return Component.literal("§2Сфера Кракена");
         }

         if (clean.contains("визер") || clean.contains("wither")) {
            return Component.literal("§8Сфера Визера");
         }

         if (!clean.contains("гаст") && !clean.contains("ghast")) {
            if (stack.has(DataComponents.CUSTOM_NAME)) {
               Component c = (Component)stack.get(DataComponents.CUSTOM_NAME);
               if (c != null) {
                  String plain = c.getString().replaceAll("(?i)[§&][0-9a-fk-orx]", "").trim();
                  if (!plain.isEmpty() && !isGenericName(plain)) {
                     String color = getTierColor(plain);
                     if (plain.toLowerCase(Locale.ROOT).startsWith("сфера")) {
                        return Component.literal(color + plain);
                     }

                     return Component.literal(color + "Сфера " + plain);
                  }
               }
            }

            return (Component)(!clean.contains("sphere") && !clean.contains("сфера") ? stack.getItem().getName(stack) : Component.literal("§dСфера"));
         } else {
            return Component.literal("§fСфера Гаста");
         }
      }
   }

   private static Component resolveTalismanName(ItemStack stack) {
      DonateItems.Entry entry = match(stack);
      if (entry != null && entry.category().equals("talisman")) {
         String name = entry.display();
         String title;
         if (name.toLowerCase(Locale.ROOT).contains("талисман")) {
            title = name;
         } else if (!name.equalsIgnoreCase("Обычный")
            && !name.equalsIgnoreCase("Эпический")
            && !name.equalsIgnoreCase("Легендарный")
            && !name.equalsIgnoreCase("Мифический")) {
            title = "Талисман " + name;
         } else {
            title = name + " Талисман";
         }

         return formatDonateComponent("talisman", title);
      } else {
         String all = extractAllText(stack);
         String clean = all.replaceAll("starikzako", "").replaceAll("aestheticdlc", "").replaceAll("t\\.me", "");
         if (clean.contains("крушител") || clean.contains("krush")) {
            return Component.literal("§cТалисман Крушителя");
         }

         if (clean.contains("карател") || clean.contains("karatel")) {
            return Component.literal("§4Талисман Карателя");
         }

         if (clean.contains("вихр") || clean.contains("vihr")) {
            return Component.literal("§bТалисман Вихря");
         }

         if (clean.contains("демон") || clean.contains("demon")) {
            return Component.literal("§cТалисман Демона");
         }

         if (clean.contains("мрак") || clean.contains("mrak")) {
            return Component.literal("§8Талисман Мрака");
         }

         if (clean.contains("раздор") || clean.contains("razdor")) {
            return Component.literal("§6Талисман Раздора");
         }

         if (clean.contains("тиран") || clean.contains("tiran")) {
            return Component.literal("§4Талисман Тирана");
         }

         if (clean.contains("ярост") || clean.contains("jarost") || clean.contains("rage")) {
            return Component.literal("§cТалисман Ярости");
         }

         if (clean.contains("гринч") || clean.contains("grinch")) {
            return Component.literal("§aТалисман Гринча");
         }

         if (clean.contains("хранител") || clean.contains("hranitel")) {
            return Component.literal("§bТалисман Хранителя");
         }

         if (clean.contains("владык") || clean.contains("vladik")) {
            return Component.literal("§5Талисман Владыки");
         }

         if (clean.contains("цербер") || clean.contains("cerber")) {
            return Component.literal("§4Талисман Цербера");
         }

         if (clean.contains("легендар") || clean.contains("legend")) {
            return Component.literal("§6Легендарный Талисман");
         }

         if (clean.contains("мифическ") || clean.contains("mythic")) {
            return Component.literal("§cМифический Талисман");
         }

         if (clean.contains("эпическ") || clean.contains("epic")) {
            return Component.literal("§5Эпический Талисман");
         }

         if (clean.contains("обычн") || clean.contains("normal")) {
            return Component.literal("§aОбычный Талисман");
         }

         if (clean.contains("инфинити") || clean.contains("infinity")) {
            return Component.literal("§bТалисман Infinity");
         }

         if (clean.contains("этернити") || clean.contains("eternity")) {
            return Component.literal("§dТалисман Eternity");
         }

         if (clean.contains("стингер") || clean.contains("stinger")) {
            return Component.literal("§cТалисман Stinger");
         }

         if (clean.contains("иммортал") || clean.contains("immortal")) {
            return Component.literal("§aТалисман Immortal");
         }

         if (clean.contains("арморталити") || clean.contains("armortality")) {
            return Component.literal("§9Талисман Armortality");
         }

         if (clean.contains("флеш") || clean.contains("flash")) {
            return Component.literal("§eТалисман Flash");
         }

         if (clean.contains("арес") || clean.contains("ares")) {
            return Component.literal("§cТалисман Ареса");
         }

         if (clean.contains("титан") || clean.contains("titan")) {
            return Component.literal("§9Талисман Титана");
         }

         if (!clean.contains("хаос") && !clean.contains("haos") && !clean.contains("chaos")) {
            if (stack.has(DataComponents.CUSTOM_NAME)) {
               Component c = (Component)stack.get(DataComponents.CUSTOM_NAME);
               if (c != null) {
                  String plain = c.getString().replaceAll("(?i)[§&][0-9a-fk-orx]", "").trim();
                  if (!plain.isEmpty() && !isGenericName(plain)) {
                     String color = getTierColor(plain);
                     if (!plain.toLowerCase(Locale.ROOT).startsWith("талисман") && !plain.toLowerCase(Locale.ROOT).startsWith("тотем")) {
                        return Component.literal(color + "Талисман " + plain);
                     }

                     return Component.literal(color + plain);
                  }
               }
            }

            return (Component)(!clean.contains("talisman") && !clean.contains("талисман") && !clean.contains("tal-")
               ? stack.getItem().getName(stack)
               : Component.literal("§6Талисман"));
         } else {
            return Component.literal("§5Талисман Хаоса");
         }
      }
   }

   private static Component formatDonateComponent(String category, String title) {
      String color = getTierColor(title);
      return Component.literal(color + title);
   }

   private static String collectLore(ItemStack stack) {
      ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
      if (lore != null && !lore.lines().isEmpty()) {
         StringBuilder sb = new StringBuilder();

         for (Component line : lore.lines()) {
            sb.append(line.getString()).append(' ');
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   private static String skinHash(ItemStack stack) {
      try {
         ResolvableProfile profile = (ResolvableProfile)stack.get(DataComponents.PROFILE);
         if (profile == null) {
            return null;
         }

         GameProfile gp = profile.partialProfile();
         if (gp != null) {
            PropertyMap properties = gp.properties();
            if (properties != null) {
               for (Property property : properties.get("textures")) {
                  String hash = hashFromTextureValue(property.value());
                  if (hash != null) {
                     return hash;
                  }
               }
            }
         }
      } catch (Throwable var7) {
      }

      return null;
   }

   private static String hashFromTextureValue(String val) {
      if (val != null && !val.isEmpty()) {
         if (val.length() == 64 && val.matches("[0-9a-fA-F]+")) {
            return val;
         }

         String urlHash = hashFromUrl(val);
         if (urlHash != null) {
            return urlHash;
         }

         try {
            String json = new String(Base64.getMimeDecoder().decode(val), StandardCharsets.UTF_8);
            Matcher matcher = TEXTURE_URL.matcher(json);
            if (matcher.find()) {
               return hashFromUrl(matcher.group(1));
            }
         } catch (Throwable var4) {
         }

         return null;
      } else {
         return null;
      }
   }

   private static String hashFromUrl(String url) {
      Matcher matcher = TEXTURE_HASH.matcher(url);
      return matcher.find() ? matcher.group(1) : null;
   }

   private static List<DonateItems.Entry> load() {
      JsonObject root = readJson();
      List<DonateItems.Entry> result = new ArrayList<>();
      if (root == null) {
         return result;
      }

      for (Map.Entry<String, JsonElement> serverEntry : root.entrySet()) {
         if (serverEntry.getValue().isJsonObject()) {
            String server = serverEntry.getKey();
            JsonObject categories = serverEntry.getValue().getAsJsonObject();

            for (Map.Entry<String, JsonElement> categoryEntry : categories.entrySet()) {
               if (categoryEntry.getValue().isJsonArray()) {
                  String category = categoryEntry.getKey();

                  for (JsonElement element : categoryEntry.getValue().getAsJsonArray()) {
                     if (element.isJsonObject()) {
                        JsonObject obj = element.getAsJsonObject();
                        String display = string(obj, "name");
                        String item = string(obj, "item");
                        if (!display.isEmpty() && !item.isEmpty()) {
                           String name = normalize(display);
                           if (!name.isEmpty()) {
                              String texture = string(obj, "texture");
                              String skinHash = texture.isEmpty() ? null : hashFromTextureValue(texture);
                              result.add(
                                 new DonateItems.Entry(
                                    server,
                                    category,
                                    string(obj, "id"),
                                    display,
                                    item.toLowerCase(Locale.ROOT),
                                    string(obj, "nbtKey"),
                                    name,
                                    normalize(string(obj, "lore")),
                                    skinHash
                                 )
                              );
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return result;
   }

   private static JsonObject readJson() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.gameDirectory != null) {
            File external = new File(mc.gameDirectory, "shaders/donate_items.json");
            if (external.isFile()) {
               try (BufferedReader reader = Files.newBufferedReader(external.toPath(), StandardCharsets.UTF_8)) {
                  return JsonParser.parseReader(reader).getAsJsonObject();
               }
            }
         }
      } catch (Throwable var12) {
      }

      try (InputStream stream = DonateItems.class.getResourceAsStream("/assets/voltage/donate_items.json")) {
         if (stream != null) {
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
               return JsonParser.parseReader(reader).getAsJsonObject();
            }
         }
      } catch (Throwable var10) {
      }

      return null;
   }

   private static String string(JsonObject obj, String key) {
      JsonElement element = obj.get(key);
      return element != null && !element.isJsonNull() ? element.getAsString().trim() : "";
   }

   private static String normalize(String text) {
      if (text != null && !text.isEmpty()) {
         String cleaned = text.replaceAll("(?i)[§&](x([§&][0-9a-f]){6}|#[0-9a-f]{6}|[0-9a-f]{6}|[0-9a-fk-or])", "")
            .replaceAll("(?i)[{<#\\[][0-9a-fA-F]{6}[}>#\\]]", "")
            .replaceAll("(?i)[§&]", "")
            .replace(' ', ' ');
         StringBuilder sb = new StringBuilder(cleaned.length());

         for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            sb.append(c == 1025 ? 'Е' : (c == 1105 ? 'е' : Character.toLowerCase(c)));
         }

         return sb.toString().replaceAll("\\s+", " ").trim();
      } else {
         return "";
      }
   }

   public record Entry(
      String server,
      String category,
      String id,
      String display,
      String item,
      String nbtKey,
      String name,
      String lore,
      String skinHash
   ) {
      public Entry {
      }
   }
}
