package dev.voltage.api.storages;

import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.ServerUtil;
import dev.voltage.utils.math.TimerUtils;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

public final class RCTRepository {
   private static final String SERVER_MENU_KEY = "advancedserverselecter:server";
   private static final String SERVER_TYPE_MENU_KEY = "advancedserverselecter:server-type";
   private final TimerUtils actionTimer = new TimerUtils();
   private final TimerUtils hubDelay = new TimerUtils();
   private final TimerUtils totalTimer = new TimerUtils();
   private int targetAnarchy;
   private boolean active;
   private boolean hubSent;
   private boolean anSent;
   private boolean leftWorld;
   private int anarchyBeforeHub = -1;
   private int holyStep;
   private boolean holyMode;
   private int holyJoinSlot = -1;
   private int holyJoinAttempts;
   private boolean holyJoinClicked;

   public void tick() {
      if (this.active && this.targetAnarchy > 0) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && mc.getConnection() != null && mc.gameMode != null) {
            if (this.totalTimer.finished(30000L)) {
               ChatUtils.sendMessage("[RCT] Таймаут — не удалось перезайти на #" + this.targetAnarchy);
               this.reset();
            } else if (this.holyMode || ServerUtil.isHolyWorld()) {
               this.tickHolyWorld(mc);
            } else if (ServerUtil.isReallyWorld()) {
               this.tickReallyWorld(mc);
            } else if (!ServerUtil.isCopyTime() && !ServerUtil.isFunTime() && !ServerUtil.isSpookyTime() && !this.hubSent) {
               this.reset();
            } else {
               this.tickCopyTime(mc);
            }
         }
      }
   }

   public void onReceivePacket(Packet<?> packet) {
      if (this.active && this.targetAnarchy > 0) {
         if (packet instanceof ClientboundSystemChatPacket message) {
            String text = message.content().getString().toLowerCase(Locale.ROOT);
            if (!text.contains("хаб") && text.contains("не удалось")) {
               ChatUtils.sendMessage("[RCT] На данную анархию нельзя зайти");
               this.reset();
            }
         }
      }
   }

   public void reconnect(int anarchy) {
      if (anarchy <= 0 || ServerUtil.isHolyWorld() && anarchy > 36) {
         ChatUtils.sendMessage("[RCT] Неверный номер анархии" + (ServerUtil.isHolyWorld() ? " (1-36)" : ""));
      } else {
         this.targetAnarchy = anarchy;
         this.active = true;
         this.hubSent = false;
         this.anSent = false;
         this.leftWorld = false;
         this.anarchyBeforeHub = -1;
         this.holyMode = ServerUtil.isHolyWorld();
         this.holyStep = 0;
         this.holyJoinSlot = -1;
         this.holyJoinAttempts = 0;
         this.holyJoinClicked = false;
         this.actionTimer.reset();
         this.hubDelay.reset();
         this.totalTimer.reset();
         ChatUtils.sendMessage("[RCT] Перезаход на #" + anarchy + "...");
      }
   }

   public void reset() {
      this.targetAnarchy = 0;
      this.active = false;
      this.hubSent = false;
      this.anSent = false;
      this.leftWorld = false;
      this.anarchyBeforeHub = -1;
      this.holyMode = false;
      this.holyStep = 0;
      this.holyJoinSlot = -1;
      this.holyJoinAttempts = 0;
      this.holyJoinClicked = false;
   }

   public boolean isActive() {
      return this.active;
   }

   private void tickCopyTime(Minecraft mc) {
      int current = ServerUtil.getAnarchy();
      String title = sidebarTitle(mc);
      if (current == this.targetAnarchy && this.anSent && title != null && title.contains("Анархия-")) {
         ChatUtils.sendMessage("[RCT] Перезаход на анархию #" + this.targetAnarchy + " выполнен");
         this.reset();
      } else if (!this.hubSent) {
         this.anarchyBeforeHub = current;
         mc.getConnection().sendCommand("hub");
         this.hubSent = true;
         this.anSent = false;
         this.hubDelay.reset();
      } else {
         if (!this.anSent) {
            boolean worldChanged = current != this.anarchyBeforeHub || title != null && !title.contains("Анархия-");
            if (this.hubDelay.getElapsedTime() >= 890L && worldChanged) {
               mc.getConnection().sendCommand("an" + this.targetAnarchy);
               this.anSent = true;
            }
         }
      }
   }

   private void tickReallyWorld(Minecraft mc) {
      int current = ServerUtil.getAnarchy();
      if (!this.hubSent) {
         this.anarchyBeforeHub = current;
         mc.getConnection().sendCommand("hub");
         this.hubSent = true;
         this.leftWorld = false;
         this.actionTimer.reset();
      } else {
         if (!this.leftWorld && current != this.anarchyBeforeHub) {
            this.leftWorld = true;
         }

         if (this.leftWorld) {
            if (current == this.targetAnarchy) {
               ChatUtils.sendMessage("[RCT] Перезаход на ГРИФ #" + this.targetAnarchy + " выполнен");
               this.reset();
            } else {
               if (mc.gui.screen() instanceof ContainerScreen screen) {
                  String title = stripColors(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
                  ChestMenu menu = (ChestMenu)screen.getMenu();
                  int limit = containerSlotCount(menu);
                  if (title.contains("выбор сервера")) {
                     for (int i = 0; i < limit; i++) {
                        Slot slot = menu.getSlot(i);
                        ItemStack stack = slot.getItem();
                        String name = stripColors(stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
                        if (name.contains("гриферское выживание") && stack.getItem() == Blocks.CRAFTING_TABLE.asItem()) {
                           if (clickSlotPickup(mc, slot.index)) {
                              this.actionTimer.reset();
                           }

                           return;
                        }
                     }
                  } else if (title.contains("выбор мира грифа")) {
                     for (int i = 0; i < limit; i++) {
                        Slot slot = menu.getSlot(i);
                        ItemStack stack = slot.getItem();
                        if (stack.getItem() == Items.PLAYER_HEAD && itemMatchesAnarchy(stack, this.targetAnarchy)) {
                           if (clickSlotPickup(mc, slot.index)) {
                              this.actionTimer.reset();
                           }

                           return;
                        }
                     }
                  }
               } else if (this.actionTimer.finished(500L)) {
                  selectCompass(mc);
                  mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                  this.actionTimer.reset();
               }
            }
         }
      }
   }

   private void tickHolyWorld(Minecraft mc) {
      this.holyMode = true;
      if (this.holyJoinClicked && !(mc.gui.screen() instanceof ContainerScreen)) {
         int current = ServerUtil.getAnarchy();
         if (current == this.targetAnarchy || current <= 0 || this.holyJoinAttempts > 0) {
            ChatUtils.sendMessage("[RCT] Перезаход на анархию #" + this.targetAnarchy + " выполнен");
            this.reset();
            return;
         }
      }

      if (this.holyStep == 0) {
         mc.getConnection().sendCommand("hub");
         this.holyStep = 1;
         this.actionTimer.reset();
      } else if (this.holyStep == 1) {
         if (this.actionTimer.getElapsedTime() >= 40L) {
            selectCompass(mc);
            this.holyStep = 2;
            this.actionTimer.reset();
         }
      } else if (this.holyStep == 2) {
         if (mc.player.getMainHandItem().getItem() == Items.COMPASS) {
            if (this.actionTimer.getElapsedTime() >= 40L) {
               mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
               this.holyStep = 3;
               this.actionTimer.reset();
            }
         } else if (this.actionTimer.getElapsedTime() >= 40L) {
            selectCompass(mc);
            this.actionTimer.reset();
         }
      } else if (this.holyStep == 3) {
         if (mc.gui.screen() instanceof ContainerScreen) {
            if (this.actionTimer.getElapsedTime() >= 150L) {
               this.holyStep = 4;
               this.actionTimer.reset();
            }
         } else if (this.actionTimer.getElapsedTime() >= 150L) {
            if (mc.player.getMainHandItem().getItem() == Items.COMPASS) {
               mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            } else {
               selectCompass(mc);
               this.holyStep = 2;
            }

            this.actionTimer.reset();
         }
      } else if (this.holyStep == 4) {
         if (mc.gui.screen() instanceof ContainerScreen) {
            if (this.actionTimer.getElapsedTime() >= 225L && clickSlotPickup(mc, 12)) {
               this.holyStep = 5;
               this.actionTimer.reset();
            }
         } else {
            this.holyStep = 2;
            this.actionTimer.reset();
         }
      } else if (this.holyStep == 5) {
         if (mc.gui.screen() instanceof ContainerScreen screen) {
            if (this.actionTimer.getElapsedTime() >= 225L) {
               int categorySlot = findHolyCategorySlot(screen, this.targetAnarchy);
               if (categorySlot >= 0 && clickSlotPickup(mc, categorySlot)) {
                  this.holyStep = 6;
                  this.holyJoinSlot = -1;
                  this.holyJoinAttempts = 0;
                  this.holyJoinClicked = false;
                  this.actionTimer.reset();
               }
            }
         } else {
            this.holyStep = 2;
            this.actionTimer.reset();
         }
      } else {
         if (this.holyStep == 6) {
            if (!(mc.gui.screen() instanceof ContainerScreen screen)) {
               if (this.holyJoinClicked) {
                  ChatUtils.sendMessage("[RCT] Перезаход на анархию #" + this.targetAnarchy + " выполнен");
                  this.reset();
               } else {
                  this.holyStep = 2;
                  this.actionTimer.reset();
               }

               return;
            }

            if (!this.actionTimer.finished(this.holyJoinClicked ? 300L : 225L)) {
               return;
            }

            if (!mc.player.containerMenu.getCarried().isEmpty()) {
               if (this.holyJoinSlot >= 0) {
                  if (clickSlotPickup(mc, this.holyJoinSlot)) {
                     this.actionTimer.reset();
                  }
               } else if (clickSlotPickup(mc, -999)) {
                  this.actionTimer.reset();
               }

               return;
            }

            int slot = this.findHolyAnarchySlot(screen);
            if (slot < 0) {
               if (this.actionTimer.getElapsedTime() >= 1500L && this.holyJoinAttempts == 0) {
                  ChatUtils.sendMessage("[RCT] Не нашёл анархию #" + this.targetAnarchy + " в меню");
                  this.reset();
               }

               return;
            }

            this.holyJoinSlot = slot;
            if (this.holyJoinAttempts >= 6) {
               ChatUtils.sendMessage("[RCT] Не удалось зайти на #" + this.targetAnarchy + " (сервер не принял клик)");
               this.reset();
               return;
            }

            if (!clickSlotPickup(mc, slot)) {
               return;
            }

            this.holyJoinClicked = true;
            this.holyJoinAttempts++;
            this.actionTimer.reset();
         }
      }
   }

   private int findHolyAnarchySlot(ContainerScreen screen) {
      AbstractContainerMenu menu = screen.getMenu();
      int limit = containerSlotCount(menu);

      for (int i = 0; i < limit; i++) {
         Slot slot = menu.getSlot(i);
         ItemStack stack = slot.getItem();
         if (!stack.isEmpty()
            && (
               serverNumber(readMenuValue(stack, "advancedserverselecter:server")) == this.targetAnarchy
                  || stack.getItem() == Items.PLAYER_HEAD && itemMatchesAnarchy(stack, this.targetAnarchy)
            )) {
            return slot.index;
         }
      }

      return -1;
   }

   private static int findHolyCategorySlot(ContainerScreen screen, int targetAnarchy) {
      AbstractContainerMenu menu = screen.getMenu();
      int limit = containerSlotCount(menu);

      for (int i = 0; i < limit; i++) {
         Slot slot = menu.getSlot(i);
         ItemStack stack = slot.getItem();
         if (!stack.isEmpty()) {
            String menuType = readMenuValue(stack, "advancedserverselecter:server-type");
            if (menuType != null && menuType.equalsIgnoreCase(categoryKeyFor(targetAnarchy))) {
               return slot.index;
            }

            String name = stripColors(stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
            String category = categoryKeyFor(targetAnarchy);
            if (matchesAnarchyRange(name, targetAnarchy) || matchesCategory(name, category)) {
               return slot.index;
            }

            ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
            if (lore != null) {
               for (Component line : lore.lines()) {
                  String loreText = stripColors(line.getString()).toLowerCase(Locale.ROOT);
                  if (matchesAnarchyRange(loreText, targetAnarchy) || matchesCategory(loreText, category)) {
                     return slot.index;
                  }
               }
            }
         }
      }

      return -1;
   }

   private static boolean matchesCategory(String text, String category) {
      if (text != null && !text.isEmpty()) {
         return switch (category) {
            case "solo" -> text.contains("соло") || text.contains("solo") || text.contains("одиноч");
            case "duo" -> text.contains("дуо") || text.contains("duo");
            case "trio" -> text.contains("трио") || text.contains("trio");
            case "clans" -> text.contains("клан") || text.contains("clan");
            default -> false;
         };
      } else {
         return false;
      }
   }

   private static boolean itemMatchesAnarchy(ItemStack stack, int targetAnarchy) {
      if (serverNumber(readMenuValue(stack, "advancedserverselecter:server")) == targetAnarchy) {
         return true;
      }

      if (matchesAnarchyNumber(stack.getHoverName().getString(), targetAnarchy)) {
         return true;
      }

      ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
      if (lore != null) {
         for (Component line : lore.lines()) {
            if (matchesAnarchyNumber(line.getString(), targetAnarchy)) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean matchesAnarchyNumber(String rawText, int targetAnarchy) {
      if (rawText != null && !rawText.isBlank()) {
         String text = stripColors(rawText).toLowerCase(Locale.ROOT);
         String target = Pattern.quote(Integer.toString(targetAnarchy));
         Pattern explicit = Pattern.compile("(?:#|№|анарх(?:ия|ию)?|сервер|гриф(?:ерский)?)[^0-9]{0,12}(" + target + ")(?![0-9])(?!\\s*[-–—])", 2);
         return explicit.matcher(text).find() ? true : text.trim().matches(target);
      } else {
         return false;
      }
   }

   private static String readMenuValue(ItemStack stack, String key) {
      CustomData customData = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
      if (customData != null && !customData.isEmpty()) {
         Optional<CompoundTag> values = customData.copyTag().getCompound("PublicBukkitValues");
         return values.<String>flatMap(tag -> tag.getString(key)).orElse(null);
      } else {
         return null;
      }
   }

   private static int serverNumber(String value) {
      if (value != null && !value.isBlank()) {
         String normalized = value.trim().toLowerCase(Locale.ROOT);
         return normalized.equals("lanarchy") ? 1 : ServerUtil.parseLeadingInt(normalized);
      } else {
         return -1;
      }
   }

   private static String categoryKeyFor(int anarchy) {
      if (anarchy <= 9) {
         return "solo";
      } else if (anarchy <= 21) {
         return "duo";
      } else if (anarchy <= 30) {
         return "trio";
      } else {
         return anarchy <= 36 ? "clans" : "";
      }
   }

   private static boolean matchesAnarchyRange(String text, int target) {
      if (text != null && !text.isEmpty()) {
         Matcher m = Pattern.compile("(?:#|№|от|с)?\\s*(\\d{1,2})\\s*(?:[-–—]|до|по)\\s*(?:#|№)?\\s*(\\d{1,2})").matcher(text);

         while (m.find()) {
            try {
               int min = Integer.parseInt(m.group(1));
               int max = Integer.parseInt(m.group(2));
               if (min > max) {
                  int tmp = min;
                  min = max;
                  max = tmp;
               }

               if (target >= min && target <= max) {
                  return true;
               }
            } catch (Exception var6) {
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static int categorySlotFor(int anarchy) {
      if (anarchy <= 9) {
         return 0;
      } else if (anarchy <= 21) {
         return 1;
      } else if (anarchy <= 30) {
         return 2;
      } else {
         return anarchy <= 36 ? 3 : -1;
      }
   }

   private static int containerSlotCount(AbstractContainerMenu menu) {
      if (menu instanceof ChestMenu chest) {
         return chest.getRowCount() * 9;
      } else {
         int size = menu.slots.size();
         return size > 36 ? size - 36 : size;
      }
   }

   private static boolean clickSlotPickup(Minecraft mc, int slot) {
      if (mc.gameMode != null && mc.player != null && mc.gui.screen() instanceof ContainerScreen screen) {
         AbstractContainerMenu menu = mc.player.containerMenu;
         if (menu.containerId == ((ChestMenu)screen.getMenu()).containerId && (slot == -999 || slot >= 0 && slot < menu.slots.size())) {
            mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void selectCompass(Minecraft mc) {
      if (mc.player != null && mc.getConnection() != null) {
         Inventory inv = mc.player.getInventory();

         for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).getItem() == Items.COMPASS) {
               inv.setSelectedSlot(i);
               mc.getConnection().send(new ServerboundSetCarriedItemPacket(i));
               return;
            }
         }

         if (mc.gameMode != null) {
            int selected = inv.getSelectedSlot();

            for (int i = 9; i < 36; i++) {
               if (inv.getItem(i).getItem() == Items.COMPASS) {
                  mc.gameMode.handleContainerInput(0, i, selected, ContainerInput.SWAP, mc.player);
                  inv.setSelectedSlot(selected);
                  mc.getConnection().send(new ServerboundSetCarriedItemPacket(selected));
                  return;
               }
            }
         }
      }
   }

   private static String sidebarTitle(Minecraft mc) {
      if (mc.level == null) {
         return null;
      }

      Objective objective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
      return objective != null ? objective.getDisplayName().getString() : null;
   }

   private static String stripColors(String s) {
      return s == null ? "" : s.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
   }
}
