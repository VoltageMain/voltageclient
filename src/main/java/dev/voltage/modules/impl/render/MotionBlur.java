package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.motionblur.MotionBlurRenderer;

public final class MotionBlur extends Module {
   public static MotionBlur INSTANCE;
   public final SliderSetting strength = this.setting(new SliderSetting("Сила", "Эффект", 50.0, 0.0, 100.0, 1.0));
   public final BooleanSetting blurHands = this.setting(new BooleanSetting("Размывать руки", "Эффект", true));

   public MotionBlur() {
      super("MotionBlur", "Плавный кинематографичный моушн-блюр (накопительное размытие движения).", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static MotionBlur get() {
      return INSTANCE;
   }

   public float persistence() {
      float amount = this.strength.get().floatValue() / 100.0F;
      return amount <= 0.001F ? 0.0F : (float)Math.min(0.95, Math.pow(amount, 0.8) * 0.95);
   }

   @Override
   protected void onEnable() {
      MotionBlurRenderer.reset();
   }

   @Override
   protected void onDisable() {
      MotionBlurRenderer.cleanup();
   }
}
