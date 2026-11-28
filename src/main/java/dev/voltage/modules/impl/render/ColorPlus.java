package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.colorplus.ColorPlusRenderer;

public final class ColorPlus extends Module {
   public static ColorPlus INSTANCE;
   public final BooleanSetting goldenHour = this.setting(new BooleanSetting("Золотой час", "Атмосфера", true));
   public final SliderSetting time = this.setting(new SliderSetting("Время суток", "Атмосфера", 11500.0, 0.0, 24000.0, 50.0).visibleWhen(this.goldenHour::get));
   public final SliderSetting warmth = this.setting(new SliderSetting("Теплота", "Атмосфера", 0.75, 0.0, 1.0, 0.05));
   public final SliderSetting haze = this.setting(new SliderSetting("Дымка", "Атмосфера", 0.35, 0.0, 1.0, 0.05));
   public final SliderSetting saturation = this.setting(new SliderSetting("Насыщенность", "Цвет", 1.15, 0.0, 2.0, 0.05));
   public final SliderSetting exposure = this.setting(new SliderSetting("Экспозиция", "Цвет", 1.05, 0.5, 1.8, 0.05));
   public final SliderSetting bloom = this.setting(new SliderSetting("Bloom", "Свет", 0.4, 0.0, 1.5, 0.05));
   public final SliderSetting sunSize = this.setting(new SliderSetting("Размер солнца", "Свет", 1.0, 0.4, 2.5, 0.1));
   public final SliderSetting sunGlow = this.setting(new SliderSetting("Свечение солнца", "Свет", 0.8, 0.0, 2.0, 0.05));
   public final SliderSetting rays = this.setting(new SliderSetting("Солнечные лучи", "Свет", 0.45, 0.0, 1.5, 0.05));
   public final SliderSetting flare = this.setting(new SliderSetting("Блики объектива", "Свет", 0.3, 0.0, 1.0, 0.05));

   public ColorPlus() {
      super("ColorPlus", "Шейдерная атмосфера: золотой свет, круглое солнце, bloom, дымка и блики.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      ColorPlusRenderer.cleanup();
   }
}
