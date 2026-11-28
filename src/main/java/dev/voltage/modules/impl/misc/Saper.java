package dev.voltage.modules.impl.misc;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.SaperScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;

public final class Saper extends Module {
   public static Saper INSTANCE;

   public Saper() {
      super("Saper", "Открывает классический Сапёр отдельным окном.", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();

      try {
         if (ClientCore.INSTANCE.configStorage().isLoading()) {
            return;
         }
      } catch (Throwable var3) {
      }

      if (mc.gui != null && !(mc.gui.screen() instanceof SaperScreen)) {
         mc.gui.setScreen(new SaperScreen(this));
      }
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null && mc.gui.screen() instanceof SaperScreen) {
         mc.gui.setScreen(null);
      }
   }
}
