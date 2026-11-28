package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import net.minecraft.client.Minecraft;

public class NoSlow extends Module {
   public static NoSlow INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Мод", "Основное", "Vanilla", "Vanilla", "Grim"));

   public NoSlow() {
      super("NoSlow", "Убирает замедление при еде, зельях и блоке щитом", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;
   }

   public boolean shouldRemoveItemUseSlow() {
      if (!this.isEnabled()) {
         return false;
      } else if (this.mode.is("Grim")) {
         Minecraft mc = Minecraft.getInstance();
         return mc.player != null && (mc.player.tickCount & 1) == 0;
      } else {
         return true;
      }
   }

   public boolean shouldAllowSprintWhileUsing() {
      return this.isEnabled() && !this.mode.is("Grim");
   }
}
