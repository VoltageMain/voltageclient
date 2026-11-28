package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.util.List;

public final class ShaderESP extends Module {
   public static ShaderESP INSTANCE;
   private final MultiSetting targets = this.setting(
      new MultiSetting("Цели", "Основное", List.of("Игроки", "Голые", "Враждебные", "Мирные", "Предметы", "Кристаллы"), "Игроки", "Враждебные", "Мирные")
   );
   private final BooleanSetting ignoreSelf = this.setting(new BooleanSetting("Игнорировать себя", "Основное", true));
   private final SliderSetting maxDistance = this.setting(new SliderSetting("Максимальная дистанция", "Основное", 90.0, 6.0, 240.0, 1.0));
   private final BooleanSetting throughWalls = this.setting(new BooleanSetting("Через стены", "Основное", true));
   private final ModeSetting colorMode = this.setting(new ModeSetting("Цвет", "Цвет", "Синхронизация", "Синхронизация", "Свой", "По здоровью", "Радуга"));
   private final ColorSetting color = this.setting(new ColorSetting("Свой цвет", "Цвет", 0xFF8B5CF6).visibleWhen(() -> this.colorMode.is("Свой")));
   private final SliderSetting outlineWidth = this.setting(new SliderSetting("Толщина контура", "Свечение", 2.4, 0.0, 8.0, 0.2));
   private final SliderSetting glowRadius = this.setting(new SliderSetting("Радиус свечения", "Свечение", 14.0, 0.0, 48.0, 1.0));
   private final SliderSetting glowStrength = this.setting(new SliderSetting("Сила свечения", "Свечение", 1.15, 0.0, 3.0, 0.05));
   private final SliderSetting fillOpacity = this.setting(new SliderSetting("Заливка силуэта", "Свечение", 0.35, 0.0, 1.0, 0.05));
   private final BooleanSetting pulse = this.setting(new BooleanSetting("Пульсация", "Свечение", true));

   public ShaderESP() {
      super("ShaderESP", "Шейдерная подсветка сущностей", Category.VISUALS, "ESP");
      INSTANCE = this;
   }

   public boolean targets(String option) {
      return this.targets.isSelected(option);
   }

   public boolean ignoreSelf() {
      return this.ignoreSelf.get();
   }

   public double maxDistance() {
      return this.maxDistance.get();
   }

   public boolean throughWalls() {
      return this.throughWalls.get();
   }

   public String colorMode() {
      return this.colorMode.get();
   }

   public int customColor() {
      return this.color.get();
   }

   public float outlineWidth() {
      return this.outlineWidth.get().floatValue();
   }

   public float glowRadius() {
      return this.glowRadius.get().floatValue();
   }

   public float glowStrength() {
      return this.glowStrength.get().floatValue();
   }

   public float fillOpacity() {
      return this.fillOpacity.get().floatValue();
   }

   public float pulseFactor() {
      if (!this.pulse.get()) {
         return 1.0F;
      }

      double phase = System.currentTimeMillis() * 0.0013 % (Math.PI * 2);
      return 0.86F + 0.14F * (float)Math.sin(phase);
   }
}
