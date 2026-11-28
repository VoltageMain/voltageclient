package dev.voltage.modules.impl.render.environment;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;

/**
 * Общий локальный поток погоды: полосы ветра, порывы и смешение направления.
 * Порт WindFX из Visual Client Community (Alatic, MIT). GPU-качание террейна
 * (native terrain) не портируется — Voltage сохраняет ванильный рендер величины.
 */
public final class WindFX extends Module {
   private static double x;
   private static double z;
   private static double previousX;
   private static double previousZ;
   private static double time;
   private static double swayLevel;
   private static Object world;

   private static WindFX instance;

   private final SliderSetting strength = this.setting(new SliderSetting("Сила ветра", "Основное", 0.8, 0.0, 3.0, 0.05));
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость ветра", "Основное", 1.0, 0.1, 3.0, 0.05));
   private final SliderSetting direction = this.setting(new SliderSetting("Направление (°)", "Основное", 35.0, 0.0, 360.0, 1.0));
   private final BooleanSetting vegetationSway = this.setting(new BooleanSetting("Качание растительности", "Поведение", true));
   private final BooleanSetting airborne = this.setting(new BooleanSetting("Ленты в воздухе", "Поведение", true));
   private final BooleanSetting gusts = this.setting(new BooleanSetting("Порывы ветра", "Поведение", true));
   private final SliderSetting frequency = this.setting(new SliderSetting("Частота порывов", "Поведение", 1.0, 0.0, 3.0, 0.05).visibleWhen(this.gusts::get));
   private final BooleanSetting weather = this.setting(new BooleanSetting("Интеграция с погодой", "Поведение", true));

   public WindFX() {
      super("WindFX", "Видимые потоки ветра: полосы, порывы и качание листвы.", Category.VISUALS, "Эффекты");
      instance = this;
      AtmosphericWind.setSource(seconds -> WindFX.running()
         ? new AtmosphericWind.Flow(x, z)
         : AtmosphericWind.fallback(seconds));
   }

   static boolean running() {
      return instance != null && instance.isEnabled();
   }

   static boolean leaves() {
      return running() && instance.vegetationSway.get();
   }

   static boolean weatherIntegration() {
      return running() && instance.weather.get();
   }

   /** Текущий аппроксимированный вектор ветра. */
   public static double flowX() {
      return x;
   }

   public static double flowZ() {
      return z;
   }

   public static double animationTime() {
      return time;
   }

   @Override
   protected void onDisable() {
      WindStreaks.clear();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != world) {
         world = mc.level;
         x = z = previousX = previousZ = time = swayLevel = 0.0;
      }
      if (mc.level == null || mc.player == null) {
         WindStreaks.clear();
         return;
      }
      if (mc.isPaused()) {
         return;
      }

      previousX = x;
      previousZ = z;
      boolean on = isEnabled();

      time += 0.05 * (on ? this.speed.get() : 1.0);
      double rain = 0.0;
      boolean thunder = false;
      if (on && this.weather.get()) {
         rain = Math.max(0.0, mc.level.getRainLevel(1.0F));
         thunder = mc.level.isThundering();
      }
      double force = on
         ? WindMath.strength(this.strength.get(), rain, thunder) * 0.45
         : 0.0;
      if (on && this.gusts.get()) {
         force *= WindMath.gust(time, this.frequency.get());
      }
      force = Math.min(3.0, force);
      double angle = Math.toRadians(this.direction.get());
      x += (Math.cos(angle) * force - x) * 0.08;
      z += (Math.sin(angle) * force - z) * 0.08;
      swayLevel += ((on && this.vegetationSway.get() ? 1.0 : 0.0) - swayLevel) * 0.12;

      WindStreaks.tick(mc, on && this.airborne.get(), x, z, this.speed.get());
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      WindStreaks.render(Minecraft.getInstance(), poseStack, collector);
   }
}
