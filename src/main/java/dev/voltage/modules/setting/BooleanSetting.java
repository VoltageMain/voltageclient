package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

public final class BooleanSetting extends Setting<Boolean> {
   private boolean value;

   public BooleanSetting(String name, String section, boolean value) {
      super(name, section);
      this.value = value;
   }

   public Boolean get() {
      return this.value;
   }

   public void set(boolean value) {
      this.value = value;
      ConfigStorage.markDirty();
   }

   public void toggle() {
      this.value = !this.value;
      ConfigStorage.markDirty();
   }
}
