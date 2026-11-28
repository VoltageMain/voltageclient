package dev.voltage.modules.impl.misc;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.AimTrainerScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;

/**
 * Aim Trainer — тренажёр прицела отдельным окном.
 * <p>
 * Режимы Grid / Flick / Reaction, замер точности и времени реакции,
 * рекорды сохраняются между запусками.
 */
public final class AimTrainer extends Module {
   public static AimTrainer INSTANCE;

   private final SliderSetting duration = this.setting(new SliderSetting("Длительность", "Основное", 30.0, 15.0, 120.0, 5.0));

   public AimTrainer() {
      super("AimTrainer", "Тренажёр прицела: мишени, реакция, рекорды", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   public int durationSeconds() {
      return (int)Math.round(this.duration.get());
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();

      try {
         if (ClientCore.INSTANCE.configStorage().isLoading()) {
            return;
         }
      } catch (Throwable ignored) {
      }

      if (mc.gui != null && !(mc.gui.screen() instanceof AimTrainerScreen)) {
         mc.gui.setScreen(new AimTrainerScreen(this));
      }
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null && mc.gui.screen() instanceof AimTrainerScreen) {
         mc.gui.setScreen(null);
      }
   }
}
