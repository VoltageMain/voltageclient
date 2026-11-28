package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

public final class TextSetting extends Setting<String> {
   private String value;

   public TextSetting(String name, String section, String value) {
      super(name, section);
      this.value = value;
   }

   public String get() {
      return this.value;
   }

   public void set(String value) {
      ConfigStorage.markDirty();
      this.value = value;
   }
}
