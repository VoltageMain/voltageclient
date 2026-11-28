package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.player.HotbarUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

public final class AutoPotion extends Module {
   public static AutoPotion INSTANCE;

   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Пакетный", "Пакетный", "Legit"));
   private final ModeSetting swapMode = this.setting(
      new ModeSetting("Свап", "Основное", "Хотбар", "Хотбар", "Оффхенд").visibleWhen(() -> this.mode.is("Legit"))
   );
   private final MultiSetting potions = this.setting(
      new MultiSetting(
         "Зелья",
         "Основное",
         List.of("Сила", "Скорость", "Огнестойкость", "Регенерация", "Исцеление", "Невидимость"),
         "Сила",
         "Скорость",
         "Огнестойкость"
      )
   );
   private final SliderSetting health = this.setting(new SliderSetting("ХП для лечения", "Основное", 12.0, 2.0, 20.0, 0.5));
   private final SliderSetting delay = this.setting(new SliderSetting("Задержка (тиков)", "Основное", 16.0, 4.0, 60.0, 1.0));
   private final BooleanSetting restoreItem = this.setting(new BooleanSetting("Возвращать предмет", "Основное", true));

   private static final int PENDING_TICKS = 60;
   private final Map<Holder<MobEffect>, Integer> pendingEffects = new HashMap<>();

   private int cooldown;
   private int sequence;
   private int stateTicks;
   private boolean legitActive;
   private boolean legitTurned;
   private float savedYaw;
   private float savedPitch;
   private int hotbarSwapInvSlot = -1;
   private int hotbarSwapSlot = -1;
   private boolean offhandSwapped;
   private int offhandSwapMenuSlot = -1;
   private InteractionHand hand = InteractionHand.MAIN_HAND;

   public AutoPotion() {
      super("AutoPotion", "Кидает сплэш-зелья под себя при отсутствии эффектов или низком ХП", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.hardReset();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.hardReset();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         this.hardReset();
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
      }

      if (this.stateTicks > 0) {
         this.stateTicks--;
      }

      this.tickPendingEffects(mc);

      if (this.legitActive) {
         this.tickLegitThrow(mc);
         return;
      }

      if (this.cooldown > 0 || mc.gui.screen() != null || mc.player.containerMenu.containerId != 0) {
         return;
      }

      PotionChoice choice = this.findTriggeredPotion(mc);
      if (choice == null) {
         return;
      }

      if (this.mode.is("Пакетный")) {
         if (this.throwPacket(mc, choice.slot())) {
            this.markPending(choice.effects());
            this.cooldown = (int)Math.round(this.delay.get());
         } else {
            this.cooldown = 10;
         }

         return;
      }

      if (!this.prepareSwap(mc, choice.slot())) {
         this.cooldown = 10;
         return;
      }

      this.markPending(choice.effects());
      this.savedYaw = mc.player.getYRot();
      this.savedPitch = mc.player.getXRot();
      this.legitTurned = true;
      this.legitActive = true;
      this.stateTicks = 2;
      mc.player.setXRot(90.0F);
   }

   private boolean throwPacket(Minecraft mc, int invSlot) {
      int savedSlot = mc.player.getInventory().getSelectedSlot();
      int useSlot = invSlot;
      boolean swapInventory = invSlot >= 9;

      if (swapInventory) {
         useSlot = this.findHotbarTarget(mc, savedSlot);
         if (useSlot == -1) {
            return false;
         }

         mc.gameMode.handleContainerInput(0, invSlot, useSlot, ContainerInput.SWAP, mc.player);
      }

      float yaw = RotationStorage.instance.isRotating() ? RotationStorage.instance.serverYaw() : mc.player.getYRot();
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(useSlot));
      mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, this.sequence++, yaw, 90.0F));
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(savedSlot));

      if (swapInventory) {
         mc.gameMode.handleContainerInput(0, invSlot, useSlot, ContainerInput.SWAP, mc.player);
      }

      return true;
   }

   private int findHotbarTarget(Minecraft mc, int savedSlot) {
      for (int i = 0; i < 9; i++) {
         if (i != savedSlot && mc.player.getInventory().getItem(i).isEmpty()) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (i != savedSlot && !this.isSplashPotion(mc.player.getInventory().getItem(i))) {
            return i;
         }
      }

      return savedSlot;
   }

   private void tickLegitThrow(Minecraft mc) {
      if (this.stateTicks > 0) {
         return;
      }

      mc.gameMode.useItem(mc.player, this.hand);
      mc.player.swing(this.hand);
      this.restoreSwap(mc);
      this.legitActive = false;
      this.cooldown = (int)Math.round(this.delay.get());
   }

   private boolean prepareSwap(Minecraft mc, int invSlot) {
      if (this.swapMode.is("Оффхенд")
         && !mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
         && !(AutoTotem.INSTANCE != null && AutoTotem.INSTANCE.isEnabled() && AutoTotem.INSTANCE.isOffhandBusy())) {
         if (this.isSplashPotion(mc.player.getOffhandItem())) {
            this.hand = InteractionHand.OFF_HAND;
            return true;
         }

         this.offhandSwapMenuSlot = invSlot < 9 ? 36 + invSlot : invSlot;
         mc.gameMode.handleContainerInput(0, this.offhandSwapMenuSlot, 40, ContainerInput.SWAP, mc.player);
         this.offhandSwapped = true;
         this.hand = InteractionHand.OFF_HAND;
         return true;
      }

      if (invSlot < 9) {
         HotbarUtil.switchTo(invSlot);
         this.hotbarSwapSlot = -1;
         this.hand = InteractionHand.MAIN_HAND;
         return true;
      }

      int selected = mc.player.getInventory().getSelectedSlot();
      mc.gameMode.handleContainerInput(0, invSlot, selected, ContainerInput.SWAP, mc.player);
      this.hotbarSwapInvSlot = invSlot;
      this.hotbarSwapSlot = selected;
      this.hand = InteractionHand.MAIN_HAND;
      return true;
   }

   private void restoreSwap(Minecraft mc) {
      if (this.legitTurned) {
         mc.player.setYRot(this.savedYaw);
         mc.player.setXRot(this.savedPitch);
         this.legitTurned = false;
      }

      if (this.offhandSwapped && this.restoreItem.get() && this.offhandSwapMenuSlot != -1) {
         mc.gameMode.handleContainerInput(0, this.offhandSwapMenuSlot, 40, ContainerInput.SWAP, mc.player);
      }

      this.offhandSwapped = false;
      this.offhandSwapMenuSlot = -1;

      if (this.hotbarSwapInvSlot != -1 && this.restoreItem.get()) {
         mc.gameMode.handleContainerInput(0, this.hotbarSwapInvSlot, this.hotbarSwapSlot, ContainerInput.SWAP, mc.player);
         this.hotbarSwapInvSlot = -1;
         this.hotbarSwapSlot = -1;
      }
   }

   private void hardReset() {
      Minecraft mc = Minecraft.getInstance();
      if ((this.legitActive || this.hotbarSwapInvSlot != -1 || this.offhandSwapped) && mc.player != null && mc.gameMode != null) {
         this.restoreSwap(mc);
      }

      this.pendingEffects.clear();
      this.legitActive = false;
      this.stateTicks = 0;
      this.offhandSwapped = false;
      this.offhandSwapMenuSlot = -1;
      this.hotbarSwapInvSlot = -1;
      this.hotbarSwapSlot = -1;
      this.savedYaw = 0.0F;
      this.savedPitch = 0.0F;
      this.cooldown = 0;
   }

   private PotionChoice findTriggeredPotion(Minecraft mc) {
      float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
      double healThreshold = this.health.get();

      for (String option : this.potions.options()) {
         if (!this.potions.isSelected(option)) {
            continue;
         }

         Holder<MobEffect> effect = effectFor(option);
         if (effect == null || this.pendingEffects.containsKey(effect)) {
            continue;
         }

         boolean isHeal = "Исцеление".equals(option) || "Регенерация".equals(option);
         boolean triggered = isHeal ? hp <= healThreshold && !mc.player.hasEffect(effect) : !mc.player.hasEffect(effect);
         if (!triggered) {
            continue;
         }

         int slot = this.findSplashPotion(mc, effect);
         if (slot != -1) {
            return new PotionChoice(slot, potionEffects(mc.player.getInventory().getItem(slot)));
         }
      }

      return null;
   }

   private void markPending(List<Holder<MobEffect>> effects) {
      for (Holder<MobEffect> effect : effects) {
         this.pendingEffects.put(effect, PENDING_TICKS);
      }
   }

   private void tickPendingEffects(Minecraft mc) {
      if (this.pendingEffects.isEmpty()) {
         return;
      }

      Iterator<Map.Entry<Holder<MobEffect>, Integer>> iterator = this.pendingEffects.entrySet().iterator();
      while (iterator.hasNext()) {
         Map.Entry<Holder<MobEffect>, Integer> entry = iterator.next();
         int left = entry.getValue() - 1;
         if (left <= 0 || mc.player.hasEffect(entry.getKey())) {
            iterator.remove();
         } else {
            entry.setValue(left);
         }
      }
   }

   private static List<Holder<MobEffect>> potionEffects(ItemStack stack) {
      PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
      if (contents == null) {
         return List.of();
      }

      List<Holder<MobEffect>> effects = new ArrayList<>();
      for (MobEffectInstance instance : contents.getAllEffects()) {
         effects.add(instance.getEffect());
      }

      return effects;
   }

   private int findSplashPotion(Minecraft mc, Holder<MobEffect> effectFilter) {
      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!this.isSplashPotion(stack)) {
            continue;
         }

         if (effectFilter == null || potionHasEffect(stack, effectFilter)) {
            return i;
         }
      }

      return -1;
   }

   private boolean isSplashPotion(ItemStack stack) {
      return stack.is(Items.SPLASH_POTION) && stack.has(DataComponents.POTION_CONTENTS);
   }

   private static boolean potionHasEffect(ItemStack stack, Holder<MobEffect> effect) {
      PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
      if (contents == null) {
         return false;
      }

      for (MobEffectInstance instance : contents.getAllEffects()) {
         if (instance.getEffect() == effect) {
            return true;
         }
      }

      return false;
   }

   private record PotionChoice(int slot, List<Holder<MobEffect>> effects) {
   }

   private static Holder<MobEffect> effectFor(String option) {
      return switch (option) {
         case "Сила" -> MobEffects.STRENGTH;
         case "Скорость" -> MobEffects.SPEED;
         case "Огнестойкость" -> MobEffects.FIRE_RESISTANCE;
         case "Регенерация" -> MobEffects.REGENERATION;
         case "Исцеление" -> MobEffects.INSTANT_HEALTH;
         case "Невидимость" -> MobEffects.INVISIBILITY;
         default -> null;
      };
   }
}
