package dev.voltage.modules.impl.player.autobuy;

import dev.voltage.utils.player.DonateItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

public final class AutoBuyItem {
   private String id;
   private String name;
   private String category;
   private String query;
   private String match;
   private boolean exact;
   private boolean enabled;
   private double maxPrice;
   private double minDiscount;
   private String texture;
   private String nbtKey;
   private List<String> loreKeywords = new ArrayList<>();
   private double marketPrice = 0.0;
   private long lastMarketScanTime = 0L;
   private transient ItemStack cachedPreviewStack;

   public AutoBuyItem() {
   }

   public AutoBuyItem(
      String id,
      String name,
      String category,
      String query,
      String match,
      boolean exact,
      boolean enabled,
      double maxPrice,
      double minDiscount,
      String texture,
      String nbtKey
   ) {
      this.id = id != null ? id : "minecraft:stone";
      this.name = name != null ? name : "";
      this.category = category != null ? category : "Прочее";
      this.query = query != null ? query : "";
      this.match = match != null ? match : "";
      this.exact = exact;
      this.enabled = enabled;
      this.maxPrice = maxPrice;
      this.minDiscount = minDiscount > 0.0 ? minDiscount : 30.0;
      this.texture = texture != null ? texture : "";
      this.nbtKey = nbtKey != null ? nbtKey : "";
   }

   public String getId() {
      return this.id != null ? this.id : "minecraft:stone";
   }

   public void setId(String id) {
      this.id = id;
      this.cachedPreviewStack = null;
   }

   public String getName() {
      return this.name != null ? this.name : "";
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getCategory() {
      return this.category != null ? this.category : "Прочее";
   }

   public void setCategory(String category) {
      this.category = category;
   }

   public String getQuery() {
      return this.query != null ? this.query : "";
   }

   public void setQuery(String query) {
      this.query = query;
   }

   public String getSearchQuery() {
      String cleanName = cleanSmallCaps(this.getName().replaceAll("(?i)[§&][0-9a-fk-orx]", "")).trim();
      if (this.query != null && !this.query.isEmpty() && !isGenericWord(this.query)) {
         return cleanSmallCaps(this.query).trim();
      } else if (!cleanName.isEmpty()) {
         return cleanName;
      } else {
         return this.match != null && !this.match.isEmpty() ? cleanSmallCaps(this.match).trim() : "";
      }
   }

   private static boolean isGenericWord(String q) {
      if (q == null) {
         return true;
      }

      String lower = q.toLowerCase(Locale.ROOT).trim();
      return lower.equals("шлем")
         || lower.equals("нагрудник")
         || lower.equals("поножи")
         || lower.equals("ботинки")
         || lower.equals("меч")
         || lower.equals("кирка")
         || lower.equals("топор")
         || lower.equals("лопата")
         || lower.equals("лук")
         || lower.equals("арбалет")
         || lower.equals("трезубец")
         || lower.equals("сфера")
         || lower.equals("талисман")
         || lower.equals("тотем")
         || lower.equals("штаны")
         || lower.equals("зелье")
         || lower.equals("снежок");
   }

   private static String cleanSmallCaps(String text) {
      return text == null
         ? ""
         : text.replace("Iɴғɪɴɪᴛʏ", "Infinity")
            .replace("ɪɴғɪɴɪᴛʏ", "Infinity")
            .replace("ᴇᴛᴇʀɴɪᴛʏ", "Eternity")
            .replace("sᴛɪɴɢᴇʀ", "Stinger")
            .replace("ᴀʀᴍᴏʀᴛᴀʟɪᴛʏ", "Armortality")
            .replace("ɪᴍᴍᴏʀᴛᴀʟ", "Immortal")
            .replace("ғʟᴀsʜ", "Flash")
            .replace("ᴄᴇʀʙᴇʀ", "Cerber");
   }

   public String getMatch() {
      return this.match != null ? this.match : "";
   }

   public void setMatch(String match) {
      this.match = match;
   }

   public boolean isExact() {
      return this.exact;
   }

   public void setExact(boolean exact) {
      this.exact = exact;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public double getMaxPrice() {
      return this.maxPrice;
   }

   public void setMaxPrice(double maxPrice) {
      this.maxPrice = maxPrice;
   }

   public double getMinDiscount() {
      return this.minDiscount > 0.0 ? this.minDiscount : 30.0;
   }

   public void setMinDiscount(double minDiscount) {
      this.minDiscount = minDiscount;
   }

   public double getMarketPrice() {
      return this.marketPrice;
   }

   public void setMarketPrice(double marketPrice) {
      this.marketPrice = marketPrice;
      this.lastMarketScanTime = System.currentTimeMillis();
   }

   public long getLastMarketScanTime() {
      return this.lastMarketScanTime;
   }

   public double getEffectiveMaxPrice(double defaultDiscountPercent) {
      if (this.maxPrice > 0.0) {
         return this.maxPrice;
      } else if (this.marketPrice > 0.0) {
         double disc = this.minDiscount > 0.0 ? this.minDiscount : (defaultDiscountPercent > 0.0 ? defaultDiscountPercent : 30.0);
         return this.marketPrice * (1.0 - disc / 100.0);
      } else {
         return 0.0;
      }
   }

   public String getTexture() {
      return this.texture != null ? this.texture : "";
   }

   public void setTexture(String texture) {
      this.texture = texture;
      this.cachedPreviewStack = null;
   }

   public String getNbtKey() {
      return this.nbtKey != null ? this.nbtKey : "";
   }

   public void setNbtKey(String nbtKey) {
      this.nbtKey = nbtKey;
   }

   public List<String> getLoreKeywords() {
      return this.loreKeywords;
   }

   public void setLoreKeywords(List<String> loreKeywords) {
      this.loreKeywords = loreKeywords != null ? loreKeywords : new ArrayList<>();
   }

   public ItemStack getPreviewStack() {
      if (this.cachedPreviewStack == null || this.cachedPreviewStack.isEmpty()) {
         try {
            Item item = (Item)BuiltInRegistries.ITEM.getValue(Identifier.parse(this.getId()));
            if (item == null || item == Items.AIR) {
               item = Items.STONE;
            }

            ItemStack stack = new ItemStack(item);
            if (!this.getName().isEmpty()) {
               stack.set(DataComponents.CUSTOM_NAME, Component.literal(this.getName()));
            }

            this.cachedPreviewStack = stack;
         } catch (Exception e) {
            this.cachedPreviewStack = new ItemStack(Items.CHEST);
         }
      }

      return this.cachedPreviewStack;
   }

   public boolean matches(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         String stackId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
         if (!stackId.equalsIgnoreCase(this.getId())) {
            return false;
         }

         String hoverName = normalizeString(stack.getHoverName().getString());
         String targetName = normalizeString(this.getName());
         if (targetName.isEmpty()) {
            return false;
         }

         String itemOnlyLore = getItemOnlyLore(stack);
         if (stack.is(Items.PLAYER_HEAD)) {
            String sphereCore = getCoreName(targetName);
            if (sphereCore.isEmpty()) {
               return false;
            }

            DonateItems.Entry entry = DonateItems.match(stack);
            if (entry != null) {
               String entryName = normalizeString(entry.name());
               String entryDisplay = normalizeString(entry.display());
               if (entryName.contains(sphereCore) || entryDisplay.contains(sphereCore)) {
                  return true;
               }
            }

            return hoverName.contains(sphereCore) || itemOnlyLore.contains(sphereCore);
         } else if (stack.is(Items.TOTEM_OF_UNDYING)) {
            String talismanCore = getCoreName(targetName);
            if (talismanCore.isEmpty()) {
               return false;
            }

            DonateItems.Entry entry = DonateItems.match(stack);
            if (entry != null) {
               String entryName = normalizeString(entry.name());
               String entryDisplay = normalizeString(entry.display());
               if (entryName.contains(talismanCore) || entryDisplay.contains(talismanCore)) {
                  return true;
               }
            }

            return hoverName.contains(talismanCore) || itemOnlyLore.contains(talismanCore);
         } else {
            if (targetName.contains("солнца") && stack.is(Items.GOLDEN_HELMET)) {
               return hoverName.contains("солнца") || itemOnlyLore.contains("солнца") || itemOnlyLore.contains("неразрушим");
            }

            if (this.match != null && !this.match.isEmpty()) {
               String normMatch = normalizeString(this.match);
               if (!hoverName.contains(normMatch)) {
                  return false;
               }

               String targetType = getGeneralItemType(targetName);
               return targetType.isEmpty() || hoverName.contains(targetType);
            } else if (this.nbtKey != null && !this.nbtKey.isEmpty()) {
               if (itemOnlyLore.contains(normalizeString(this.nbtKey))) {
                  return true;
               }

               DonateItems.Entry entry = DonateItems.match(stack);
               return entry != null && entry.nbtKey().equalsIgnoreCase(this.nbtKey) ? true : hoverName.contains(targetName);
            } else {
               if (!this.category.equals("Кастомные")) {
                  return this.exact ? hoverName.equals(targetName) : hoverName.contains(targetName);
               }

               if (!this.loreKeywords.isEmpty()) {
                  for (String kw : this.loreKeywords) {
                     if (!itemOnlyLore.contains(normalizeString(kw))) {
                        return false;
                     }
                  }
               }

               return hoverName.equals(targetName) || hoverName.contains(targetName);
            }
         }
      } else {
         return false;
      }
   }

   private static String getItemOnlyLore(ItemStack stack) {
      ItemLore itemLore = (ItemLore)stack.get(DataComponents.LORE);
      if (itemLore == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder();

      for (Component line : itemLore.lines()) {
         String str = line.getString().replaceAll("§.", "").toLowerCase(Locale.ROOT).trim();
         if (!str.startsWith("продавец")
            && !str.startsWith("seller")
            && !str.startsWith("истекает")
            && !str.startsWith("expires")
            && !str.startsWith("цена")
            && !str.startsWith("price")
            && !str.startsWith("нажмите")
            && !str.startsWith("click")
            && !str.startsWith("купить")
            && !str.startsWith("продать")) {
            sb.append(str).append(" ");
         }
      }

      return normalizeString(sb.toString());
   }

   private static String getCoreName(String name) {
      return name == null
         ? ""
         : name.replace("сфера", "").replace("талисман", "").replace("руна", "").replace("«", "").replace("»", "").replace("\"", "").trim();
   }

   private static String getGeneralItemType(String str) {
      if (str.contains("шлем")) {
         return "шлем";
      } else if (str.contains("нагрудник")) {
         return "нагрудник";
      } else if (str.contains("поножи") || str.contains("штаны")) {
         return "поножи";
      } else if (str.contains("ботинки")) {
         return "ботинки";
      } else if (str.contains("меч")) {
         return "меч";
      } else if (str.contains("кирка")) {
         return "кирка";
      } else if (str.contains("топор")) {
         return "топор";
      } else if (str.contains("лопата")) {
         return "лопата";
      } else if (str.contains("лук")) {
         return "лук";
      } else if (str.contains("арбалет")) {
         return "арбалет";
      } else {
         return str.contains("трезубец") ? "трезубец" : "";
      }
   }

   private static String normalizeString(String text) {
      return text == null
         ? ""
         : text.replaceAll("(?i)[§&][0-9a-fk-orx]", "")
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
            .replaceAll("[\\s\\-_•*►«»\"]+", "")
            .trim()
            .toLowerCase(Locale.ROOT);
   }
}
