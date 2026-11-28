package dev.voltage.modules.impl.misc;

import dev.voltage.gui.AnimeScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.utils.client.AnimePlayer;
import net.minecraft.client.Minecraft;

/**
 * Anime — просмотр аниме с русской озвучкой прямо в игре.
 * <p>
 * Источник — AniLibria (открытое API, без регистрации): поиск релизов,
 * список серий и HLS-стрим. Декодирует системный FFmpeg, поэтому картинка
 * идёт в родном fps без потери цвета.
 */
public final class Anime extends Module {
   public static Anime INSTANCE;

   private final BindSetting openKey = this.setting(new BindSetting("Кнопка меню", "Основное", -1));
   private final ActionSetting openMenu = this.setting(new ActionSetting("Открыть плеер", "Основное", this::openScreen));
   private final ModeSetting quality = this.setting(new ModeSetting("Качество", "Основное", "720p", "480p", "720p", "1080p"));

   public Anime() {
      super("Anime", "Аниме с русской озвучкой: поиск и просмотр в игре", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   public void openScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null) {
         mc.gui.setScreen(new AnimeScreen());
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
      String mode = this.quality.get();
      AnimePlayer.INSTANCE.setMaxHeight("1080p".equals(mode) ? 1080 : ("720p".equals(mode) ? 720 : 480));
   }

   @Override
   protected void onDisable() {
      AnimePlayer.INSTANCE.stop();
      super.onDisable();
   }
}
