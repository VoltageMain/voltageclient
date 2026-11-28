package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.raytrace.RayTraceRenderer;

public final class WetWorld extends Module {
   public static WetWorld INSTANCE;
   public final SliderSetting reflectivity = this.setting(new SliderSetting("Глянец", "Настройки", 0.7, 0.0, 1.0, 0.05));
   public final SliderSetting wetness = this.setting(new SliderSetting("Влажность", "Настройки", 0.65, 0.0, 1.0, 0.05));
   public final SliderSetting gloss = this.setting(new SliderSetting("Блик света", "Настройки", 0.6, 0.0, 1.0, 0.05));
   public final SliderSetting ripple = this.setting(new SliderSetting("Рябь", "Настройки", 0.0, 0.0, 1.0, 0.05));
   public final BooleanSetting upOnly = this.setting(new BooleanSetting("Только пол/вода", "Настройки", true));
   public final BooleanSetting debug = this.setting(new BooleanSetting("Отладка (не включать)", "Настройки", false));

   public WetWorld() {
      super("WetWorld", "Мокрый мир: чистый реалистичный глянец намокания и аккуратные блики света без лишнего затемнения и ряби.", Category.VISUALS, "Мир");
      INSTANCE = this;
      RayTraceRenderer.initHook();
   }

   public static WetWorld get() {
      return INSTANCE;
   }

   @Override
   protected void onDisable() {
      RayTraceRenderer.reset();
   }
}
