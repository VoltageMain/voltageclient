package dev.voltage.gui.theme;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.render.color.ColorUtil;

public final class Theme {
   public static final int BACKDROP = ColorUtil.rgba(4, 4, 6, 124);
   public static final int WINDOW = ColorUtil.rgba(7, 7, 7, 185);
   public static final int WINDOW_BORDER = ColorUtil.rgba(255, 255, 255, 12);
   public static final int SIDEBAR = ColorUtil.rgba(7, 7, 7, 185);
   public static final int CARD = ColorUtil.rgba(7, 7, 7, 185);
   public static final int CARD_HOVER = ColorUtil.rgba(14, 14, 14, 195);
   public static final int CARD_BORDER = ColorUtil.rgba(255, 255, 255, 8);
   public static final int DIVIDER = ColorUtil.rgba(255, 255, 255, 18);
   public static final int FIELD = ColorUtil.rgba(8, 9, 10, 178);
   public static final int FIELD_BORDER = ColorUtil.rgba(255, 255, 255, 9);
   public static final int TEXT_PRIMARY = ColorUtil.rgba(238, 239, 242, 255);
   public static final int TEXT_SECONDARY = ColorUtil.rgba(192, 194, 201, 255);
   public static final int TEXT_MUTED = ColorUtil.rgba(117, 120, 130, 255);
   public static int SECTION = ColorUtil.rgba(255, 132, 122, 255);
   public static int ACCENT = ColorUtil.rgba(255, 132, 122, 255);
   public static int ACCENT_DARK = ColorUtil.rgba(126, 58, 56, 255);
   public static int ACCENT_SOFT = ColorUtil.rgba(255, 132, 122, 38);
   public static int ACCENT_SOFT_STRONG = ColorUtil.rgba(255, 132, 122, 62);
   public static int TOGGLE_ON = ColorUtil.rgba(255, 132, 122, 255);
   public static int GRADIENT_START = ColorUtil.rgba(255, 103, 108, 255);
   public static int GRADIENT_END = ColorUtil.rgba(255, 173, 134, 255);
   public static final int TOGGLE_OFF = ColorUtil.rgba(100, 100, 108, 255);
   public static final int TOGGLE_KNOB = ColorUtil.rgba(255, 255, 255, 255);
   public static final int TOGGLE_KNOB_SHADOW = ColorUtil.rgba(0, 0, 0, 40);
   public static final int ROW_HOVER = ColorUtil.rgba(255, 255, 255, 10);
   public static final int CHIP = ColorUtil.rgba(255, 255, 255, 8);
   public static final int CHIP_BORDER = ColorUtil.rgba(255, 255, 255, 12);
   public static final int PANEL_SHADOW = ColorUtil.rgba(0, 0, 0, 92);
   public static Theme.ThemePreset currentTheme = Theme.ThemePreset.SUNSET;

   public static void applyTheme(Theme.ThemePreset preset) {
      applyTheme(preset, true);
   }

   public static void applyTheme(Theme.ThemePreset preset, boolean syncModuleColors) {
      currentTheme = preset;
      applyAccent(preset.accent);
      GRADIENT_START = preset.gradientStart;
      GRADIENT_END = preset.gradientEnd;
      if (syncModuleColors) {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            for (Setting<?> setting : module.settings()) {
               if (setting instanceof ColorSetting colorSetting) {
                  colorSetting.set(preset.accent);
               }
            }
         }
      }
   }

   public static void applyAccent(int color) {
      int accent = ColorUtil.withAlpha(color, 255);
      SECTION = accent;
      ACCENT = accent;
      ACCENT_DARK = ColorUtil.darken(accent, 0.52F);
      ACCENT_SOFT = ColorUtil.withAlpha(accent, 38);
      ACCENT_SOFT_STRONG = ColorUtil.withAlpha(accent, 62);
      TOGGLE_ON = accent;
   }

   private Theme() {
   }

   public enum ThemePreset {
      EMERALD(
         "Emerald",
         ColorUtil.rgba(46, 204, 113, 255),
         ColorUtil.rgba(39, 174, 96, 255),
         ColorUtil.rgba(46, 204, 113, 38),
         ColorUtil.rgba(46, 204, 113, 62),
         ColorUtil.rgba(46, 204, 113, 255),
         ColorUtil.rgba(39, 174, 96, 255)
      ),
      VIOLET(
         "Violet",
         ColorUtil.rgba(155, 89, 182, 255),
         ColorUtil.rgba(142, 68, 173, 255),
         ColorUtil.rgba(155, 89, 182, 38),
         ColorUtil.rgba(155, 89, 182, 62),
         ColorUtil.rgba(155, 89, 182, 255),
         ColorUtil.rgba(142, 68, 173, 255)
      ),
      SUNSET(
         "Sunset",
         ColorUtil.rgba(255, 132, 122, 255),
         ColorUtil.rgba(126, 58, 56, 255),
         ColorUtil.rgba(255, 132, 122, 38),
         ColorUtil.rgba(255, 132, 122, 62),
         ColorUtil.rgba(255, 103, 108, 255),
         ColorUtil.rgba(255, 173, 134, 255)
      ),
      BLUE(
         "Blue",
         ColorUtil.rgba(52, 152, 219, 255),
         ColorUtil.rgba(41, 128, 185, 255),
         ColorUtil.rgba(52, 152, 219, 38),
         ColorUtil.rgba(52, 152, 219, 62),
         ColorUtil.rgba(52, 152, 219, 255),
         ColorUtil.rgba(41, 128, 185, 255)
      ),
      TEAL(
         "Teal",
         ColorUtil.rgba(26, 188, 156, 255),
         ColorUtil.rgba(22, 160, 133, 255),
         ColorUtil.rgba(26, 188, 156, 38),
         ColorUtil.rgba(26, 188, 156, 62),
         ColorUtil.rgba(26, 188, 156, 255),
         ColorUtil.rgba(22, 160, 133, 255)
      ),
      PINK(
         "Pink",
         ColorUtil.rgba(233, 30, 99, 255),
         ColorUtil.rgba(194, 24, 91, 255),
         ColorUtil.rgba(233, 30, 99, 38),
         ColorUtil.rgba(233, 30, 99, 62),
         ColorUtil.rgba(233, 30, 99, 255),
         ColorUtil.rgba(194, 24, 91, 255)
      ),
      INDIGO(
         "Indigo",
         ColorUtil.rgba(63, 81, 181, 255),
         ColorUtil.rgba(48, 63, 159, 255),
         ColorUtil.rgba(63, 81, 181, 38),
         ColorUtil.rgba(63, 81, 181, 62),
         ColorUtil.rgba(63, 81, 181, 255),
         ColorUtil.rgba(48, 63, 159, 255)
      ),
      GOLD(
         "Gold",
         ColorUtil.rgba(241, 196, 15, 255),
         ColorUtil.rgba(212, 172, 13, 255),
         ColorUtil.rgba(241, 196, 15, 38),
         ColorUtil.rgba(241, 196, 15, 62),
         ColorUtil.rgba(241, 196, 15, 255),
         ColorUtil.rgba(212, 172, 13, 255)
      );

      public final String name;
      public final int accent;
      public final int accentDark;
      public final int accentSoft;
      public final int accentSoftStrong;
      public final int gradientStart;
      public final int gradientEnd;

      ThemePreset(String name, int accent, int accentDark, int accentSoft, int accentSoftStrong, int gradientStart, int gradientEnd) {
         this.name = name;
         this.accent = accent;
         this.accentDark = accentDark;
         this.accentSoft = accentSoft;
         this.accentSoftStrong = accentSoftStrong;
         this.gradientStart = gradientStart;
         this.gradientEnd = gradientEnd;
      }
   }
}
