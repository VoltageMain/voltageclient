package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

public class Beautifully extends Module {
   public static Beautifully INSTANCE;
   public final BooleanSetting highlightInventoryPotions = this.setting(new BooleanSetting("Подсветка зелий в инвентаре", "Основное", false));
   public final BooleanSetting animateTab = this.setting(new BooleanSetting("Анимация TAB", "Анимации", true));
   public final BooleanSetting animateF3 = this.setting(new BooleanSetting("Анимация F3", "Анимации", true));
   public final BooleanSetting softText = this.setting(new BooleanSetting("Мягкий текст", "Анимации", true));
   public final BooleanSetting animateInventory = this.setting(new BooleanSetting("Анимация инвентаря", "Анимации", true));
   public final BooleanSetting noInventoryDim = this.setting(new BooleanSetting("Без затемнения", "Анимации", true));

   public Beautifully() {
      super("Beautifully", "Улучшения визуальной составляющей ванильного интерфейса.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public static boolean isActive() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static boolean shouldHighlightInventoryPotions() {
      return isActive() && INSTANCE.highlightInventoryPotions.get();
   }

   public static boolean shouldAnimateTab() {
      return isActive() && INSTANCE.animateTab.get();
   }

   public static boolean shouldAnimateF3() {
      return isActive() && INSTANCE.animateF3.get();
   }

   public static boolean shouldSoftText() {
      return isActive() && INSTANCE.softText.get();
   }

   public static boolean shouldAnimateInventory() {
      return isActive() && INSTANCE.animateInventory.get();
   }

   public static boolean shouldSkipInventoryDim() {
      return isActive() && INSTANCE.noInventoryDim.get();
   }

   public static int getPotionHighlightColor(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
         if (contents == null) {
            return 0;
         }

         boolean hasBeneficial = false;
         boolean hasHarmful = false;
         if (contents.potion().isPresent()) {
            for (MobEffectInstance effect : ((Potion)((Holder)contents.potion().get()).value()).getEffects()) {
               MobEffectCategory category = ((MobEffect)effect.getEffect().value()).getCategory();
               if (category == MobEffectCategory.BENEFICIAL) {
                  hasBeneficial = true;
               } else if (category == MobEffectCategory.HARMFUL) {
                  hasHarmful = true;
               }
            }
         }

         for (MobEffectInstance effect : contents.customEffects()) {
            MobEffectCategory category = ((MobEffect)effect.getEffect().value()).getCategory();
            if (category == MobEffectCategory.BENEFICIAL) {
               hasBeneficial = true;
            } else if (category == MobEffectCategory.HARMFUL) {
               hasHarmful = true;
            }
         }

         if (!hasBeneficial && !hasHarmful) {
            return 0;
         } else if (hasBeneficial && !hasHarmful) {
            return 0;
         } else {
            return hasHarmful && !hasBeneficial ? 1526661120 : 0;
         }
      } else {
         return 0;
      }
   }
}
