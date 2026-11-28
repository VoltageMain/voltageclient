package dev.voltage.render.font;

import dev.voltage.render.font.msdf.MsdfFont;
import dev.voltage.render.font.msdf.MsdfFontRenderer;
import dev.voltage.render.font.ttf.TtfFontRenderer;

public final class Fonts {
   public static final FontRenderer REGULAR = chain(new MsdfFont("inter_regular"));
   public static final FontRenderer MEDIUM = chain(new MsdfFont("inter_semibold"));
   public static final FontRenderer LOGO = new MsdfFontRenderer(new MsdfFont("logo_voltage"));
   public static final FontRenderer ICON = new MsdfFontRenderer(new MsdfFont("icon"));
   public static final FontRenderer CATEGORY_ICON = new MsdfFontRenderer(new MsdfFont("category_icons"));
   public static final FontRenderer ICON_NEW = new MsdfFontRenderer(new MsdfFont("iconnew"));
   public static final FontRenderer REFERENCE_ICONS = new MsdfFontRenderer(new MsdfFont("reference_icons"));
   public static final FontRenderer REFERENCE_CHEVRONS = new MsdfFontRenderer(new MsdfFont("reference_chevrons"));
   public static final FontRenderer REFERENCE_SIDEBAR = new MsdfFontRenderer(new MsdfFont("reference_sidebar"));
   public static final FontRenderer VOLTAGE_ICONS = new MsdfFontRenderer(new MsdfFont("voltage_icons"));
   public static final FontRenderer POTION_ICON = new MsdfFontRenderer(new MsdfFont("potion_icon"));
   public static final FontRenderer CALENDAR_ICON = new MsdfFontRenderer(new MsdfFont("calendar_icon"));
   public static final FontRenderer SWORD_ICON = new MsdfFontRenderer(new MsdfFont("swords_icon"));
   public static final FontRenderer MSDF = chain(new MsdfFont("sf_regular"));
   public static final FontRenderer EMOJI = new TtfFontRenderer("fonts/ttf/SegoeUISymbol.ttf", "emoji", 32.0F);
   public static final FontRenderer SUISSE = chain(new MsdfFont("suisse"));
   public static final FontRenderer DO = new MsdfFontRenderer(new MsdfFont("do", "icons.ttf"));
   public static final FontRenderer DO2 = new MsdfFontRenderer(new MsdfFont("do", "icons2.ttf"));
   public static final FontRenderer PRISMA_ICON = new MsdfFontRenderer(new MsdfFont("prismabrat"));
   public static final FontRenderer WEXSIDE_MENU_ICONS = new MsdfFontRenderer(new MsdfFont("wexside_menu_icons"));
   public static final FontRenderer MAIN_MENU_ICONS = new MsdfFontRenderer(new MsdfFont("main_menu_icons"));
   public static final FontRenderer SF_SEMIBOLD = chain(new MsdfFont("sfprodisplaysemibold"));
   public static final FontRenderer SF_BOLD = chain(new MsdfFont("sfprodisplaybold"));
   public static final FontRenderer HUD_ICONS = new MsdfFontRenderer(new MsdfFont("hud_icons"));
   public static final FontRenderer MUSIC_ICONS = new MsdfFontRenderer(new MsdfFont("music_icons"));
   public static final FontRenderer HEART_ICON = new MsdfFontRenderer(new MsdfFont("heart_icon"));
   public static final FontRenderer ICON1 = new MsdfFontRenderer(new MsdfFont("icon1"));
   public static final FontRenderer ALT_ICONS = new TtfFontRenderer("fonts/ttf/menu/altmanager.ttf", "altmanager", 32.0F);
   public static final FontRenderer ICON_CLIENT = new TtfFontRenderer("fonts/ttf/menu/iconclient.ttf", "iconclient", 32.0F);
   public static final FontRenderer SVG_ICONS = new TtfFontRenderer("fonts/ttf/menu/menu_svg_icons.ttf", "menu_svg_icons", 32.0F);

   private static MsdfFont[] utf8Fallback() {
      return new MsdfFont[]{new MsdfFont("sf_pro", "sf_pro_display_regular"), new MsdfFont("inter_semibold")};
   }

   private static FontRenderer chain(MsdfFont primary, MsdfFont... extraFallback) {
      MsdfFont[] base = utf8Fallback();
      MsdfFont[] all = new MsdfFont[1 + extraFallback.length + base.length];
      all[0] = primary;
      System.arraycopy(extraFallback, 0, all, 1, extraFallback.length);
      System.arraycopy(base, 0, all, 1 + extraFallback.length, base.length);
      return new MsdfFontRenderer(all);
   }

   private Fonts() {
   }
}
