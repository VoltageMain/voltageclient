package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.raytrace.RayTraceRenderer;

public final class RayTrace extends Module {
   public static RayTrace INSTANCE;
   public static final String MODE_WET_FLOORS = "Мокрый пол";
   public static final String MODE_ALL_SURFACES = "Все поверхности";
   public static final String MODE_WATER_ONLY = "Только вода";
   public static final String MODE_MIRROR = "Зеркало";
   public final ModeSetting surfaceMode = this.setting(
      new ModeSetting("Режим", "Основное", "Мокрый пол", "Мокрый пол", "Все поверхности", "Только вода", "Зеркало")
   );
   public final SliderSetting wetness = this.setting(new SliderSetting("Сила намокания", "Намокание", 0.85, 0.0, 1.0, 0.05));
   public final SliderSetting wetDarken = this.setting(new SliderSetting("Затемнение", "Намокание", 0.45, 0.0, 0.9, 0.05));
   public final BooleanSetting puddles = this.setting(new BooleanSetting("Лужи", "Намокание", true));
   public final SliderSetting puddleAmount = this.setting(new SliderSetting("Плотность луж", "Намокание", 0.5, 0.0, 1.0, 0.05).visibleWhen(this.puddles::get));
   public final SliderSetting puddleScale = this.setting(new SliderSetting("Размер луж", "Намокание", 1.2, 0.3, 3.0, 0.1).visibleWhen(this.puddles::get));
   public final SliderSetting reflectionIntensity = this.setting(new SliderSetting("Интенсивность", "Отражения", 1.0, 0.0, 2.0, 0.05));
   public final SliderSetting roughness = this.setting(new SliderSetting("Размытие", "Отражения", 0.15, 0.0, 1.0, 0.01));
   public final SliderSetting fresnel = this.setting(new SliderSetting("Френель", "Отражения", 1.5, 0.2, 3.0, 0.1));
   public final SliderSetting specular = this.setting(new SliderSetting("Блики света", "Отражения", 1.0, 0.0, 3.0, 0.1));
   public final SliderSetting distortion = this.setting(new SliderSetting("Искажение воды", "Волны", 0.35, 0.0, 1.0, 0.01));
   public final SliderSetting waveSpeed = this.setting(new SliderSetting("Скорость волн", "Волны", 0.8, 0.1, 3.0, 0.1));
   public final BooleanSetting rainRipples = this.setting(new BooleanSetting("Рябь от дождя", "Волны", true));
   public final BooleanSetting footprints = this.setting(new BooleanSetting("Мокрые следы", "Волны", true).visibleWhen(this.rainRipples::get));
   public final BooleanSetting thunder = this.setting(new BooleanSetting("Гроза (молнии)", "Гроза", false));
   public final SliderSetting thunderInterval = this.setting(new SliderSetting("Частота молний", "Гроза", 8.0, 3.0, 30.0, 1.0).visibleWhen(this.thunder::get));
   public final SliderSetting thunderBrightness = this.setting(new SliderSetting("Яркость вспышки", "Гроза", 1.2, 0.0, 3.0, 0.1).visibleWhen(this.thunder::get));
   public final BooleanSetting volumetricFog = this.setting(new BooleanSetting("Объемный туман", "Атмосфера", false));
   public final SliderSetting fogDensity = this.setting(
      new SliderSetting("Плотность тумана", "Атмосфера", 20.0, 0.0, 100.0, 1.0).visibleWhen(this.volumetricFog::get)
   );
   public final SliderSetting fogDistance = this.setting(
      new SliderSetting("Дистанция тумана", "Атмосфера", 80.0, 15.0, 200.0, 2.0).visibleWhen(this.volumetricFog::get)
   );
   public final ModeSetting fogColorMode = this.setting(
      new ModeSetting("Цвет тумана", "Атмосфера", "Атмосферный", "Атмосферный", "Тема", "Свой").visibleWhen(this.volumetricFog::get)
   );
   public final ColorSetting fogCustomColor = this.setting(
      new ColorSetting("Свой цвет тумана", "Атмосфера", 11581640)
         .visibleWhen(() -> this.volumetricFog.get() && "Свой".equalsIgnoreCase(this.fogColorMode.get()))
   );
   public final BooleanSetting temporal = this.setting(new BooleanSetting("Стабилизация (TAA)", "Качество", true));
   public final SliderSetting temporalBlend = this.setting(new SliderSetting("Сглаживание", "Качество", 0.8, 0.0, 0.95, 0.05).visibleWhen(this.temporal::get));
   public final ModeSetting debugMode = this.setting(new ModeSetting("Debug вид", "Качество", "Выкл", "Выкл", "Мокрость", "Трейс"));

   public RayTrace() {
      super("RayTrace", "Мокрый пол: сочные отражения как после дождя — лужи, волны, рябь и блики на мокрых поверхностях.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static RayTrace get() {
      return INSTANCE;
   }

   @Override
   protected void onDisable() {
      RayTraceRenderer.reset();
   }
}
