package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.TripleSwapScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.InventoryWalk;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.TextSetting;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public final class TripleSwap extends Module {
   public static TripleSwap INSTANCE;
   private final BindSetting menuKey = this.setting(new BindSetting("Кнопка меню", "Основное", -1));
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Default", "Default", "Grim"));
   private final TextSetting slotOne = this.setting(new TextSetting("Triple slot 1", "Данные", "").visibleWhen(() -> false));
   private final TextSetting slotTwo = this.setting(new TextSetting("Triple slot 2", "Данные", "").visibleWhen(() -> false));
   private final TextSetting slotThree = this.setting(new TextSetting("Triple slot 3", "Данные", "").visibleWhen(() -> false));
   private final ItemStack[] previews = new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

   private int pendingSlot = -1;
   private int pendingTicks;
   private boolean inputHeld;
   private boolean prevUp;
   private boolean prevDown;
   private boolean prevLeft;
   private boolean prevRight;
   private boolean prevJump;
   private boolean prevSprint;

   public TripleSwap() {
      super("TripleSwap", "Круговое меню на три предмета для быстрого свапа в оффхенд", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key == this.menuKey.get() && mc.player != null && mc.level != null && mc.gui.screen() == null) {
         mc.gui.setScreen(new TripleSwapScreen(this, key));
      }
   }

   public void select(int index) {
      if (index >= 0 && index < 3) {
         int found = this.findConfiguredStack(index);
         if (found != -1) {
            if (this.mode.is("Grim")) {
               // Grim: перед свапом на пару тиков встаём, чтобы сервер увидел
               // остановку до пакета контейнера, и только потом свапаем.
               this.pendingSlot = found;
               this.pendingTicks = 2;
               this.stopMovement();
            } else {
               this.swapHand(found);
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      if (this.pendingSlot == -1) {
         return;
      }

      if (this.pendingTicks > 0) {
         this.pendingTicks--;
         return;
      }

      int slot = this.pendingSlot;
      this.pendingSlot = -1;
      this.swapHand(slot);
      this.restoreMovement();
   }

   private void stopMovement() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options == null) {
         return;
      }

      if (!this.inputHeld) {
         this.prevUp = mc.options.keyUp.isDown();
         this.prevDown = mc.options.keyDown.isDown();
         this.prevLeft = mc.options.keyLeft.isDown();
         this.prevRight = mc.options.keyRight.isDown();
         this.prevJump = mc.options.keyJump.isDown();
         this.prevSprint = mc.options.keySprint.isDown();
         this.inputHeld = true;
      }

      mc.options.keyUp.setDown(false);
      mc.options.keyDown.setDown(false);
      mc.options.keyLeft.setDown(false);
      mc.options.keyRight.setDown(false);
      mc.options.keyJump.setDown(false);
      mc.options.keySprint.setDown(false);
   }

   private void restoreMovement() {
      if (!this.inputHeld) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.keyUp.setDown(this.prevUp);
         mc.options.keyDown.setDown(this.prevDown);
         mc.options.keyLeft.setDown(this.prevLeft);
         mc.options.keyRight.setDown(this.prevRight);
         mc.options.keyJump.setDown(this.prevJump);
         mc.options.keySprint.setDown(this.prevSprint);
      }

      this.inputHeld = false;
   }

   public void assignFromMainHand(int index) {
      Minecraft mc = Minecraft.getInstance();
      if (index >= 0 && index < 3 && mc.player != null) {
         ItemStack held = mc.player.getMainHandItem();
         if (!held.isEmpty()) {
            this.previews[index] = held.copy();
            this.settingFor(index).set(encode(held));
            save();
         }
      }
   }

   public void clearSlot(int index) {
      if (index >= 0 && index < 3) {
         this.previews[index] = ItemStack.EMPTY;
         this.settingFor(index).set("");
         save();
      }
   }

   public boolean hasSlot(int index) {
      return index >= 0 && index < 3 && !this.settingFor(index).get().isEmpty();
   }

   public boolean isOffhandSelected(int index) {
      Minecraft mc = Minecraft.getInstance();
      return this.hasSlot(index) && mc.player != null && matches(mc.player.getOffhandItem(), this.settingFor(index).get());
   }

   public ItemStack preview(int index) {
      if (!this.hasSlot(index)) {
         return ItemStack.EMPTY;
      }

      ItemStack cached = this.previews[index];
      if (!cached.isEmpty() && matches(cached, this.settingFor(index).get())) {
         return cached;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (matches(stack, this.settingFor(index).get())) {
               this.previews[index] = stack.copy();
               return this.previews[index];
            }
         }

         ItemStack offhand = mc.player.getOffhandItem();
         if (matches(offhand, this.settingFor(index).get())) {
            this.previews[index] = offhand.copy();
            return this.previews[index];
         }
      }

      return ItemStack.EMPTY;
   }

   public String slotName(int index) {
      ItemStack stack = this.preview(index);
      if (!stack.isEmpty()) {
         return stack.getHoverName().getString();
      }

      String[] data = decode(this.settingFor(index).get());
      return data == null ? "" : data[1];
   }

   private int findConfiguredStack(int index) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.hasSlot(index)) {
         String fingerprint = this.settingFor(index).get();

         for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = mc.player.containerMenu.getSlot(slot).getItem();
            if (matches(stack, fingerprint)) {
               return slot;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   private void swapHand(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         int containerId = mc.player.containerMenu.containerId;
         InventoryWalk.runWithPacketPassThrough(() -> {
            mc.gameMode.handleContainerInput(containerId, slot, 40, ContainerInput.SWAP, mc.player);
            mc.getConnection().send(new ServerboundContainerClosePacket(containerId));
         });
      }
   }

   private static String encode(ItemStack stack) {
      Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
      String name = Base64.getUrlEncoder().withoutPadding().encodeToString(stack.getHoverName().getString().getBytes(StandardCharsets.UTF_8));
      return id + "|" + name + "|" + stack.getComponents().hashCode();
   }

   private static boolean matches(ItemStack stack, String fingerprint) {
      if (stack != null && !stack.isEmpty() && fingerprint != null && !fingerprint.isEmpty()) {
         String[] data = decode(fingerprint);
         if (data == null) {
            return false;
         }

         Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
         return id.toString().equals(data[0])
            && stack.getHoverName().getString().equals(data[1])
            && Integer.toString(stack.getComponents().hashCode()).equals(data[2]);
      } else {
         return false;
      }
   }

   private static String[] decode(String fingerprint) {
      try {
         String[] raw = fingerprint.split("\\|", 3);
         return raw.length != 3 ? null : new String[]{raw[0], new String(Base64.getUrlDecoder().decode(raw[1]), StandardCharsets.UTF_8), raw[2]};
      } catch (RuntimeException ignored) {
         return null;
      }
   }

   private TextSetting settingFor(int index) {
      return switch (index) {
         case 0 -> this.slotOne;
         case 1 -> this.slotTwo;
         default -> this.slotThree;
      };
   }

   private static void save() {
      try {
         if (!ClientCore.INSTANCE.configStorage().isLoading()) {
            ConfigStorage.saveActive();
         }
      } catch (Throwable var1) {
      }
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui.screen() instanceof TripleSwapScreen screen) {
         screen.onClose();
      }

      this.pendingSlot = -1;
      this.pendingTicks = 0;
      this.restoreMovement();
      super.onDisable();
   }
}
