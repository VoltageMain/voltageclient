package dev.voltage.modules.impl.render.lyrics;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.render.AspectRatio;
import dev.voltage.modules.impl.render.Zoom;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.chat.ChatUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Lyrics3D extends Module {
   public static Lyrics3D INSTANCE;
   private final ModeSetting sourceMode = this.setting(new ModeSetting("Источник", "Основное", "Медиа", "Медиа", "Ручной"));
   private final ModeSetting splitMode = this.setting(new ModeSetting("Разделение", "Основное", "Умное", "Умное", "Полные строки"));
   private final ModeSetting fontMode = this.setting(
      new ModeSetting("Шрифт", "Основное", "Semibold", "Semibold", "Regular", "SF Semibold", "SF Bold", "Suisse")
   );
   private final SliderSetting textScale = this.setting(new SliderSetting("Размер текста", "Основное", 1.0, 0.5, 2.5, 0.05));
   private final BooleanSetting shadow = this.setting(new BooleanSetting("Тень", "Основное", true));
   private final SliderSetting maxLines = this.setting(new SliderSetting("Строк максимум", "Основное", 3.0, 1.0, 6.0, 1.0));
   private final SliderSetting minDistance = this.setting(new SliderSetting("Дистанция мин", "Основное", 3.5, 1.2, 6.0, 0.1));
   private final SliderSetting maxDistance = this.setting(new SliderSetting("Дистанция макс", "Основное", 6.0, 2.0, 10.0, 0.1));
   private final SliderSetting arcSpread = this.setting(new SliderSetting("Разброс дуги", "Основное", 70.0, 20.0, 85.0, 5.0));
   private final SliderSetting heightOffset = this.setting(new SliderSetting("Высота", "Основное", 0.35, -1.0, 1.5, 0.05));
   private final SliderSetting timeOffset = this.setting(new SliderSetting("Смещение (мс)", "Дополнительно", 0.0, -5000.0, 5000.0, 50.0));
   private final BooleanSetting debug = this.setting(new BooleanSetting("Отладка", "Дебаг", false));
   private final List<LyricLine> rawLyrics = new ArrayList<>();
   private final List<LyricLine> lyricsQueue = new CopyOnWriteArrayList<>();
   private final List<KaraokeLine3D> activeLines = new CopyOnWriteArrayList<>();
   private long audioClockMs = 0L;
   private long lastTickRealMs = 0L;
   private long lastReportedPosMs = 0L;
   private long lastEffectiveTimeMs = 0L;
   private long trackStartRealMs = 0L;
   private boolean playing = false;
   private String currentKey = "";
   private String trackTitle = "";
   private String trackArtist = "";
   private int currentIndex = 0;

   public Lyrics3D() {
      super("Lyrics3D", "Караоке-текст в мире: кастомный шрифт клиента, строки подсвечиваются белым слева направо по ходу музыки.", Category.VISUALS, "Декор");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.resetState();
      if (this.sourceMode.is("Медиа")) {
         MediaWatcher.ensureStarted();
      }
   }

   @Override
   protected void onDisable() {
      this.resetState();
      MediaWatcher.stop();
   }

   private void resetState() {
      this.activeLines.clear();
      this.rawLyrics.clear();
      this.lyricsQueue.clear();
      this.currentKey = "";
      this.trackTitle = "";
      this.trackArtist = "";
      this.currentIndex = 0;
      this.audioClockMs = 0L;
      this.lastEffectiveTimeMs = 0L;
      this.lastReportedPosMs = 0L;
      this.lastTickRealMs = System.currentTimeMillis();
      this.trackStartRealMs = System.currentTimeMillis();
      this.playing = false;
   }

   public void loadTrack(String title, String artist) {
      this.trackTitle = title != null ? title.trim() : "";
      this.trackArtist = artist != null ? artist.trim() : "";
      this.currentKey = (this.trackTitle + " - " + this.trackArtist).toLowerCase();
      this.clearPlayback();
      String expectedKey = this.currentKey;
      LrcLibClient.fetchLyricsAsync(this.trackTitle, this.trackArtist).thenAccept(lines -> {
         if (this.currentKey.equalsIgnoreCase(expectedKey)) {
            this.activeLines.clear();
            this.rawLyrics.clear();
            this.lyricsQueue.clear();
            this.rawLyrics.addAll((Collection<? extends LyricLine>)lines);
            this.rebuildQueue();
            this.currentIndex = 0;
            this.playing = !this.lyricsQueue.isEmpty();
            Minecraft.getInstance().execute(() -> {
               if (lines.isEmpty()) {
                  ChatUtils.sendMessage("§c[Lyrics3D]§f Синхронный текст не найден для \"" + this.trackTitle + "\".");
               } else {
                  ChatUtils.sendMessage("§a[Lyrics3D]§f Загружено строк: §7" + lines.size());
               }
            });
         }
      });
   }

   private void clearPlayback() {
      this.activeLines.clear();
      this.rawLyrics.clear();
      this.lyricsQueue.clear();
      this.currentIndex = 0;
      this.audioClockMs = 0L;
      this.lastEffectiveTimeMs = 0L;
      this.lastReportedPosMs = 0L;
      this.trackStartRealMs = System.currentTimeMillis();
      this.lastTickRealMs = System.currentTimeMillis();
      this.playing = false;
   }

   private void rebuildQueue() {
      this.lyricsQueue.clear();
      if (this.splitMode.is("Умное")) {
         this.lyricsQueue.addAll(LyricLineSplitter.splitLongLines(this.rawLyrics));
      } else {
         this.lyricsQueue.addAll(this.rawLyrics);
      }
   }

   public void play() {
      if (!this.lyricsQueue.isEmpty()) {
         this.lastTickRealMs = System.currentTimeMillis();
         this.playing = true;
      }
   }

   public void pause() {
      this.playing = false;
   }

   public void togglePlayPause() {
      if (this.playing) {
         this.pause();
      } else {
         this.play();
      }
   }

   public void stop() {
      this.clearPlayback();
   }

   public void seek(long ms) {
      this.audioClockMs = Math.max(0L, ms);
      this.resyncQueue(this.effectiveTime());
      this.lastEffectiveTimeMs = this.effectiveTime();
   }

   public long effectiveTime() {
      return Math.max(0L, this.audioClockMs + this.timeOffset.get().longValue());
   }

   public boolean isPlaying() {
      return this.playing;
   }

   public String statusInfo() {
      return "Трек: "
         + (this.trackTitle.isEmpty() ? "нет" : this.trackTitle + " — " + this.trackArtist)
         + ", строк: "
         + this.lyricsQueue.size()
         + ", время: "
         + formatTime(this.effectiveTime())
         + (this.playing ? " (играет)" : " (пауза)");
   }

   private static String formatTime(long ms) {
      return String.format("%02d:%02d.%03d", ms / 60000L, ms % 60000L / 1000L, ms % 1000L);
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         if (!this.activeLines.isEmpty()) {
            this.activeLines.clear();
         }

         this.lastTickRealMs = System.currentTimeMillis();
      } else {
         this.tickClock();
      }
   }

   private void tickClock() {
      long now = System.currentTimeMillis();
      long dt = this.lastTickRealMs > 0L ? Math.min(250L, now - this.lastTickRealMs) : 0L;
      this.lastTickRealMs = now;
      if (this.sourceMode.is("Медиа")) {
         MediaWatcher.ensureStarted();
         MediaWatcher.Snapshot snap = MediaWatcher.latest();
         if (snap == null || snap.title().isBlank()) {
            this.playing = false;
            this.activeLines.removeIf(line -> !line.isTest());
            return;
         }

         String key = (snap.title().trim() + " - " + snap.artist().trim()).toLowerCase();
         if (!key.equals(this.currentKey)) {
            this.loadTrack(snap.title().trim(), snap.artist().trim());
            return;
         }

         if (this.lyricsQueue.isEmpty()) {
            return;
         }

         if (now - this.trackStartRealMs > 1500L && snap.positionMs() > 0L && Math.abs(snap.positionMs() - this.lastReportedPosMs) > 1500L) {
            this.lastReportedPosMs = snap.positionMs();
            this.audioClockMs = snap.positionMs();
         }

         this.playing = snap.status() == MediaWatcher.Status.PLAYING;
         if (this.playing) {
            this.audioClockMs += dt;
         }

         long effective = this.effectiveTime();
         if (Math.abs(effective - this.lastEffectiveTimeMs) > 1500L) {
            this.resyncQueue(effective);
         }

         this.lastEffectiveTimeMs = effective;
         this.spawnDueLines(effective, now);
      } else if (this.playing && !this.lyricsQueue.isEmpty()) {
         this.audioClockMs += dt;
         this.spawnDueLines(this.effectiveTime(), now);
      }

      this.activeLines.removeIf(line -> line.isDead(now));
   }

   private void spawnDueLines(long effective, long now) {
      while (this.currentIndex < this.lyricsQueue.size()) {
         LyricLine line = this.lyricsQueue.get(this.currentIndex);
         long nextStartMs = this.currentIndex + 1 < this.lyricsQueue.size()
            ? this.lyricsQueue.get(this.currentIndex + 1).timestampMs()
            : line.timestampMs() + 3500L;
         long durationMs = Math.max(1400L, Math.min(5500L, nextStartMs - line.timestampMs()));
         if (effective >= line.timestampMs()) {
            long sinceLine = effective - line.timestampMs();
            if (sinceLine < durationMs) {
               this.spawn(line.text(), now - sinceLine, durationMs);
            }

            this.currentIndex++;
            continue;
         }
         break;
      }
   }

   private void resyncQueue(long effective) {
      this.activeLines.removeIf(linex -> !linex.isTest());
      this.currentIndex = 0;
      long now = System.currentTimeMillis();

      for (int i = 0; i < this.lyricsQueue.size(); i++) {
         LyricLine line = this.lyricsQueue.get(i);
         long nextStartMs = i + 1 < this.lyricsQueue.size() ? this.lyricsQueue.get(i + 1).timestampMs() : line.timestampMs() + 3500L;
         long durationMs = Math.max(1200L, Math.min(5000L, nextStartMs - line.timestampMs()));
         if (effective < line.timestampMs()) {
            break;
         }

         long sinceLine = effective - line.timestampMs();
         if (sinceLine < durationMs) {
            this.spawn(line.text(), now - sinceLine, durationMs);
         }

         this.currentIndex = i + 1;
      }
   }

   private Vec3 findSpawnPos(Vec3 head, float yawDeg) {
      double spread = this.arcSpread.get();
      double minD = this.minDistance.get();
      double maxD = Math.max(minD + 0.5, this.maxDistance.get());
      Vec3 best = null;
      double bestMinDist = -1.0;

      for (int attempt = 0; attempt < 16; attempt++) {
         double angleOffset = ThreadLocalRandom.current().nextDouble(-spread, spread);
         double yawRad = Math.toRadians(yawDeg + angleOffset);
         double distance = ThreadLocalRandom.current().nextDouble(minD, maxD);
         double dx = -Math.sin(yawRad);
         double dz = Math.cos(yawRad);
         Vec3 candidate = new Vec3(head.x + dx * distance, head.y, head.z + dz * distance);
         if (this.activeLines.isEmpty()) {
            return candidate;
         }

         double nearest = Double.MAX_VALUE;

         for (KaraokeLine3D other : this.activeLines) {
            double d = candidate.distanceTo(other.getBasePosition());
            if (d < nearest) {
               nearest = d;
            }
         }

         if (nearest >= 1.8) {
            return candidate;
         }

         if (nearest > bestMinDist) {
            bestMinDist = nearest;
            best = candidate;
         }
      }

      return best;
   }

   private void spawn(String text, long spawnTimeMs, long durationMs) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && text != null && !text.isBlank()) {
         while (this.activeLines.size() >= this.maxLines.get().intValue()) {
            this.activeLines.remove(0);
         }

         Vec3 eye = mc.player.getEyePosition();
         float yaw = mc.gameRenderer.mainCamera().yRot();
         Vec3 pos = this.findSpawnPos(eye, yaw);
         if (pos != null) {
            pos = pos.add(0.0, this.heightOffset.get(), 0.0);
            this.activeLines.add(new KaraokeLine3D(text, pos, spawnTimeMs, durationMs, this.shadow.get()));
         }
      }
   }

   public void spawnTestLine() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Camera cam = mc.gameRenderer.mainCamera();
         Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F).rotate(cam.rotation());
         Vec3 target = cam.position().add(forward.x * 4.0, forward.y * 4.0 + this.heightOffset.get(), forward.z * 4.0);
         this.activeLines.add(new KaraokeLine3D("Караоке 3D — тест подсветки", target, System.currentTimeMillis(), 6000L, this.shadow.get(), true));
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         this.renderLyrics(renderer, mc);
         this.drawDebugOverlay(renderer);
      }
   }

   private void renderLyrics(Renderer2D renderer, Minecraft mc) {
      if (!this.activeLines.isEmpty()) {
         FontRenderer font = this.selectedFont();
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         float userScale = this.textScale.get().floatValue();
         long now = System.currentTimeMillis();

         for (KaraokeLine3D line : this.activeLines) {
            Vec3 pos = line.getBasePosition();
            double dist = cam.distanceTo(pos);
            float distFactor = (float)Mth.clamp(1.0 - dist / 36.0, 0.42, 1.0);
            float size = 13.5F * distFactor * userScale;
            Vec2 screen = this.worldToScreen(mc, pos.x, pos.y, pos.z);
            if (screen != null) {
               line.renderScreen(renderer, font, screen.x, screen.y, size, this.shadow.get(), now);
            }
         }
      }
   }

   private FontRenderer selectedFont() {
      return switch (this.fontMode.get()) {
         case "Regular" -> Fonts.REGULAR;
         case "SF Semibold" -> Fonts.SF_SEMIBOLD;
         case "SF Bold" -> Fonts.SF_BOLD;
         case "Suisse" -> Fonts.SUISSE;
         default -> Fonts.MEDIUM;
      };
   }

   private Vec2 worldToScreen(Minecraft mc, double wx, double wy, double wz) {
      Camera cam = mc.gameRenderer.mainCamera();
      Vector3f rel = new Vector3f((float)(wx - cam.position().x), (float)(wy - cam.position().y), (float)(wz - cam.position().z));
      Quaternionf conjugate = new Quaternionf(cam.rotation()).conjugate();
      rel.rotate(conjugate);
      float depth = -rel.z;
      if (depth <= 0.05F) {
         return null;
      }

      float fov = cam.getFov();
      if (Zoom.INSTANCE != null) {
         fov = Zoom.INSTANCE.getEffectiveFov(fov);
      }

      double halfHeight = depth * Math.tan(Math.toRadians(fov * 0.5));
      double screenWidth = mc.getWindow().getGuiScaledWidth();
      double screenHeight = mc.getWindow().getGuiScaledHeight();
      float aspect = (float)(screenWidth / screenHeight);
      AspectRatio aspectRatio = AspectRatio.INSTANCE;
      if (aspectRatio != null && aspectRatio.isActive()) {
         aspect = aspectRatio.getRatio();
      }

      float sx = (float)(screenWidth / 2.0 + rel.x / (halfHeight * aspect) * (screenWidth / 2.0));
      float sy = (float)(screenHeight / 2.0 - rel.y / halfHeight * (screenHeight / 2.0));
      return !(sx < -400.0F) && !(sx > screenWidth + 400.0) && !(sy < -400.0F) && !(sy > screenHeight + 400.0) ? new Vec2(sx, sy) : null;
   }

   private void drawDebugOverlay(Renderer2D renderer) {
      if (this.debug.get()) {
         float x = 10.0F;
         float y = 64.0F;
         Fonts.MEDIUM.draw(renderer, "[Lyrics3D]", x, y, 14.0F, -42406);
         Fonts.MEDIUM.draw(renderer, this.statusInfo(), x, y + 15.0F, 12.0F, -2236963);
         String sourceLine;
         if (this.sourceMode.is("Медиа")) {
            MediaWatcher.Snapshot snap = MediaWatcher.latest();
            if (snap != null) {
               sourceLine = "Медиа: "
                  + snap.title()
                  + " — "
                  + snap.artist()
                  + " ["
                  + (snap.status() == MediaWatcher.Status.PLAYING ? "играет" : "пауза")
                  + " "
                  + snap.positionMs() / 1000L
                  + "с]";
            } else {
               sourceLine = "Медиа: нет данных (" + MediaWatcher.lastError() + ")";
            }
         } else {
            sourceLine = "Источник: ручной (.lyrics track/play/seek)";
         }

         Fonts.MEDIUM.draw(renderer, sourceLine, x, y + 30.0F, 12.0F, -8824);
         Fonts.MEDIUM
            .draw(
               renderer,
               "Строк на экране: " + this.activeLines.size() + " | Очередь: " + this.currentIndex + "/" + this.lyricsQueue.size(),
               x,
               y + 45.0F,
               12.0F,
               -5570646
            );
      }
   }
}
