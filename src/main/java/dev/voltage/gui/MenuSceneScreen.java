package dev.voltage.gui;

import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class MenuSceneScreen extends Screen {
   static final int WHITE = -1447447;
   static final int MUTED = -7171185;
   private final Map<String, Float> motion = new HashMap<>();
   private long opened;
   private long lastFrame;
   protected float dt;
   protected float fade;
   protected float sw;
   protected float sh;
   protected float mx;
   protected float my;

   MenuSceneScreen(String title) {
      super(Component.literal(title));
   }

   protected float uiScale() {
      return Math.max(0.1F, Math.min(this.width / 716.0F, this.height / 403.0F));
   }

   protected void init() {
      this.opened = this.lastFrame = System.nanoTime();
      this.motion.clear();
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor g) {
   }

   public void extractBackground(GuiGraphicsExtractor g, int x, int y, float tick) {
   }

   protected Renderer2D scene(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      long now = System.nanoTime();
      this.dt = Math.min(0.05F, (float)(now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      this.fade = this.appear(0);
      float scale = this.uiScale();
      this.sw = this.width / scale;
      this.sh = this.height / scale;
      this.mx = mouseX / scale;
      this.my = mouseY / scale;
      Renderer2D r = new Renderer2D(g, scale);
      r.image("textures/menu/greenhouse.png", 0.0F, 0.0F, this.sw, this.sh, -1);
      r.horizontalGradient(0.0F, 0.0F, this.sw, this.sh, 0.0F, -1341979389, 335808003);
      r.verticalGradient(0.0F, 0.0F, this.sw, this.sh, 0.0F, 369098752, 1241513984);
      return r;
   }

   protected float appear(int index) {
      float t = ColorUtil.clamp01(((float)(System.nanoTime() - this.opened) / 1000000.0F - index * 42) / 420.0F);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   protected float animate(String key, boolean active) {
      float value = this.motion.getOrDefault(key, 0.0F);
      value += ((active ? 1.0F : 0.0F) - value) * (1.0F - (float)Math.exp(-this.dt * 15.0F));
      this.motion.put(key, value);
      return value;
   }

   protected void button(Renderer2D r, String key, String label, String glyph, MenuSceneScreen.Box box, boolean selected, int index) {
      float a = this.appear(index);
      float hover = this.animate(key, box.hit(this.mx, this.my));
      float offset = (1.0F - a) * 7.0F;
      int fill = ColorUtil.lerp(906495750, 1496001317, hover);
      r.blurRect(box.x, box.y + offset, box.w, box.h, 5.0F, 10.0F, ColorUtil.multiplyAlpha(fill, a));
      if (selected) {
         r.shadow(box.x, box.y + offset, box.w, box.h, 5.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.1F * a));
         r.horizontalGradient(
            box.x,
            box.y + offset,
            box.w,
            box.h,
            5.0F,
            ColorUtil.multiplyAlpha(Theme.ACCENT, a),
            ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.ACCENT, Theme.ACCENT_DARK, 0.25F), a)
         );
      } else {
         r.rounded(box.x, box.y + offset, box.w, box.h, 5.0F, ColorUtil.multiplyAlpha(fill, a * 0.58F));
      }

      int color = selected ? -1447447 : ColorUtil.lerp(-7171185, -1447447, hover);
      float iconSize = 8.0F;
      float iconX = box.x + 12.0F - Fonts.MAIN_MENU_ICONS.width(glyph, iconSize) * 0.5F;
      FontAlign.drawAtMid(Fonts.MAIN_MENU_ICONS, r, glyph, iconX, box.y + offset + box.h * 0.5F, 8.0F, ColorUtil.multiplyAlpha(color, a));
      text(r, label, box.x + 25.0F + hover * 1.25F, box.y + offset + box.h / 2.0F, 8.0F, color, a);
   }

   static void text(Renderer2D r, String text, float x, float mid, float size, int color, float a) {
      FontAlign.drawAtMid(Fonts.REGULAR, r, text, x, mid, size, ColorUtil.multiplyAlpha(color, a));
   }

   static void ttf(Renderer2D r, FontRenderer font, String glyph, float centerX, float centerY, float size, int color, float alpha) {
      float x = centerX - font.width(glyph, size) * 0.5F;
      FontAlign.drawAtMid(font, r, glyph, x, centerY, size, ColorUtil.multiplyAlpha(color, alpha));
   }

   static void svg(Renderer2D r, String name, float centerX, float centerY, float size, int color, float alpha) {
      r.image("textures/menu/icons/" + name + ".svg", centerX - size * 0.5F, centerY - size * 0.5F, size, size, ColorUtil.multiplyAlpha(color, alpha));
   }

   protected record Box(float x, float y, float w, float h) {
      protected Box {
      }

      boolean hit(double px, double py) {
         return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
      }
   }
}
