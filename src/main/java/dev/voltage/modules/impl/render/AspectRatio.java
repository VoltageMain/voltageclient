package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.anim.Animation;
import net.minecraft.client.Minecraft;

public final class AspectRatio extends Module {
   public static AspectRatio INSTANCE;
   public final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "4:3", "4:3", "16:9", "16:10", "21:9", "1:1", "5:4", "3:2", "Кастом"));
   public final SliderSetting customRatio = this.setting(
      new SliderSetting("Значение", "Основное", 1.33, 0.1, 3.5, 0.01).visibleWhen(() -> this.mode.is("Кастом"))
   );
   public final BooleanSetting affectHands = this.setting(new BooleanSetting("Влиять на руки", "Настройки", false));
   public final BooleanSetting smooth = this.setting(new BooleanSetting("Плавность", "Анимация", false));
   public final SliderSetting smoothness = this.setting(new SliderSetting("Скорость анимации", "Анимация", 10.0, 1.0, 30.0, 1.0).visibleWhen(this.smooth::get));
   private final Animation animatedRatio = new Animation(1.7777778F);
   private String lastMode = "4:3";

   public AspectRatio() {
      super("AspectRatio", "Изменяет соотношение сторон экрана и камеры.", Category.VISUALS, "Камера");
      INSTANCE = this;
   }

   public static AspectRatio get() {
      return INSTANCE;
   }

   @Override
   protected void onEnable() {
      float target = this.getTargetRatio();
      if (!this.smooth.get()) {
         this.animatedRatio.set(target);
      } else {
         this.animatedRatio.set(this.getDefaultRatio());
      }
   }

   @Override
   protected void onDisable() {
      if (!this.smooth.get()) {
         this.animatedRatio.set(this.getDefaultRatio());
      }
   }

   @Override
   public void onClientTick() {
      String currentMode = this.mode.get();
      if (!currentMode.equals(this.lastMode)) {
         if (!currentMode.equals("Кастом")) {
            float presetVal = switch (currentMode) {
               case "4:3" -> 1.3333334F;
               case "16:9" -> 1.7777778F;
               case "16:10" -> 1.6F;
               case "21:9" -> 2.3333333F;
               case "1:1" -> 1.0F;
               case "5:4" -> 1.25F;
               case "3:2" -> 1.5F;
               default -> 1.33F;
            };
            this.customRatio.set(Math.round(presetVal * 100.0) / 100.0);
         }

         this.lastMode = currentMode;
      }
   }

   public float getDefaultRatio() {
      Minecraft mc = Minecraft.getInstance();
      return mc.getWindow() != null && mc.getWindow().getHeight() > 0 ? (float)mc.getWindow().getWidth() / mc.getWindow().getHeight() : 1.7777778F;
   }

   public float getTargetRatio() {
      if (!this.isEnabled()) {
         return this.getDefaultRatio();
      }

      return switch (this.mode.get()) {
         case "4:3" -> 1.3333334F;
         case "16:9" -> 1.7777778F;
         case "16:10" -> 1.6F;
         case "21:9" -> 2.3333333F;
         case "1:1" -> 1.0F;
         case "5:4" -> 1.25F;
         case "3:2" -> 1.5F;
         default -> this.customRatio.get().floatValue();
      };
   }

   public float getRatio() {
      float target = this.getTargetRatio();
      if (!this.smooth.get()) {
         this.animatedRatio.set(target);
         return target;
      } else {
         return this.animatedRatio.update(target, this.smoothness.get().floatValue());
      }
   }

   public boolean isActive() {
      if (this.isEnabled()) {
         return true;
      }

      if (this.smooth.get()) {
         float def = this.getDefaultRatio();
         float current = this.animatedRatio.value();
         if (Math.abs(current - def) > 0.002F) {
            return true;
         }
      }

      return false;
   }
}
