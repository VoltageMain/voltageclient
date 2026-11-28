package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;

public class SeeInvisibles extends Module {
   public static SeeInvisibles INSTANCE;
   public final SliderSetting opacity = this.setting(new SliderSetting("Прозрачность", "Основное", 0.5, 0.1, 1.0, 0.1));

   public SeeInvisibles() {
      super("SeeInvisibles", "Показывает невидимых игроков.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }
}
