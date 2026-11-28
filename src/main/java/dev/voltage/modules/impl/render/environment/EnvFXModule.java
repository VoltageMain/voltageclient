package dev.voltage.modules.impl.render.environment;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;

/**
 * Базовый модуль Environment FX. Набор настроек 1:1 из Visual Client Community
 * (customColors / color / secondary / count / radius / size / speed / opacity / night).
 */
public abstract class EnvFXModule extends Module {
   public final BooleanSetting customColors = this.setting(new BooleanSetting("Свои цвета", "Основное", false));
   public final ColorSetting color = this.setting(new ColorSetting("Основной цвет", "Основное", ColorUtil.rgb(239, 163, 72)).visibleWhen(this.customColors::get));
   public final ColorSetting secondary = this.setting(new ColorSetting("Цвет подсветки", "Основное", ColorUtil.rgb(255, 255, 255)).visibleWhen(this.customColors::get));
   public final SliderSetting count = this.setting(new SliderSetting("Количество", "Основное", this.kind().count, 1.0, this.kind().count, 1.0));
   public final SliderSetting radius = this.setting(new SliderSetting("Радиус спавна", "Основное", 14.0, 5.0, 28.0, 1.0));
   public final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 1.0, 0.3, 2.5, 0.1));
   public final SliderSetting speed = this.setting(new SliderSetting("Скорость анимации", "Основное", 1.0, 0.2, 2.0, 0.1));
   public final SliderSetting opacity = this.setting(new SliderSetting("Прозрачность", "Основное", 0.8, 0.1, 1.0, 0.05));
   public final BooleanSetting night = this.setting(new BooleanSetting("Только ночью", "Основное", false));

   protected EnvFXModule(String name, String description, Category category, String group, double colorPrimary, double colorSecondary, double countValue) {
      super(name, description, category, group);
      EnvFXEngine.register(this);
      this.count.set(countValue);
      int primary = (int)colorPrimary;
      this.color.set(0xFF000000 | (primary & 0xFFFFFF));
      this.secondary.set(0xFF000000 | ((int)colorSecondary & 0xFFFFFF));
   }

   protected EnvFXModule(String name, String description, Category category, String group) {
      super(name, description, category, group);
      EnvFXEngine.register(this);
      this.count.set(this.kind().count);
      int primary = parseHex(this.kind().primary);
      this.color.set(0xFF000000 | primary);
      this.secondary.set(0xFF000000 | parseHex(this.kind().secondary));
   }

   public abstract EnvFXKind kind();

   static int parseHex(String hex) {
      try {
         return Integer.parseInt(hex.replace("#", ""), 16);
      } catch (Exception e) {
         return 0xFFFFFF;
      }
   }

   @Override
   public void onClientTick() {
      EnvFXEngine.tick(Minecraft.getInstance());
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      EnvFXEngine.render(this, poseStack, collector);
   }
}
