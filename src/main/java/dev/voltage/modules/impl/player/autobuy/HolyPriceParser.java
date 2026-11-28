package dev.voltage.modules.impl.player.autobuy;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class HolyPriceParser {
   private static final Pattern PRICE_NUMBER_PATTERN = Pattern.compile("\\$?([\\d\\s,. ]+)\\s*([¤\\$]|монет|руб|coins|мани|ккк|kkk|кк|kk|к|k|м|m|млн|тыс)?", 66);
   private static final Pattern DURABILITY_PATTERN = Pattern.compile("(\\d+)(?:\\s*/\\s*(\\d+))?");
   private static final DecimalFormat PRICE_FORMAT;

   private HolyPriceParser() {
   }

   public static double parseUnitPrice(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null && !lore.lines().isEmpty()) {
            double unitPrice = -1.0;
            double totalPrice = -1.0;

            for (Component lineComp : lore.lines()) {
               String rawLine = lineComp.getString().replaceAll("§.", "").trim();
               if (!rawLine.isEmpty()) {
                  String clean = rawLine.replaceAll("[|►•*]", "").trim();
                  String lower = clean.toLowerCase(Locale.ROOT);
                  if (lower.contains("цена за 1 ед")
                     || lower.contains("цена за штуку")
                     || lower.contains("цена за 1 шт")
                     || lower.contains("за 1 шт")
                     || lower.contains("за штуку")) {
                     double val = extractNumberFromLine(clean);
                     if (val > 0.0) {
                        unitPrice = val;
                     }
                  } else if (lower.contains("цена:")
                     || lower.contains("цена ")
                     || lower.contains("стоимость")
                     || lower.contains("купить за")
                     || lower.contains("цена продажи")) {
                     double val = extractNumberFromLine(clean);
                     if (val > 0.0) {
                        totalPrice = val;
                     }
                  }
               }
            }

            if (unitPrice > 0.0) {
               return unitPrice;
            } else if (totalPrice > 0.0) {
               int count = Math.max(1, stack.getCount());
               return totalPrice / count;
            } else {
               return parseFallbackPrice(stack);
            }
         } else {
            return parseFallbackPrice(stack);
         }
      } else {
         return -1.0;
      }
   }

   public static double parseTotalPrice(ItemStack stack) {
      double unit = parseUnitPrice(stack);
      return unit <= 0.0 ? -1.0 : unit * Math.max(1, stack.getCount());
   }

   private static double extractNumberFromLine(String line) {
      if (line != null && !line.isEmpty()) {
         String target = line;
         if (line.contains(":")) {
            target = line.substring(line.indexOf(58) + 1).trim();
         }

         Matcher m = PRICE_NUMBER_PATTERN.matcher(target);
         if (m.find()) {
            String digits = m.group(1);
            String suffix = m.group(2);
            double val = parseNumberWithSuffix(digits, suffix);
            if (val > 0.0) {
               return val;
            }
         }

         String onlyDigits = target.replaceAll("[^0-9.,]", "").replace(',', '.');

         try {
            return Double.parseDouble(onlyDigits);
         } catch (Exception var7) {
            return -1.0;
         }
      } else {
         return -1.0;
      }
   }

   private static double parseFallbackPrice(ItemStack stack) {
      try {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String str = line.getString().replaceAll("§.", "").trim();
               if (str.contains("$") || str.contains("¤") || str.contains("монет") || str.toLowerCase(Locale.ROOT).contains("цена")) {
                  double val = extractNumberFromLine(str);
                  if (val > 0.0) {
                     return val;
                  }
               }
            }
         }

         String name = stack.getHoverName().getString().replaceAll("§.", "");
         if (name.contains("$") || name.contains("¤") || name.toLowerCase(Locale.ROOT).contains("цена")) {
            double val = extractNumberFromLine(name);
            if (val > 0.0) {
               return val;
            }
         }
      } catch (Exception var7) {
      }

      return -1.0;
   }

   public static double parseNumberWithSuffix(String rawNum, String suffix) {
      if (rawNum != null && !rawNum.isEmpty()) {
         String clean = rawNum.replaceAll("[\\s, ]", "").trim();
         if (clean.isEmpty()) {
            return -1.0;
         }

         try {
            double multiplier = 1.0;
            if (suffix != null) {
               String s = suffix.toLowerCase(Locale.ROOT).trim();
               if (s.equals("ккк") || s.equals("kkk") || s.equals("млрд")) {
                  multiplier = 1.0E9;
               } else if (s.equals("кк") || s.equals("kk") || s.equals("млн") || s.equals("м") || s.equals("m")) {
                  multiplier = 1000000.0;
               } else if (s.equals("к") || s.equals("k") || s.equals("тыс")) {
                  multiplier = 1000.0;
               }
            }

            return Double.parseDouble(clean) * multiplier;
         } catch (Exception e) {
            return -1.0;
         }
      } else {
         return -1.0;
      }
   }

   public static double calculateDiscountPercent(double lotPrice, double marketPrice) {
      if (marketPrice <= 0.0 || lotPrice <= 0.0) {
         return 0.0;
      } else {
         return lotPrice >= marketPrice ? 0.0 : (marketPrice - lotPrice) / marketPrice * 100.0;
      }
   }

   public static String formatPrice(long price) {
      return price <= 0L ? "0$" : PRICE_FORMAT.format(price) + "$";
   }

   public static String formatPriceShort(double price) {
      long p = Math.round(price);
      if (p >= 1000000000L) {
         return String.format(Locale.US, "%.1fккк$", p / 1.0E9).replace(".0", "");
      } else if (p >= 1000000L) {
         return String.format(Locale.US, "%.1fкк$", p / 1000000.0).replace(".0", "");
      } else {
         return p >= 1000L ? String.format(Locale.US, "%.1fк$", p / 1000.0).replace(".0", "") : p + "$";
      }
   }

   public static String formatHolySellPrice(double price) {
      long p = Math.round(price);
      if (p <= 0L) {
         return "1000";
      }

      if (p >= 1000000L) {
         double millions = p / 1000000.0;
         if (millions == Math.floor(millions)) {
            return String.format(Locale.US, "%.0fm", millions);
         }

         String s = String.format(Locale.US, "%.2f", millions);
         if (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
         }

         return s + "m";
      } else if (p >= 1000L) {
         double thousands = p / 1000.0;
         if (thousands == Math.floor(thousands)) {
            return String.format(Locale.US, "%.0fk", thousands);
         }

         String s = String.format(Locale.US, "%.1f", thousands);
         if (s.endsWith(".0")) {
            s = s.substring(0, s.length() - 2);
         }

         return s + "k";
      } else {
         return String.valueOf(p);
      }
   }

   public static int getRemainingDurability(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String str = line.getString().replaceAll("§.", "").toLowerCase(Locale.ROOT);
               if (str.contains("прочность") || str.contains("durability")) {
                  String afterKeyword = str;
                  if (str.contains(":")) {
                     afterKeyword = str.substring(str.indexOf(58) + 1).trim();
                  }

                  Matcher m = DURABILITY_PATTERN.matcher(afterKeyword);
                  if (m.find()) {
                     try {
                        return Integer.parseInt(m.group(1).trim());
                     } catch (Exception var8) {
                     }
                  }
               }
            }
         }

         if (stack.isDamageableItem()) {
            int max = stack.getMaxDamage();
            if (max <= 0) {
               return 999999;
            }

            int curDamage = stack.getDamageValue();
            return Math.max(0, max - curDamage);
         } else {
            return 999999;
         }
      } else {
         return 999999;
      }
   }

   static {
      DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
      symbols.setGroupingSeparator(' ');
      PRICE_FORMAT = new DecimalFormat("#,###", symbols);
   }
}
