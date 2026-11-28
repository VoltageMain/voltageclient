package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.modules.KeyNames;

public final class BindSetting extends Setting<Integer> {
   private int key;
   private boolean listening;

   public BindSetting(String name, String section, int key) {
      super(name, section);
      this.key = key;
   }

   public Integer get() {
      return this.key;
   }

   public void set(int key) {
      ConfigStorage.markDirty();
      this.key = key;
   }

   public void clear() {
      this.key = -1;
   }

   public boolean listening() {
      return this.listening;
   }

   public void setListening(boolean listening) {
      this.listening = listening;
   }

   public String label() {
      return this.listening ? "Press key" : KeyNames.of(this.key);
   }
}
