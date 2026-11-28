package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;

public final class Chroma extends Module {
   public static Chroma INSTANCE;
   public final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Мир", 8.0, 0.0, 32.0, 0.5));
   public final SliderSetting strength = this.setting(new SliderSetting("Сила", "Мир", 100.0, 0.0, 100.0, 1.0));
   public final SliderSetting softness = this.setting(new SliderSetting("Мягкость", "Мир", 1.5, 0.0, 8.0, 0.1));

   public Chroma() {
      super("Chroma", "мир ждёт в сером", "the world waits in grey", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static Chroma get() {
      return INSTANCE;
   }

   public boolean isActive() {
      return this.isEnabled();
   }

   public float radiusValue() {
      return this.radius.get().floatValue();
   }

   public float strengthFactor() {
      return this.strength.get().floatValue() / 100.0F;
   }

   public float softnessValue() {
      return this.softness.get().floatValue();
   }
}
