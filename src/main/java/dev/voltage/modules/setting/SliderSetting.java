package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

public final class SliderSetting extends Setting<Double> {
   private final double min;
   private final double max;
   private final double step;
   private double value;

   public SliderSetting(String name, String section, double value, double min, double max, double step) {
      super(name, section);
      this.min = min;
      this.max = max;
      this.step = step;
      this.set(value);
   }

   public Double get() {
      return this.value;
   }

   public void set(double value) {
      ConfigStorage.markDirty();
      double clamped = Math.max(this.min, Math.min(this.max, value));
      double stepped = Math.round(clamped / this.step + 1.0E-9) * this.step;
      this.value = Math.max(this.min, Math.min(this.max, stepped));
   }

   public double min() {
      return this.min;
   }

   public double max() {
      return this.max;
   }

   public double fraction() {
      return (this.value - this.min) / (this.max - this.min);
   }

   public void setFromFraction(double fraction) {
      ConfigStorage.markDirty();
      this.set(this.min + (this.max - this.min) * Math.max(0.0, Math.min(1.0, fraction)));
   }

   public void snap() {
      this.set(this.value);
   }
}
