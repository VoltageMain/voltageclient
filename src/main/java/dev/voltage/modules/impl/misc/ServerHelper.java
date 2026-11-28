package dev.voltage.modules.impl.misc;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.InventoryWalk;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.utils.client.NotificationManager;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemLore;

public class ServerHelper extends Module {
   public static ServerHelper INSTANCE;
   private static final List<Item> BACKPACK_ITEMS = List.of(
      (Item)Items.DYED_SHULKER_BOX.magenta(),
      (Item)Items.DYED_SHULKER_BOX.purple(),
      (Item)Items.DYED_SHULKER_BOX.red(),
      (Item)Items.DYED_SHULKER_BOX.pink(),
      (Item)Items.DYED_SHULKER_BOX.blue(),
      (Item)Items.DYED_SHULKER_BOX.lime(),
      Items.SHULKER_BOX
   );
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "FunTime", "FunTime", "HolyWorld", "Lony", "Spooky"));
   private final BindSetting disorientationKey = this.setting(
      new BindSetting("Дезориентация", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting trapKey = this.setting(
      new BindSetting("Трапка", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting plastKey = this.setting(
      new BindSetting("Пласт", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting pilKey = this.setting(
      new BindSetting("Явная пыль", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting fireSwirlKey = this.setting(
      new BindSetting("Огненный смерч", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting windChargeKey = this.setting(
      new BindSetting("Заряд ветра", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting snegKey = this.setting(
      new BindSetting("Снег заморозки", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting auraKey = this.setting(
      new BindSetting("Божья аура", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime") || this.mode.get().equals("Spooky"))
   );
   private final BindSetting hlopushkaKey = this.setting(new BindSetting("Хлопушка", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime")));
   private final BindSetting holywaterKey = this.setting(
      new BindSetting("Святая вода", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting gnevKey = this.setting(new BindSetting("Зелье Гнева", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime")));
   private final BindSetting paladinKey = this.setting(
      new BindSetting("Зелье Палладина", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting assassinKey = this.setting(
      new BindSetting("Зелье Ассасина", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting radiationKey = this.setting(
      new BindSetting("Зелье Радиации", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting snotvornoeKey = this.setting(
      new BindSetting("Снотворное", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting healingPotionFtKey = this.setting(
      new BindSetting("Зелье исцеления", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting funtimeAhSearchBind = this.setting(
      new BindSetting("Поиск на аукционе (/ah)", "FunTime Binds", -1).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BindSetting explosiveTrapKey = this.setting(
      new BindSetting("Взрывная трапка", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting holyTrapKey = this.setting(
      new BindSetting("Обычная трапка", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting stunKey = this.setting(new BindSetting("Стан", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld")));
   private final BindSetting explosiveThingKey = this.setting(
      new BindSetting("Взрывная штучка", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting jackLanternKey = this.setting(
      new BindSetting("Светильник Джека", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting expBottleKey = this.setting(
      new BindSetting("Пузырь опыта", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting holySnowKey = this.setting(
      new BindSetting("Ком снега", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting healingPotionKey = this.setting(
      new BindSetting("Зелье исцеления", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld"))
   );
   private final BindSetting backpackKey = this.setting(new BindSetting("Рюкзак", "HolyWorld Binds", -1).visibleWhen(() -> this.mode.get().equals("HolyWorld")));
   private final BindSetting featherKey = this.setting(new BindSetting("Перышко", "Lony Binds", -1).visibleWhen(() -> this.mode.get().equals("Lony")));
   private final BindSetting magmaKey = this.setting(new BindSetting("Ливалка", "Lony Binds", -1).visibleWhen(() -> this.mode.get().equals("Lony")));
   private final BindSetting cryingObsidianKey = this.setting(new BindSetting("Тряпка", "Lony Binds", -1).visibleWhen(() -> this.mode.get().equals("Lony")));
   private final BindSetting clayKey = this.setting(new BindSetting("Ливалка с платформой", "Lony Binds", -1).visibleWhen(() -> this.mode.get().equals("Lony")));
   private final BooleanSetting consumablesSetting = this.setting(
      new BooleanSetting("Таймер расходников", "Основное", true).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BooleanSetting showRadiusOnHold = this.setting(
      new BooleanSetting("Радиус в руке", "Основное", true).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private final BooleanSetting autoPointSetting = this.setting(
      new BooleanSetting("Авто поинт ивентов", "Основное", true).visibleWhen(() -> this.mode.get().equals("FunTime"))
   );
   private ServerHelper.Action pendingAction;
   private ServerHelper.LegitUseTask legitTask;

   public ServerHelper() {
      super("ServerHelper", "Помощник для серверов", Category.MISCELLANEOUS, "Управление");
      INSTANCE = this;
   }

   public boolean isFunTimeMode() {
      return this.mode.get().equals("FunTime");
   }

   public boolean isHolyWorldMode() {
      return this.mode.get().equals("HolyWorld");
   }

   public boolean isLonyMode() {
      return this.mode.get().equals("Lony");
   }

   public boolean isSpookyMode() {
      return this.mode.get().equals("Spooky");
   }

   public boolean isConsumablesEnabled() {
      return this.isFunTimeMode() && this.consumablesSetting.get();
   }

   public boolean isShowRadiusEnabled() {
      return this.isFunTimeMode() && this.showRadiusOnHold.get();
   }

   public boolean isAutoPointEnabled() {
      return this.isFunTimeMode() && this.autoPointSetting.get();
   }

   public List<ServerHelper.HelperBind> getFunTimeHelperBinds() {
      return List.of(
         new ServerHelper.HelperBind("Дезориентация", Items.ENDER_EYE, this.disorientationKey),
         new ServerHelper.HelperBind("Трапка", Items.NETHERITE_SCRAP, this.trapKey),
         new ServerHelper.HelperBind("Пласт", Items.DRIED_KELP, this.plastKey),
         new ServerHelper.HelperBind("Явная пыль", Items.SUGAR, this.pilKey),
         new ServerHelper.HelperBind("Огненный смерч", Items.FIRE_CHARGE, this.fireSwirlKey),
         new ServerHelper.HelperBind("Заряд ветра", Items.WIND_CHARGE, this.windChargeKey),
         new ServerHelper.HelperBind("Снег заморозки", Items.SNOWBALL, this.snegKey),
         new ServerHelper.HelperBind("Божья аура", Items.PHANTOM_MEMBRANE, this.auraKey),
         new ServerHelper.HelperBind("Хлопушка", Items.SPLASH_POTION, this.hlopushkaKey),
         new ServerHelper.HelperBind("Святая вода", Items.SPLASH_POTION, this.holywaterKey),
         new ServerHelper.HelperBind("Зелье Гнева", Items.SPLASH_POTION, this.gnevKey),
         new ServerHelper.HelperBind("Зелье Палладина", Items.SPLASH_POTION, this.paladinKey),
         new ServerHelper.HelperBind("Зелье Ассасина", Items.SPLASH_POTION, this.assassinKey),
         new ServerHelper.HelperBind("Зелье Радиации", Items.SPLASH_POTION, this.radiationKey),
         new ServerHelper.HelperBind("Снотворное", Items.SPLASH_POTION, this.snotvornoeKey),
         new ServerHelper.HelperBind("Зелье исцеления", Items.SPLASH_POTION, this.healingPotionFtKey)
      );
   }

   public List<ServerHelper.HelperBind> getHolyWorldHelperBinds() {
      return List.of(
         new ServerHelper.HelperBind("Взрывная трапка", Items.PRISMARINE_SHARD, this.explosiveTrapKey),
         new ServerHelper.HelperBind("Обычная трапка", Items.POPPED_CHORUS_FRUIT, this.holyTrapKey),
         new ServerHelper.HelperBind("Стан", Items.NETHER_STAR, this.stunKey),
         new ServerHelper.HelperBind("Взрывная штучка", Items.FIRE_CHARGE, this.explosiveThingKey),
         new ServerHelper.HelperBind("Светильник Джека", Items.JACK_O_LANTERN, this.jackLanternKey),
         new ServerHelper.HelperBind("Пузырь опыта", Items.EXPERIENCE_BOTTLE, this.expBottleKey),
         new ServerHelper.HelperBind("Ком снега", Items.SNOWBALL, this.holySnowKey, true),
         new ServerHelper.HelperBind("Зелье исцеления", Items.SPLASH_POTION, this.healingPotionKey),
         new ServerHelper.HelperBind("Рюкзак", (Item)Items.DYED_SHULKER_BOX.lime(), this.backpackKey)
      );
   }

   public List<ServerHelper.HelperBind> getLonyHelperBinds() {
      return List.of(
         new ServerHelper.HelperBind("Перышко", Items.FEATHER, this.featherKey),
         new ServerHelper.HelperBind("Ливалка", Items.MAGMA_CREAM, this.magmaKey),
         new ServerHelper.HelperBind("Тряпка", Items.CRYING_OBSIDIAN, this.cryingObsidianKey),
         new ServerHelper.HelperBind("Ливалка с платформой", Items.CLAY_BALL, this.clayKey)
      );
   }

   public List<ServerHelper.HelperBind> getSpookyHelperBinds() {
      return List.of(
         new ServerHelper.HelperBind("Дезориентация", Items.ENDER_EYE, this.disorientationKey),
         new ServerHelper.HelperBind("Трапка", Items.NETHERITE_SCRAP, this.trapKey),
         new ServerHelper.HelperBind("Пласт", Items.DRIED_KELP, this.plastKey),
         new ServerHelper.HelperBind("Явная пыль", Items.SUGAR, this.pilKey),
         new ServerHelper.HelperBind("Снег заморозки", Items.SNOWBALL, this.snegKey),
         new ServerHelper.HelperBind("Божья аура", Items.PHANTOM_MEMBRANE, this.auraKey)
      );
   }

   @Override
   public void onEnable() {
      this.pendingAction = null;
      this.legitTask = null;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.cancelLegitTask();
      this.pendingAction = null;
      super.onDisable();
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui == null || mc.gui.screen() == null) {
         if (this.mode.get().equals("HolyWorld")) {
            if (key == this.explosiveTrapKey.get()) {
               this.pendingAction = ServerHelper.Action.EXPLOSIVE_TRAP;
            } else if (key == this.holyTrapKey.get()) {
               this.pendingAction = ServerHelper.Action.HOLY_TRAP;
            } else if (key == this.stunKey.get()) {
               this.pendingAction = ServerHelper.Action.STUN;
            } else if (key == this.explosiveThingKey.get()) {
               this.pendingAction = ServerHelper.Action.EXPLOSIVE_THING;
            } else if (key == this.jackLanternKey.get()) {
               this.pendingAction = ServerHelper.Action.JACK_LANTERN;
            } else if (key == this.expBottleKey.get()) {
               this.pendingAction = ServerHelper.Action.EXP_BOTTLE;
            } else if (key == this.holySnowKey.get()) {
               this.pendingAction = ServerHelper.Action.HOLY_SNOW;
            } else if (key == this.healingPotionKey.get()) {
               this.pendingAction = ServerHelper.Action.HEALING_POTION;
            } else if (key == this.backpackKey.get()) {
               this.pendingAction = ServerHelper.Action.BACKPACK;
            }
         } else if (this.mode.get().equals("FunTime")) {
            if (key == this.funtimeAhSearchBind.get()) {
               this.performAhSearch();
            } else {
               if (key == this.disorientationKey.get()) {
                  this.pendingAction = ServerHelper.Action.DISORIENTATION;
               } else if (key == this.trapKey.get()) {
                  this.pendingAction = ServerHelper.Action.TRAP;
               } else if (key == this.plastKey.get()) {
                  this.pendingAction = ServerHelper.Action.PLAST;
               } else if (key == this.pilKey.get()) {
                  this.pendingAction = ServerHelper.Action.DUST;
               } else if (key == this.fireSwirlKey.get()) {
                  this.pendingAction = ServerHelper.Action.FIRE_SWIRL;
               } else if (key == this.windChargeKey.get()) {
                  this.pendingAction = ServerHelper.Action.WIND_CHARGE;
               } else if (key == this.snegKey.get()) {
                  this.pendingAction = ServerHelper.Action.FREEZE_SNOW;
               } else if (key == this.auraKey.get()) {
                  this.pendingAction = ServerHelper.Action.AURA;
               } else if (key == this.hlopushkaKey.get()) {
                  this.pendingAction = ServerHelper.Action.HLOPUSHKA;
               } else if (key == this.holywaterKey.get()) {
                  this.pendingAction = ServerHelper.Action.HOLYWATER;
               } else if (key == this.gnevKey.get()) {
                  this.pendingAction = ServerHelper.Action.GNEV;
               } else if (key == this.paladinKey.get()) {
                  this.pendingAction = ServerHelper.Action.PALADIN;
               } else if (key == this.assassinKey.get()) {
                  this.pendingAction = ServerHelper.Action.ASSASSIN;
               } else if (key == this.radiationKey.get()) {
                  this.pendingAction = ServerHelper.Action.RADIATION;
               } else if (key == this.snotvornoeKey.get()) {
                  this.pendingAction = ServerHelper.Action.SNOTVORNOE;
               } else if (key == this.healingPotionFtKey.get()) {
                  this.pendingAction = ServerHelper.Action.HEALING_POTION;
               }
            }
         } else if (this.mode.get().equals("Lony")) {
            if (key == this.featherKey.get()) {
               this.pendingAction = ServerHelper.Action.LONY_FEATHER;
            } else if (key == this.magmaKey.get()) {
               this.pendingAction = ServerHelper.Action.LONY_MAGMA;
            } else if (key == this.cryingObsidianKey.get()) {
               this.pendingAction = ServerHelper.Action.LONY_OBSIDIAN;
            } else if (key == this.clayKey.get()) {
               this.pendingAction = ServerHelper.Action.LONY_CLAY;
            }
         } else {
            if (this.mode.get().equals("Spooky")) {
               if (key == this.disorientationKey.get()) {
                  this.pendingAction = ServerHelper.Action.DISORIENTATION;
               } else if (key == this.trapKey.get()) {
                  this.pendingAction = ServerHelper.Action.TRAP;
               } else if (key == this.plastKey.get()) {
                  this.pendingAction = ServerHelper.Action.PLAST;
               } else if (key == this.pilKey.get()) {
                  this.pendingAction = ServerHelper.Action.DUST;
               } else if (key == this.snegKey.get()) {
                  this.pendingAction = ServerHelper.Action.FREEZE_SNOW;
               } else if (key == this.auraKey.get()) {
                  this.pendingAction = ServerHelper.Action.AURA;
               }
            }
         }
      }
   }

   private void performAhSearch() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         ItemStack held = mc.player.getMainHandItem();
         if (held.isEmpty()) {
            NotificationManager.info("Возьмите предмет в руку для поиска на аукционе!");
         } else {
            String itemName = held.getHoverName().getString();
            if (mc.getConnection() != null) {
               mc.getConnection().sendCommand("ah search " + itemName);
               NotificationManager.info("Поиск на аукционе: /ah search " + itemName);
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.cancelLegitTask();
         this.pendingAction = null;
      } else if (this.legitTask != null) {
         this.tickLegitTask();
      } else if (this.pendingAction != null && mc.gameMode != null) {
         this.startLegitActionUse(this.pendingAction);
         this.pendingAction = null;
         if (this.legitTask != null) {
            this.tickLegitTask();
         }
      }
   }

   private void startLegitActionUse(ServerHelper.Action action) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null && mc.player != null) {
         if (!this.matchesAction(mc.player.getMainHandItem(), action)) {
            if (!this.matchesAction(mc.player.getOffhandItem(), action)) {
               int previousSlot = mc.player.getInventory().getSelectedSlot();
               int hotbarSlot = this.findMatchingSlot(action, 0, 8);
               if (hotbarSlot != -1) {
                  if (!this.isCoolingDown(action, mc.player.getInventory().getItem(hotbarSlot))) {
                     this.legitTask = ServerHelper.LegitUseTask.hotbar(hotbarSlot, previousSlot, action);
                  }
               } else {
                  int inventorySlot = this.findMatchingSlot(action, 9, 35);
                  if (inventorySlot != -1) {
                     if (!this.isCoolingDown(action, mc.player.getInventory().getItem(inventorySlot))) {
                        this.legitTask = ServerHelper.LegitUseTask.inventory(inventorySlot, previousSlot, action);
                     }
                  } else {
                     NotificationManager.fail(action.failText);
                  }
               }
            } else if (!this.isCoolingDown(action, mc.player.getOffhandItem())) {
               this.legitTask = ServerHelper.LegitUseTask.currentHand(InteractionHand.OFF_HAND, action);
            }
         } else if (!this.isCoolingDown(action, mc.player.getMainHandItem())) {
            this.legitTask = ServerHelper.LegitUseTask.currentHand(InteractionHand.MAIN_HAND, action);
         }
      }
   }

   private boolean isCoolingDown(ServerHelper.Action action, ItemStack stack) {
      Minecraft mc = Minecraft.getInstance();
      if (action.item != null && !this.isBackpackAction(action) && mc.player != null && stack != null) {
         if (!mc.player.getCooldowns().isOnCooldown(stack)) {
            return false;
         }

         NotificationManager.cooldown("У предмета " + action.cooldownName + " есть кд");
         return true;
      } else {
         return false;
      }
   }

   private void tickLegitTask() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null && this.legitTask != null) {
         switch (this.legitTask.stage) {
            case PREPARE:
               this.prepareLegitTask();
               break;
            case USE:
               this.useLegitTaskItem();
               break;
            case RESTORE:
               this.restoreLegitTask();
         }
      } else {
         this.cancelLegitTask();
      }
   }

   private void prepareLegitTask() {
      Minecraft mc = Minecraft.getInstance();
      if (this.legitTask.inventorySlot != -1) {
         this.swapInventoryWithHotbar(this.legitTask.inventorySlot, this.legitTask.hotbarSlot);
         this.legitTask.inventorySwapped = true;
         this.switchToSlot(this.legitTask.hotbarSlot);
      } else if (this.legitTask.hotbarSlot != this.legitTask.previousSlot) {
         this.switchToSlot(this.legitTask.hotbarSlot);
         this.legitTask.slotSwitched = true;
      }

      this.legitTask.stage = ServerHelper.LegitStage.USE;
   }

   private void useLegitTaskItem() {
      Minecraft mc = Minecraft.getInstance();
      mc.gameMode.useItem(mc.player, this.legitTask.hand);
      mc.player.swing(this.legitTask.hand);
      if (this.legitTask.action != null) {
         NotificationManager.success(this.legitTask.action.successText);
      }

      this.legitTask.stage = ServerHelper.LegitStage.RESTORE;
   }

   private void restoreLegitTask() {
      Minecraft mc = Minecraft.getInstance();
      if (this.legitTask.inventorySwapped) {
         this.swapInventoryWithHotbar(this.legitTask.inventorySlot, this.legitTask.hotbarSlot);
         this.legitTask.inventorySwapped = false;
      }

      if (this.legitTask.slotSwitched) {
         this.switchToSlot(this.legitTask.previousSlot);
         this.legitTask.slotSwitched = false;
      }

      this.legitTask = null;
   }

   private void cancelLegitTask() {
      if (this.legitTask != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
            if (this.legitTask.inventorySwapped) {
               this.swapInventoryWithHotbar(this.legitTask.inventorySlot, this.legitTask.hotbarSlot);
            }

            if (this.legitTask.slotSwitched) {
               this.switchToSlot(this.legitTask.previousSlot);
            }
         }

         this.legitTask = null;
      }
   }

   private void swapInventoryWithHotbar(int inventorySlot, int hotbarSlot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         InventoryWalk.runWithPacketPassThrough(
            () -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, inventorySlot, hotbarSlot, ContainerInput.SWAP, mc.player)
         );
      }
   }

   private void switchToSlot(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && slot >= 0 && slot <= 8) {
         mc.player.getInventory().setSelectedSlot(slot);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
         }
      }
   }

   private int findMatchingSlot(ServerHelper.Action action, int start, int end) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      for (int slot = start; slot <= end; slot++) {
         if (this.matchesAction(mc.player.getInventory().getItem(slot), action)) {
            return slot;
         }
      }

      return -1;
   }

   public static String normalizeText(String text) {
      return text != null && !text.isEmpty()
         ? text.replaceAll("(?i)§[0-9a-fk-or]", "")
            .replace(' ', ' ')
            .replace('\u200b', ' ')
            .replace('\u200e', ' ')
            .replace('\u200f', ' ')
            .replace("Ⅰ", "i")
            .replace("Ⅱ", "ii")
            .replace("Ⅲ", "iii")
            .replace("Ⅳ", "iv")
            .replace("ⅰ", "i")
            .replace("ⅱ", "ii")
            .replace("ⅲ", "iii")
            .replace("ⅳ", "iv")
            .toLowerCase(Locale.ROOT)
            .replace('ё', 'е')
            .replace('і', 'i')
            .replace('І', 'i')
            .trim()
         : "";
   }

   private String getFullItemText(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         sb.append(stack.getHoverName().getString()).append(" ");
         Component customName = (Component)stack.get(DataComponents.CUSTOM_NAME);
         if (customName != null) {
            sb.append(customName.getString()).append(" ");
         }

         Component itemName = (Component)stack.get(DataComponents.ITEM_NAME);
         if (itemName != null) {
            sb.append(itemName.getString()).append(" ");
         }

         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               sb.append(line.getString()).append(" ");
            }
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   private boolean isBackpackAction(ServerHelper.Action action) {
      return action == ServerHelper.Action.BACKPACK;
   }

   private boolean matchesBackpack(ItemStack stack, ServerHelper.Action action) {
      if (stack != null && !stack.isEmpty()) {
         String name = normalizeText(this.getFullItemText(stack));
         boolean hasBackpackWord = name.contains("рюкзак") || name.contains("backpack") || name.contains("рукзак");
         return action == ServerHelper.Action.BACKPACK && (BACKPACK_ITEMS.contains(stack.getItem()) || hasBackpackWord);
      } else {
         return false;
      }
   }

   private boolean matchesAction(ItemStack stack, ServerHelper.Action action) {
      if (stack == null || stack.isEmpty()) {
         return false;
      }

      if (this.isBackpackAction(action)) {
         return this.matchesBackpack(stack, action);
      }

      if (stack.getItem() != action.item) {
         return false;
      }

      String name = normalizeText(this.getFullItemText(stack));
      if (!action.query.isEmpty() && name.contains(action.query)) {
         return true;
      }

      if (action != ServerHelper.Action.TRAP || !name.contains("тряп") && !name.contains("трап") && !name.contains("trap")) {
         if (action != ServerHelper.Action.HOLY_TRAP || !name.contains("трап") && !name.contains("тряп") && !name.contains("холи") && !name.contains("обычн")) {
            if (action != ServerHelper.Action.EXPLOSIVE_TRAP || !name.contains("взрыв") && !name.contains("трап") && !name.contains("тряп")) {
               if (action != ServerHelper.Action.STUN || !name.contains("стан") && !name.contains("stun")) {
                  if (action != ServerHelper.Action.EXPLOSIVE_THING || !name.contains("взрыв") && !name.contains("штучк")) {
                     if (action != ServerHelper.Action.JACK_LANTERN || !name.contains("джека") && !name.contains("светильник") && !name.contains("jack")) {
                        if (action != ServerHelper.Action.EXP_BOTTLE
                           || !name.contains("опыт") && !name.contains("пузыр") && !name.contains("exp") && !name.contains("bottle")) {
                           if (action != ServerHelper.Action.HOLY_SNOW && action != ServerHelper.Action.FREEZE_SNOW
                              || !name.contains("снег") && !name.contains("snow") && !name.contains("ком")) {
                              if (action == ServerHelper.Action.HEALING_POTION && stack.getItem() == Items.SPLASH_POTION) {
                                 if (name.contains("исцелен")
                                    || name.contains("лечени")
                                    || name.contains("healing")
                                    || name.contains("health")
                                    || name.contains("хил")) {
                                    return true;
                                 }

                                 PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
                                 if (contents != null) {
                                    if (contents.is(Potions.HEALING) || contents.is(Potions.STRONG_HEALING)) {
                                       return true;
                                    }

                                    if (contents.potion().isPresent()) {
                                       Holder<Potion> holder = (Holder<Potion>)contents.potion().get();
                                       if (holder.is(Potions.HEALING) || holder.is(Potions.STRONG_HEALING)) {
                                          return true;
                                       }

                                       for (MobEffectInstance effect : ((Potion)holder.value()).getEffects()) {
                                          if (effect.getEffect().is(MobEffects.INSTANT_HEALTH)) {
                                             return true;
                                          }
                                       }
                                    }

                                    for (MobEffectInstance effect : contents.customEffects()) {
                                       if (effect.getEffect().is(MobEffects.INSTANT_HEALTH)) {
                                          return true;
                                       }
                                    }
                                 }
                              }

                              return action.query.isEmpty();
                           } else {
                              return true;
                           }
                        } else {
                           return true;
                        }
                     } else {
                        return true;
                     }
                  } else {
                     return true;
                  }
               } else {
                  return true;
               }
            } else {
               return true;
            }
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   private enum Action {
      DISORIENTATION("дезориентация", "дезориентации", Items.ENDER_EYE, "Использовал дезориентацию!", "Дезориентация не найдена!"),
      TRAP("трапка", "трапки", Items.NETHERITE_SCRAP, "Использовал трапку!", "Трапка не найдена!"),
      PLAST("пласт", "пласта", Items.DRIED_KELP, "Использовал пласт!", "Пласт не найден!"),
      DUST("пыль", "пыли", Items.SUGAR, "Использовал пыль!", "Пыль не найдена!"),
      FIRE_SWIRL("огненный смерч", "огненного смерча", Items.FIRE_CHARGE, "Использовал огненный смерч!", "Огненный смерч не найден!"),
      WIND_CHARGE("заряд ветра", "заряда ветра", Items.WIND_CHARGE, "Использовал заряд ветра!", "Заряд ветра не найден!"),
      FREEZE_SNOW("заморозка", "снега", Items.SNOWBALL, "Использовал снег!", "Снег не найден!"),
      AURA("божья", "ауры", Items.PHANTOM_MEMBRANE, "Использовал ауру!", "Аура не найдена!"),
      HLOPUSHKA("хлопушка", "хлопушки", Items.SPLASH_POTION, "Использовал хлопушку!", "Хлопушка не найдена!"),
      HOLYWATER("святая вода", "святой воды", Items.SPLASH_POTION, "Использовал святую воду!", "Святая вода не найдена!"),
      GNEV("зелье гнева", "зелья гнева", Items.SPLASH_POTION, "Использовал зелье гнева!", "Зелье гнева не найдено!"),
      PALADIN("палладина", "зелья палладина", Items.SPLASH_POTION, "Использовал зелье палладина!", "Зелье палладина не найдено!"),
      ASSASSIN("ассасина", "зелья ассасина", Items.SPLASH_POTION, "Использовал зелье ассасина!", "Зелье ассасина не найдено!"),
      RADIATION("радиации", "зелья радиации", Items.SPLASH_POTION, "Использовал зелье радиации!", "Зелье радиации не найдено!"),
      SNOTVORNOE("снотворное", "снотворного", Items.SPLASH_POTION, "Использовал снотворное!", "Снотворное не найдено!"),
      EXPLOSIVE_TRAP("взрывная трапка", "взрывной трапки", Items.PRISMARINE_SHARD, "Использовал взрывную трапку!", "Взрывная трапка не найдена!"),
      HOLY_TRAP("трапка", "трапки", Items.POPPED_CHORUS_FRUIT, "Использовал трапку!", "Трапка не найдена!"),
      STUN("стан", "стана", Items.NETHER_STAR, "Использовал стан!", "Стан не найден!"),
      EXPLOSIVE_THING("взрывная", "взрывной штучки", Items.FIRE_CHARGE, "Использовал взрывную штучку!", "Взрывная штучка не найдена!"),
      JACK_LANTERN("светильник джека", "светильника джека", Items.JACK_O_LANTERN, "Использовал светильник Джека!", "Светильник Джека не найден!"),
      EXP_BOTTLE("пузырь опыта", "пузыря опыта", Items.EXPERIENCE_BOTTLE, "Использовал пузырь опыта!", "Пузырь опыта не найден!"),
      HOLY_SNOW("снег", "снега", Items.SNOWBALL, "Использовал ком снега!", "Ком снега не найден!"),
      HEALING_POTION("исцелен", "зелья исцеления", Items.SPLASH_POTION, "Использовал взрывное зелье исцеления!", "Взрывное зелье исцеления не найдено!"),
      BACKPACK("рюкзак", "рюкзака", (Item)Items.DYED_SHULKER_BOX.lime(), "Использовал рюкзак!", "Рюкзак не найден!"),
      LONY_FEATHER("", "перышка", Items.FEATHER, "Использовал перышко!", "Перышко не найдено!"),
      LONY_MAGMA("", "ливалки", Items.MAGMA_CREAM, "Использовал ливалку!", "Ливалка не найдена!"),
      LONY_OBSIDIAN("", "тряпки", Items.CRYING_OBSIDIAN, "Использовал тряпку!", "Тряпка не найдена!"),
      LONY_CLAY("", "ливалки с платформой", Items.CLAY_BALL, "Использовал ливалку с платформой!", "Ливалка с платформой не найдена!");

      private final String query;
      private final String cooldownName;
      private final Item item;
      private final String successText;
      private final String failText;

      Action(String query, String cooldownName, Item item, String successText, String failText) {
         this.query = query.toLowerCase(Locale.ROOT);
         this.cooldownName = cooldownName;
         this.item = item;
         this.successText = successText;
         this.failText = failText;
      }
   }

   public static final class HelperBind {
      private final String name;
      private final Item item;
      private final BindSetting bind;
      private final boolean enchanted;

      public HelperBind(String name, Item item, BindSetting bind) {
         this(name, item, bind, false);
      }

      public HelperBind(String name, Item item, BindSetting bind, boolean enchanted) {
         this.name = name;
         this.item = item;
         this.bind = bind;
         this.enchanted = enchanted;
      }

      public String name() {
         return this.name;
      }

      public Item item() {
         return this.item;
      }

      public BindSetting bind() {
         return this.bind;
      }

      public boolean isEnchanted() {
         return this.enchanted;
      }
   }

   private enum LegitStage {
      PREPARE,
      USE,
      RESTORE;
   }

   private static final class LegitUseTask {
      private final int inventorySlot;
      private final int hotbarSlot;
      private final int previousSlot;
      private final InteractionHand hand;
      private final ServerHelper.Action action;
      private ServerHelper.LegitStage stage;
      private boolean inventorySwapped;
      private boolean slotSwitched;

      private LegitUseTask(int inventorySlot, int hotbarSlot, int previousSlot, InteractionHand hand, ServerHelper.Action action, ServerHelper.LegitStage stage) {
         this.inventorySlot = inventorySlot;
         this.hotbarSlot = hotbarSlot;
         this.previousSlot = previousSlot;
         this.hand = hand;
         this.action = action;
         this.stage = stage;
      }

      private static ServerHelper.LegitUseTask currentHand(InteractionHand hand, ServerHelper.Action action) {
         return new ServerHelper.LegitUseTask(-1, -1, -1, hand, action, ServerHelper.LegitStage.USE);
      }

      private static ServerHelper.LegitUseTask hotbar(int hotbarSlot, int previousSlot, ServerHelper.Action action) {
         return new ServerHelper.LegitUseTask(-1, hotbarSlot, previousSlot, InteractionHand.MAIN_HAND, action, ServerHelper.LegitStage.PREPARE);
      }

      private static ServerHelper.LegitUseTask inventory(int inventorySlot, int previousSlot, ServerHelper.Action action) {
         return new ServerHelper.LegitUseTask(inventorySlot, previousSlot, previousSlot, InteractionHand.MAIN_HAND, action, ServerHelper.LegitStage.PREPARE);
      }
   }
}
