package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class FullBright extends Module {
   public static FullBright INSTANCE;
   public final SliderSetting intensity = this.setting(new SliderSetting("Интенсивность", "Освещение", 10.0, 1.0, 15.0, 0.5));
   public final BooleanSetting adaptive = this.setting(new BooleanSetting("Адаптивный свет", "Освещение", true));
   public final SliderSetting radius = this.setting(new SliderSetting("Дистанция", "Освещение", 12.0, 4.0, 64.0, 2.0).visibleWhen(this.adaptive::get));
   public final BooleanSetting onlyWhenDark = this.setting(new BooleanSetting("Только в темноте", "Освещение", true).visibleWhen(this.adaptive::get));
   public final SliderSetting darkThreshold = this.setting(
      new SliderSetting("Порог темноты", "Освещение", 7.0, 0.0, 15.0, 1.0).visibleWhen(() -> this.adaptive.get() && this.onlyWhenDark.get())
   );
   public final BooleanSetting smoothTransition = this.setting(new BooleanSetting("Плавный переход", "Освещение", true));
   private static final float RAMP_BAND = 4.0F;
   private float animatedFactor = 0.0F;
   private float animatedIntensity = 10.0F;
   private float animatedRadius = 12.0F;
   private float animatedGamma = 1.0F;
   private long lastFrameNano = 0L;

   public FullBright() {
      super("FullBright", "Осветляет тёмные участки мира через гамму или локальный адаптивный свет.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static FullBright get() {
      return INSTANCE;
   }

   public boolean isAdaptive() {
      return this.adaptive.get();
   }

   public boolean isActiveOrTransitioning() {
      return this.adaptive.get() ? this.animatedFactor > 0.001F : this.isEnabled() || this.animatedFactor > 0.001F;
   }

   public float getAnimatedFactor() {
      return this.animatedFactor;
   }

   public float getAnimatedIntensity() {
      return this.animatedIntensity;
   }

   public float getAnimatedRadius() {
      return this.animatedRadius;
   }

   public void updateFrame(float partialTick) {
      long now = System.nanoTime();
      if (this.lastFrameNano == 0L) {
         this.lastFrameNano = now;
      }

      float dt = (float)((now - this.lastFrameNano) / 1.0E9);
      this.lastFrameNano = now;
      dt = Math.max(1.0E-4F, Math.min(0.1F, dt));
      float targetFactor = this.computeTargetFactor();
      float targetIntensity = this.intensity.get().floatValue();
      float targetRadius = this.radius.get().floatValue();
      float baseGamma = this.getVanillaGamma();
      float targetGamma = this.isEnabled() ? targetIntensity : baseGamma;
      if (this.smoothTransition.get()) {
         float speed = 8.0F;
         float blend = 1.0F - (float)Math.exp(-speed * dt);
         this.animatedFactor = this.animatedFactor + (targetFactor - this.animatedFactor) * blend;
         this.animatedIntensity = this.animatedIntensity + (targetIntensity - this.animatedIntensity) * blend;
         this.animatedRadius = this.animatedRadius + (targetRadius - this.animatedRadius) * blend;
         this.animatedGamma = this.animatedGamma + (targetGamma - this.animatedGamma) * blend;
      } else {
         this.animatedFactor = targetFactor;
         this.animatedIntensity = targetIntensity;
         this.animatedRadius = targetRadius;
         this.animatedGamma = targetGamma;
      }
   }

   private float computeTargetFactor() {
      if (!this.isEnabled()) {
         return 0.0F;
      }

      if (this.adaptive.get() && this.onlyWhenDark.get()) {
         float light = this.sampleLightLevel();
         if (light < 0.0F) {
            return this.animatedFactor;
         }

         float threshold = this.darkThreshold.get().floatValue();
         float need = (threshold - light) / 4.0F;
         return Math.max(0.0F, Math.min(1.0F, need));
      } else {
         return 1.0F;
      }
   }

   private float sampleLightLevel() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
         return mc.level.getMaxLocalRawBrightness(eye);
      } else {
         return -1.0F;
      }
   }

   public float getVanillaGamma() {
      Minecraft mc = Minecraft.getInstance();
      return mc.options != null && mc.options.gamma() != null ? ((Double)mc.options.gamma().get()).floatValue() : 1.0F;
   }

   public float gamma() {
      return this.gamma(0.0F);
   }

   public float gamma(float partialTick) {
      return this.animatedGamma;
   }
}
