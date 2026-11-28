package dev.voltage.modules.impl.render;

import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.MusicStreamer;
import dev.voltage.utils.client.SoundCloud;
import net.minecraft.client.DeltaTracker;

/**
 * HUD-плеер в стиле системного виджета: крупная обложка, название с артистом,
 * строка прогресса с таймингами по краям и ряд иконок управления.
 * <p>
 * Ширина панели фиксирована — длинное название не растягивает элемент, а
 * прокручивается внутри своей области (или обрезается, если прокрутка
 * выключена). Кнопки кликабельны, пока открыт чат: именно там HUD-элементы
 * перетаскиваются, и {@link #handleClick} забирает клик по кнопке раньше, чем
 * начнётся drag.
 */
public final class MusicHud extends Module {
   public static MusicHud INSTANCE;

   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 215);
   private static final float WIDTH = 124.0F;
   private static final float HEIGHT = 50.0F;
   private static final float PAD = 6.0F;
   private static final float PANEL_RADIUS = 10.0F;

   private static final float ART = 22.0F;
   private static final float ART_RADIUS = 6.0F;
   private static final float ART_GAP = 6.0F;

   /** Обе строки центрируются по обложке: её центр — 6 + 22 / 2 = 17. */
   private static final float TITLE_Y = 13.5F;
   private static final float ARTIST_Y = 22.5F;
   private static final float TITLE_SIZE = 7.0F;
   private static final float ARTIST_SIZE = 6.0F;

   /** Центр полосы прогресса. */
   private static final float PROGRESS_Y = 34.0F;
   private static final float PROGRESS_HEIGHT = 2.0F;
   private static final float TIME_SIZE = 5.5F;
   private static final float TIME_LEFT_WIDTH = 16.0F;
   private static final float TIME_RIGHT_WIDTH = 18.0F;

   /** Центр ряда управления. */
   private static final float CONTROLS_Y = 42.5F;
   private static final float CONTROL_CENTER = WIDTH * 0.5F;
   private static final float CONTROL_STEP = 18.0F;
   /** Половина стороны кликабельной области кнопки. */
   private static final float CONTROL_HIT = 8.5F;

   private static final float ICON_SIZE = 14.0F;
   private static final float SIDE_ICON_SIZE = 11.0F;
   /** Оптическая поправка для несимметричных иконок «назад/вперёд». */
   private static final float OPTICAL_SHIFT = 0.7F;

   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Позиция", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Позиция", 120.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   private final BooleanSetting showArtwork = this.setting(new BooleanSetting("Обложка", "Вид", true));
   private final BooleanSetting showProgress = this.setting(new BooleanSetting("Прогресс", "Вид", true));
   private final BooleanSetting showTime = this.setting(new BooleanSetting("Время", "Вид", true));
   private final BooleanSetting showControls = this.setting(new BooleanSetting("Кнопки", "Вид", true));
   private final BooleanSetting scrollTitle = this.setting(new BooleanSetting("Прокрутка названия", "Вид", true));

   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private float currentWidth;
   private float currentHeight;

   public MusicHud() {
      super("MusicHud", "Мини-плеер на экране: трек, прогресс и управление", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public void setX(float x) {
      this.xCoord.set(x);
   }

   public float y() {
      return this.yCoord.get().floatValue();
   }

   public void setY(float y) {
      this.yCoord.set(y);
   }

   public float width() {
      return this.currentWidth;
   }

   public float height() {
      return this.currentHeight;
   }

   public boolean isDragging() {
      return this.dragging;
   }

   public void setDragging(boolean dragging) {
      this.dragging = dragging;
   }

   public float getDragOffsetX() {
      return this.dragOffsetX;
   }

   public void setDragOffsetX(float dragOffsetX) {
      this.dragOffsetX = dragOffsetX;
   }

   public float getDragOffsetY() {
      return this.dragOffsetY;
   }

   public void setDragOffsetY(float dragOffsetY) {
      this.dragOffsetY = dragOffsetY;
   }

   // ============================================================== управление

   /**
    * Клик по кнопкам плеера. Возвращает {@code true}, если клик поглощён, —
    * тогда HUD не начинает перетаскиваться.
    */
   public boolean handleClick(double mouseX, double mouseY) {
      MusicStreamer player = MusicStreamer.INSTANCE;
      if (!this.isEnabled() || this.currentWidth <= 1.0F || player.current() == null) {
         return false;
      }

      if (this.showControls.get()) {
         float cy = this.y() + CONTROLS_Y;
         for (int i = 0; i < 3; i++) {
            float cx = this.controlX(i);
            if (Math.abs(mouseX - cx) <= CONTROL_HIT && Math.abs(mouseY - cy) <= CONTROL_HIT) {
               if (i == 0) {
                  player.previous();
               } else if (i == 1) {
                  player.togglePause();
               } else {
                  player.next();
               }

               return true;
            }
         }
      }

      return false;
   }

   private float controlX(int index) {
      return this.x() + CONTROL_CENTER + (index - 1) * CONTROL_STEP;
   }

   // ================================================================ отрисовка

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      MusicStreamer player = MusicStreamer.INSTANCE;
      SoundCloud.Track track = player.current();
      if (track == null) {
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
         return;
      }

      float x = this.x();
      float y = this.y();
      this.currentWidth = WIDTH;
      this.currentHeight = HEIGHT;
      renderer.glassShadow(x, y, WIDTH, HEIGHT, PANEL_RADIUS, 8.0F, Theme.PANEL_SHADOW);
      renderer.blurRect(false, x, y, WIDTH, HEIGHT, PANEL_RADIUS, 8.0F, PANEL_COLOR);
      renderer.rounded(x, y, WIDTH, HEIGHT, PANEL_RADIUS, Theme.WINDOW_BORDER);

      float artSize = this.showArtwork.get() ? ART : 0.0F;
      float textX = x + PAD + (artSize > 0.0F ? artSize + ART_GAP : 0.0F);
      float textW = x + WIDTH - PAD - textX - SIDE_ICON_SIZE - 3.0F;

      if (artSize > 0.0F) {
         float artY = y + PAD;
         this.drawArtwork(renderer, track, x + PAD, artY, artSize);
         if (player.isPaused()) {
            renderer.rounded(x + PAD, artY, artSize, artSize, ART_RADIUS, ColorUtil.rgba(0, 0, 0, 90));
         }
      }

      this.drawTitle(renderer, track.title(), textX, y + TITLE_Y, textW, TITLE_SIZE, Theme.TEXT_PRIMARY);

      String artist = track.artist() == null ? "" : track.artist();
      String shownArtist = this.fit(Fonts.REGULAR, artist, ARTIST_SIZE, textW);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, shownArtist, textX, y + ARTIST_Y, ARTIST_SIZE, Theme.TEXT_MUTED);

      drawIcon(renderer, "F", x + WIDTH - PAD - 6.0F, y + TITLE_Y - 2.0F, SIDE_ICON_SIZE, Theme.TEXT_MUTED);

      if (this.showProgress.get() || this.showTime.get()) {
         this.drawProgress(renderer, player, x, y);
      }

      if (this.showControls.get()) {
         this.drawControls(renderer, player, x, y);
      }
   }

   private void drawProgress(Renderer2D renderer, MusicStreamer player, float x, float y) {
      double duration = Math.max(1.0, player.durationSeconds());
      double position = Math.min(duration, Math.max(0.0, player.positionSeconds()));
      float cy = y + PROGRESS_Y;

      if (this.showTime.get()) {
         String elapsed = this.formatTime((int)player.positionSeconds());
         String remaining = "-" + this.formatTime((int)player.durationSeconds());
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, elapsed, x + PAD, cy, TIME_SIZE, Theme.TEXT_SECONDARY);
         float remainingW = Fonts.REGULAR.width(remaining, TIME_SIZE);
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, remaining, x + WIDTH - PAD - remainingW, cy, TIME_SIZE, Theme.TEXT_MUTED);
      }

      if (!this.showProgress.get()) {
         return;
      }

      float barX = x + PAD + TIME_LEFT_WIDTH;
      float barW = WIDTH - PAD * 2.0F - TIME_LEFT_WIDTH - TIME_RIGHT_WIDTH;
      float barY = cy - PROGRESS_HEIGHT * 0.5F;
      float radius = PROGRESS_HEIGHT * 0.5F;

      // Только заполнение: дорожку и ползунок не рисуем.
      float filled = (float)(barW * (position / duration));
      if (filled > 0.5F) {
         renderer.rounded(barX, barY, Math.max(PROGRESS_HEIGHT, filled), PROGRESS_HEIGHT, radius, Theme.ACCENT);
      }
   }

   private void drawControls(Renderer2D renderer, MusicStreamer player, float x, float y) {
      float cy = y + CONTROLS_Y;
      boolean paused = player.isPaused();

      for (int i = 0; i < 3; i++) {
         float cx = x + CONTROL_CENTER + (i - 1) * CONTROL_STEP;
         String glyph;
         if (i == 0) {
            glyph = "C";
         } else if (i == 1) {
            glyph = paused ? "A" : "B";
         } else {
            glyph = "D";
         }

         // У «назад» масса смещена вправо, у «вперёд» — влево: правим оптически.
         float shift = i == 0 ? -OPTICAL_SHIFT : (i == 2 ? OPTICAL_SHIFT : 0.0F);
         int color = i == 1 ? Theme.ACCENT : ColorUtil.multiplyAlpha(Theme.ACCENT, 0.72F);
         drawIcon(renderer, glyph, cx + shift, cy, ICON_SIZE, color);
      }

      drawIcon(renderer, "G", x + WIDTH - PAD - 5.0F, cy, SIDE_ICON_SIZE, Theme.TEXT_MUTED);
   }

   /** Иконки плеера — глифы MSDF-шрифта {@code music_icons} (A..G). */
   private static void drawIcon(Renderer2D renderer, String glyph, float cx, float cy, float size, int color) {
      float width = Fonts.MUSIC_ICONS.width(glyph, size);
      FontAlign.drawAtMid(Fonts.MUSIC_ICONS, renderer, glyph, cx - width * 0.5F, cy, size, color);
   }

   /** Название: помещается — рисуем целиком, иначе бегущая строка в своей области. */
   private void drawTitle(Renderer2D renderer, String text, float x, float midY, float maxWidth, float size, int color) {
      String title = text == null ? "" : text;
      float width = Fonts.MEDIUM.width(title, size);
      if (width <= maxWidth) {
         FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, x, midY, size, color);
         return;
      }

      if (!this.scrollTitle.get()) {
         FontAlign.drawAtMid(Fonts.MEDIUM, renderer, this.fit(Fonts.MEDIUM, title, size, maxWidth), x, midY, size, color);
         return;
      }

      float gap = 16.0F;
      float cycle = width + gap;
      double seconds = System.currentTimeMillis() / 1000.0;
      float offset = (float)(seconds * 18.0 % cycle);
      renderer.pushScissor(x, midY - 6.0F, maxWidth, 12.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, x - offset, midY, size, color);
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, x - offset + cycle, midY, size, color);
      renderer.popScissor();
   }

   // ================================================================== обложка

   private void drawArtwork(Renderer2D renderer, SoundCloud.Track track, float x, float y, float size) {
      String url = track.artwork();
      if (url != null && url.contains("-t500x500")) {
         url = url.replace("-t500x500", "-t67x67");
      }

      TextureCache.TextureHandle texture = TextureCache.remote(url);
      renderer.rounded(x, y, size, size, ART_RADIUS, ColorUtil.rgba(255, 255, 255, 14));
      if (texture == null) {
         drawIcon(renderer, "E", x + size * 0.5F, y + size * 0.5F, size * 0.55F, ColorUtil.rgba(255, 255, 255, 40));
         return;
      }

      float u0 = 0.0F;
      float v0 = 0.0F;
      float u1 = 1.0F;
      float v1 = 1.0F;
      if (texture.width() > texture.height()) {
         float crop = texture.height() / (float)texture.width();
         u0 = (1.0F - crop) * 0.5F;
         u1 = 1.0F - u0;
      } else if (texture.height() > texture.width()) {
         float crop = texture.width() / (float)texture.height();
         v0 = (1.0F - crop) * 0.5F;
         v1 = 1.0F - v0;
      }

      renderer.roundedImage(texture, x, y, size, size, u0, v0, u1, v1, ART_RADIUS, -1);
   }

   private String fit(FontRenderer font, String text, float size, float maxWidth) {
      String value = text == null ? "" : text;
      if (font.width(value, size) <= maxWidth) {
         return value;
      }

      while (value.length() > 2 && font.width(value + "..", size) > maxWidth) {
         value = value.substring(0, value.length() - 1);
      }

      return value + "..";
   }

   private String formatTime(int seconds) {
      int safe = Math.max(0, seconds);
      return String.format("%d:%02d", safe / 60, safe % 60);
   }
}
