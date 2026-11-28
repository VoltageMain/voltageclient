package dev.voltage.modules.impl.player.autoah;

import dev.voltage.modules.impl.player.AutoAhSell;
import dev.voltage.modules.impl.player.autobuy.HolyPriceParser;
import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.NotificationManager;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class AutoAhSellManager {
   public static final AutoAhSellManager INSTANCE = new AutoAhSellManager();
   private static final Pattern STRICT_PRICE_PATTERN = Pattern.compile(
      ":\\s*\\$?([\\d\\s,. ]+)\\s*([¤\\$]|монет|руб|coins|мани|ккк|kkk|кк|kk|к|k|м|m|млн|тыс)?", 66
   );
   private static final Pattern ENCHANT_LORE_PATTERN = Pattern.compile("^([а-яa-z\\s]+)\\s+(X{0,3}(?:IX|IV|V?I{0,3})|\\d+)", 66);
   private AutoAhSellManager.State state = AutoAhSellManager.State.IDLE;
   private long stateTimer = 0L;
   private ItemStack targetItem = ItemStack.EMPTY;
   private String targetDisplayName = "";
   private String targetCleanQuery = "";
   private boolean targetDamageable = false;
   private int targetMaxDamage = 0;
   private int targetDamage = 0;
   private int targetDurability = 0;
   private double targetDurabilityRatio = 1.0;
   private int targetCount = 1;
   private AutoAhSellManager.EnchantmentProfile targetEnchantProfile = new AutoAhSellManager.EnchantmentProfile();
   private List<String> targetFeatureLore = new ArrayList<>();
   private int lastScannedContainerId = -1;
   private long calculatedPrice = 0L;
   private int scannedLotsCount = 0;
   private double minLotPrice = 0.0;
   private double maxLotPrice = 0.0;
   private double avgLotPrice = 0.0;
   private String scannedPricesPreview = "";
   private static final Set<String> GENERIC_CATEGORY_WORDS = Set.of(
      "сфера",
      "талисман",
      "шар",
      "шлем",
      "нагрудник",
      "штаны",
      "поножи",
      "ботинки",
      "меч",
      "кирка",
      "топор",
      "лопата",
      "мотыга",
      "лук",
      "арбалет",
      "голова",
      "череп",
      "предмет",
      "сет",
      "броня",
      "брони",
      "вещь",
      "комплект",
      "щит"
   );

   private AutoAhSellManager() {
   }

   public AutoAhSellManager.State getState() {
      return this.state;
   }

   public boolean isRunning() {
      return this.state != AutoAhSellManager.State.IDLE && this.state != AutoAhSellManager.State.FINISHED;
   }

   public void startAutoAh() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.getConnection() == null) {
         ChatUtils.sendMessage("§cВы не на сервере!");
      } else if (this.isRunning()) {
         this.stop();
         ChatUtils.sendMessage("§eПредыдущий процесс авто-оценки остановлен.");
      } else {
         ItemStack held = mc.player.getMainHandItem();
         if (held != null && !held.isEmpty()) {
            this.targetItem = held.copy();
            this.targetCount = Math.max(1, held.getCount());
            this.targetDamageable = held.isDamageableItem() && held.getMaxDamage() > 0;
            if (this.targetDamageable) {
               this.targetMaxDamage = held.getMaxDamage();
               this.targetDamage = held.getDamageValue();
               this.targetDurability = Math.max(0, this.targetMaxDamage - this.targetDamage);
               this.targetDurabilityRatio = this.targetMaxDamage > 0 ? (double)this.targetDurability / this.targetMaxDamage : 1.0;
            } else {
               this.targetMaxDamage = 0;
               this.targetDamage = 0;
               this.targetDurability = 0;
               this.targetDurabilityRatio = 1.0;
            }

            this.targetEnchantProfile = extractEnchantmentProfile(held);
            this.targetFeatureLore = extractFeatureLoreLines(held);
            this.targetCleanQuery = getSearchQuery(held);
            this.targetDisplayName = this.targetCleanQuery.isEmpty() ? getCleanItemName(held) : this.targetCleanQuery;
            if (this.targetCleanQuery.isEmpty()) {
               ChatUtils.sendMessage("§cНе удалось определить название предмета для поиска!");
            } else {
               this.state = AutoAhSellManager.State.SEARCHING;
               this.stateTimer = System.currentTimeMillis();
               mc.getConnection().sendCommand("ah search " + this.targetCleanQuery);
               ChatUtils.sendMessage("§fПоиск на аукционе: §b/ah search " + this.targetCleanQuery);
               NotificationManager.info("Поиск на /ah: " + this.targetCleanQuery);
               this.state = AutoAhSellManager.State.WAITING_FOR_AH_GUI;
               this.stateTimer = System.currentTimeMillis() + 4500L;
            }
         } else {
            ChatUtils.sendMessage("§cВозьмите предмет в руку для автоматической оценки и продажи!");
            NotificationManager.fail("Возьмите предмет в руку!");
         }
      }
   }

   public void stop() {
      this.state = AutoAhSellManager.State.FINISHED;
   }

   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && this.isRunning()) {
         long now = System.currentTimeMillis();
         switch (this.state) {
            case IDLE:
            case SEARCHING:
            case FINISHED:
            default:
               break;
            case WAITING_FOR_AH_GUI:
               AbstractContainerMenu menu = mc.player.containerMenu;
               if (menu != null && menu != mc.player.inventoryMenu && this.isAuctionMenu(menu)) {
                  this.state = AutoAhSellManager.State.SCANNING_ITEMS;
                  long scanDelay = 350L;
                  if (AutoAhSell.INSTANCE != null) {
                     scanDelay = Math.max(250L, AutoAhSell.INSTANCE.getScanDelay());
                  }

                  this.stateTimer = now + scanDelay;
               } else if (now > this.stateTimer) {
                  ChatUtils.sendMessage("§cАукцион не открылся (таймаут). Попробуйте снова.");
                  NotificationManager.fail("Таймаут открытия /ah");
                  this.stop();
               }
               break;
            case SCANNING_ITEMS:
               if (now < this.stateTimer) {
                  return;
               }

               AbstractContainerMenu menux = mc.player.containerMenu;
               if (menux == null || menux == mc.player.inventoryMenu || !this.isAuctionMenu(menux)) {
                  ChatUtils.sendMessage("§cОкно аукциона было закрыто во время сканирования.");
                  this.stop();
                  return;
               }

               boolean hasAnyItem = false;

               for (int i = 0; i < Math.min(menux.slots.size(), 45); i++) {
                  if (((Slot)menux.slots.get(i)).hasItem() && !this.isGuiItem(((Slot)menux.slots.get(i)).getItem())) {
                     hasAnyItem = true;
                     break;
                  }
               }

               if (!hasAnyItem && now < this.stateTimer + 1200L) {
                  return;
               }

               this.lastScannedContainerId = menux.containerId;
               boolean success = this.evaluateAuctionItems(menux);
               if (!success || this.calculatedPrice <= 0L) {
                  this.closeContainer(mc, menux.containerId);
                  ChatUtils.sendMessage("§cНа аукционе не найдено идентичных лотов с реальной ценой! Продажа отменена в целях безопасности.");
                  NotificationManager.fail("Нет подходящих лотов");
                  this.stop();
                  return;
               }

               this.state = AutoAhSellManager.State.CLOSING_GUI;
               this.closeContainer(mc, menux.containerId);
               this.stateTimer = now + 150L;
               return;
            case CLOSING_GUI:
               if (now < this.stateTimer) {
                  return;
               }

               this.state = AutoAhSellManager.State.SELLING;
               this.stateTimer = now;
               break;
            case SELLING:
               ItemStack currentHeld = mc.player.getMainHandItem();
               if (currentHeld.isEmpty() || currentHeld.getItem() != this.targetItem.getItem() || currentHeld.getCount() != this.targetCount) {
                  ChatUtils.sendMessage("§cПредмет в руке изменился! Продажа отменена.");
                  NotificationManager.fail("Предмет в руке изменился");
                  this.stop();
                  return;
               }

               if (mc.getConnection() != null && this.calculatedPrice > 0L) {
                  String sellPrice = HolyPriceParser.formatHolySellPrice(this.calculatedPrice);
                  mc.getConnection().sendCommand("ah sell " + sellPrice);
                  String durInfo = this.targetDamageable
                     ? " §7(Прочность: §e" + Math.round(this.targetDurabilityRatio * 100.0) + "%§7)"
                     : (this.targetCount > 1 ? " §7(Кол-во: §e" + this.targetCount + " шт.§7)" : "");
                  ChatUtils.sendMessage("§fПредмет: §e" + this.targetDisplayName + durInfo);
                  ChatUtils.sendMessage(
                     "§fЛотов: §e"
                        + this.scannedLotsCount
                        + " §7| Мин: §e"
                        + formatPrice(this.minLotPrice)
                        + " §7| Ср: §6"
                        + formatPrice(this.avgLotPrice)
                        + " §7| Макс: §e"
                        + formatPrice(this.maxLotPrice)
                  );
                  if (!this.scannedPricesPreview.isEmpty()) {
                     ChatUtils.sendMessage("§7Цены на AH: §f" + this.scannedPricesPreview);
                  }

                  ChatUtils.sendMessage("§aКоманда продажи отправлена: §b/ah sell " + sellPrice);
                  NotificationManager.success("/ah sell " + sellPrice + " отправлено");
               }

               this.state = AutoAhSellManager.State.FINISHED;
         }
      }
   }

   private boolean evaluateAuctionItems(AbstractContainerMenu menu) {
      int containerSlotCount = menu.slots.size() - 36;
      if (containerSlotCount <= 0) {
         containerSlotCount = Math.min(menu.slots.size(), 54);
      }

      List<Double> comparablePrices = new ArrayList<>();
      String targetKey = this.getItemKey(this.targetItem);
      String targetNormalizedName = this.targetCleanQuery.toLowerCase();
      boolean isTargetCustom = this.targetItem.has(DataComponents.CUSTOM_NAME) || isHeadItem(this.targetItem) || !this.targetFeatureLore.isEmpty();

      for (int i = 0; i < containerSlotCount; i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !this.isGuiItem(stack)) {
               String lotKey = this.getItemKey(stack);
               String lotCleanName = getSearchQuery(stack).toLowerCase();
               String lotRawHover = stack.getHoverName().getString().toLowerCase();
               boolean isMatch = lotKey.equals(targetKey);
               if (!isMatch && isTargetCustom) {
                  isMatch = lotCleanName.contains(targetNormalizedName)
                     || targetNormalizedName.contains(lotCleanName)
                     || lotRawHover.contains(targetNormalizedName);
               }

               if (isMatch) {
                  if (isTargetCustom && !targetNormalizedName.isEmpty()) {
                     boolean nameMatch = lotCleanName.contains(targetNormalizedName)
                        || targetNormalizedName.contains(lotCleanName)
                        || lotRawHover.contains(targetNormalizedName);
                     if (!nameMatch) {
                        continue;
                     }
                  }

                  if (!this.targetFeatureLore.isEmpty()) {
                     List<String> lotFeatureLore = extractFeatureLoreLines(stack);
                     if (!isLoreCompatible(this.targetFeatureLore, lotFeatureLore)) {
                        continue;
                     }
                  }

                  AutoAhSellManager.EnchantmentProfile lotEnchantProfile = extractEnchantmentProfile(stack);
                  if (isEnchantmentCompatible(this.targetEnchantProfile, lotEnchantProfile)) {
                     double unitPrice = parseHolyWorldPrice(stack);
                     if (!(unitPrice <= 0.0)) {
                        double stackPrice = unitPrice * Math.max(1, this.targetCount);
                        double durabilityMultiplier = 1.0;
                        if (this.targetDamageable && stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                           int lotMaxDamage = stack.getMaxDamage();
                           int lotDamage = stack.getDamageValue();
                           int lotDur = Math.max(0, lotMaxDamage - lotDamage);
                           double lotDurRatio = lotMaxDamage > 0 ? (double)lotDur / lotMaxDamage : 1.0;
                           boolean respectDurability = AutoAhSell.INSTANCE == null || AutoAhSell.INSTANCE.isRespectDurability();
                           if (respectDurability) {
                              if (this.targetDurabilityRatio >= 0.95 && lotDurRatio >= 0.95) {
                                 durabilityMultiplier = 1.0;
                              } else {
                                 double ratio = this.targetDurabilityRatio / Math.max(0.1, lotDurRatio);
                                 durabilityMultiplier = Math.min(2.5, Math.max(0.2, ratio));
                              }
                           }
                        }

                        double finalComparablePrice = stackPrice * durabilityMultiplier;
                        comparablePrices.add(finalComparablePrice);
                     }
                  }
               }
            }
         }
      }

      if (comparablePrices.isEmpty()) {
         return false;
      }

      Collections.sort(comparablePrices);
      List<Double> filteredPrices = new ArrayList<>(comparablePrices);
      if (filteredPrices.size() >= 3) {
         double median = this.getMedian(filteredPrices);
         filteredPrices.removeIf(px -> px > median * 2.8 || px < median * 0.5);
         if (filteredPrices.isEmpty()) {
            filteredPrices = new ArrayList<>(comparablePrices);
         }
      }

      this.scannedLotsCount = filteredPrices.size();
      this.minLotPrice = filteredPrices.get(0);
      this.maxLotPrice = filteredPrices.get(filteredPrices.size() - 1);
      StringBuilder sbPreview = new StringBuilder();
      int previewCount = Math.min(filteredPrices.size(), 5);

      for (int p = 0; p < previewCount; p++) {
         if (p > 0) {
            sbPreview.append(", ");
         }

         sbPreview.append(formatPrice(filteredPrices.get(p)));
      }

      if (filteredPrices.size() > 5) {
         sbPreview.append("... (+").append(filteredPrices.size() - 5).append(")");
      }

      this.scannedPricesPreview = sbPreview.toString();
      double sum = 0.0;

      for (double p : filteredPrices) {
         sum += p;
      }

      this.avgLotPrice = sum / filteredPrices.size();
      double medianPrice = this.getMedian(filteredPrices);
      String mode = AutoAhSell.INSTANCE != null ? AutoAhSell.INSTANCE.getPricingMode() : "Средняя";

      double var41 = switch (mode) {
         case "Самая дешёвая" -> this.minLotPrice;
         case "Медиана" -> medianPrice;
         case "Демпинг (Мин - 1)" -> Math.max(1.0, this.minLotPrice - 1.0);
         case "Выгодная (Умная)" -> {
            if (filteredPrices.size() <= 2) {
               yield this.avgLotPrice;
            } else {
               double lowestAvg = (filteredPrices.get(0) + filteredPrices.get(1)) / 2.0;
               yield lowestAvg * 0.6 + this.avgLotPrice * 0.4;
            }
         }
         case "Средняя" -> this.avgLotPrice;
         default -> this.avgLotPrice;
      };
      if (AutoAhSell.INSTANCE != null) {
         double discountPercent = AutoAhSell.INSTANCE.getDiscountPercent();
         if (discountPercent > 0.0) {
            var41 *= 1.0 - discountPercent / 100.0;
         }
      }

      var41 = Math.max(var41, this.minLotPrice * 0.75);
      this.calculatedPrice = Math.max(1L, Math.round(var41));
      return true;
   }

   public static double parseHolyWorldPrice(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null && !lore.lines().isEmpty()) {
            double unitPrice = -1.0;
            double totalPrice = -1.0;
            double fallbackTotalPrice = -1.0;
            int stackCount = Math.max(1, stack.getCount());

            for (Component lineComp : lore.lines()) {
               String rawLine = lineComp.getString().replaceAll("§.", "").trim();
               if (!rawLine.isEmpty()) {
                  String clean = rawLine.replaceAll("[|►•*]", "").trim();
                  String lower = clean.toLowerCase();
                  boolean hasUnitLabel = lower.contains("цена за") || lower.startsWith("за ");
                  boolean isUnitPrice = hasUnitLabel && (lower.contains("ед") || lower.contains("шт") || lower.contains("штук") || lower.contains("предмет"));
                  if (isUnitPrice) {
                     double val = extractStrictPriceValue(clean);
                     if (val > 0.0) {
                        unitPrice = val;
                     }
                  } else if (lower.contains("цена") || lower.contains("стоимость") || lower.contains("купить за")) {
                     double val = extractStrictPriceValue(clean);
                     if (val > 0.0) {
                        totalPrice = val;
                     }
                  } else if (looksLikeCurrencyPrice(lower)) {
                     double val = extractStrictPriceValue(clean);
                     if (val > 0.0) {
                        fallbackTotalPrice = val;
                     }
                  }
               }
            }

            if (unitPrice > 0.0) {
               return unitPrice;
            }

            if (totalPrice > 0.0) {
               return totalPrice / stackCount;
            }

            if (fallbackTotalPrice > 0.0) {
               return fallbackTotalPrice / stackCount;
            }

            double parsedUnitPrice = HolyPriceParser.parseUnitPrice(stack);
            return parsedUnitPrice > 0.0 ? parsedUnitPrice : -1.0;
         } else {
            return -1.0;
         }
      } else {
         return -1.0;
      }
   }

   private static boolean looksLikeCurrencyPrice(String lowerLine) {
      return lowerLine.contains("¤")
         || lowerLine.contains("$")
         || lowerLine.contains("монет")
         || lowerLine.contains("руб")
         || lowerLine.contains("coin")
         || lowerLine.contains("мани");
   }

   private static double extractStrictPriceValue(String line) {
      if (line != null && !line.isBlank()) {
         int colonIndex = line.indexOf(58);
         String afterLabel;
         if (colonIndex >= 0) {
            afterLabel = line.substring(colonIndex + 1).trim();
         } else {
            afterLabel = line.replaceFirst(
                  "(?i)^\\s*(?:цена\\s+за\\s+(?:1\\s+)?(?:ед\\.?|шт\\.?|штуку)|за\\s+(?:1\\s+)?(?:ед\\.?|шт\\.?|штуку)|цена|стоимость|купить\\s+за)\\s*[:：=\\-—»]?\\s*",
                  ""
               )
               .trim();
         }

         afterLabel = afterLabel.replaceFirst("^[\\s:：=\\-—»]+", "").trim();
         Matcher m = STRICT_PRICE_PATTERN.matcher(":" + afterLabel);
         if (m.find()) {
            String digits = m.group(1);
            String suffix = m.group(2);
            return parseNumberWithSuffix(digits, suffix);
         }

         String onlyDigits = afterLabel.replaceAll("[^0-9.,]", "").replace(',', '.');

         try {
            return Double.parseDouble(onlyDigits);
         } catch (Exception var6) {
            return -1.0;
         }
      } else {
         return -1.0;
      }
   }

   private static double parseNumberWithSuffix(String rawNum, String suffix) {
      if (rawNum != null && !rawNum.isEmpty()) {
         String clean = normalizePriceNumber(rawNum);
         if (clean.isEmpty()) {
            return -1.0;
         }

         try {
            double multiplier = 1.0;
            if (suffix != null) {
               String s = suffix.toLowerCase().trim();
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

   private static String normalizePriceNumber(String rawNum) {
      String value = rawNum.replaceAll("[\\s ]", "").trim();
      int comma = value.lastIndexOf(44);
      int dot = value.lastIndexOf(46);
      if (comma >= 0 && dot >= 0) {
         char decimalSeparator = (char)(comma > dot ? 44 : 46);
         char groupingSeparator = (char)(decimalSeparator == ',' ? 46 : 44);
         value = value.replace(String.valueOf(groupingSeparator), "");
         if (decimalSeparator == ',') {
            value = value.replace(',', '.');
         }
      } else if (comma >= 0 || dot >= 0) {
         char separator = (char)(comma >= 0 ? 44 : 46);
         int separatorIndex = value.lastIndexOf(separator);
         int digitsAfter = value.length() - separatorIndex - 1;
         if (digitsAfter != 1 && digitsAfter != 2) {
            value = value.replace(String.valueOf(separator), "");
         } else if (separator == ',') {
            value = value.replace(',', '.');
         }
      }

      return value;
   }

   private static String formatPrice(double price) {
      long p = Math.round(price);
      if (p >= 1000000L) {
         double m = p / 1000000.0;
         return String.format(Locale.US, "%.2fкк¤", m).replace(".00", "");
      } else if (p >= 1000L) {
         double k = p / 1000.0;
         return String.format(Locale.US, "%.1fк¤", k).replace(".0", "");
      } else {
         return p + "¤";
      }
   }

   private static List<String> extractFeatureLoreLines(ItemStack stack) {
      List<String> features = new ArrayList<>();
      if (stack != null && !stack.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String str = line.getString().replaceAll("§.", "").trim().toLowerCase();
               if (!str.isEmpty()
                  && !str.startsWith("продавец")
                  && !str.startsWith("цена")
                  && !str.startsWith("истекает")
                  && !str.startsWith("нажмите")
                  && !str.startsWith("редкость")
                  && !str.startsWith("прочность")
                  && !str.startsWith("когда в ведущей")
                  && !str.startsWith("урон при")
                  && !str.startsWith("скорость атаки")
                  && !str.startsWith("+")) {
                  String clean = str.replaceAll("[\\-_—–~«»\"'\\[\\](){}⟨⟩【】『』「」*|/\\\\:;,.!?<>+=#@$%^&]", " ").replaceAll("\\s+", " ").trim();
                  if (!clean.isEmpty()) {
                     features.add(clean);
                  }
               }
            }
         }

         return features;
      } else {
         return features;
      }
   }

   private static boolean isLoreCompatible(List<String> targetFeatures, List<String> lotFeatures) {
      if (targetFeatures != null && !targetFeatures.isEmpty()) {
         if (lotFeatures != null && !lotFeatures.isEmpty()) {
            int matches = 0;

            for (String targetLine : targetFeatures) {
               for (String lotLine : lotFeatures) {
                  if (lotLine.contains(targetLine) || targetLine.contains(lotLine)) {
                     matches++;
                     break;
                  }
               }
            }

            double ratio = (double)matches / targetFeatures.size();
            return ratio >= 0.5;
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   private static AutoAhSellManager.EnchantmentProfile extractEnchantmentProfile(ItemStack stack) {
      AutoAhSellManager.EnchantmentProfile profile = new AutoAhSellManager.EnchantmentProfile();
      if (stack != null && !stack.isEmpty()) {
         ItemEnchantments componentEnchants = (ItemEnchantments)stack.get(DataComponents.ENCHANTMENTS);
         if (componentEnchants == null || componentEnchants.isEmpty()) {
            componentEnchants = (ItemEnchantments)stack.get(DataComponents.STORED_ENCHANTMENTS);
         }

         if (componentEnchants != null && !componentEnchants.isEmpty()) {
            for (Entry<Holder<Enchantment>> entry : componentEnchants.entrySet()) {
               Holder<Enchantment> holder = (Holder<Enchantment>)entry.getKey();
               int level = entry.getIntValue();
               String key = holder.getRegisteredName().toLowerCase();
               if (key.contains(":")) {
                  key = key.substring(key.indexOf(58) + 1);
               }

               profile.enchants.put(key, level);
               profile.maxLevel = Math.max(profile.maxLevel, level);
               profile.totalLevelSum += level;
            }
         }

         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String str = line.getString().replaceAll("§.", "").trim();
               if (!str.isEmpty()
                  && !str.startsWith("Продавец")
                  && !str.startsWith("Цена")
                  && !str.startsWith("Истекает")
                  && !str.startsWith("Нажмите")
                  && !str.startsWith("Редкость")
                  && !str.startsWith("Прочность")
                  && !str.startsWith("Особенности")) {
                  Matcher m = ENCHANT_LORE_PATTERN.matcher(str);
                  if (m.find()) {
                     String name = m.group(1).trim().toLowerCase();
                     String roman = m.group(2).trim();
                     int level = parseRomanNumeral(roman);
                     profile.enchants.put(name, Math.max(profile.enchants.getOrDefault(name, 0), level));
                     profile.maxLevel = Math.max(profile.maxLevel, level);
                     profile.totalLevelSum += level;
                     if (isCustomServerEnchant(name) || level >= 6) {
                        profile.customLoreEnchants.add(name);
                     }
                  }
               }
            }
         }

         return profile;
      } else {
         return profile;
      }
   }

   private static boolean isCustomServerEnchant(String name) {
      return name.contains("разрушитель")
         || name.contains("богач")
         || name.contains("критический")
         || name.contains("вампиризм")
         || name.contains("палач")
         || name.contains("ярость")
         || name.contains("охотник")
         || name.contains("ураган")
         || name.contains("отшельник")
         || name.contains("метеор")
         || name.contains("титан")
         || name.contains("берсерк");
   }

   private static boolean isEnchantmentCompatible(AutoAhSellManager.EnchantmentProfile target, AutoAhSellManager.EnchantmentProfile lot) {
      if (target != null && !target.isEmpty()) {
         if (lot != null && !lot.isEmpty()) {
            if (target.maxLevel >= 6) {
               if (lot.maxLevel < 6) {
                  return false;
               }

               if (Math.abs(target.maxLevel - lot.maxLevel) > 1) {
                  return false;
               }
            }

            if (!target.customLoreEnchants.isEmpty()) {
               if (lot.customLoreEnchants.isEmpty()) {
                  return false;
               }

               int common = 0;

               for (String ench : target.customLoreEnchants) {
                  if (lot.customLoreEnchants.contains(ench) || lot.enchants.containsKey(ench)) {
                     common++;
                  }
               }

               if (common < Math.max(1, (target.customLoreEnchants.size() + 1) / 2)) {
                  return false;
               }
            }

            int matchCount = 0;

            for (java.util.Map.Entry<String, Integer> entry : target.enchants.entrySet()) {
               String name = entry.getKey();
               int targetLvl = entry.getValue();
               if (lot.enchants.containsKey(name)) {
                  int lotLvl = lot.enchants.get(name);
                  if (Math.abs(targetLvl - lotLvl) <= 1) {
                     matchCount++;
                  }
               }
            }

            double similarity = (double)matchCount / Math.max(1, target.enchants.size());
            return target.enchants.size() < 4 || !(similarity < 0.6);
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   private static int parseRomanNumeral(String s) {
      if (s != null && !s.isEmpty()) {
         try {
            return Integer.parseInt(s);
         } catch (NumberFormatException var3) {
            s = s.toUpperCase().trim();

            return switch (s) {
               case "I" -> 1;
               case "II" -> 2;
               case "III" -> 3;
               case "IV" -> 4;
               case "V" -> 5;
               case "VI" -> 6;
               case "VII" -> 7;
               case "VIII" -> 8;
               case "IX" -> 9;
               case "X" -> 10;
               default -> 1;
            };
         }
      } else {
         return 1;
      }
   }

   private double getMedian(List<Double> sortedList) {
      if (sortedList.isEmpty()) {
         return 0.0;
      }

      int size = sortedList.size();
      return size % 2 == 1 ? sortedList.get(size / 2) : (sortedList.get(size / 2 - 1) + sortedList.get(size / 2)) / 2.0;
   }

   private void closeContainer(Minecraft mc, int containerId) {
      if (mc.player != null) {
         if (mc.getConnection() != null && containerId != -1) {
            mc.getConnection().send(new ServerboundContainerClosePacket(containerId));
         }

         mc.player.closeContainer();
      }
   }

   private boolean isAuctionMenu(AbstractContainerMenu menu) {
      return menu instanceof ChestMenu;
   }

   private boolean isGuiItem(ItemStack stack) {
      String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      if (!id.contains("stained_glass_pane") && !id.contains("barrier") && !id.contains("structure_void")) {
         String name = stack.getHoverName().getString().toLowerCase();
         return name.contains("следующая")
            || name.contains("предыдущая")
            || name.contains("страница")
            || name.contains("назад")
            || name.contains("фильтр")
            || name.contains("сортировк")
            || name.contains("обновить")
            || name.contains("закрыть")
            || name.contains("баланс");
      } else {
         return true;
      }
   }

   private String getItemKey(ItemStack stack) {
      return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().toLowerCase();
   }

   public static String getCleanItemName(ItemStack stack) {
      return stack.isEmpty() ? "" : normalizeToPlainText(stack.getHoverName().getString());
   }

   public static String getSearchQuery(ItemStack stack) {
      if (stack.isEmpty()) {
         return "";
      }

      String candidate = "";
      if (stack.has(DataComponents.CUSTOM_NAME)) {
         Component comp = (Component)stack.get(DataComponents.CUSTOM_NAME);
         if (comp != null) {
            candidate = comp.getString();
         }
      }

      if (candidate.isEmpty() || isGenericHeadName(candidate)) {
         String hover = stack.getHoverName().getString();
         if (!isGenericHeadName(hover)) {
            candidate = hover;
         }
      }

      if (isGenericHeadName(candidate) || candidate.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null && !lore.lines().isEmpty()) {
            for (Component line : lore.lines()) {
               String str = line.getString().replaceAll("§.", "").trim();
               if (!str.isEmpty()
                  && !str.startsWith("Цена")
                  && !str.startsWith("Стоимость")
                  && !str.startsWith("Продавец")
                  && !str.startsWith("Игрок")
                  && !str.startsWith("Редкость")
                  && !str.startsWith("Прочность")
                  && !str.startsWith("Особенности")) {
                  candidate = str;
                  break;
               }
            }
         }
      }

      if (candidate.isEmpty() || isGenericHeadName(candidate)) {
         ResolvableProfile profile = (ResolvableProfile)stack.get(DataComponents.PROFILE);
         if (profile != null && profile.name().isPresent()) {
            String pName = (String)profile.name().get();
            if (!pName.isEmpty() && !isGenericHeadName(pName)) {
               candidate = pName;
            }
         }
      }

      if (candidate.isEmpty()) {
         candidate = stack.getHoverName().getString();
      }

      String cleaned = normalizeToPlainText(candidate);
      boolean isCustom = stack.has(DataComponents.CUSTOM_NAME) || isHeadItem(stack);
      String keyword = extractBestSearchKeyword(cleaned, isCustom);
      if (!keyword.isEmpty() && !isGenericHeadName(keyword)) {
         return keyword;
      }

      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      return path.replace('_', ' ');
   }

   private static boolean isHeadItem(ItemStack stack) {
      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase();
      return path.contains("head") || path.contains("skull");
   }

   public static String extractBestSearchKeyword(String text, boolean isCustom) {
      if (text != null && !text.isEmpty()) {
         String cleaned = text.replaceAll("[\\-_—–~«»\"'\\[\\](){}⟨⟩【】『』「」*|/\\\\:;,.!?<>+=#@$%^&]", " ").replaceAll("\\s+", " ").trim();
         if (cleaned.isEmpty()) {
            return "";
         }

         if (!isCustom) {
            return cleaned;
         }

         String[] tokens = cleaned.split(" ");
         if (tokens.length == 1) {
            return tokens[0];
         }

         List<String> specificTokens = new ArrayList<>();

         for (String token : tokens) {
            String lower = token.toLowerCase();
            if (!GENERIC_CATEGORY_WORDS.contains(lower) && !lower.isEmpty()) {
               specificTokens.add(token);
            }
         }

         return !specificTokens.isEmpty() ? String.join(" ", specificTokens).trim() : cleaned;
      } else {
         return "";
      }
   }

   private static boolean isGenericHeadName(String name) {
      if (name != null && !name.isEmpty()) {
         String clean = normalizeToPlainText(name).toLowerCase().trim();
         return clean.equals("голова игрока")
            || clean.equals("голова")
            || clean.equals("player head")
            || clean.equals("head")
            || clean.equals("череп")
            || clean.equals("skull")
            || clean.startsWith("голова ");
      } else {
         return true;
      }
   }

   public static String normalizeToPlainText(String input) {
      if (input != null && !input.isEmpty()) {
         String text = input.replaceAll("(?i)[§&][0-9a-fk-or]", "").trim();
         StringBuilder sb = new StringBuilder();
         int len = text.length();
         int i = 0;

         while (i < len) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp >= 119808 && cp <= 119833) {
               sb.append((char)(65 + (cp - 119808)));
            } else if (cp >= 119834 && cp <= 119859) {
               sb.append((char)(97 + (cp - 119834)));
            } else if (cp >= 119860 && cp <= 119885) {
               sb.append((char)(65 + (cp - 119860)));
            } else if (cp >= 119886 && cp <= 119911) {
               sb.append((char)(97 + (cp - 119886)));
            } else if (cp >= 119912 && cp <= 119937) {
               sb.append((char)(65 + (cp - 119912)));
            } else if (cp >= 119938 && cp <= 119963) {
               sb.append((char)(97 + (cp - 119938)));
            } else if (cp >= 120120 && cp <= 120145) {
               sb.append((char)(65 + (cp - 120120)));
            } else if (cp >= 120146 && cp <= 120171) {
               sb.append((char)(97 + (cp - 120146)));
            } else if (cp >= 120224 && cp <= 120249) {
               sb.append((char)(65 + (cp - 120224)));
            } else if (cp >= 120250 && cp <= 120275) {
               sb.append((char)(97 + (cp - 120250)));
            } else if (cp >= 120276 && cp <= 120301) {
               sb.append((char)(65 + (cp - 120276)));
            } else if (cp >= 120302 && cp <= 120327) {
               sb.append((char)(97 + (cp - 120302)));
            } else if (cp >= 120432 && cp <= 120457) {
               sb.append((char)(65 + (cp - 120432)));
            } else if (cp >= 120458 && cp <= 120483) {
               sb.append((char)(97 + (cp - 120458)));
            } else if (cp >= 9398 && cp <= 9423) {
               sb.append((char)(65 + (cp - 9398)));
            } else if (cp >= 9424 && cp <= 9449) {
               sb.append((char)(97 + (cp - 9424)));
            } else if (cp >= 65313 && cp <= 65338) {
               sb.append((char)(65 + (cp - 65313)));
            } else if (cp >= 65345 && cp <= 65370) {
               sb.append((char)(97 + (cp - 65345)));
            } else {
               char c = (char)cp;
               switch (c) {
                  case 'ǫ':
                     sb.append('Q');
                     break;
                  case 'ɢ':
                     sb.append('G');
                     break;
                  case 'ɪ':
                     sb.append('I');
                     break;
                  case 'ɴ':
                     sb.append('N');
                     break;
                  case 'ʀ':
                     sb.append('R');
                     break;
                  case 'ʏ':
                     sb.append('Y');
                     break;
                  case 'ʙ':
                     sb.append('B');
                     break;
                  case 'ʜ':
                     sb.append('H');
                     break;
                  case 'ʟ':
                     sb.append('L');
                     break;
                  case 'х':
                     sb.append('X');
                     break;
                  case 'ѕ':
                  case 'ꜱ':
                     sb.append('S');
                     break;
                  case 'ғ':
                  case 'ꜰ':
                     sb.append('F');
                     break;
                  case 'ᴀ':
                     sb.append('A');
                     break;
                  case 'ᴄ':
                     sb.append('C');
                     break;
                  case 'ᴅ':
                     sb.append('D');
                     break;
                  case 'ᴇ':
                     sb.append('E');
                     break;
                  case 'ᴊ':
                     sb.append('J');
                     break;
                  case 'ᴋ':
                     sb.append('K');
                     break;
                  case 'ᴍ':
                     sb.append('M');
                     break;
                  case 'ᴏ':
                     sb.append('O');
                     break;
                  case 'ᴘ':
                     sb.append('P');
                     break;
                  case 'ᴛ':
                     sb.append('T');
                     break;
                  case 'ᴜ':
                     sb.append('U');
                     break;
                  case 'ᴠ':
                     sb.append('V');
                     break;
                  case 'ᴡ':
                     sb.append('W');
                     break;
                  case 'ᴢ':
                     sb.append('Z');
                     break;
                  default:
                     if (isDecorativeSymbol(cp)) {
                        sb.append(' ');
                     } else {
                        sb.append(c);
                     }
               }
            }
         }

         String result = sb.toString().replaceAll("\\s+", " ").trim();
         return result.replaceAll("^[«»\"'\\[\\](){}⟨⟩【】『』「」]+", "").replaceAll("[«»\"'\\[\\](){}⟨⟩【】『』「」]+$", "").trim();
      } else {
         return "";
      }
   }

   private static boolean isDecorativeSymbol(int cp) {
      if (cp >= 126976 && cp <= 129791) {
         return true;
      } else if (cp >= 9632 && cp <= 9727) {
         return true;
      } else if (cp >= 9728 && cp <= 9983) {
         return true;
      } else {
         return cp >= 9984 && cp <= 10175
            ? true
            : cp == 171
               || cp == 187
               || cp == 126
               || cp == 8226
               || cp == 8251
               || cp == 9658
               || cp == 9668
               || cp == 9654
               || cp == 9664
               || cp == 9884
               || cp == 12304
               || cp == 12305
               || cp == 12302
               || cp == 12303
               || cp == 12300
               || cp == 12301
               || cp == 10216
               || cp == 10217
               || cp == 12298
               || cp == 12299;
      }
   }

   private static class EnchantmentProfile {
      final Map<String, Integer> enchants = new HashMap<>();
      final Set<String> customLoreEnchants = new HashSet<>();
      int maxLevel = 0;
      int totalLevelSum = 0;

      boolean isEmpty() {
         return this.enchants.isEmpty() && this.customLoreEnchants.isEmpty();
      }
   }

   public enum State {
      IDLE,
      SEARCHING,
      WAITING_FOR_AH_GUI,
      SCANNING_ITEMS,
      CLOSING_GUI,
      SELLING,
      FINISHED;
   }
}
