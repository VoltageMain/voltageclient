package dev.voltage.modules;

import dev.voltage.modules.setting.Setting;

public final class BasicModule extends Module {
   public BasicModule(String name, String description, Category category, String group, Setting<?>... settings) {
      super(name, description, category, group);

      for (Setting<?> setting : settings) {
         this.setting(setting);
      }
   }
}
