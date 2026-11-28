package dev.voltage.gui;

import dev.voltage.modules.impl.misc.AimTrainer;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/**
 * Тренажёр прицела: мишени, реакция, точность, рекорды.
 * <p>
 * Три режима — Grid (несколько мишеней сразу), Flick (одна мишень, переброс),
 * Reaction (замер времени реакции). Сессия ограничена по времени, результат
 * и лучший рекорд по каждому режиму сохраняются в voltage/aimtrainer.properties.
 */
public final class AimTrainerScreen extends Screen {
   private static final float WINDOW_W = 660.0F;
   private static final float WINDOW_H = 486.0F;
   private static final float ARENA_X = 14.0F;
   private static final float ARENA_Y = 78.0F;
   private static final float ARENA_W = WINDOW_W - 28.0F;
   private static final float ARENA_H = 338.0F;
   private static final float FOOTER_Y = 428.0F;
   private static final int PANEL_TEXT = ColorUtil.rgba(238, 239, 242, 255);

   private enum Mode {
      GRID("Grid", "мишени", 4, 26.0F),
      FLICK("Flick", "переброс", 1, 30.0F),
      REACTION("Reaction", "реакция", 1, 34.0F);

      final String label;
      final String hint;
      final int alive;
      final float radius;

      Mode(String label, String hint, int alive, float radius) {
         this.label = label;
         this.hint = hint;
         this.alive = alive;
         this.radius = radius;
      }
   }

   private enum State {
      READY,
      RUNNING,
      DONE
   }

   private static final class Target {
      float x;
      float y;
      float radius;
      long born;

      Target(float x, float y, float radius, long born) {
         this.x = x;
         this.y = y;
         this.radius = radius;
         this.born = born;
      }
   }

   private static final class HitFx {
      final float x;
      final float y;
      final float radius;
      final long at;

      HitFx(float x, float y, float radius, long at) {
         this.x = x;
         this.y = y;
         this.radius = radius;
         this.at = at;
      }
   }

   private static Properties records;

   private final AimTrainer module;
   private final Random random = new Random();
   private final List<Target> targets = new ArrayList<>();
   private final List<HitFx> effects = new ArrayList<>();
   private final List<Long> reactions = new ArrayList<>();

   private Mode mode = Mode.GRID;
   private State state = State.READY;
   private int hits;
   private int misses;
   private int combo;
   private int bestCombo;
   private int score;
   private long startedAt;
   private long endsAt;
   private long nextSpawnAt;
   private long finishedAt;
   private boolean newRecord;
   private float flash;
   private int hoveredMode = -1;
   private boolean hoveredButton;
   private boolean hoveredRestart;
   private float windowX;
   private float windowY;
   private float uiScale = 1.0F;

   public AimTrainerScreen(AimTrainer module) {
      super(Component.literal("Aim Trainer"));
      this.module = module;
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
      this.layout();
      float mx = this.localX(mouseX);
      float my = this.localY(mouseY);
      this.update(mx, my);
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      renderer.rect(0.0F, 0.0F, this.width, this.height, ColorUtil.rgba(0, 0, 0, 190));
      Matrix3x2fStack pose = renderer.poseStack();
      pose.pushMatrix();
      pose.translate(this.windowX, this.windowY);
      pose.scale(this.uiScale);
      this.drawWindow(renderer, mx, my);
      pose.popMatrix();
   }

   private void layout() {
      float availableWidth = Math.max(1.0F, this.width - 16.0F);
      float availableHeight = Math.max(1.0F, this.height - 16.0F);
      this.uiScale = Math.min(1.0F, Math.min(availableWidth / WINDOW_W, availableHeight / WINDOW_H));
      this.windowX = (this.width - WINDOW_W * this.uiScale) * 0.5F;
      this.windowY = (this.height - WINDOW_H * this.uiScale) * 0.5F;
   }

   private float localX(double screenX) {
      return (float)((screenX - this.windowX) / this.uiScale);
   }

   private float localY(double screenY) {
      return (float)((screenY - this.windowY) / this.uiScale);
   }

   // ------------------------------------------------------------------ логика

   private void update(float mouseX, float mouseY) {
      long now = System.nanoTime();
      this.hoveredMode = -1;
      for (int i = 0; i < Mode.values().length; i++) {
         if (in(mouseX, mouseY, this.tabX(i), 38.0F, 108.0F, 24.0F)) {
            this.hoveredMode = i;
         }
      }

      this.hoveredButton = in(mouseX, mouseY, this.buttonX(), this.buttonY(), this.buttonW(), 28.0F);
      this.hoveredRestart = this.state == State.DONE && in(mouseX, mouseY, WINDOW_W * 0.5F - 102.0F, ARENA_Y + 210.0F, 96.0F, 28.0F);
      this.flash = Math.max(0.0F, this.flash - 0.06F);

      if (this.state != State.RUNNING) {
         return;
      }

      if (now >= this.endsAt) {
         this.finish(now);
         return;
      }

      if (this.mode == Mode.REACTION) {
         if (this.targets.isEmpty() && now >= this.nextSpawnAt) {
            this.spawn(now);
         }
      } else if (this.targets.size() < this.mode.alive) {
         this.spawn(now);
      }

      this.effects.removeIf(effect -> now - effect.at > 320_000_000L);
   }

   private void start() {
      long now = System.nanoTime();
      this.state = State.RUNNING;
      this.targets.clear();
      this.effects.clear();
      this.reactions.clear();
      this.hits = 0;
      this.misses = 0;
      this.combo = 0;
      this.bestCombo = 0;
      this.score = 0;
      this.flash = 0.0F;
      this.startedAt = now;
      this.endsAt = now + this.module.durationSeconds() * 1_000_000_000L;
      this.nextSpawnAt = now;
      if (this.mode == Mode.REACTION) {
         this.nextSpawnAt = now + 700_000_000L;
      } else {
         for (int i = 0; i < this.mode.alive; i++) {
            this.spawn(now);
         }
      }
   }

   private void finish(long now) {
      this.state = State.DONE;
      this.finishedAt = now;
      this.targets.clear();
      this.score = this.hits * 100 + this.bestCombo * 25;
      this.newRecord = this.score > this.recordScore() && this.score > 0;
      this.saveRecord();
   }

   private void spawn(long now) {
      float radius = this.mode.radius;
      float minX = ARENA_X + radius + 10.0F;
      float maxX = ARENA_X + ARENA_W - radius - 10.0F;
      float minY = ARENA_Y + radius + 18.0F;
      float maxY = ARENA_Y + ARENA_H - radius - 12.0F;
      float x = minX;
      float y = minY;

      for (int attempt = 0; attempt < 24; attempt++) {
         x = minX + this.random.nextFloat() * (maxX - minX);
         y = minY + this.random.nextFloat() * (maxY - minY);
         boolean clear = true;

         for (Target other : this.targets) {
            float dx = other.x - x;
            float dy = other.y - y;
            if (dx * dx + dy * dy < (radius + other.radius + 26.0F) * (radius + other.radius + 26.0F)) {
               clear = false;
               break;
            }
         }

         if (clear) {
            break;
         }
      }

      this.targets.add(new Target(x, y, radius, now));
      if (this.mode == Mode.REACTION) {
         this.nextSpawnAt = Long.MAX_VALUE;
      }
   }

   private void clickArena(float x, float y) {
      long now = System.nanoTime();
      if (this.state != State.RUNNING) {
         return;
      }

      for (int i = 0; i < this.targets.size(); i++) {
         Target target = this.targets.get(i);
         float dx = target.x - x;
         float dy = target.y - y;
         if (dx * dx + dy * dy <= target.radius * target.radius) {
            this.targets.remove(i);
            this.hits++;
            this.combo++;
            this.bestCombo = Math.max(this.bestCombo, this.combo);
            this.effects.add(new HitFx(target.x, target.y, target.radius, now));
            if (this.mode == Mode.REACTION) {
               this.reactions.add((now - target.born) / 1_000_000L);
               this.nextSpawnAt = now + (600L + this.random.nextInt(900)) * 1_000_000L;
            } else {
               this.spawn(now);
            }

            return;
         }
      }

      this.misses++;
      this.combo = 0;
      this.flash = 1.0F;
      if (this.mode == Mode.REACTION && this.targets.isEmpty()) {
         this.nextSpawnAt = now + (500L + this.random.nextInt(700)) * 1_000_000L;
      }
   }

   // ------------------------------------------------------------------ отрисовка

   private void drawWindow(Renderer2D r, float mouseX, float mouseY) {
      r.glassShadow(0.0F, 0.0F, WINDOW_W, WINDOW_H, 14.0F, 18.0F, dev.voltage.gui.theme.Theme.PANEL_SHADOW);
      r.blurRect(false, 0.0F, 0.0F, WINDOW_W, WINDOW_H, 14.0F, 10.0F, dev.voltage.gui.theme.Theme.WINDOW);
      r.roundedOutline(0.0F, 0.0F, WINDOW_W, WINDOW_H, 14.0F, 1.0F, dev.voltage.gui.theme.Theme.WINDOW_BORDER);
      this.drawHeader(r);
      this.drawTabs(r, mouseX, mouseY);
      this.drawArena(r);
      this.drawFooter(r);
      if (this.state == State.READY) {
         this.drawReady(r);
      } else if (this.state == State.DONE) {
         this.drawDone(r, mouseX, mouseY);
      }
   }

   private void drawHeader(Renderer2D r) {
      FontAlign.drawAtMid(Fonts.MEDIUM, r, "voltage", 16.0F, 20.0F, 9.5F, PANEL_TEXT);
      float logoWidth = Fonts.MEDIUM.width("voltage", 9.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, "aim trainer", 16.0F + logoWidth + 6.0F, 20.0F, 8.0F, dev.voltage.gui.theme.Theme.TEXT_MUTED);
      String right = this.state == State.RUNNING ? this.secondsLeft() + " с" : this.module.durationSeconds() + " с сессия";
      float width = Fonts.REGULAR.width(right, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, right, WINDOW_W - width - 16.0F, 20.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_MUTED);
   }

   private void drawTabs(Renderer2D r, float mouseX, float mouseY) {
      for (int i = 0; i < Mode.values().length; i++) {
         Mode value = Mode.values()[i];
         boolean active = value == this.mode;
         boolean hovered = this.hoveredMode == i;
         float x = this.tabX(i);
         int fill = active
            ? ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, 0.16F)
            : (hovered ? dev.voltage.gui.theme.Theme.CHIP : ColorUtil.rgba(255, 255, 255, 6));
         r.rounded(x, 38.0F, 108.0F, 24.0F, 7.0F, fill);
         if (active) {
            r.roundedOutline(x, 38.0F, 108.0F, 24.0F, 7.0F, 1.0F, ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, 0.45F));
         }

         int textColor = active ? dev.voltage.gui.theme.Theme.ACCENT : (hovered ? PANEL_TEXT : dev.voltage.gui.theme.Theme.TEXT_MUTED);
         FontAlign.drawAtMid(Fonts.MEDIUM, r, value.label, x + 12.0F, 50.0F, 8.0F, textColor);
         String hint = value.hint;
         float hintWidth = Fonts.REGULAR.width(hint, 6.5F);
         FontAlign.drawAtMid(Fonts.REGULAR, r, hint, x + 108.0F - hintWidth - 12.0F, 50.0F, 6.5F, ColorUtil.rgba(117, 120, 130, active ? 200 : 120));
      }
   }

   private void drawArena(Renderer2D r) {
      r.rounded(ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 10.0F, ColorUtil.rgba(255, 255, 255, 5));
      r.roundedOutline(ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 10.0F, 1.0F, ColorUtil.rgba(255, 255, 255, 8));

      if (this.flash > 0.01F) {
         r.rounded(ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 10.0F, ColorUtil.rgba(255, 70, 70, (int)(this.flash * 40.0F)));
      }

      long now = System.nanoTime();
      for (Target target : this.targets) {
         float grow = Math.min(1.0F, (now - target.born) / 120_000_000.0F);
         float radius = target.radius * (0.65F + 0.35F * grow);
         int alpha = (int)(255.0F * Math.min(1.0F, 0.35F + grow * 0.65F));
         r.trueCircle(target.x, target.y, radius, ColorUtil.rgba(255, 255, 255, (int)(18.0F * grow)));
         r.circleOutline(target.x, target.y, radius, 2.0F, ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, alpha / 255.0F));
         r.trueCircle(target.x, target.y, radius * 0.32F, ColorUtil.rgba(238, 239, 242, alpha));
      }

      for (HitFx effect : this.effects) {
         float progress = Math.min(1.0F, (now - effect.at) / 320_000_000.0F);
         float radius = effect.radius * (1.0F + progress * 0.9F);
         r.circleOutline(effect.x, effect.y, radius, 2.0F, ColorUtil.rgba(255, 255, 255, (int)(180.0F * (1.0F - progress))));
      }

      if (this.state == State.RUNNING) {
         float total = Math.max(1.0F, this.endsAt - this.startedAt);
         float left = Math.max(0.0F, this.endsAt - now) / total;
         r.rounded(ARENA_X + 12.0F, ARENA_Y + 10.0F, ARENA_W - 24.0F, 3.0F, 1.5F, ColorUtil.rgba(255, 255, 255, 20));
         if (left > 0.002F) {
            r.rounded(ARENA_X + 12.0F, ARENA_Y + 10.0F, (ARENA_W - 24.0F) * left, 3.0F, 1.5F, dev.voltage.gui.theme.Theme.ACCENT);
         }

         if (this.combo > 1) {
            String comboText = "x" + this.combo;
            float width = Fonts.MEDIUM.width(comboText, 10.0F);
            FontAlign.drawAtMid(Fonts.MEDIUM, r, comboText, ARENA_X + ARENA_W - width - 16.0F, ARENA_Y + 28.0F, 10.0F, dev.voltage.gui.theme.Theme.ACCENT);
         }
      }
   }

   private void drawFooter(Renderer2D r) {
      String hitsText = "попадания " + this.hits;
      String accuracyText = "точность " + this.accuracy() + "%";
      String reactionText = "сред. " + (this.averageReaction() < 0L ? "—" : this.averageReaction() + " мс");
      FontAlign.drawAtMid(Fonts.REGULAR, r, hitsText, ARENA_X + 2.0F, FOOTER_Y + 8.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_SECONDARY);
      float hitsWidth = Fonts.REGULAR.width(hitsText, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, accuracyText, ARENA_X + 2.0F + hitsWidth + 18.0F, FOOTER_Y + 8.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_SECONDARY);
      float accuracyWidth = Fonts.REGULAR.width(accuracyText, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, reactionText, ARENA_X + 2.0F + hitsWidth + accuracyWidth + 36.0F, FOOTER_Y + 8.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_MUTED);

      String recordText = "рекорд " + this.recordScore();
      float recordWidth = Fonts.REGULAR.width(recordText, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, recordText, WINDOW_W - recordWidth - 16.0F, FOOTER_Y + 8.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_MUTED);
   }

   private void drawReady(Renderer2D r) {
      float centerX = WINDOW_W * 0.5F;
      float centerY = ARENA_Y + ARENA_H * 0.5F;
      String title = this.mode.label.toLowerCase();
      float titleWidth = Fonts.MEDIUM.width(title, 20.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, r, title, centerX - titleWidth * 0.5F, centerY - 26.0F, 20.0F, PANEL_TEXT);
      String hint = this.mode == Mode.REACTION ? "мишень появится внезапно — жми как можно быстрее" : "кликай по мишеням, промах ломает комбо";
      float hintWidth = Fonts.REGULAR.width(hint, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, hint, centerX - hintWidth * 0.5F, centerY + 2.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_MUTED);
      this.drawButton(r, "Старт", centerX - this.buttonW() * 0.5F, this.buttonY(), this.buttonW(), 28.0F, this.hoveredButton);
   }

   private void drawDone(Renderer2D r, float mouseX, float mouseY) {
      float centerX = WINDOW_W * 0.5F;
      r.rounded(ARENA_X, ARENA_Y, ARENA_W, ARENA_H, 10.0F, ColorUtil.rgba(0, 0, 0, 120));
      String scoreText = String.valueOf(this.score);
      float scoreWidth = Fonts.MEDIUM.width(scoreText, 30.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, r, scoreText, centerX - scoreWidth * 0.5F, ARENA_Y + 92.0F, 30.0F, PANEL_TEXT);
      String label = "счёт";
      float labelWidth = Fonts.REGULAR.width(label, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, label, centerX - labelWidth * 0.5F, ARENA_Y + 118.0F, 7.5F, dev.voltage.gui.theme.Theme.TEXT_MUTED);

      String details = "точность " + this.accuracy() + "%   ·   комбо " + this.bestCombo + "   ·   " + (this.averageReaction() < 0L ? "без реакции" : this.averageReaction() + " мс");
      float detailsWidth = Fonts.REGULAR.width(details, 8.0F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, details, centerX - detailsWidth * 0.5F, ARENA_Y + 146.0F, 8.0F, dev.voltage.gui.theme.Theme.TEXT_SECONDARY);

      String note = this.newRecord ? "новый рекорд" : "рекорд " + this.recordScore();
      float noteWidth = Fonts.REGULAR.width(note, 7.5F);
      FontAlign.drawAtMid(Fonts.REGULAR, r, note, centerX - noteWidth * 0.5F, ARENA_Y + 166.0F, 7.5F, this.newRecord ? dev.voltage.gui.theme.Theme.ACCENT : dev.voltage.gui.theme.Theme.TEXT_MUTED);

      this.drawButton(r, "Ещё раз", centerX - 102.0F, ARENA_Y + 210.0F, 96.0F, 28.0F, this.hoveredRestart);
      this.drawButton(r, "Режимы", centerX + 6.0F, ARENA_Y + 210.0F, 96.0F, 28.0F, in(mouseX, mouseY, centerX + 6.0F, ARENA_Y + 210.0F, 96.0F, 28.0F));
   }

   private void drawButton(Renderer2D r, String label, float x, float y, float width, float height, boolean hovered) {
      int fill = hovered
         ? ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, 0.22F)
         : ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, 0.13F);
      r.rounded(x, y, width, height, 8.0F, fill);
      r.roundedOutline(x, y, width, height, 8.0F, 1.0F, ColorUtil.multiplyAlpha(dev.voltage.gui.theme.Theme.ACCENT, 0.35F));
      float textWidth = Fonts.MEDIUM.width(label, 8.5F);
      FontAlign.drawAtMid(Fonts.MEDIUM, r, label, x + (width - textWidth) * 0.5F, y + height * 0.5F, 8.5F, PANEL_TEXT);
   }

   // ------------------------------------------------------------------ ввод

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      this.layout();
      float x = this.localX(event.x());
      float y = this.localY(event.y());
      if (event.button() != 0) {
         return true;
      }

      if (in(x, y, WINDOW_W - 22.0F, 8.0F, 14.0F, 14.0F)) {
         this.onClose();
         return true;
      }

      for (int i = 0; i < Mode.values().length; i++) {
         if (in(x, y, this.tabX(i), 38.0F, 108.0F, 24.0F)) {
            if (this.mode != Mode.values()[i]) {
               this.mode = Mode.values()[i];
               this.state = State.READY;
               this.targets.clear();
               this.effects.clear();
               this.reactions.clear();
               this.hits = 0;
               this.misses = 0;
               this.combo = 0;
               this.bestCombo = 0;
               this.score = 0;
            }

            return true;
         }
      }

      if (this.state == State.DONE) {
         if (in(x, y, WINDOW_W * 0.5F - 102.0F, ARENA_Y + 210.0F, 96.0F, 28.0F)) {
            this.start();
            return true;
         }

         if (in(x, y, WINDOW_W * 0.5F + 6.0F, ARENA_Y + 210.0F, 96.0F, 28.0F)) {
            this.state = State.READY;
            return true;
         }
      }

      if (this.state == State.READY && this.hoveredButton) {
         this.start();
         return true;
      }

      if (this.state == State.RUNNING && in(x, y, ARENA_X, ARENA_Y, ARENA_W, ARENA_H)) {
         this.clickArena(x, y);
         return true;
      }

      return true;
   }

   public boolean keyPressed(KeyEvent event) {
      if (event.key() == 256) {
         this.onClose();
         return true;
      }

      if (event.key() == 82) {
         this.start();
         return true;
      }

      if (event.key() == 258 || event.key() == 9) {
         Mode[] values = Mode.values();
         this.mode = values[(this.mode.ordinal() + 1) % values.length];
         this.state = State.READY;
         this.targets.clear();
         return true;
      }

      return true;
   }

   public void onClose() {
      super.onClose();
      if (this.module.isEnabled()) {
         this.module.setEnabled(false);
      }
   }

   // ------------------------------------------------------------------ утилиты

   private float tabX(int index) {
      return 16.0F + index * 114.0F;
   }

   private float buttonX() {
      return WINDOW_W * 0.5F - 60.0F;
   }

   private float buttonY() {
      return ARENA_Y + ARENA_H - 46.0F;
   }

   private float buttonW() {
      return 120.0F;
   }

   private int secondsLeft() {
      long left = Math.max(0L, this.endsAt - System.nanoTime());
      return (int)Math.ceil(left / 1_000_000_000.0);
   }

   private int accuracy() {
      int total = this.hits + this.misses;
      return total == 0 ? 0 : Math.round(100.0F * this.hits / total);
   }

   private long averageReaction() {
      if (this.reactions.isEmpty()) {
         return -1L;
      }

      long sum = 0L;
      for (long value : this.reactions) {
         sum += value;
      }

      return sum / this.reactions.size();
   }

   private static boolean in(float x, float y, float rx, float ry, float rw, float rh) {
      return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
   }

   // ------------------------------------------------------------------ рекорды

   private int recordScore() {
      return Integer.parseInt(this.records().getProperty(this.mode.name().toLowerCase() + ".score", "0"));
   }

   private void saveRecord() {
      Properties properties = this.records();
      String key = this.mode.name().toLowerCase();
      int previous = Integer.parseInt(properties.getProperty(key + ".score", "0"));
      if (this.score > previous) {
         properties.setProperty(key + ".score", String.valueOf(this.score));
      }

      long average = this.averageReaction();
      if (average > 0L) {
         int previousAverage = Integer.parseInt(properties.getProperty(key + ".reaction", "0"));
         if (previousAverage <= 0 || average < previousAverage) {
            properties.setProperty(key + ".reaction", String.valueOf(average));
         }
      }

      File file = recordFile();
      try (FileOutputStream output = new FileOutputStream(file)) {
         properties.store(output, "voltage aim trainer");
      } catch (Throwable ignored) {
      }
   }

   private Properties records() {
      if (records != null) {
         return records;
      }

      records = new Properties();
      File file = recordFile();
      if (file.isFile()) {
         try (FileInputStream input = new FileInputStream(file)) {
            records.load(input);
         } catch (Throwable ignored) {
         }
      }

      return records;
   }

   private static File recordFile() {
      File directory = new File(Minecraft.getInstance().gameDirectory, "voltage");
      if (!directory.exists()) {
         directory.mkdirs();
      }

      return new File(directory, "aimtrainer.properties");
   }
}
