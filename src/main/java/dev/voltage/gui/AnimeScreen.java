package dev.voltage.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.AniLibria;
import dev.voltage.utils.client.AnimePlayer;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;

/** Аниме-плеер: каталог AniLibria, серии и просмотр прямо в игре. */
public final class AnimeScreen extends Screen {
   private static final float WINDOW_W = 600.0F;
   private static final float WINDOW_H = 360.0F;
   private static final float WINDOW_RADIUS = 13.0F;
   private static final float LEFT_W = 236.0F;
   private static final float ROW_H = 42.0F;
   private static final float ROW_GAP = 3.0F;
   private static final int VISIBLE_ROWS = 6;
   private static final float CHIP_W = 26.0F;

   private final Animation openAnim = new Animation(0.0F);
   private final AnimePlayer player = AnimePlayer.INSTANCE;

   private String query = "";
   private boolean editing;
   private float scrollY;
   private float targetScrollY;
   private int hoveredRow = -1;
   private boolean hoveredSearch;
   private boolean hoveredPlay;
   private boolean hoveredPrev;
   private boolean hoveredNext;
   private boolean hoveredVolume;
   private boolean hoveredBar;
   private int hoveredChip = -1;
   private boolean draggingVolume;
   private boolean draggingBar;
   private boolean fullscreen;
   private boolean hoveredFullscreen;
   private double seekPreview = -1.0;
   private float chipScroll;

   private DynamicTexture videoTexture;
   private long uploadedSeq = -1L;

   public AnimeScreen() {
      super(Component.literal("Anime"));
   }

   @Override
   protected void init() {
      super.init();
      if (this.player.results().isEmpty()) {
         this.player.searchAsync("");
      }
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

   public void onClose() {
      this.player.stop();
      super.onClose();
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      float progress = Easing.clamp01(Easing.outCubic(this.openAnim.update(1.0F, 12.0F)));
      if (this.fullscreen) {
         this.renderFullscreen(renderer, mouseX, mouseY);
         return;
      }

      float winX = (this.width - WINDOW_W) * 0.5F;
      float winY = (this.height - WINDOW_H) * 0.5F;
      renderer.glassShadow(winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, 16.0F, ColorUtil.multiplyAlpha(Theme.PANEL_SHADOW, progress));
      renderer.blurRect(false, winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, 10.0F, ColorUtil.multiplyAlpha(Theme.WINDOW, progress));
      renderer.rounded(winX, winY, WINDOW_W, WINDOW_H, WINDOW_RADIUS, ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress));
      this.renderHeader(renderer, winX, winY, progress);
      renderer.rect(winX + 12.0F, winY + 34.0F, WINDOW_W - 24.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      renderer.rect(winX + 14.0F + LEFT_W + 8.0F, winY + 42.0F, 1.0F, WINDOW_H - 58.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      this.renderCatalog(renderer, winX, winY, mouseX, mouseY, progress);
      this.renderPlayer(renderer, winX, winY, mouseX, mouseY, progress);
   }

   private void renderHeader(Renderer2D renderer, float winX, float winY, float progress) {
      float headerY = winY + 8.0F;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, "voltage", winX + 16.0F, headerY + 9.0F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
      float titleW = Fonts.MEDIUM.width("voltage", 9.5F);
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, "anime", winX + 16.0F + titleW + 6.0F, headerY + 9.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      String quality = this.player.quality();
      String tag = quality == null || quality.isBlank() ? "AniLibria" : "AniLibria · " + quality;
      float tagW = Fonts.REGULAR.width(tag, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, tag, winX + WINDOW_W - tagW - 16.0F, headerY + 9.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      renderer.circle(winX + WINDOW_W - tagW - 24.0F, headerY + 9.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
   }

   private void renderCatalog(Renderer2D renderer, float winX, float winY, int mouseX, int mouseY, float progress) {
      float x = winX + 14.0F;
      float searchY = winY + 42.0F;
      float searchH = 22.0F;
      this.hoveredSearch = this.inside(mouseX, mouseY, x, searchY, LEFT_W, searchH);
      int searchBg = this.editing ? Theme.ACCENT_SOFT_STRONG : (this.hoveredSearch ? Theme.ROW_HOVER : Theme.FIELD);
      renderer.rounded(x, searchY, LEFT_W, searchH, 5.0F, ColorUtil.multiplyAlpha(searchBg, progress));
      String display = this.query.isEmpty() && !this.editing ? "Название аниме..." : this.query + (this.editing ? "_" : "");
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
      List<AniLibria.Release> releases = this.player.results();
      this.scrollY = this.scrollY + (this.targetScrollY - this.scrollY) * 0.35F;
      this.hoveredRow = -1;
      renderer.pushScissor((int)x, (int)listY, (int)LEFT_W, (int)listH);

      if (releases.isEmpty()) {
         String message = this.player.error();
         String empty = this.fit(Fonts.REGULAR, message != null && !message.isBlank() ? message : this.player.status(), 7.5F, LEFT_W);
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, empty, x + LEFT_W * 0.5F, listY + 34.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      }

      int current = this.player.releaseIndex();

      for (int i = 0; i < releases.size(); i++) {
         float rowY = listY + i * (ROW_H + ROW_GAP) - this.scrollY;
         if (rowY + ROW_H < listY - 4.0F || rowY > listY + listH + 4.0F) {
            continue;
         }

         boolean hovered = this.inside(mouseX, mouseY, x, rowY, LEFT_W, ROW_H) && mouseY >= listY && mouseY <= listY + listH;
         if (hovered) {
            this.hoveredRow = i;
         }

         AniLibria.Release release = releases.get(i);
         boolean active = i == current;
         int rowBg = active
            ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress)
            : (hovered ? ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress) : ColorUtil.rgba(255, 255, 255, 8));
         renderer.rounded(x, rowY, LEFT_W, ROW_H, 5.0F, rowBg);
         if (active) {
            renderer.rect(x, rowY + 7.0F, 2.0F, ROW_H - 14.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
         }

         this.drawPoster(renderer, release.poster(), x + 6.0F, rowY + 4.0F, 24.0F, 34.0F, progress);
         String meta = (release.year() > 0 ? release.year() + " · " : "") + (release.episodesTotal() > 0 ? release.episodesTotal() + " сер." : "");
         float textX = x + 36.0F;
         float textW = LEFT_W - (textX - x) - 10.0F;
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            this.fit(Fonts.MEDIUM, release.display(), 8.0F, textW),
            textX,
            rowY + 14.0F,
            8.0F,
            ColorUtil.multiplyAlpha(active ? Theme.ACCENT : Theme.TEXT_PRIMARY, progress)
         );
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, this.fit(Fonts.REGULAR, meta, 7.0F, textW), textX, rowY + 26.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      }

      renderer.popScissor();
   }

   private void renderPlayer(Renderer2D renderer, float winX, float winY, int mouseX, int mouseY, float progress) {
      float x = winX + 14.0F + LEFT_W + 10.0F;
      float w = winX + WINDOW_W - 14.0F - x;
      float videoY = winY + 42.0F;
      float videoH = w * 9.0F / 16.0F;
      renderer.rounded(x, videoY, w, videoH, 6.0F, ColorUtil.multiplyAlpha(ColorUtil.rgba(0, 0, 0, 210), progress));
      this.drawVideoFrame(renderer, x, videoY, w, videoH, progress);

      AniLibria.Release release = this.player.selected();
      float titleY = videoY + videoH + 12.0F;
      String title = release == null ? "Ничего не выбрано" : this.fit(Fonts.MEDIUM, release.display(), 9.0F, w - 90.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, title, x, titleY, 9.0F, ColorUtil.multiplyAlpha(release == null ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY, progress));
      String count = this.player.episodes().isEmpty() ? "" : this.player.episodes().size() + " сер.";
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, count, x + w - Fonts.REGULAR.width(count, 7.0F), titleY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );

      this.renderEpisodes(renderer, x, titleY + 6.0F, w, mouseX, mouseY, progress);

      double duration = Math.max(1.0, this.player.durationSeconds());
      double position = this.seekPreview >= 0.0 ? this.seekPreview : Math.min(duration, Math.max(0.0, this.player.positionSeconds()));
      float barY = titleY + 30.0F;
      this.hoveredBar = this.inside(mouseX, mouseY, x, barY - 5.0F, w, 12.0F);
      renderer.rounded(x, barY, w, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      float filled = (float)(w * (position / duration));
      if (filled > 1.0F) {
         renderer.rounded(x, barY, filled, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
      }

      if (this.hoveredBar || this.draggingBar) {
         renderer.circle(x + filled, barY + 2.0F, 4.0F, ColorUtil.multiplyAlpha(-1, progress));
      }

      String pos = this.formatTime((int)position);
      String dur = this.formatTime((int)duration);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, pos, x, barY + 11.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, dur, x + w - Fonts.REGULAR.width(dur, 7.0F), barY + 11.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));

      float rowY = barY + 21.0F;
      float btnH = 22.0F;
      float prevW = 40.0F;
      float playW = 84.0F;
      float nextW = 40.0F;
      float fsW = 26.0F;
      float gap = 8.0F;
      float totalW = prevW + playW + nextW + fsW + gap * 3.0F;
      float bx = x + (w - totalW) * 0.5F;
      this.hoveredPrev = this.inside(mouseX, mouseY, bx, rowY, prevW, btnH);
      this.drawButton(renderer, bx, rowY, prevW, btnH, "<<", this.hoveredPrev, false, progress);
      bx += prevW + gap;
      this.hoveredPlay = this.inside(mouseX, mouseY, bx, rowY, playW, btnH);
      boolean playing = this.player.state() == AnimePlayer.State.PLAYING;
      String playLabel = this.player.state() == AnimePlayer.State.LOADING ? "..." : (playing ? "II" : ">");
      this.drawButton(renderer, bx, rowY, playW, btnH, playLabel, this.hoveredPlay, true, progress);
      bx += playW + gap;
      this.hoveredNext = this.inside(mouseX, mouseY, bx, rowY, nextW, btnH);
      this.drawButton(renderer, bx, rowY, nextW, btnH, ">>", this.hoveredNext, false, progress);
      bx += nextW + gap;
      this.hoveredFullscreen = this.inside(mouseX, mouseY, bx, rowY, fsW, btnH);
      this.drawButton(renderer, bx, rowY, fsW, btnH, "[]", this.hoveredFullscreen, false, progress);

      float volY = rowY + btnH + 9.0F;
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Громкость", x, volY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
      String volText = (int)(this.player.volume() * 100.0F) + "%";
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, volText, x + w - Fonts.REGULAR.width(volText, 7.0F), volY, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      float trackY = volY + 9.0F;
      this.hoveredVolume = this.inside(mouseX, mouseY, x, trackY - 6.0F, w, 12.0F);
      renderer.rounded(x, trackY, w, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      float volFilled = w * this.player.volume();
      if (volFilled > 1.0F) {
         renderer.rounded(x, trackY, volFilled, 4.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
      }

      renderer.circle(x + volFilled, trackY + 2.0F, 3.5F, ColorUtil.multiplyAlpha(-1, progress));

      String error = this.player.error();
      if (error != null && !error.isBlank()) {
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, this.fit(Fonts.REGULAR, error, 7.0F, w), x, trackY + 12.0F, 7.0F, ColorUtil.multiplyAlpha(-495247, progress));
      } else {
         String status = this.fit(Fonts.REGULAR, this.player.status(), 7.5F, w);
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, status, x, trackY + 12.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
      }
   }

   /** Полноэкранный режим: видео на весь экран, Esc — обратно в окно. */
   private void renderFullscreen(Renderer2D renderer, int mouseX, int mouseY) {
      renderer.rect(0.0F, 0.0F, this.width, this.height, ColorUtil.rgba(0, 0, 0, 255));
      float[] rect = this.fullscreenRect();
      float x = rect[0];
      float y = rect[1];
      float w = rect[2];
      float h = rect[3];
      this.drawVideoFrame(renderer, x, y, w, h, 1.0F);

      double duration = Math.max(1.0, this.player.durationSeconds());
      double position = this.seekPreview >= 0.0 ? this.seekPreview : Math.min(duration, Math.max(0.0, this.player.positionSeconds()));
      float barY = y + h - 26.0F;
      float barX = x + 48.0F;
      float barW = w - 96.0F;
      this.hoveredBar = this.inside(mouseX, mouseY, barX, barY - 5.0F, barW, 12.0F);
      renderer.rounded(barX, barY, barW, 4.0F, 2.0F, ColorUtil.rgba(255, 255, 255, 55));
      float filled = (float)(barW * (position / duration));
      if (filled > 1.0F) {
         renderer.rounded(barX, barY, filled, 4.0F, 2.0F, ColorUtil.multiplyAlpha(-1, 0.86F));
      }

      if (this.hoveredBar || this.draggingBar) {
         renderer.circle(barX + filled, barY + 2.0F, 4.0F, -1);
      }

      String pos = this.formatTime((int)position);
      String dur = this.formatTime((int)duration);
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, pos, barX, barY + 12.0F, 7.5F, ColorUtil.multiplyAlpha(-1, 0.75F));
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, dur, barX + barW - Fonts.REGULAR.width(dur, 7.5F), barY + 12.0F, 7.5F, ColorUtil.multiplyAlpha(-1, 0.75F));
      String hint = "ЛКМ — пауза · F — окно · Esc — выйти";
      FontAlign.drawAtMid(Fonts.REGULAR, renderer, hint, x + w * 0.5F, barY + 12.0F, 7.5F, ColorUtil.multiplyAlpha(-1, 0.43F));
   }

   private float[] fullscreenRect() {
      float scale = Math.min(this.width / 16.0F, this.height / 9.0F);
      float w = 16.0F * scale;
      float h = 9.0F * scale;
      return new float[]{(this.width - w) * 0.5F, (this.height - h) * 0.5F, w, h};
   }

   /** Полоска серий: чипы с номерами, колесо мыши листает. */
   private void renderEpisodes(Renderer2D renderer, float x, float y, float w, int mouseX, int mouseY, float progress) {
      List<AniLibria.Episode> episodes = this.player.episodes();
      this.hoveredChip = -1;
      if (episodes.isEmpty()) {
         return;
      }

      float height = 18.0F;
      renderer.pushScissor((int)x, (int)(y + 4.0F), (int)w, (int)height + 4);
      int current = this.player.episodeIndex();

      for (int i = 0; i < episodes.size(); i++) {
         float chipX = x + i * (CHIP_W + 3.0F) - this.chipScroll;
         if (chipX + CHIP_W < x - 2.0F || chipX > x + w + 2.0F) {
            continue;
         }

         boolean hovered = this.inside(mouseX, mouseY, chipX, y + 4.0F, CHIP_W, height);
         if (hovered) {
            this.hoveredChip = i;
         }

         boolean active = i == current;
         int bg = active
            ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress)
            : (hovered ? ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress));
         renderer.rounded(chipX, y + 4.0F, CHIP_W, height, 4.0F, bg);
         String label = String.valueOf(episodes.get(i).ordinal());
         FontAlign.drawAtMid(
            Fonts.REGULAR,
            renderer,
            label,
            chipX + (CHIP_W - Fonts.REGULAR.width(label, 7.0F)) * 0.5F,
            y + 4.0F + height * 0.5F,
            7.0F,
            ColorUtil.multiplyAlpha(active ? Theme.ACCENT : (hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED), progress)
         );
      }

      renderer.popScissor();
   }

   private void drawVideoFrame(Renderer2D renderer, float x, float y, float w, float h, float progress) {
      long seq = this.player.frameSeq();
      int frameW = this.player.frameWidth();
      int frameH = this.player.frameHeight();
      if (seq != this.uploadedSeq && frameW > 0 && frameH > 0) {
         if (this.videoTexture == null
            || this.videoTexture.getPixels().getWidth() != frameW
            || this.videoTexture.getPixels().getHeight() != frameH) {
            if (this.videoTexture != null) {
               this.videoTexture.close();
            }

            NativeImage created = new NativeImage(NativeImage.Format.RGBA, frameW, frameH, false);
            this.videoTexture = new DynamicTexture(() -> "voltage/anime", created);
         }

         NativeImage image = this.videoTexture.getPixels();
         if (this.player.copyFrame(image.getPixelBytes(), this.uploadedSeq)) {
            this.videoTexture.upload();
            this.uploadedSeq = seq;
         }
      }

      if (this.videoTexture == null) {
         AniLibria.Release release = this.player.selected();
         if (release != null) {
            this.drawPoster(renderer, release.poster(), x + w * 0.5F - 30.0F, y + h * 0.5F - 42.0F, 60.0F, 84.0F, progress);
         }

         return;
      }

      float sourceW = frameW;
      float sourceH = frameH;
      float scale = Math.min(w / sourceW, h / sourceH);
      float drawW = sourceW * scale;
      float drawH = sourceH * scale;
      TextureCache.TextureHandle handle = new TextureCache.TextureHandle(this.videoTexture.getTextureView(), TextureCache.linearSampler(), frameW, frameH);
      renderer.image(handle, x + (w - drawW) * 0.5F, y + (h - drawH) * 0.5F, drawW, drawH, ColorUtil.multiplyAlpha(-1, progress));
   }

   private void drawPoster(Renderer2D renderer, String url, float x, float y, float w, float h, float progress) {
      TextureCache.TextureHandle texture = TextureCache.remote(url);
      renderer.rounded(x, y, w, h, 4.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
      if (texture == null) {
         return;
      }

      float u0 = 0.0F;
      float v0 = 0.0F;
      float u1 = 1.0F;
      float v1 = 1.0F;
      float sourceAspect = texture.width() / (float)texture.height();
      float targetAspect = w / h;
      if (sourceAspect > targetAspect) {
         float crop = targetAspect / sourceAspect;
         u0 = (1.0F - crop) * 0.5F;
         u1 = 1.0F - u0;
      } else if (sourceAspect < targetAspect) {
         float crop = sourceAspect / targetAspect;
         v0 = (1.0F - crop) * 0.5F;
         v1 = 1.0F - v0;
      }

      renderer.imageRegion(texture, x, y, w, h, u0, v0, u1, v1, ColorUtil.multiplyAlpha(-1, progress));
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
      float x = winX + 14.0F + LEFT_W + 10.0F;
      float w = winX + WINDOW_W - 14.0F - x;
      float value = (float)((mouseX - x) / w);
      this.player.setVolume(Math.max(0.0F, Math.min(1.0F, value)));
   }

   private void updateSeekFromMouse(double mouseX) {
      float x;
      float w;
      if (this.fullscreen) {
         float[] rect = this.fullscreenRect();
         x = rect[0] + 48.0F;
         w = rect[2] - 96.0F;
      } else {
         float winX = (this.width - WINDOW_W) * 0.5F;
         x = winX + 14.0F + LEFT_W + 10.0F;
         w = winX + WINDOW_W - 14.0F - x;
      }
      float fraction = Math.max(0.0F, Math.min(1.0F, (float)((mouseX - x) / w)));
      this.seekPreview = fraction * this.player.durationSeconds();
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();
      if (this.fullscreen) {
         if (button != 0) {
            return true;
         }

         float[] rect = this.fullscreenRect();
         float barY = rect[1] + rect[3] - 26.0F;
         if (this.inside(mx, my, rect[0] + 48.0F, barY - 5.0F, rect[2] - 96.0F, 12.0F)) {
            this.draggingBar = true;
            this.updateSeekFromMouse(mx);
            return true;
         }

         if (this.inside(mx, my, rect[0], rect[1], rect[2], rect[3])) {
            if (this.player.isActive()) {
               this.player.togglePause();
            } else if (!this.player.episodes().isEmpty()) {
               this.player.playEpisode(this.player.episodeIndex());
            }

            return true;
         }

         this.fullscreen = false;
         return true;
      }

      float winX = (this.width - WINDOW_W) * 0.5F;
      float winY = (this.height - WINDOW_H) * 0.5F;

      if (button == 0 && !this.inside(mx, my, winX, winY, WINDOW_W, WINDOW_H)) {
         this.onClose();
         return true;
      }

      if (this.hoveredSearch && button == 0) {
         this.editing = true;
         return true;
      }

      this.editing = false;

      if (this.hoveredRow != -1 && button == 0) {
         this.chipScroll = 0.0F;
         this.player.selectRelease(this.hoveredRow);
         return true;
      }

      if (this.hoveredChip != -1 && button == 0) {
         this.player.playEpisode(this.hoveredChip);
         return true;
      }

      if (button == 0) {
         if (this.hoveredPrev) {
            this.player.previousEpisode();
            return true;
         }

         if (this.hoveredPlay) {
            if (this.player.isActive()) {
               this.player.togglePause();
            } else if (!this.player.episodes().isEmpty()) {
               this.player.playEpisode(this.player.episodeIndex());
            }

            return true;
         }

         if (this.hoveredNext) {
            this.player.nextEpisode();
            return true;
         }

         if (this.hoveredFullscreen) {
            this.fullscreen = true;
            return true;
         }

         if (this.hoveredVolume) {
            this.draggingVolume = true;
            this.updateVolumeFromMouse(mx);
            return true;
         }

         if (this.hoveredBar) {
            this.draggingBar = true;
            this.updateSeekFromMouse(mx);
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

      if (this.draggingBar) {
         this.updateSeekFromMouse(event.x());
         return true;
      }

      return super.mouseDragged(event, dragX, dragY);
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      this.draggingVolume = false;
      if (this.draggingBar) {
         this.draggingBar = false;
         if (this.seekPreview >= 0.0) {
            this.player.seek(this.seekPreview);
            this.seekPreview = -1.0;
         }
      }

      return super.mouseReleased(event);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      List<AniLibria.Episode> episodes = this.player.episodes();
      float winX = (this.width - WINDOW_W) * 0.5F;
      float winY = (this.height - WINDOW_H) * 0.5F;
      float x = winX + 14.0F + LEFT_W + 10.0F;
      float w = winX + WINDOW_W - 14.0F - x;
      float titleY = winY + 42.0F + w * 9.0F / 16.0F + 12.0F;

      if (!episodes.isEmpty() && this.inside(mouseX, mouseY, x, titleY + 2.0F, w, 22.0F)) {
         float max = Math.max(0.0F, episodes.size() * (CHIP_W + 3.0F) - w);
         this.chipScroll = (float)Math.max(0.0, Math.min(max, this.chipScroll - verticalAmount * 60.0));
         return true;
      }

      float listY = winY + 42.0F + 22.0F + 8.0F;
      if (this.inside(mouseX, mouseY, winX + 14.0F, listY, LEFT_W, winY + WINDOW_H - 16.0F - listY)) {
         int size = this.player.results().size();
         float maxScroll = Math.max(0.0F, size * (ROW_H + ROW_GAP) - VISIBLE_ROWS * (ROW_H + ROW_GAP));
         this.targetScrollY = (float)Math.max(0.0, Math.min(maxScroll, this.targetScrollY - verticalAmount * 34.0));
         return true;
      }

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
         if (this.fullscreen) {
            this.fullscreen = false;
            return true;
         }

         if (this.editing) {
            this.editing = false;
            return true;
         }

         this.onClose();
         return true;
      }

      if (key == 70 && !this.editing) {
         this.fullscreen = !this.fullscreen;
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
