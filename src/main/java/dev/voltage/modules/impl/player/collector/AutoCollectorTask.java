package dev.voltage.modules.impl.player.collector;

import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.NotificationManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class AutoCollectorTask {
   private static final Pattern PRICE_PATTERN = Pattern.compile("(?i)(?:цена|стоимость|price)[:\\s]*\\$?([\\d\\s,.]+)\\$?", 64);
   private static final Pattern RAW_NUM_PATTERN = Pattern.compile("([\\d\\s,.]+)\\s*(?:\\$|монет|руб|coins|мани|к|k|кк|kk)", 66);
   private final CollectorPreset preset;
   private final boolean autoBuy;
   private final boolean autoSort;
   private final boolean autoArmor;
   private final long searchDelay;
   private final long buyDelay;
   private final long sortDelay;
   private final double maxPrice;
   private AutoCollectorTask.State state = AutoCollectorTask.State.IDLE;
   private long stateTimer = 0L;
   private int currentMissingIndex = 0;
   private final List<AutoCollectorTask.MissingItem> missingItems = new ArrayList<>();
   private int ahOpenTimeout = 0;
   private int lastContainerId = -1;
   private int sortStep = 0;
   private boolean isFinished = false;

   public AutoCollectorTask(
      CollectorPreset preset, boolean autoBuy, boolean autoSort, boolean autoArmor, long searchDelay, long buyDelay, long sortDelay, double maxPrice
   ) {
      this.preset = preset;
      this.autoBuy = autoBuy;
      this.autoSort = autoSort;
      this.autoArmor = autoArmor;
      this.searchDelay = Math.max(100L, searchDelay);
      this.buyDelay = Math.max(50L, buyDelay);
      this.sortDelay = Math.max(30L, sortDelay);
      this.maxPrice = maxPrice;
   }

   public AutoCollectorTask.State getState() {
      return this.state;
   }

   public boolean isRunning() {
      return this.state != AutoCollectorTask.State.IDLE && this.state != AutoCollectorTask.State.FINISHED && !this.isFinished;
   }

   public void start() {
      if (this.preset == null) {
         this.stop();
      } else {
         this.state = AutoCollectorTask.State.PREPARING;
         this.stateTimer = System.currentTimeMillis();
         this.currentMissingIndex = 0;
         this.isFinished = false;
         NotificationManager.info("Запуск AutoCollector для пресета: " + this.preset.getName());
      }
   }

   public void stop() {
      this.state = AutoCollectorTask.State.FINISHED;
      this.isFinished = true;
   }

   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && !this.isFinished) {
         long now = System.currentTimeMillis();
         switch (this.state) {
            case IDLE:
            case BUYING_ITEM:
            case FINISHED:
            default:
               break;
            case PREPARING:
               this.computeMissingItems(mc);
               if (this.missingItems.isEmpty()) {
                  if (this.autoSort) {
                     this.state = AutoCollectorTask.State.SORTING_INVENTORY;
                     this.stateTimer = now + this.sortDelay;
                     this.sortStep = 0;
                     NotificationManager.info("Все предметы в наличии. Начинаю раскладку инвентаря...");
                  } else {
                     this.finishSuccess("Все предметы собраны!");
                  }
               } else if (!this.autoBuy) {
                  NotificationManager.info("Не хватает " + this.missingItems.size() + " предметов (авто-скупка выключена). Сортирую...");
                  this.state = AutoCollectorTask.State.SORTING_INVENTORY;
                  this.stateTimer = now + this.sortDelay;
                  this.sortStep = 0;
               } else {
                  this.currentMissingIndex = 0;
                  this.state = AutoCollectorTask.State.SEARCHING_AH;
                  this.stateTimer = now;
                  NotificationManager.info("Не хватает предметов: " + this.missingItems.size() + ". Начинаю поиск на аукционе...");
               }
               break;
            case SEARCHING_AH:
               if (now < this.stateTimer) {
                  return;
               }

               if (this.currentMissingIndex >= this.missingItems.size()) {
                  this.computeMissingItems(mc);
                  if (this.autoSort) {
                     this.state = AutoCollectorTask.State.SORTING_INVENTORY;
                     this.stateTimer = now + this.sortDelay;
                     this.sortStep = 0;
                  } else {
                     this.finishSuccess("Сбор предметов завершен!");
                  }

                  return;
               }

               AutoCollectorTask.MissingItem item = this.missingItems.get(this.currentMissingIndex);
               String query = this.getSearchQuery(item);
               if (query.isEmpty()) {
                  this.currentMissingIndex++;
                  this.stateTimer = now + 50L;
                  return;
               }

               if (mc.getConnection() != null) {
                  mc.getConnection().sendCommand("ah search " + query);
                  NotificationManager.info("Поиск на /ah: " + query);
               }

               this.state = AutoCollectorTask.State.WAITING_FOR_AH_GUI;
               this.stateTimer = now + 3000L;
               this.ahOpenTimeout = 0;
               break;
            case WAITING_FOR_AH_GUI:
               AbstractContainerMenu menux = mc.player.containerMenu;
               if (menux != null && menux != mc.player.inventoryMenu && this.isAuctionMenu(menux)) {
                  this.state = AutoCollectorTask.State.SCANNING_AH_ITEMS;
                  this.stateTimer = now + this.buyDelay;
               } else if (now > this.stateTimer) {
                  this.currentMissingIndex++;
                  this.state = AutoCollectorTask.State.SEARCHING_AH;
                  this.stateTimer = now + this.searchDelay;
               }
               break;
            case SCANNING_AH_ITEMS:
               if (now < this.stateTimer) {
                  return;
               }

               AbstractContainerMenu menuxx = mc.player.containerMenu;
               if (menuxx == null || menuxx == mc.player.inventoryMenu) {
                  this.state = AutoCollectorTask.State.SEARCHING_AH;
                  this.stateTimer = now + this.searchDelay;
                  return;
               }

               AutoCollectorTask.MissingItem missing = this.missingItems.get(this.currentMissingIndex);
               int bestSlot = this.findCheapestMatchingSlot(menuxx, missing);
               if (bestSlot != -1 && mc.gameMode != null) {
                  this.lastContainerId = menuxx.containerId;
                  mc.gameMode.handleContainerInput(menuxx.containerId, bestSlot, 0, ContainerInput.PICKUP, mc.player);
                  this.state = AutoCollectorTask.State.WAITING_FOR_CONFIRM_GUI;
                  this.stateTimer = now + 1500L;
               } else {
                  this.closeCurrentContainer(mc);
                  this.currentMissingIndex++;
                  this.state = AutoCollectorTask.State.SEARCHING_AH;
                  this.stateTimer = now + this.searchDelay;
               }
               break;
            case WAITING_FOR_CONFIRM_GUI:
               AbstractContainerMenu menu = mc.player.containerMenu;
               if (menu != null && menu != mc.player.inventoryMenu) {
                  if (this.isConfirmMenu(menu)) {
                     this.state = AutoCollectorTask.State.CONFIRMING_PURCHASE;
                     this.stateTimer = now + this.buyDelay;
                  } else if (menu.containerId != this.lastContainerId) {
                     this.closeCurrentContainer(mc);
                     this.currentMissingIndex++;
                     this.state = AutoCollectorTask.State.SEARCHING_AH;
                     this.stateTimer = now + this.searchDelay;
                  }
               } else if (now > this.stateTimer) {
                  this.closeCurrentContainer(mc);
                  this.currentMissingIndex++;
                  this.state = AutoCollectorTask.State.SEARCHING_AH;
                  this.stateTimer = now + this.searchDelay;
               }
               break;
            case CONFIRMING_PURCHASE:
               if (now < this.stateTimer) {
                  return;
               }

               AbstractContainerMenu menu2 = mc.player.containerMenu;
               if (menu2 != null && menu2 != mc.player.inventoryMenu && mc.gameMode != null) {
                  int confirmSlot = this.findConfirmSlot(menu2);
                  if (confirmSlot != -1) {
                     mc.gameMode.handleContainerInput(menu2.containerId, confirmSlot, 0, ContainerInput.PICKUP, mc.player);
                     NotificationManager.info("Покупка подтверждена!");
                  }
               }

               this.closeCurrentContainer(mc);
               this.currentMissingIndex++;
               this.state = AutoCollectorTask.State.SEARCHING_AH;
               this.stateTimer = now + this.searchDelay;
               break;
            case SORTING_INVENTORY:
               if (now < this.stateTimer) {
                  return;
               }

               boolean stepDone = this.executeNextSortStep(mc);
               if (stepDone) {
                  this.stateTimer = now + this.sortDelay;
               } else {
                  this.finishSuccess("Раскладка инвентаря успешно завершена!");
               }
         }
      }
   }

   private void computeMissingItems(Minecraft mc) {
      this.missingItems.clear();
      if (mc.player != null && this.preset != null) {
         Map<String, Integer> availableCount = new HashMap<>();

         for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
               String key = this.getItemKey(stack);
               availableCount.put(key, availableCount.getOrDefault(key, 0) + stack.getCount());
            }
         }

         for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
               ItemStack stack = mc.player.getItemBySlot(slot);
               if (!stack.isEmpty()) {
                  String key = this.getItemKey(stack);
                  availableCount.put(key, availableCount.getOrDefault(key, 0) + stack.getCount());
               }
            }
         }

         ItemStack offhand = mc.player.getOffhandItem();
         if (!offhand.isEmpty()) {
            String key = this.getItemKey(offhand);
            availableCount.put(key, availableCount.getOrDefault(key, 0) + offhand.getCount());
         }

         for (int i = 0; i < 41; i++) {
            CollectorSlotConfig cfg = this.preset.getSlot(i);
            if (cfg != null && !cfg.isEmpty()) {
               String key = cfg.getItemId().toLowerCase();
               int targetCount = cfg.getCount();
               int available = availableCount.getOrDefault(key, 0);
               if (available < targetCount) {
                  int diff = targetCount - available;
                  this.missingItems.add(new AutoCollectorTask.MissingItem(cfg, i, diff));
                  availableCount.put(key, 0);
               } else {
                  availableCount.put(key, available - targetCount);
               }
            }
         }
      }
   }

   private String getItemKey(ItemStack stack) {
      Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
      return id.toString().toLowerCase();
   }

   private String getSearchQuery(AutoCollectorTask.MissingItem missing) {
      if (!missing.slotConfig.getCustomName().isEmpty()) {
         return missing.slotConfig.getCustomName().replaceAll("§.", "").trim();
      }

      ItemStack stack = missing.slotConfig.getStack();
      if (!stack.isEmpty()) {
         String hover = stack.getHoverName().getString().replaceAll("§.", "").trim();
         if (!hover.isEmpty()) {
            return hover;
         }
      }

      String rawId = missing.slotConfig.getItemId();
      if (rawId.contains(":")) {
         rawId = rawId.substring(rawId.indexOf(58) + 1);
      }

      return rawId.replace('_', ' ');
   }

   private boolean isAuctionMenu(AbstractContainerMenu menu) {
      return menu instanceof ChestMenu;
   }

   private boolean isConfirmMenu(AbstractContainerMenu menu) {
      if (!(menu instanceof ChestMenu)) {
         return false;
      }

      for (Slot slot : menu.slots) {
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            String name = stack.getHoverName().getString().toLowerCase();
            if (name.contains("подтверд") || name.contains("купить") || name.contains("confirm")) {
               return true;
            }
         }
      }

      return false;
   }

   private int findConfirmSlot(AbstractContainerMenu menu) {
      for (int i = 0; i < Math.min(menu.slots.size(), 54); i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            Item item = stack.getItem();
            String name = stack.getHoverName().getString().toLowerCase();
            String id = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (id.contains("lime")
               || id.contains("green")
               || name.contains("подтверд")
               || name.contains("купить")
               || name.contains("да")
               || name.contains("confirm")) {
               return i;
            }
         }
      }

      return -1;
   }

   private int findCheapestMatchingSlot(AbstractContainerMenu menu, AutoCollectorTask.MissingItem missing) {
      int bestSlot = -1;
      double lowestPrice = Double.MAX_VALUE;
      String targetKey = missing.slotConfig.getItemId().toLowerCase();
      String targetCustomName = missing.slotConfig.getCustomName().replaceAll("§.", "").toLowerCase().trim();
      int upperSlots = menu.slots.size() - 36;

      for (int i = 0; i < upperSlots; i++) {
         Slot slot = (Slot)menu.slots.get(i);
         if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) {
               String itemKey = this.getItemKey(stack);
               if (itemKey.equals(targetKey)) {
                  if (!targetCustomName.isEmpty()) {
                     String stackName = stack.getHoverName().getString().replaceAll("§.", "").toLowerCase().trim();
                     if (!stackName.contains(targetCustomName)) {
                        continue;
                     }
                  }

                  double price = this.parsePrice(stack);
                  if (price > 0.0 && price < lowestPrice) {
                     if (this.maxPrice <= 0.0 || price <= this.maxPrice) {
                        lowestPrice = price;
                        bestSlot = i;
                     }
                  } else if (price <= 0.0 && lowestPrice == Double.MAX_VALUE) {
                     bestSlot = i;
                  }
               }
            }
         }
      }

      return bestSlot;
   }

   private double parsePrice(ItemStack stack) {
      try {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String str = line.getString();
               Matcher m = PRICE_PATTERN.matcher(str);
               if (m.find()) {
                  return this.cleanNumber(m.group(1));
               }

               Matcher m2 = RAW_NUM_PATTERN.matcher(str);
               if (m2.find()) {
                  return this.cleanNumber(m2.group(1));
               }
            }
         }

         String name = stack.getHoverName().getString();
         Matcher m = PRICE_PATTERN.matcher(name);
         if (m.find()) {
            return this.cleanNumber(m.group(1));
         }
      } catch (Exception var8) {
      }

      return -1.0;
   }

   private double cleanNumber(String raw) {
      if (raw == null) {
         return -1.0;
      }

      String cleaned = raw.replaceAll("[\\s,]", "").replace("k", "000").replace("к", "000");

      try {
         return Double.parseDouble(cleaned);
      } catch (Exception e) {
         return -1.0;
      }
   }

   private void closeCurrentContainer(Minecraft mc) {
      if (mc.player != null && mc.player.containerMenu != null && mc.player.containerMenu != mc.player.inventoryMenu) {
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
         }

         mc.player.closeContainer();
      }
   }

   private boolean executeNextSortStep(Minecraft mc) {
      if (mc.player != null && mc.gameMode != null && this.preset != null) {
         AbstractContainerMenu menu = mc.player.inventoryMenu;
         int containerId = menu.containerId;

         for (int pIndex = 0; pIndex < 41; pIndex++) {
            CollectorSlotConfig targetConfig = this.preset.getSlot(pIndex);
            if (targetConfig != null && !targetConfig.isEmpty()) {
               int targetMenuSlot = this.mapPresetSlotToMenuSlot(pIndex);
               if (targetMenuSlot != -1) {
                  ItemStack currentStackInTarget = menu.getSlot(targetMenuSlot).getItem();
                  if (!this.matchesTarget(currentStackInTarget, targetConfig)) {
                     int sourceMenuSlot = this.findMatchingItemInInventory(menu, targetConfig, targetMenuSlot);
                     if (sourceMenuSlot != -1) {
                        mc.gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, mc.player);
                        mc.gameMode.handleContainerInput(containerId, targetMenuSlot, 0, ContainerInput.PICKUP, mc.player);
                        if (!mc.player.containerMenu.getCarried().isEmpty()) {
                           mc.gameMode.handleContainerInput(containerId, sourceMenuSlot, 0, ContainerInput.PICKUP, mc.player);
                        }

                        return true;
                     }
                  }
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private int mapPresetSlotToMenuSlot(int pIndex) {
      if (pIndex == 0) {
         return this.autoArmor ? 5 : -1;
      } else if (pIndex == 1) {
         return this.autoArmor ? 6 : -1;
      } else if (pIndex == 2) {
         return this.autoArmor ? 7 : -1;
      } else if (pIndex == 3) {
         return this.autoArmor ? 8 : -1;
      } else if (pIndex == 4) {
         return 45;
      } else if (pIndex >= 5 && pIndex <= 31) {
         return 9 + (pIndex - 5);
      } else {
         return pIndex >= 32 && pIndex <= 40 ? 36 + (pIndex - 32) : -1;
      }
   }

   private boolean matchesTarget(ItemStack stack, CollectorSlotConfig config) {
      if (stack != null && !stack.isEmpty()) {
         String itemKey = this.getItemKey(stack);
         if (!itemKey.equals(config.getItemId().toLowerCase())) {
            return false;
         } else if (!config.getCustomName().isEmpty()) {
            String name = stack.getHoverName().getString().replaceAll("§.", "").toLowerCase();
            return name.contains(config.getCustomName().replaceAll("§.", "").toLowerCase());
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private int findMatchingItemInInventory(AbstractContainerMenu menu, CollectorSlotConfig config, int excludeSlot) {
      for (int slot = 9; slot <= 45; slot++) {
         if (slot != excludeSlot) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (this.matchesTarget(stack, config)) {
               return slot;
            }
         }
      }

      return -1;
   }

   private void finishSuccess(String message) {
      this.state = AutoCollectorTask.State.FINISHED;
      this.isFinished = true;
      NotificationManager.success("AutoCollector: " + message);
      ChatUtils.sendMessage("§a[AutoCollector] " + message);
   }

   public record MissingItem(CollectorSlotConfig slotConfig, int targetSlotIndex, int neededCount) {
      public MissingItem {
      }
   }

   public enum State {
      IDLE,
      PREPARING,
      SEARCHING_AH,
      WAITING_FOR_AH_GUI,
      SCANNING_AH_ITEMS,
      BUYING_ITEM,
      WAITING_FOR_CONFIRM_GUI,
      CONFIRMING_PURCHASE,
      SORTING_INVENTORY,
      FINISHED;
   }
}
