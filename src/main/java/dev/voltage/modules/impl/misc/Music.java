package dev.voltage.modules.impl.misc;

import dev.voltage.gui.MusicScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.utils.client.MusicStreamer;
import net.minecraft.client.Minecraft;

/**
 * Music — музыка внутри игры.
 * <p>
 * Открывает отдельное меню (в стиле AutoBuy): поиск треков в SoundCloud,
 * список результатов и плеер. Играется полный трек, а не 30-секундное превью.
 */
public final class Music extends Module {
   public static Music INSTANCE;

   private final BindSetting openKey = this.setting(new BindSetting("Кнопка меню", "Основное", -1));
   private final ActionSetting openMenu = this.setting(new ActionSetting("Открыть меню", "Основное", this::openScreen));
   private final BooleanSetting autoNext = this.setting(new BooleanSetting("Авто-следующий", "Основное", true));

   public Music() {
      super("Music", "Музыка: поиск треков в SoundCloud и стриминг в игре", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   public void openScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null) {
         mc.gui.setScreen(new MusicScreen());
      }
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key != -1 && key == this.openKey.get() && mc.player != null && mc.level != null && mc.gui.screen() == null) {
         this.openScreen();
      }
   }

   @Override
   public void onClientTick() {
      MusicStreamer.INSTANCE.setAutoNext(this.autoNext.get());
   }

   @Override
   protected void onDisable() {
      MusicStreamer.INSTANCE.stop();
      super.onDisable();
   }
}
