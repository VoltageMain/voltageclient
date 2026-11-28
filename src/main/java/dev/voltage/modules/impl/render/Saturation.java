package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;

public final class Saturation extends Module {
   public static Saturation INSTANCE;
   public final SliderSetting saturation = this.setting(new SliderSetting("Насыщенность", "Цвет", 150.0, 0.0, 300.0, 1.0));
   public final SliderSetting brightness = this.setting(new SliderSetting("Яркость", "Цвет", 100.0, 0.0, 200.0, 1.0));
   public final SliderSetting contrast = this.setting(new SliderSetting("Контраст", "Цвет", 100.0, 0.0, 200.0, 1.0));
   public final SliderSetting vibrance = this.setting(new SliderSetting("Вибрантность", "Цвет", 0.0, 0.0, 100.0, 1.0));

   public Saturation() {
      super("Saturation", "Делает мир насыщеннее: цвет, яркость и контраст.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static Saturation get() {
      return INSTANCE;
   }

   public boolean isActive() {
      return this.isEnabled();
   }

   public float saturationFactor() {
      return this.saturation.get().floatValue() / 100.0F;
   }

   public float brightnessFactor() {
      return this.brightness.get().floatValue() / 100.0F;
   }

   public float contrastFactor() {
      return this.contrast.get().floatValue() / 100.0F;
   }

   public float vibranceFactor() {
      return this.vibrance.get().floatValue() / 100.0F;
   }
}
