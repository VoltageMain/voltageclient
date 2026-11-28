package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.player.InventoryUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class AutoGapple extends Module {
   public static AutoGapple INSTANCE;

   private static final int OFFHAND_SWAP_BUTTON = 40;
   private static final int SWAP_TIMEOUT = 40;
   private static final int USE_RETRIES = 12;
   private static final int RESTORE_DELAY = 2;

   private final SliderSetting health = this.setting(new SliderSetting("Здоровье", "Основное", 15.0, 1.0, 20.0, 0.5));
   private final MultiSetting types = this.setting(
      new MultiSetting("Типы яблок", "Основное", List.of("Обычные", "Зачарованные"), "Обычные", "Зачарованные")
   );
   private final BooleanSetting restoreItem = this.setting(new BooleanSetting("Возвращать предмет", "Основное", true));
   private final BooleanSetting keepInOffhand = this.setting(new BooleanSetting("Оставлять яблоко", "Основное", false));
   private final BooleanSetting yieldToTotem = this.setting(new BooleanSetting("Приоритет тотема", "Основное", true));
   private final BooleanSetting protectRightClick = this.setting(new BooleanSetting("Не прерывать ПКМ", "Основное", true));

   private State state = State.IDLE;
   private ItemStack originalOffhand = ItemStack.EMPTY;
   private int sourceSlot = -1;
   private int waitTicks;
   private int retries;
   private boolean useStarted;
   private boolean usedByModule;
   private boolean keep;

   public AutoGapple() {
      super("AutoGapple", "Ест золотые яблоки при низком ХП", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      this.reset();
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         this.releaseOwnUse(mc);
         this.keep = false;
         if (!this.isOwnUse(mc)
            && (this.state == State.SWAP || this.state == State.EAT || this.state == State.RESTORE)
            && this.sourceSlot >= 0) {
            this.restoreOriginal(mc);
         }
      }

      this.reset();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         this.reset();
         return;
      }

      if (mc.gui.screen() != null || mc.player.containerMenu.containerId != 0) {
         return;
      }

      boolean needed = this.needed(mc);
      if (!needed) {
         if (this.state == State.EAT) {
            this.releaseOwnUse(mc);
         }

         if (this.state == State.SWAP || this.state == State.EAT) {
            this.beginRestore(mc, this.keepInOffhand.get() && this.isApple(mc.player.getOffhandItem()));
         } else if (this.state == State.RESTORE) {
            this.tickRestore(mc);
         }

         return;
      }

      switch (this.state) {
         case IDLE -> this.tickIdle(mc);
         case SWAP -> this.tickSwap(mc);
         case EAT -> this.tickEat(mc);
         case RESTORE -> this.tickRestore(mc);
      }
   }

   private void tickIdle(Minecraft mc) {
      if (this.totemWantsOffhand() || this.blockedByRightClick(mc)) {
         return;
      }

      if (this.isApple(mc.player.getOffhandItem())) {
         this.beginEat();
         return;
      }

      int slot = this.findApple(mc);
      if (slot < 0) {
         return;
      }

      this.originalOffhand = mc.player.getOffhandItem().copy();
      this.sourceSlot = slot;
      this.swapWithOffhand(mc, slot);
      this.state = State.SWAP;
      this.waitTicks = 0;
      this.retries = 0;
      this.useStarted = false;
      this.usedByModule = false;
      this.keep = false;
   }

   private void tickSwap(Minecraft mc) {
      if (this.totemWantsOffhand()) {
         this.beginRestore(mc, true);
         return;
      }

      if (this.isApple(mc.player.getOffhandItem())) {
         this.beginEat();
         return;
      }

      if (++this.waitTicks > SWAP_TIMEOUT) {
         if (this.sourceSlot >= 0 && this.isApple(mc.player.getInventory().getItem(this.sourceSlot)) && ++this.retries < 2) {
            this.swapWithOffhand(mc, this.sourceSlot);
            this.waitTicks = 0;
            return;
         }

         this.beginRestore(mc, false);
      }
   }

   private void tickEat(Minecraft mc) {
      if (this.totemWantsOffhand()) {
         this.beginRestore(mc, true);
         return;
      }

      if (!this.isApple(mc.player.getOffhandItem())) {
         this.beginRestore(mc, false);
         return;
      }

      if (this.isOwnUse(mc)) {
         this.useStarted = true;
         this.waitTicks = 0;
         return;
      }

      if (this.useStarted) {
         this.beginRestore(mc, this.keepInOffhand.get() && this.isApple(mc.player.getOffhandItem()));
         return;
      }

      if (this.blockedByRightClick(mc)) {
         return;
      }

      if (mc.player.getCooldowns().isOnCooldown(mc.player.getOffhandItem())) {
         return;
      }

      if (++this.retries > USE_RETRIES) {
         this.beginRestore(mc, false);
         return;
      }

      this.usedByModule = true;
      InventoryUtils.useItemServerRot(InteractionHand.OFF_HAND);
   }

   private void tickRestore(Minecraft mc) {
      if (this.isOwnUse(mc) && !this.usedByModule) {
         return;
      }

      if (++this.waitTicks > RESTORE_DELAY || !this.isApple(mc.player.getOffhandItem())) {
         this.restoreOriginal(mc);
         this.reset();
      }
   }

   private boolean needed(Minecraft mc) {
      return mc.player.getHealth() + mc.player.getAbsorptionAmount() <= this.health.get();
   }

   private boolean blockedByRightClick(Minecraft mc) {
      if (!this.protectRightClick.get()) {
         return false;
      }

      return mc.player.isUsingItem() && !this.isOwnUse(mc);
   }

   private boolean isOwnUse(Minecraft mc) {
      return mc.player.isUsingItem()
         && mc.player.getUsedItemHand() == InteractionHand.OFF_HAND
         && this.isApple(mc.player.getUseItem());
   }

   private void releaseOwnUse(Minecraft mc) {
      if (this.usedByModule && this.isOwnUse(mc) && mc.gameMode != null) {
         mc.gameMode.releaseUsingItem(mc.player);
      }
   }

   private boolean totemWantsOffhand() {
      AutoTotem totem = AutoTotem.INSTANCE;
      if (!this.yieldToTotem.get() || totem == null || !totem.isEnabled()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || totem.isOffhandBusy());
   }

   private boolean isApple(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }

      if (stack.is(Items.GOLDEN_APPLE)) {
         return this.types.isSelected("Обычные");
      }

      return stack.is(Items.ENCHANTED_GOLDEN_APPLE) && this.types.isSelected("Зачарованные");
   }

   private int findApple(Minecraft mc) {
      int plain = -1;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.ENCHANTED_GOLDEN_APPLE) && this.types.isSelected("Зачарованные")) {
            return i;
         }

         if (plain < 0 && stack.is(Items.GOLDEN_APPLE) && this.types.isSelected("Обычные")) {
            plain = i;
         }
      }

      return plain;
   }

   private void beginEat() {
      this.state = State.EAT;
      this.useStarted = false;
      this.usedByModule = false;
      this.waitTicks = 0;
      this.retries = 0;
      this.keep = false;
   }

   private void beginRestore(Minecraft mc, boolean keepApple) {
      this.releaseOwnUse(mc);
      this.keep = keepApple;
      this.state = State.RESTORE;
      this.waitTicks = 0;
   }

   private void restoreOriginal(Minecraft mc) {
      if (this.keep || !this.restoreItem.get() || this.sourceSlot < 0 || mc.player.containerMenu.containerId != 0) {
         return;
      }

      ItemStack source = mc.player.getInventory().getItem(this.sourceSlot);
      boolean matches = this.originalOffhand.isEmpty()
         ? source.isEmpty()
         : ItemStack.isSameItemSameComponents(source, this.originalOffhand);
      if (matches) {
         this.swapWithOffhand(mc, this.sourceSlot);
      }
   }

   private void swapWithOffhand(Minecraft mc, int inventorySlot) {
      int menuSlot = inventorySlot < 9 ? 36 + inventorySlot : inventorySlot;
      mc.gameMode.handleContainerInput(0, menuSlot, OFFHAND_SWAP_BUTTON, ContainerInput.SWAP, mc.player);
   }

   private void reset() {
      this.state = State.IDLE;
      this.originalOffhand = ItemStack.EMPTY;
      this.sourceSlot = -1;
      this.waitTicks = 0;
      this.retries = 0;
      this.useStarted = false;
      this.usedByModule = false;
      this.keep = false;
   }

   private enum State {
      IDLE,
      SWAP,
      EAT,
      RESTORE
   }
}
