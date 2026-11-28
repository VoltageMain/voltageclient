package dev.voltage.gui;

import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.MusicStreamer;
import dev.voltage.utils.client.SoundCloud;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Меню музыки в стиле AutoBuy: источник, поиск, список треков, плеер. */
public final class MusicScreen extends Screen {
   private static final float WINDOW_W = 600.0F;
   private static final float WINDOW_H = 360.0F;
   private static final float WINDOW_RADIUS = 13.0F;
   private static final float LEFT_W = 300.0F;
   private static final float ROW_H = 28.0F;
   private static final float ROW_GAP = 2.0F;
   private static final int VISIBLE_ROWS = 8;

   private final Animation openAnim = new Animation(0.0F);
   private final MusicStreamer player = MusicStreamer.INSTANCE;

   private String query = "";
   private boolean editing;
   private float scrollY;
   private float targetScrollY;
   private int hoveredRow = -1;
   private int hoveredSource = -1;
   private boolean hoveredSearch;
   private boolean hoveredPlay;
   private boolean hoveredPrev;
   private boolean hoveredNext;
   private boolean hoveredVolume;
   private boolean draggingVolume;

   public MusicScreen() {
      super(Component.literal("Music"));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean isInGameUi() {
      return true;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      float progress = Easing.clamp01(Easing.outCubic(this.openAnim.update(1.0F, 12.0F)));
      float winX = (this.width - WINDOW_W) * 0.5F;
      float winY = (this.height - WINDOW_H) * 0.5F;
      renderer.glassShadow(winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, 16.0F, ColorUtil.multiplyAlpha(Theme.PANEL_SHADOW, progress));
      renderer.blurRect(false, winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, 10.0F, ColorUtil.multiplyAlpha(Theme.WINDOW, progress));
      renderer.rounded(winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress));
      this.renderHeader(renderer, winX, winY, progress);
      renderer.rect(winX + 12.0F, winY + 34.0F, WINDOW_W - 24.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      renderer.rect(winX + 14.0F + LEFT_W + 8.0F, winY + 42.0F, 1.0F, WINDOW_H - 58.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      this.renderSearchAndList(renderer, winX, winY, mouseX, mouseY, progress);
      this.renderPlayer(renderer, winX, winY, mouseX, mouseY, progress);
   }

   private void renderHeader(Renderer2D renderer, float winX, float winY, float progress) {
      float headerY = winY + 8.0F;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, "voltage", winX + 16.0F, headerY + 9.0F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
      float titleW = Fonts.MEDIUM.width("voltage", 9.5F);
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, "music", winX + 16.0F + titleW + 6.0F, headerY + 9.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      String tag = this.player.source().label();
      float tagW = Fonts.REGULAR.width(tag, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, tag, winX + WINDOW_W - tagW - 16.0F, headerY + 9.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      renderer.circle(winX + WINDOW_W - tagW - 24.0F, headerY + 9.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
   }

   private void renderSearchAndList(Renderer2D renderer, float winX, float winY, int mouseX, int mouseY, float progress) {
      float x = winX + 14.0F;
      float sourceY = winY + 42.0F;
      float sourceH = 17.0F;
      float pillX = x;
      this.hoveredSource = -1;
      MusicStreamer.Source[] sources = MusicStreamer.Source.values();

      for (int i = 0; i < sources.length; i++) {
         MusicStreamer.Source source = sources[i];
         String label = source.label();
         float pillW = Fonts.MEDIUM.width(label, 7.5F) + 16.0F;
         boolean selected = this.player.source() == source;
         boolean hovered = this.inside(mouseX, mouseY, pillX, sourceY, pillW, sourceH);
         if (hovered) {
            this.hoveredSource = i;
         }

         int bg = selected ? Theme.ACCENT_SOFT_STRONG : (hovered ? Theme.ROW_HOVER : Theme.FIELD);
         renderer.rounded(pillX, sourceY, pillW, sourceH, 4.0F, ColorUtil.multiplyAlpha(bg, progress));
         int color = selected ? Theme.ACCENT : (hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, label, pillX + 8.0F, sourceY, sourceH, 7.5F, ColorUtil.multiplyAlpha(color, progress));
         pillX += pillW + 5.0F;
      }

      FontAlign.drawInBox(Fonts.REGULAR, renderer, "или ссылка", pillX + 4.0F, sourceY, sourceH, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

      float searchY = sourceY + sourceH + 7.0F;
      float searchH = 22.0F;
      this.hoveredSearch = this.inside(mouseX, mouseY, x, searchY, LEFT_W, searchH);
      int searchBg = this.editing ? Theme.ACCENT_SOFT_STRONG : (this.hoveredSearch ? Theme.ROW_HOVER : Theme.FIELD);
      renderer.rounded(x, searchY, LEFT_W, searchH, 5.0F, ColorUtil.multiplyAlpha(searchBg, progress));
      String display = this.query.isEmpty() && !this.editing ? "Название трека или ссылка..." : this.query + (this.editing ? "_" : "");
      int color = this.query.isEmpty() && !this.editing ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY;
      FontAlign.drawInBox(Fonts.REGULAR, renderer, display, x + 8.0F, searchY, searchH, 8.0F, ColorUtil.multiplyAlpha(color, progress));
      String enter = "Enter";
      float enterW = Fonts.REGULAR.width(enter, 7.0F) + 10.0F;
      renderer.rounded(x + LEFT_W - enterW - 5.0F, searchY + 4.0F, enterW, searchH - 8.0F, 3.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      FontAlign.drawInBox(
         Fonts.REGULAR, renderer, enter, x + LEFT_W - enterW - 5.0F, searchY + 4.0F, searchH - 8.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );

      float listY = searchY + searchH + 8.0F;
      float listH = winY + WINDOW_H - 16.0F - listY;
      List<SoundCloud.Track> results = this.player.results();
      this.scrollY = this.scrollY + (this.targetScrollY - this.scrollY) * 0.35F;
      this.hoveredRow = -1;
      renderer.pushScissor((int)x, (int)listY, (int)LEFT_W, (int)listH);

      if (results.isEmpty()) {
         String empty = this.player.status();
         float emptyW = Fonts.REGULAR.width(empty, 8.0F);
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, empty, x + (LEFT_W - emptyW) * 0.5F, listY + 34.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      }

      int currentIndex = this.player.currentIndex();

      for (int i = 0; i < results.size(); i++) {
         float rowY = listY + i * (ROW_H + ROW_GAP) - this.scrollY;
         if (rowY + ROW_H < listY - 4.0F || rowY > listY + listH + 4.0F) {
            continue;
         }

         boolean hovered = this.inside(mouseX, mouseY, x, rowY, LEFT_W, ROW_H) && mouseY >= listY && mouseY <= listY + listH;
         if (hovered) {
            this.hoveredRow = i;
         }

         SoundCloud.Track track = results.get(i);
         boolean isCurrent = i == currentIndex;
         int rowBg = isCurrent
            ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress)
            : (hovered ? ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress) : ColorUtil.rgba(255, 255, 255, 8));
         renderer.rounded(x, rowY, LEFT_W, ROW_H, 5.0F, rowBg);
         if (isCurrent) {
            renderer.rect(x, rowY + 6.0F, 2.0F, ROW_H - 12.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
         }

         this.drawArtwork(renderer, track, x + 6.0F, rowY + 4.0F, 20.0F, progress);
         String duration = this.formatTime(track.seconds());
         float durW = Fonts.REGULAR.width(duration, 7.0F);
         float textX = x + 32.0F;
         float textW = LEFT_W - (textX - x) - durW - 14.0F;
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, duration, x + LEFT_W - durW - 8.0F, rowY + ROW_H * 0.5F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         String title = this.fit(Fonts.MEDIUM, track.title(), 8.0F, textW);
         String artist = this.fit(Fonts.REGULAR, track.artist(), 7.0F, textW);
         int titleColor = isCurrent ? Theme.ACCENT : Theme.TEXT_PRIMARY;
         FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, textX, rowY + 10.0F, 8.0F, ColorUtil.multiplyAlpha(titleColor, progress));
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, artist, textX, rowY + 19.5F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      }

      renderer.popScissor();
   }

   private void renderPlayer(Renderer2D renderer, float winX, float winY, int mouseX, int mouseY, float progress) {
      float x = winX + 14.0F + LEFT_W + 16.0F;
      float w = winX + WINDOW_W - 14.0F - x;
      float cardY = winY + 42.0F;
      renderer.rounded(x, cardY, w, 122.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD, progress));
      renderer.rounded(x, cardY, w, 122.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD_BORDER, progress));
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, "СЕЙЧАС ИГРАЕТ", x + 10.0F, cardY + 12.0F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

      SoundCloud.Track track = this.player.current();
      float artSize = 60.0F;
      float artX = x + 10.0F;
      float artY = cardY + 22.0F;
      this.drawArtwork(renderer, track, artX, artY, artSize, progress);

      float textX = artX + artSize + 10.0F;
      float textW = x + w - 10.0F - textX;
      String title = track == null ? "Ничего не играет" : this.fit(Fonts.MEDIUM, track.title(), 9.0F, textW);
      String artist = track == null ? "" : this.fit(Fonts.REGULAR, track.artist(), 7.5F, textW);
      int titleColor = track == null ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, textX, cardY + 32.0F, 9.0F, ColorUtil.multiplyAlpha(titleColor, progress));
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, artist, textX, cardY + 46.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      String kind = track == null || track.streams().isEmpty() ? "" : track.streams().get(0).preset();
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, kind, textX, cardY + 60.0F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

      double duration = Math.max(1.0, this.player.durationSeconds());
      double position = Math.min(duration, Math.max(0.0, this.player.positionSeconds()));
      float barX = x + 10.0F;
      float barW = w - 20.0F;
      float barY = cardY + 92.0F;
      renderer.rounded(barX, barY, barW, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      float filled = (float)(barW * (position / duration));
      if (filled > 1.0F) {
         renderer.rounded(barX, barY, filled, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
         renderer.circle(barX + filled, barY + 2.0F, 3.0F, ColorUtil.multiplyAlpha(-1, progress));
      }

      String pos = this.formatTime((int)position);
      String dur = this.formatTime((int)duration);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, pos, barX, cardY + 104.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, dur, barX + barW - Fonts.REGULAR.width(dur, 7.0F), cardY + 104.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

      float rowY = cardY + 136.0F;
      float btnH = 28.0F;
      float prevW = 40.0F;
      float playW = 84.0F;
      float nextW = 40.0F;
      float gap = 8.0F;
      float totalW = prevW + playW + nextW + gap * 2.0F;
      float bx = x + (w - totalW) * 0.5F;
      this.hoveredPrev = this.inside(mouseX, mouseY, bx, rowY, prevW, btnH);
      this.drawButton(renderer, bx, rowY, prevW, btnH, "<<", this.hoveredPrev, false, progress);
      bx += prevW + gap;
      this.hoveredPlay = this.inside(mouseX, mouseY, bx, rowY, playW, btnH);
      boolean playing = this.player.isActive() && !this.player.isPaused();
      this.drawButton(renderer, bx, rowY, playW, btnH, playing ? "II" : ">", this.hoveredPlay, true, progress);
      bx += playW + gap;
      this.hoveredNext = this.inside(mouseX, mouseY, bx, rowY, nextW, btnH);
      this.drawButton(renderer, bx, rowY, nextW, btnH, ">>", this.hoveredNext, false, progress);

      float volY = rowY + btnH + 18.0F;
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Громкость", x + 10.0F, volY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
      String volText = (int)(this.player.volume() * 100.0F) + "%";
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, volText, x + w - 10.0F - Fonts.REGULAR.width(volText, 7.0F), volY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      float trackY = volY + 12.0F;
      float trackW = w - 20.0F;
      this.hoveredVolume = this.inside(mouseX, mouseY, x + 10.0F, trackY - 6.0F, trackW, 12.0F);
      renderer.rounded(x + 10.0F, trackY, trackW, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      float volFilled = trackW * this.player.volume();
      if (volFilled > 1.0F) {
         renderer.rounded(x + 10.0F, trackY, volFilled, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
      }

      renderer.circle(x + 10.0F + volFilled, trackY + 2.0F, 3.5F, ColorUtil.multiplyAlpha(-1, progress));

      float statusY = trackY + 26.0F;
      String status = this.player.status();
      String error = this.player.error();
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, this.fit(Fonts.REGULAR, status, 7.5F, w - 20.0F), x + 10.0F, statusY, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
      if (error != null && !error.isBlank()) {
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, this.fit(Fonts.REGULAR, error, 7.0F, w - 20.0F), x + 10.0F, statusY + 12.0F, 7.0F, ColorUtil.multiplyAlpha(-495247, progress)
         );
      }

      String hint = "ЛКМ по треку — играть · Enter — поиск";
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, hint, x + 10.0F, winY + WINDOW_H - 20.0F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
   }

   /** Обложка: квадратный кроп из картинки трека. */
   private void drawArtwork(Renderer2D renderer, SoundCloud.Track track, float x, float y, float size, float progress) {
      String url = track == null ? null : track.artwork();
      if (url != null && url.contains("-t500x500")) {
         url = url.replace("-t500x500", size <= 24.0F ? "-t67x67" : (size <= 72.0F ? "-t200x200" : "-t500x500"));
      }

      TextureCache.TextureHandle texture = TextureCache.remote(url);
      renderer.rounded(x, y, size, size, 4.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      if (texture == null) {
         renderer.circle(x + size * 0.5F, y + size * 0.5F, size * 0.16F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress));
         renderer.circle(x + size * 0.5F, y + size * 0.5F, size * 0.08F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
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

      renderer.imageRegion(texture, x, y, size, size, u0, v0, u1, v1, ColorUtil.multiplyAlpha(-1, progress));
   }

   private void drawButton(Renderer2D renderer, float x, float y, float w, float h, String label, boolean hovered, boolean primary, float progress) {
      int bg = primary
         ? ColorUtil.multiplyAlpha(hovered ? Theme.ACCENT : Theme.ACCENT_SOFT_STRONG, progress)
         : ColorUtil.multiplyAlpha(hovered ? Theme.ROW_HOVER : Theme.FIELD, progress);
      renderer.rounded(x, y, w, h, 5.0F, bg);
      int color = primary && hovered ? -16777216 : (hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
      float textW = Fonts.MEDIUM.width(label, 9.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, label, x + (w - textW) * 0.5F, y + h * 0.5F, 9.0F, ColorUtil.multiplyAlpha(color, progress));
   }

   private boolean inside(double mouseX, double mouseY, float x, float y, float w, float h) {
      return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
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

   private void updateVolumeFromMouse(double mouseX) {
      float winX = (this.width - WINDOW_W) * 0.5F;
      float x = winX + 14.0F + LEFT_W + 16.0F;
      float w = winX + WINDOW_W - 14.0F - x;
      float trackW = w - 20.0F;
      float value = (float)((mouseX - x - 10.0F) / trackW);
      this.player.setVolume(Math.max(0.0F, Math.min(1.0F, value)));
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();
      float winX = (this.width - WINDOW_W) * 0.5F;
      float winY = (this.height - WINDOW_H) * 0.5F;

      if (button == 0 && !this.inside(mx, my, winX, winY, WINDOW_W, WINDOW_H)) {
         this.onClose();
         return true;
      }

      if (this.hoveredSource != -1 && button == 0) {
         this.player.setSource(MusicStreamer.Source.values()[this.hoveredSource]);
         return true;
      }

      if (this.hoveredSearch && button == 0) {
         this.editing = true;
         return true;
      }

      this.editing = false;

      if (this.hoveredRow != -1 && button == 0) {
         this.player.playIndex(this.hoveredRow);
         return true;
      }

      if (button == 0) {
         if (this.hoveredPrev) {
            this.player.previous();
            return true;
         }

         if (this.hoveredPlay) {
            if (this.player.isActive() || this.player.isPaused()) {
               this.player.togglePause();
            } else if (this.player.current() != null) {
               this.player.playIndex(this.player.currentIndex());
            } else if (!this.player.results().isEmpty()) {
               this.player.playIndex(0);
            }

            return true;
         }

         if (this.hoveredNext) {
            this.player.next();
            return true;
         }

         if (this.hoveredVolume) {
            this.draggingVolume = true;
            this.updateVolumeFromMouse(mx);
            return true;
         }
      }

      return super.mouseClicked(event, doubleClick);
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (this.draggingVolume) {
         this.updateVolumeFromMouse(event.x());
         return true;
      }

      return super.mouseDragged(event, dragX, dragY);
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      this.draggingVolume = false;
      return super.mouseReleased(event);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      int size = this.player.results().size();
      float maxScroll = Math.max(0.0F, size * (ROW_H + ROW_GAP) - VISIBLE_ROWS * (ROW_H + ROW_GAP));
      this.targetScrollY = (float)Math.max(0.0, Math.min(maxScroll, this.targetScrollY - verticalAmount * 28.0));
      return true;
   }

   public boolean charTyped(CharacterEvent event) {
      char c = (char)event.codepoint();
      if (this.editing && !Character.isISOControl(c)) {
         this.query = this.query + c;
         return true;
      }

      return super.charTyped(event);
   }

   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      if (key == 256) {
         if (this.editing) {
            this.editing = false;
            return true;
         }

         this.onClose();
         return true;
      }

      if ((key == 257 || key == 335) && this.editing) {
         this.editing = false;
         this.player.searchAsync(this.query);
         return true;
      }

      if (key == 259 && this.editing && !this.query.isEmpty()) {
         this.query = this.query.substring(0, this.query.length() - 1);
         return true;
      }

      return super.keyPressed(event);
   }
}
