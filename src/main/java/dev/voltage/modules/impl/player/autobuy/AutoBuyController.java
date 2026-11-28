package dev.voltage.modules.impl.player.autobuy;

import dev.voltage.modules.impl.player.AutoBuy;
import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.NotificationManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

public final class AutoBuyController {
   public static final AutoBuyController INSTANCE = new AutoBuyController();
   private final AutoBuyCameraRotator cameraRotator = new AutoBuyCameraRotator();
   private long lastActionTime = 0L;
   private long lastRefreshTime = 0L;
   private long lastSearchTime = 0L;
   private long lastAhCommandTime = 0L;
   private long lastAuctionProgressTime = 0L;
   private int observedAuctionContainerId = -1;
   private int searchItemIndex = 0;
   private String currentSearchQuery = "";
   private long currentSearchStartTime = 0L;
   private boolean buyingInProgress = false;
   private long buyingStartTime = 0L;
   private AutoBuyItem pendingTargetItem = null;
   private ItemStack lastAttemptStack = ItemStack.EMPTY;
   private String lastAttemptName = "";
   private int lastAttemptCount = 1;
   private long lastAttemptPrice = 0L;
   private int lastAttemptPing = 0;
   private long lastAttemptTime = 0L;
   private boolean isFullParseMode = false;
   private boolean parseOnlyMode = false;
   private int parseItemIndex = 0;
   private int parseRefreshCount = 0;
   private int successfullyParsedCount = 0;
   private int totalParsedCount = 0;
   private final List<Double> currentItemScannedPrices = new ArrayList<>();
   private long lastParseStepTime = 0L;
   private boolean isAutoSelling = false;
   private long lastAutoSellTime = System.currentTimeMillis();
   private AutoBuyController.AutoSellState autoSellState = AutoBuyController.AutoSellState.IDLE;
   private final List<Integer> sellableInventorySlots = new ArrayList<>();
   private int currentSellSlot = -1;
   private ItemStack currentSellHandStack = ItemStack.EMPTY;
   private AutoBuyItem currentSellMatchingItem = null;
   private int currentSellHandDurability = 999999;
   private int currentSellMaxDurability = 0;
   private final List<Double> autoSellScannedPrices = new ArrayList<>();
   private int autoSellRefreshCount = 0;
   private long autoSellStepTime = 0L;
   private boolean telegramSellCycle = false;
   private long lastAutoPayTime = System.currentTimeMillis();
   private ItemStack pendingBuyStack = ItemStack.EMPTY;
   private String pendingBuyName = "";
   private int pendingBuyCount = 1;
   private long pendingBuyPrice = 0L;

   private AutoBuyController() {
   }

   public AutoBuyCameraRotator getCameraRotator() {
      return this.cameraRotator;
   }

   public boolean isFullParseMode() {
      return this.isFullParseMode;
   }

   public boolean isAutoSelling() {
      return this.isAutoSelling;
   }

   public String getBalanceForTelegram() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         long balance = this.parsePlayerCoinBalance(mc);
         return balance < 0L ? "Не нашёл строку баланса на табло." : "Твой баланс: " + String.format(Locale.US, "%,d", balance) + " ¤";
      } else {
         return "Нет подключения к игровому серверу.";
      }
   }

   public String startTelegramSellCycle() {
      Minecraft mc = Minecraft.getInstance();
      AutoBuy autoBuy = AutoBuy.INSTANCE;
      if (mc.player == null || mc.level == null || autoBuy == null) {
         return "Сначала зайди на сервер, затем повтори /sell.";
      }

      if (this.isAutoSelling) {
         return "Авто-продажа уже идёт.";
      }

      boolean wasEnabled = autoBuy.isEnabled();
      if (!wasEnabled) {
         autoBuy.setEnabled(true);
      }

      this.isFullParseMode = false;
      this.parseOnlyMode = false;
      this.buyingInProgress = false;
      this.pendingTargetItem = null;
      this.pendingBuyStack = ItemStack.EMPTY;
      this.telegramSellCycle = true;
      this.startAutoSell(mc);
      if (!this.isAutoSelling) {
         this.telegramSellCycle = false;
         if (!wasEnabled) {
            autoBuy.setEnabled(false);
         }

         return "В инвентаре нет предметов из списка AutoBuy для продажи.";
      } else {
         return "Автобай приостановлен: выставляю купленные предметы. После продажи продолжу скупку.";
      }
   }

   public String restartAuctionFromTelegram() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         this.reopenAuction(mc);
         return "Аукцион переоткрыт.";
      } else {
         return "Сначала зайди на сервер, затем повтори /restart.";
      }
   }

   private void reopenAuction(Minecraft mc) {
      if (mc.player != null && mc.getConnection() != null) {
         long now = System.currentTimeMillis();
         if (mc.player.containerMenu != mc.player.inventoryMenu) {
            mc.player.closeContainer();
         }

         this.buyingInProgress = false;
         this.pendingTargetItem = null;
         this.pendingBuyStack = ItemStack.EMPTY;
         this.pendingBuyPrice = 0L;
         this.lastSearchTime = now;
         this.currentSearchStartTime = now;
         this.lastAhCommandTime = now;
         this.lastAuctionProgressTime = now;
         this.observedAuctionContainerId = -1;
         AutoBuy autoBuy = AutoBuy.INSTANCE;
         String query = autoBuy != null && autoBuy.getMode().contains("Поиск") ? this.currentSearchQuery.trim() : "";
         mc.getConnection().sendCommand(query.isEmpty() ? "ah" : "ah search " + query);
      }
   }

   public void startFullMarketScan() {
      List<AutoBuyItem> enabled = AutoBuyStorage.INSTANCE.getEnabledItems();
      if (enabled.isEmpty()) {
         NotificationManager.fail("Нет включенных предметов для парсинга!");
      } else {
         this.isFullParseMode = true;
         this.parseOnlyMode = true;
         this.parseItemIndex = 0;
         this.parseRefreshCount = 0;
         this.successfullyParsedCount = 0;
         this.totalParsedCount = enabled.size();
         this.currentItemScannedPrices.clear();
         this.lastParseStepTime = System.currentTimeMillis();
         this.lastAhCommandTime = 0L;
         this.buyingInProgress = false;
         this.pendingTargetItem = null;
         if (AutoBuy.INSTANCE != null && !AutoBuy.INSTANCE.isEnabled()) {
            AutoBuy.INSTANCE.setEnabled(true);
         }

         Minecraft mc = Minecraft.getInstance();
         if (mc.getConnection() != null) {
            String query = enabled.get(0).getSearchQuery();
            mc.getConnection().sendCommand("ah search " + query);
         }

         ChatUtils.sendMessage(
            "§a[AutoBuy Парсер] §fЗапущен парсинг рынка: §e" + this.totalParsedCount + " §fпредметов (по 4 обновления на предмет, без покупок)..."
         );
         NotificationManager.info("Запущен парсинг рынка: " + this.totalParsedCount + " предметов");
      }
   }

   public void onEnable() {
      this.cameraRotator.reset();
      this.lastActionTime = 0L;
      this.lastRefreshTime = 0L;
      this.lastSearchTime = 0L;
      this.lastAhCommandTime = 0L;
      this.lastAuctionProgressTime = System.currentTimeMillis();
      this.observedAuctionContainerId = -1;
      this.searchItemIndex = 0;
      this.currentSearchQuery = "";
      this.currentSearchStartTime = 0L;
      this.buyingInProgress = false;
      this.pendingTargetItem = null;
      this.pendingBuyStack = ItemStack.EMPTY;
      this.lastAttemptStack = ItemStack.EMPTY;
      this.isAutoSelling = false;
      this.telegramSellCycle = false;
      this.autoSellState = AutoBuyController.AutoSellState.IDLE;
      this.lastAutoSellTime = System.currentTimeMillis();
      this.lastAutoPayTime = System.currentTimeMillis();
      if (!this.isFullParseMode) {
         this.parseOnlyMode = false;
         List<AutoBuyItem> enabled = AutoBuyStorage.INSTANCE.getEnabledItems();
         NotificationManager.notify("AutoBuy запущен: " + enabled.size() + " предметов", NotificationManager.Kind.ON);
         ChatUtils.sendMessage(
            "§a[AutoBuy] §fМодуль активен. Скидка: §b-"
               + (AutoBuy.INSTANCE != null ? (int)AutoBuy.INSTANCE.getDefaultDiscount() : 30)
               + "% §7| §fРежим: §e"
               + (AutoBuy.INSTANCE != null ? AutoBuy.INSTANCE.getMode() : "")
         );
      }
   }

   public void onDisable() {
      this.cameraRotator.reset();
      this.isFullParseMode = false;
      this.parseOnlyMode = false;
      this.buyingInProgress = false;
      this.pendingTargetItem = null;
      this.pendingBuyStack = ItemStack.EMPTY;
      this.lastAttemptStack = ItemStack.EMPTY;
      this.isAutoSelling = false;
      this.telegramSellCycle = false;
      this.autoSellState = AutoBuyController.AutoSellState.IDLE;
      NotificationManager.notify("AutoBuy остановлен", NotificationManager.Kind.OFF);
   }

   public void onChatMessage(String message) {
      if (message != null && !message.isEmpty()) {
         long now = System.currentTimeMillis();
         String lower = message.toLowerCase(Locale.ROOT).replaceAll("§.", "").trim();
         boolean isSellLimit = lower.contains("лимит")
            || lower.contains("максимальн")
            || lower.contains("максимум")
            || lower.contains("нельзя выставить")
            || lower.contains("нет свободных")
            || lower.contains("слоты переполнены")
            || lower.contains("лимит лотов")
            || lower.contains("достигли лимита")
            || lower.contains("limit reached")
            || lower.contains("maximum active auctions")
            || lower.contains("no available slots")
            || lower.contains("нельзя больше выставить");
         if (this.isAutoSelling && isSellLimit) {
            this.isAutoSelling = false;
            this.autoSellState = AutoBuyController.AutoSellState.IDLE;
            this.sellableInventorySlots.clear();
            this.lastAutoSellTime = now;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
               mc.player.closeContainer();
            }

            ChatUtils.sendMessage(
               "§e[AutoSell] §fДостигнут лимит выставления лотов на аукционе. Оставшиеся вещи будут выставлены позже, авто-скупка продолжается!"
            );
            NotificationManager.notify("Лимит лотов достигнут! Авто-скупка активна", NotificationManager.Kind.OFF);
         } else if (now - this.lastAttemptTime <= 6000L && !this.lastAttemptStack.isEmpty()) {
            boolean isSuccess = lower.contains("вы купили")
               || lower.contains("вы успешно купили")
               || lower.contains("вы приобрели")
               || lower.contains("успешно куплен")
               || lower.contains("покупка успешна")
               || lower.contains("you bought")
               || lower.contains("successfully purchased")
               || lower.contains("вы приобрели предмет");
            boolean isFail = lower.contains("уже купили")
               || lower.contains("уже был куплен")
               || lower.contains("не найден")
               || lower.contains("недостаточно")
               || lower.contains("невозможно")
               || lower.contains("не удалось")
               || lower.contains("already bought")
               || lower.contains("not enough")
               || lower.contains("лот был куплен")
               || lower.contains("товар уже куплен")
               || lower.contains("предмет был куплен");
            if (isSuccess) {
               Minecraft mc = Minecraft.getInstance();
               int ping = this.lastAttemptPing > 0 ? this.lastAttemptPing : this.getCurrentPing(mc);
               AutoBuyStorage.INSTANCE.addHistory(this.lastAttemptStack, this.lastAttemptName, this.lastAttemptCount, this.lastAttemptPrice, ping);
               String formatted = HolyPriceParser.formatPrice(this.lastAttemptPrice);
               String pingText = ping > 0 ? " §8[§b" + ping + "ms§8]" : "";
               ChatUtils.sendMessage(
                  "§a[AutoBuy] §fУспешно куплен: §e" + this.lastAttemptName + " §7(x" + this.lastAttemptCount + ") §fза §a" + formatted + pingText
               );
               NotificationManager.success("Куплен " + this.lastAttemptName + " (" + formatted + (ping > 0 ? ", " + ping + "ms" : "") + ")");
               TelegramAutoBuyBot.INSTANCE.notifyPurchase(this.lastAttemptName, this.lastAttemptCount, this.lastAttemptPrice, ping);
               this.lastAttemptStack = ItemStack.EMPTY;
               this.lastAttemptPrice = 0L;
            } else if (isFail) {
               ChatUtils.sendMessage("§c[AutoBuy] Покупка не удалась: лот уже перехвачен или недоступен.");
               NotificationManager.fail("Лот уже перехвачен!");
               this.lastAttemptStack = ItemStack.EMPTY;
               this.lastAttemptPrice = 0L;
            }
         }
      }
   }

   private int getCurrentPing(Minecraft mc) {
      if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         if (info != null) {
            return info.getLatency();
         }
      }

      return 0;
   }

   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         AutoBuy autoBuy = AutoBuy.INSTANCE;
         if (autoBuy != null && autoBuy.isEnabled()) {
            long now = System.currentTimeMillis();
            if (autoBuy.isCameraRotate()) {
               this.cameraRotator.tick(true, autoBuy.getRotatePause());
            }

            if (this.isFullParseMode) {
               this.handleFullParseMode(mc, autoBuy, now);
            } else {
               if (autoBuy.isAutoSell()) {
                  long sellIntervalMs = (long)(autoBuy.getAutoSellInterval() * 60000.0);
                  if (!this.isAutoSelling && now - this.lastAutoSellTime >= sellIntervalMs) {
                     this.startAutoSell(mc);
                  }
               }

               if (this.isAutoSelling) {
                  this.handleAutoSell(mc, autoBuy, now);
               } else {
                  if (autoBuy.isAutoPay()) {
                     String targetNick = autoBuy.getAutoPayTarget().trim();
                     long payIntervalMs = (long)(autoBuy.getAutoPayInterval() * 60000.0);
                     if (!targetNick.isEmpty() && now - this.lastAutoPayTime >= payIntervalMs) {
                        this.lastAutoPayTime = now;
                        this.executeAutoPay(mc, targetNick);
                     }
                  }

                  if (this.buyingInProgress && now - this.buyingStartTime > 1500L) {
                     this.buyingInProgress = false;
                     this.pendingTargetItem = null;
                  }

                  if (mc.gui.screen() != null && mc.player.containerMenu != mc.player.inventoryMenu) {
                     AbstractContainerMenu menu = mc.player.containerMenu;
                     if (menu instanceof ChestMenu) {
                        String title = this.getMenuTitle(mc).toLowerCase(Locale.ROOT);
                        if (this.isAuctionStalled(menu, title, now)) {
                           this.reopenAuction(mc);
                           ChatUtils.sendMessage("§e[AutoBuy] Изумруд обновления не нажимался 10 секунд — переоткрываю аукцион.");
                           TelegramAutoBuyBot.INSTANCE.sendMessage("Изумруд обновления не нажимался 10 секунд — переоткрываю аукцион.");
                        } else if (!this.isConfirmMenu(title, menu)) {
                           if (this.isAuctionMenu(title, menu)) {
                              if (this.buyingInProgress) {
                                 return;
                              }

                              int bestSlot = this.findBestBuySlot(menu, autoBuy.getDefaultDiscount());
                              if (bestSlot != -1 && mc.gameMode != null) {
                                 Slot slot = (Slot)menu.slots.get(bestSlot);
                                 ItemStack stack = slot.getItem();
                                 AutoBuyItem matched = AutoBuyStorage.INSTANCE.findMatchingItem(stack);
                                 this.pendingTargetItem = matched;
                                 this.pendingBuyStack = stack.copy();
                                 this.pendingBuyName = stack.getHoverName().getString().replaceAll("§.", "").trim();
                                 this.pendingBuyCount = Math.max(1, stack.getCount());
                                 this.pendingBuyPrice = Math.max(1L, Math.round(HolyPriceParser.parseTotalPrice(stack)));
                                 this.buyingInProgress = true;
                                 this.buyingStartTime = now;
                                 this.lastActionTime = now;
                                 mc.gameMode.handleContainerInput(menu.containerId, bestSlot, 0, ContainerInput.PICKUP, mc.player);
                                 return;
                              }

                              if (autoBuy.getMode().contains("Поиск")) {
                                 long switchDelayMs = Math.round(autoBuy.getSearchSwitchDelay() * 1000.0);
                                 if (now - this.currentSearchStartTime >= switchDelayMs && now - this.lastSearchTime >= 1500L) {
                                    this.sendNextSearchCommand(mc);
                                    return;
                                 }
                              }

                              if (autoBuy.isAutoRefresh() && now - this.lastRefreshTime >= autoBuy.getRefreshDelay()) {
                                 int emeraldSlot = this.findEmeraldRefreshSlot(menu);
                                 if (emeraldSlot != -1 && mc.gameMode != null) {
                                    this.lastRefreshTime = now;
                                    this.lastActionTime = now;
                                    mc.gameMode.handleContainerInput(menu.containerId, emeraldSlot, 0, ContainerInput.PICKUP, mc.player);
                                 }
                              }
                           }
                        } else if (this.buyingInProgress || !this.pendingBuyStack.isEmpty()) {
                           ItemStack previewItem = menu.slots.size() > 13 ? ((Slot)menu.slots.get(13)).getItem() : ItemStack.EMPTY;
                           if (previewItem.isEmpty()) {
                              for (int i = 0; i < Math.min(menu.slots.size(), 27); i++) {
                                 ItemStack s = ((Slot)menu.slots.get(i)).getItem();
                                 if (!s.isEmpty() && !this.isConfirmGuiGlass(s)) {
                                    previewItem = s;
                                    break;
                                 }
                              }
                           }

                           if (!previewItem.isEmpty()) {
                              boolean isLegitTarget = false;
                              if (this.pendingTargetItem != null && this.pendingTargetItem.matches(previewItem)) {
                                 isLegitTarget = true;
                              } else if (!this.pendingBuyStack.isEmpty()) {
                                 String prevId = BuiltInRegistries.ITEM.getKey(previewItem.getItem()).toString();
                                 String targetId = BuiltInRegistries.ITEM.getKey(this.pendingBuyStack.getItem()).toString();
                                 if (prevId.equalsIgnoreCase(targetId)) {
                                    isLegitTarget = true;
                                 }
                              }

                              if (!isLegitTarget) {
                                 this.buyingInProgress = false;
                                 this.pendingTargetItem = null;
                                 this.pendingBuyStack = ItemStack.EMPTY;
                                 this.lastActionTime = now + 600L;
                                 int cancelSlot = this.findCancelSlot(menu);
                                 if (cancelSlot != -1 && mc.gameMode != null) {
                                    mc.gameMode.handleContainerInput(menu.containerId, cancelSlot, 0, ContainerInput.PICKUP, mc.player);
                                 }

                                 if (mc.player != null) {
                                    mc.player.closeContainer();
                                 }

                                 String previewName = previewItem.getHoverName().getString().replaceAll("§.", "").trim();
                                 ChatUtils.sendMessage(
                                    "§c[AutoBuy] Покупка отменена: в окне оказался лот [" + previewName + "] вместо цели. Защита от сдвига сработала!"
                                 );
                                 NotificationManager.fail("Сдвиг лота: покупка отменена!");
                              } else {
                                 int confirmSlot = this.findConfirmSlot(menu);
                                 if (confirmSlot != -1 && mc.gameMode != null) {
                                    this.lastActionTime = now + 400L;
                                    this.buyingInProgress = false;
                                    this.pendingTargetItem = null;
                                    if (!this.pendingBuyStack.isEmpty()) {
                                       this.lastAttemptStack = this.pendingBuyStack.copy();
                                       this.lastAttemptName = this.pendingBuyName;
                                       this.lastAttemptCount = this.pendingBuyCount;
                                       this.lastAttemptPrice = this.pendingBuyPrice;
                                       this.lastAttemptPing = this.getCurrentPing(mc);
                                       this.lastAttemptTime = now;
                                    }

                                    mc.gameMode.handleContainerInput(menu.containerId, confirmSlot, 0, ContainerInput.PICKUP, mc.player);
                                    this.pendingBuyStack = ItemStack.EMPTY;
                                    this.pendingBuyPrice = 0L;
                                 }
                              }
                           }
                        }
                     }
                  } else {
                     this.lastAuctionProgressTime = now;
                     this.observedAuctionContainerId = -1;
                     if (now - this.lastAhCommandTime >= 2000L) {
                        this.lastAhCommandTime = now;
                        if (mc.getConnection() != null) {
                           if (autoBuy.getMode().contains("Поиск")) {
                              this.sendNextSearchCommand(mc);
                           } else {
                              mc.getConnection().sendCommand("ah");
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isAuctionStalled(AbstractContainerMenu menu, String title, long now) {
      AutoBuy autoBuy = AutoBuy.INSTANCE;
      if (this.isAuctionMenu(title, menu) && autoBuy != null && autoBuy.isAutoRefresh() && !this.buyingInProgress) {
         int containerId = menu.containerId;
         if (containerId != this.observedAuctionContainerId) {
            this.observedAuctionContainerId = containerId;
            this.lastAuctionProgressTime = now;
         }

         long lastRefreshOrOpen = Math.max(this.lastRefreshTime, this.lastAuctionProgressTime);
         return now - lastRefreshOrOpen >= 10000L;
      } else {
         this.lastAuctionProgressTime = now;
         this.observedAuctionContainerId = -1;
         return false;
      }
   }

   private void startAutoSell(Minecraft mc) {
      if (mc.player != null) {
         this.sellableInventorySlots.clear();
         this.sellableInventorySlots.addAll(this.findSellableInventorySlots(mc));
         if (this.sellableInventorySlots.isEmpty()) {
            this.lastAutoSellTime = System.currentTimeMillis();
         } else {
            this.isAutoSelling = true;
            this.autoSellState = AutoBuyController.AutoSellState.PREPARE;
            this.autoSellStepTime = System.currentTimeMillis();
            if (mc.player.containerMenu != mc.player.inventoryMenu) {
               mc.player.closeContainer();
            }

            ChatUtils.sendMessage(
               "§a[AutoSell] §fЗапуск авто-продажи: найдено §e" + this.sellableInventorySlots.size() + " §fпредметов для выставления на аукцион..."
            );
            NotificationManager.info("Авто-продажа: " + this.sellableInventorySlots.size() + " предметов");
         }
      }
   }

   private void handleAutoSell(Minecraft mc, AutoBuy autoBuy, long now) {
      if (mc.player == null) {
         this.finishAutoSell();
      } else if (now >= this.autoSellStepTime) {
         switch (this.autoSellState) {
            case PREPARE:
               this.sellableInventorySlots.clear();
               this.sellableInventorySlots.addAll(this.findSellableInventorySlots(mc));
               if (this.sellableInventorySlots.isEmpty()) {
                  this.finishAutoSell();
                  return;
               }

               this.currentSellSlot = this.sellableInventorySlots.get(0);
               this.autoSellState = AutoBuyController.AutoSellState.SWAP_HAND;
               this.autoSellStepTime = now + 300L;
               break;
            case SWAP_HAND:
               if (this.currentSellSlot >= 0 && this.currentSellSlot <= 8) {
                  mc.player.getInventory().setSelectedSlot(this.currentSellSlot);
               } else if (this.currentSellSlot >= 9 && this.currentSellSlot <= 35 && mc.gameMode != null) {
                  int selectedHotbar = mc.player.getInventory().getSelectedSlot();
                  mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, this.currentSellSlot, selectedHotbar, ContainerInput.SWAP, mc.player);
               }

               ItemStack handStack = mc.player.getMainHandItem();
               if (handStack.isEmpty()) {
                  this.sellableInventorySlots.remove(Integer.valueOf(this.currentSellSlot));
                  this.autoSellState = AutoBuyController.AutoSellState.PREPARE;
                  this.autoSellStepTime = now + 200L;
                  return;
               }

               AutoBuyItem matched = AutoBuyStorage.INSTANCE.findMatchingItem(handStack);
               if (matched == null) {
                  this.sellableInventorySlots.remove(Integer.valueOf(this.currentSellSlot));
                  this.autoSellState = AutoBuyController.AutoSellState.PREPARE;
                  this.autoSellStepTime = now + 200L;
                  return;
               }

               this.currentSellHandStack = handStack.copy();
               this.currentSellMatchingItem = matched;
               this.currentSellHandDurability = HolyPriceParser.getRemainingDurability(handStack);
               this.currentSellMaxDurability = handStack.getMaxDamage();
               this.autoSellScannedPrices.clear();
               this.autoSellRefreshCount = 0;
               this.autoSellState = AutoBuyController.AutoSellState.OPEN_SEARCH;
               this.autoSellStepTime = now + 250L;
               break;
            case OPEN_SEARCH:
               if (mc.getConnection() != null && this.currentSellMatchingItem != null) {
                  mc.getConnection().sendCommand("ah search " + this.currentSellMatchingItem.getSearchQuery());
               }

               this.autoSellState = AutoBuyController.AutoSellState.SCANNING;
               this.autoSellStepTime = now + 1200L;
               break;
            case SCANNING:
               AbstractContainerMenu menu = mc.player.containerMenu;
               String title = this.getMenuTitle(mc).toLowerCase(Locale.ROOT);
               if (!this.isAuctionMenu(title, menu)) {
                  if (now - this.autoSellStepTime > 3000L) {
                     this.autoSellState = AutoBuyController.AutoSellState.SELL;
                  }

                  return;
               }

               this.collectAutoSellPrices(
                  menu, this.currentSellMatchingItem, this.currentSellHandDurability, this.currentSellMaxDurability, this.autoSellScannedPrices
               );
               if (this.autoSellRefreshCount < 2) {
                  int emeraldSlot = this.findEmeraldRefreshSlot(menu);
                  if (emeraldSlot != -1 && mc.gameMode != null) {
                     this.autoSellRefreshCount++;
                     this.autoSellStepTime = now + 400L;
                     mc.gameMode.handleContainerInput(menu.containerId, emeraldSlot, 0, ContainerInput.PICKUP, mc.player);
                     return;
                  }
               }

               this.autoSellState = AutoBuyController.AutoSellState.SELL;
               this.autoSellStepTime = now + 300L;
               break;
            case SELL:
               if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
                  mc.player.closeContainer();
               }

               double unitSellPrice;
               if (!this.autoSellScannedPrices.isEmpty()) {
                  Collections.sort(this.autoSellScannedPrices);
                  unitSellPrice = this.autoSellScannedPrices.get(0);
               } else if (this.currentSellMatchingItem != null && this.currentSellMatchingItem.getMarketPrice() > 0.0) {
                  unitSellPrice = this.currentSellMatchingItem.getMarketPrice();
               } else {
                  unitSellPrice = 100000.0;
               }

               int stackCount = Math.max(1, this.currentSellHandStack.getCount());
               double targetSellPrice = unitSellPrice * stackCount;
               String priceCmd = HolyPriceParser.formatHolySellPrice(targetSellPrice);
               if (mc.getConnection() != null) {
                  mc.getConnection().sendCommand("ah sell " + priceCmd);
               }

               String itemName = this.currentSellMatchingItem != null
                  ? this.currentSellMatchingItem.getName()
                  : this.currentSellHandStack.getHoverName().getString();
               String durInfo = this.currentSellHandStack.isDamageableItem() ? " §7(прочность: §e" + this.currentSellHandDurability + "§7)" : "";
               String countInfo = " x" + stackCount;
               ChatUtils.sendMessage(
                  "§a[AutoSell] §fВыставлен лот: §e"
                     + itemName
                     + countInfo
                     + durInfo
                     + " §fза §a"
                     + priceCmd
                     + " §7("
                     + HolyPriceParser.formatPrice((long)unitSellPrice)
                     + " за шт., рынок мин)"
               );
               NotificationManager.success("Выставлен " + itemName + countInfo + " (" + priceCmd + ")");
               TelegramAutoBuyBot.INSTANCE
                  .sendMessage(
                     "Выставлен на продажу: "
                        + itemName
                        + countInfo
                        + durInfo
                        + " за "
                        + priceCmd
                        + " ("
                        + HolyPriceParser.formatPrice((long)unitSellPrice)
                        + " за шт., минимум рынка)"
                  );
               this.sellableInventorySlots.remove(Integer.valueOf(this.currentSellSlot));
               this.autoSellState = AutoBuyController.AutoSellState.WAIT_NEXT;
               this.autoSellStepTime = now + 1000L;
               break;
            case WAIT_NEXT:
               if (this.sellableInventorySlots.isEmpty()) {
                  this.finishAutoSell();
               } else {
                  this.autoSellState = AutoBuyController.AutoSellState.PREPARE;
                  this.autoSellStepTime = now + 300L;
               }
         }
      }
   }

   private void finishAutoSell() {
      boolean wasTelegramCycle = this.telegramSellCycle;
      this.isAutoSelling = false;
      this.telegramSellCycle = false;
      this.autoSellState = AutoBuyController.AutoSellState.IDLE;
      this.lastAutoSellTime = System.currentTimeMillis();
      this.sellableInventorySlots.clear();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
         mc.player.closeContainer();
      }

      ChatUtils.sendMessage("§a[AutoSell] §fАвто-продажа успешно завершена! Все предметы выставлены на аукцион.");
      NotificationManager.success("Авто-продажа завершена!");
      if (wasTelegramCycle) {
         TelegramAutoBuyBot.INSTANCE.sendMessage("Продажа завершена. Автобай продолжает работу.");
      }
   }

   private List<Integer> findSellableInventorySlots(Minecraft mc) {
      List<Integer> slots = new ArrayList<>();
      if (mc.player == null) {
         return slots;
      }

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!stack.isEmpty() && !this.isGuiItem(stack)) {
            AutoBuyItem matching = AutoBuyStorage.INSTANCE.findMatchingItem(stack);
            if (matching != null && matching.isEnabled()) {
               slots.add(i);
            }
         }
      }

      return slots;
   }

   private void collectAutoSellPrices(AbstractContainerMenu menu, AutoBuyItem targetItem, int handDurability, int maxDurability, List<Double> priceList) {
      int maxSlots = Math.min(menu.slots.size(), 45);

      for (int i = 0; i < maxSlots; i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !this.isGuiItem(stack) && targetItem.matches(stack)) {
               if (stack.isDamageableItem()) {
                  int lotDurability = HolyPriceParser.getRemainingDurability(stack);
                  int maxD = maxDurability > 0 ? maxDurability : stack.getMaxDamage();
                  if (maxD > 0) {
                     double handRatio = (double)handDurability / maxD;
                     double lotRatio = (double)lotDurability / maxD;
                     if (handRatio >= 0.75 ? lotRatio < 0.7 : Math.abs(lotRatio - handRatio) > 0.35) {
                        continue;
                     }
                  }
               }

               double unitPrice = HolyPriceParser.parseUnitPrice(stack);
               if (unitPrice > 0.0 && !priceList.contains(unitPrice)) {
                  priceList.add(unitPrice);
               }
            }
         }
      }
   }

   private void handleFullParseMode(Minecraft mc, AutoBuy autoBuy, long now) {
      List<AutoBuyItem> enabled = AutoBuyStorage.INSTANCE.getEnabledItems();
      if (!enabled.isEmpty() && this.parseItemIndex < enabled.size()) {
         AutoBuyItem currentItem = enabled.get(this.parseItemIndex);
         if (mc.gui.screen() != null && mc.player.containerMenu != mc.player.inventoryMenu) {
            AbstractContainerMenu menu = mc.player.containerMenu;
            if (menu instanceof ChestMenu) {
               String title = this.getMenuTitle(mc).toLowerCase(Locale.ROOT);
               if (this.isAuctionMenu(title, menu)) {
                  this.collectItemPricesOnPage(menu, currentItem, this.currentItemScannedPrices);
                  if (this.parseRefreshCount < 4) {
                     long refreshDelay = Math.max(300L, autoBuy.getRefreshDelay());
                     if (now - this.lastParseStepTime >= refreshDelay) {
                        int emeraldSlot = this.findEmeraldRefreshSlot(menu);
                        if (emeraldSlot != -1 && mc.gameMode != null) {
                           this.lastParseStepTime = now;
                           this.parseRefreshCount++;
                           mc.gameMode.handleContainerInput(menu.containerId, emeraldSlot, 0, ContainerInput.PICKUP, mc.player);
                        }
                     }
                  } else {
                     if (!this.currentItemScannedPrices.isEmpty()) {
                        Collections.sort(this.currentItemScannedPrices);
                        double lowestMarketPrice = this.currentItemScannedPrices.get(0);
                        currentItem.setMarketPrice(lowestMarketPrice);
                        this.successfullyParsedCount++;
                        double disc = autoBuy.getDefaultDiscount();
                        double targetBuy = currentItem.getEffectiveMaxPrice(disc);
                        ChatUtils.sendMessage(
                           "§a[AutoBuy Парсер] §f"
                              + currentItem.getName()
                              + " §7(найдено лотов: "
                              + this.currentItemScannedPrices.size()
                              + ") §fРынок (мин): §b"
                              + HolyPriceParser.formatPrice((long)lowestMarketPrice)
                              + " §7| §fСкупка (-"
                              + (int)disc
                              + "%): §a"
                              + HolyPriceParser.formatPrice((long)targetBuy)
                        );
                     } else {
                        ChatUtils.sendMessage("§e[AutoBuy Парсер] §f" + currentItem.getName() + ": лотов не найдено на аукционе.");
                     }

                     AutoBuyStorage.INSTANCE.save();
                     this.parseItemIndex++;
                     this.parseRefreshCount = 0;
                     this.currentItemScannedPrices.clear();
                     this.lastParseStepTime = now;
                     if (this.parseItemIndex < enabled.size()) {
                        AutoBuyItem nextItem = enabled.get(this.parseItemIndex);
                        if (mc.getConnection() != null) {
                           mc.getConnection().sendCommand("ah search " + nextItem.getSearchQuery());
                        }
                     } else {
                        this.finishFullParse(mc);
                     }
                  }
               }
            }
         } else {
            if (now - this.lastAhCommandTime >= 1500L) {
               this.lastAhCommandTime = now;
               if (mc.getConnection() != null) {
                  mc.getConnection().sendCommand("ah search " + currentItem.getSearchQuery());
               }
            }
         }
      } else {
         this.finishFullParse(mc);
      }
   }

   private void finishFullParse(Minecraft mc) {
      this.isFullParseMode = false;
      AutoBuyStorage.INSTANCE.save();
      if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
         mc.player.closeContainer();
      }

      ChatUtils.sendMessage(
         "§a[AutoBuy Парсер] §fПарсинг рынка успешно завершен! Спарсено цен: §e"
            + this.successfullyParsedCount
            + " §fиз §e"
            + this.totalParsedCount
            + " §fпредметов. Цены сохранены."
      );
      NotificationManager.success("Парсинг завершен! Спарсено: " + this.successfullyParsedCount + "/" + this.totalParsedCount);
      if (this.parseOnlyMode) {
         this.parseOnlyMode = false;
         if (AutoBuy.INSTANCE != null) {
            AutoBuy.INSTANCE.setEnabled(false);
         }
      }
   }

   private void collectItemPricesOnPage(AbstractContainerMenu menu, AutoBuyItem targetItem, List<Double> priceList) {
      int maxSlots = Math.min(menu.slots.size(), 45);

      for (int i = 0; i < maxSlots; i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !this.isGuiItem(stack) && targetItem.matches(stack)) {
               double unitPrice = HolyPriceParser.parseUnitPrice(stack);
               if (unitPrice > 0.0 && !priceList.contains(unitPrice)) {
                  priceList.add(unitPrice);
               }
            }
         }
      }
   }

   private void sendNextSearchCommand(Minecraft mc) {
      List<AutoBuyItem> enabled = AutoBuyStorage.INSTANCE.getEnabledItems();
      if (enabled.isEmpty()) {
         NotificationManager.fail("Нет включенных предметов в AutoBuy!");
      } else {
         if (this.searchItemIndex >= enabled.size()) {
            this.searchItemIndex = 0;
         }

         AutoBuyItem target = enabled.get(this.searchItemIndex);
         String searchQuery = target.getSearchQuery();
         this.searchItemIndex++;
         this.currentSearchQuery = searchQuery;
         this.currentSearchStartTime = System.currentTimeMillis();
         this.lastSearchTime = System.currentTimeMillis();
         this.lastAhCommandTime = System.currentTimeMillis();
         if (mc.getConnection() != null && !searchQuery.isEmpty()) {
            mc.getConnection().sendCommand("ah search " + searchQuery);
         }
      }
   }

   private int findBestBuySlot(AbstractContainerMenu menu, double defaultDiscount) {
      int maxSlots = Math.min(menu.slots.size(), 45);
      int bestSlot = -1;
      double lowestUnitPrice = Double.MAX_VALUE;

      for (int i = 0; i < maxSlots; i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !this.isGuiItem(stack) && !AutoBuySellerFilter.isBlockedSeller(stack)) {
               AutoBuyItem matching = AutoBuyStorage.INSTANCE.findMatchingItem(stack);
               if (matching != null && matching.isEnabled()) {
                  double unitPrice = HolyPriceParser.parseUnitPrice(stack);
                  double totalPrice = HolyPriceParser.parseTotalPrice(stack);
                  if (!(unitPrice <= 0.0) || !(totalPrice <= 0.0)) {
                     if (unitPrice <= 0.0) {
                        unitPrice = totalPrice;
                     }

                     if (totalPrice <= 0.0) {
                        totalPrice = unitPrice;
                     }

                     if (isArmor(stack)) {
                        int durability = HolyPriceParser.getRemainingDurability(stack);
                        double minDur = AutoBuy.INSTANCE != null ? AutoBuy.INSTANCE.getMinDurability() : 0.0;
                        if (minDur > 0.0 && durability < minDur) {
                           continue;
                        }
                     }

                     double effectiveMax = matching.getEffectiveMaxPrice(defaultDiscount);
                     if (!(effectiveMax <= 0.0)) {
                        boolean priceOk = unitPrice <= effectiveMax;
                        if (stack.getCount() == 1 && totalPrice > effectiveMax) {
                           priceOk = false;
                        }

                        if (priceOk && unitPrice < lowestUnitPrice) {
                           lowestUnitPrice = unitPrice;
                           bestSlot = i;
                        }
                     }
                  }
               }
            }
         }
      }

      return bestSlot;
   }

   private static boolean isArmor(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         Item item = stack.getItem();
         String path = BuiltInRegistries.ITEM.getKey(item).getPath();
         return path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings") || path.endsWith("_boots");
      } else {
         return false;
      }
   }

   private int findEmeraldRefreshSlot(AbstractContainerMenu menu) {
      int totalSlots = menu.slots.size();
      if (totalSlots > 47) {
         Slot slot47 = (Slot)menu.slots.get(47);
         if (slot47.hasItem() && slot47.getItem().getItem() == Items.EMERALD) {
            return 47;
         }
      }

      for (int i = 45; i < Math.min(totalSlots, 54); i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (stack.getItem() != Items.NETHER_STAR) {
               String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
               if (name.contains("обновить") || name.contains("refresh")) {
                  return i;
               }

               if (stack.getItem() == Items.EMERALD) {
                  return i;
               }
            }
         }
      }

      return -1;
   }

   private int findConfirmSlot(AbstractContainerMenu menu) {
      if (menu.slots.size() > 10) {
         ItemStack stack = ((Slot)menu.slots.get(10)).getItem();
         String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
         if (path.contains("lime") || path.contains("green")) {
            return 10;
         }
      }

      for (int i = 0; i < Math.min(menu.slots.size(), 27); i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            Item item = stack.getItem();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            String name = stack.getHoverName().getString().replaceAll("§.", "").replaceAll("[►•*]", "").trim().toLowerCase(Locale.ROOT);
            boolean isGreenItem = path.contains("lime") || path.contains("green");
            boolean isConfirmText = name.contains("купить")
               || name.contains("подтвердить")
               || name.contains("согласен")
               || name.contains("да")
               || name.contains("подтверждаю");
            if (isGreenItem && isConfirmText) {
               return i;
            }
         }
      }

      for (int i = 0; i < Math.min(menu.slots.size(), 27); i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            String name = stack.getHoverName().getString().replaceAll("§.", "").replaceAll("[►•*]", "").trim().toLowerCase(Locale.ROOT);
            if (path.contains("lime") && (name.equals("купить") || name.equals("подтвердить"))) {
               return i;
            }
         }
      }

      return -1;
   }

   private int findCancelSlot(AbstractContainerMenu menu) {
      if (menu.slots.size() > 16) {
         ItemStack stack = ((Slot)menu.slots.get(16)).getItem();
         String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
         if (path.contains("red")) {
            return 16;
         }
      }

      for (int i = 0; i < Math.min(menu.slots.size(), 27); i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            Item item = stack.getItem();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            String name = stack.getHoverName().getString().replaceAll("§.", "").replaceAll("[►•*]", "").trim().toLowerCase(Locale.ROOT);
            if (path.contains("red") || name.contains("отмена") || name.contains("отменить") || name.contains("нет")) {
               return i;
            }
         }
      }

      return -1;
   }

   private boolean isConfirmGuiGlass(ItemStack stack) {
      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      return path.contains("stained_glass_pane") || path.contains("stained_glass") || path.contains("wool");
   }

   private boolean isAuctionMenu(String title, AbstractContainerMenu menu) {
      return menu.slots.size() > 63;
   }

   private boolean isConfirmMenu(String title, AbstractContainerMenu menu) {
      if (menu.slots.size() <= 63) {
         boolean hasLime = false;
         boolean hasRed = false;

         for (int i = 0; i < Math.min(menu.slots.size(), 27); i++) {
            ItemStack stack = ((Slot)menu.slots.get(i)).getItem();
            if (!stack.isEmpty()) {
               String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
               if (path.contains("lime") || path.contains("green")) {
                  hasLime = true;
               }

               if (path.contains("red")) {
                  hasRed = true;
               }
            }
         }

         if (hasLime && hasRed) {
            return true;
         }

         if (title.contains("покупка") || title.contains("подтвержд") || title.contains("confirm")) {
            return true;
         }
      }

      return false;
   }

   private boolean isGuiItem(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
         if (!path.contains("stained_glass_pane")
            && !path.contains("barrier")
            && !path.contains("structure_void")
            && !path.contains("nether_star")
            && !path.contains("compass")
            && !path.contains("clock")
            && !path.contains("hopper")
            && !path.contains("writable_book")
            && !path.contains("paper")) {
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            return name.contains("следующая")
               || name.contains("предыдущая")
               || name.contains("страница")
               || name.contains("назад")
               || name.contains("фильтр")
               || name.contains("сортировк")
               || name.contains("обновить")
               || name.contains("закрыть")
               || name.contains("баланс")
               || name.contains("личный кабинет")
               || name.contains("история")
               || name.contains("аукцион")
               || name.contains("ставки")
               || name.contains("торги")
               || name.contains("режим:")
               || name.contains("вы выставляете")
               || name.contains("мои лоты");
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   private String getMenuTitle(Minecraft mc) {
      return mc.gui.screen() != null ? mc.gui.screen().getTitle().getString() : "";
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

   private void executeAutoPay(Minecraft mc, String targetNick) {
      if (mc.getConnection() != null && mc.player != null) {
         long balance = this.parsePlayerCoinBalance(mc);
         if (balance >= 2000L) {
            long half = balance / 2L;
            String amountCmd = HolyPriceParser.formatHolySellPrice(half);
            mc.getConnection().sendCommand("pay " + targetNick + " " + amountCmd);
            ChatUtils.sendMessage(
               "§a[AutoPay] §fОтправлен перевод: §e/pay " + targetNick + " " + amountCmd + " §7(50% от баланса: " + HolyPriceParser.formatPrice(balance) + ")"
            );
            NotificationManager.success("AutoPay: " + amountCmd + " -> " + targetNick);
         }
      }
   }

   private long parsePlayerCoinBalance(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         Scoreboard scoreboard = mc.level.getScoreboard();
         if (scoreboard == null) {
            return -1L;
         }

         Objective objective = resolveSidebarObjective(scoreboard, mc.player.getScoreboardName());
         if (objective == null) {
            objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
         }

         if (objective == null) {
            return -1L;
         }

         for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective).stream().filter(e -> e != null && !e.isHidden()).toList()) {
            Component comp = decorateScoreboardName(scoreboard, entry);
            String line = comp.getString().replaceAll("§.", "").trim().toLowerCase(Locale.ROOT);
            if (line.contains("монет") || line.contains("баланс") || line.contains("coins") || line.contains("money")) {
               String digits = line.replaceAll("[^0-9]", "");
               if (!digits.isEmpty()) {
                  try {
                     return Long.parseLong(digits);
                  } catch (NumberFormatException var11) {
                  }
               }
            }
         }

         return -1L;
      } else {
         return -1L;
      }
   }

   private static Objective resolveSidebarObjective(Scoreboard scoreboard, String playerScoreName) {
      if (scoreboard == null) {
         return null;
      }

      if (playerScoreName != null) {
         PlayerTeam team = scoreboard.getPlayersTeam(playerScoreName);
         if (team != null) {
            Optional<TeamColor> color = team.getColor();
            if (color != null && color.isPresent()) {
               DisplaySlot slot = color.get().displaySlot();
               if (slot != null) {
                  Objective teamObj = scoreboard.getDisplayObjective(slot);
                  if (teamObj != null) {
                     return teamObj;
                  }
               }
            }
         }
      }

      return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
   }

   private static Component decorateScoreboardName(Scoreboard scoreboard, PlayerScoreEntry entry) {
      Component base = entry.display() != null ? entry.display() : entry.ownerName();
      if (base == null) {
         base = Component.literal(entry.owner() != null ? entry.owner() : "");
      }

      PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
      return (Component)(team == null ? base : PlayerTeam.formatNameForTeam(team, base));
   }

   private enum AutoSellState {
      IDLE,
      PREPARE,
      SWAP_HAND,
      OPEN_SEARCH,
      SCANNING,
      SELL,
      WAIT_NEXT;
   }
}
