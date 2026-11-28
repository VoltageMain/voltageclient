package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.render.color.ColorUtil;
import java.awt.Color;

public final class ColorSetting extends Setting<Integer> {
   private float hue;
   private float saturation;
   private float brightness;
   private float alpha;

   public ColorSetting(String name, String section, int argb) {
      super(name, section);
      this.set(argb);
   }

   public Integer get() {
      int rgb = ColorUtil.hsb(this.hue, this.saturation, this.brightness);
      return ColorUtil.withAlpha(rgb, Math.round(this.alpha * 255.0F));
   }

   public void set(int argb) {
      ConfigStorage.markDirty();
      float[] hsb = Color.RGBtoHSB(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, null);
      this.hue = hsb[0];
      this.saturation = hsb[1];
      this.brightness = hsb[2];
      this.alpha = (argb >>> 24 & 0xFF) / 255.0F;
   }

   public float hue() {
      return this.hue;
   }

   public float saturation() {
      return this.saturation;
   }

   public float brightness() {
      return this.brightness;
   }

   public float alpha() {
      return this.alpha;
   }

   public void setHue(float hue) {
      ConfigStorage.markDirty();
      this.hue = ColorUtil.clamp01(hue);
   }

   public void setSaturation(float saturation) {
      ConfigStorage.markDirty();
      this.saturation = ColorUtil.clamp01(saturation);
   }

   public void setBrightness(float brightness) {
      ConfigStorage.markDirty();
      this.brightness = ColorUtil.clamp01(brightness);
   }

   public void setAlpha(float alpha) {
      ConfigStorage.markDirty();
      this.alpha = ColorUtil.clamp01(alpha);
   }
}
