package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;

public final class ItemPhysics extends Module {
   public static ItemPhysics INSTANCE;
   private final BooleanSetting airRotation = this.setting(new BooleanSetting("Вращение в воздухе", "Физика", true));
   private final SliderSetting rotationSpeed = this.setting(new SliderSetting("Скорость вращения", "Физика", 1.0, 0.0, 3.0, 0.05));
   private final SliderSetting landingSmoothness = this.setting(new SliderSetting("Плавность приземления", "Физика", 0.24, 0.05, 1.0, 0.01));
   private final BooleanSetting vanillaBob = this.setting(new BooleanSetting("Ванильное покачивание", "Отображение", false));
   private final BooleanSetting randomYaw = this.setting(new BooleanSetting("Случайный поворот", "Отображение", true));

   public ItemPhysics() {
      super("ItemPhysics", "Предметы крутятся в полёте и естественно ложатся на поверхность.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public boolean airRotation() {
      return this.airRotation.get();
   }

   public float rotationSpeed() {
      return this.rotationSpeed.get().floatValue();
   }

   public float landingSmoothness() {
      return this.landingSmoothness.get().floatValue();
   }

   public boolean vanillaBob() {
      return this.vanillaBob.get();
   }

   public boolean randomYaw() {
      return this.randomYaw.get();
   }
}
