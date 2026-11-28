package dev.voltage.utils.client;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import org.bytedeco.ffmpeg.global.avutil;
import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.Frame;

/**
 * Плеер аниме на встроенном FFmpeg (JavaCV).
 * <p>
 * Декодер живёт в процессе игры: нативники лежат в jar (linux + windows), внешний
 * ffmpeg не нужен. FFmpeg сам разбирает HLS, делает правильную матрицу BT.709 и
 * отдаёт кадры в RGBA, а звук — в PCM s16.
 * <p>
 * Синхронизация: декодер читает поток с опережением в буфер (до ~96 МБ), звук
 * пишется в SourceDataLine и служит часами, видео выкладывается по меткам PTS.
 * Поэтому сетевые просадки не превращаются в рывки, а звук не отстаёт.
 */
public final class AnimePlayer {
   public static final AnimePlayer INSTANCE = new AnimePlayer();

   public enum State {
      IDLE,
      LOADING,
      PLAYING,
      PAUSED,
      ENDED,
      ERROR
   }

   private static final int AUDIO_RATE = 48000;
   private static final int AUDIO_CHANNELS = 2;
   private static final long MAX_BUFFER_BYTES = 96L << 20;
   private static final String UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";
   private static final String REFERER = "Referer: https://anilibria.top/\r\n";

   private final AniLibria api = new AniLibria();
   private final List<AniLibria.Release> results = new CopyOnWriteArrayList<>();
   private volatile AniLibria.Release selected;
   private volatile List<AniLibria.Episode> episodes = List.of();
   private volatile int releaseIndex = -1;
   private volatile int episodeIndex = -1;

   private volatile State state = State.IDLE;
   private volatile String status = "Готово";
   private volatile String error;
   private volatile String quality = "480p";
   private volatile double positionSec;
   private volatile double durationSec;
   private volatile float volume = 0.7F;
   private volatile boolean paused;
   private volatile int generation;
   private volatile int searchGeneration;
   private volatile int maxHeight = 480;

   private final Object frameLock = new Object();
   private byte[] pendingFrame;
   private volatile int frameW;
   private volatile int frameH;
   private volatile long frameSeq;

   private volatile SourceDataLine line;
   private volatile long audioBytes;
   private volatile boolean audioReady;
   private volatile long clockStartNanos;
   private volatile double basePosition;
   private volatile long startTimestamp;
   private volatile boolean producerDone;
   private volatile BlockingQueue<Object> queue;

   private volatile Process videoProcess;
   private volatile Process audioProcess;

   private AnimePlayer() {
   }

   // ------------------------------------------------------------- доступ

   public List<AniLibria.Release> results() {
      return this.results;
   }

   public AniLibria.Release selected() {
      return this.selected;
   }

   public int releaseIndex() {
      return this.releaseIndex;
   }

   public List<AniLibria.Episode> episodes() {
      return this.episodes;
   }

   public int episodeIndex() {
      return this.episodeIndex;
   }

   public AniLibria.Episode episode() {
      int index = this.episodeIndex;
      List<AniLibria.Episode> list = this.episodes;
      return index >= 0 && index < list.size() ? list.get(index) : null;
   }

   public State state() {
      return this.state;
   }

   public boolean isActive() {
      State current = this.state;
      return current == State.LOADING || current == State.PLAYING || current == State.PAUSED;
   }

   public boolean isPaused() {
      return this.paused;
   }

   public String status() {
      return this.status;
   }

   public String error() {
      return this.error;
   }

   public String quality() {
      return this.quality;
   }

   public double positionSeconds() {
      return this.positionSec;
   }

   public double durationSeconds() {
      return this.durationSec;
   }

   public float volume() {
      return this.volume;
   }

   public int frameWidth() {
      return this.frameW;
   }

   public int frameHeight() {
      return this.frameH;
   }

   public long frameSeq() {
      return this.frameSeq;
   }

   /** Копирует последний кадр в буфер текстуры. Возвращает true, если кадр новый. */
   public boolean copyFrame(ByteBuffer destination, long lastSeq) {
      synchronized (this.frameLock) {
         byte[] frame = this.pendingFrame;
         if (frame == null || this.frameSeq == lastSeq) {
            return false;
         }

         int expected = this.frameW * this.frameH * 4;
         if (frame.length < expected) {
            return false;
         }

         destination.clear();
         destination.put(frame, 0, expected);
         return true;
      }
   }

   public void setMaxHeight(int value) {
      this.maxHeight = value >= 1080 ? 1080 : (value >= 720 ? 720 : 480);
      this.quality = this.maxHeight + "p";
   }

   // ------------------------------------------------------------- каталог

   public void searchAsync(String query) {
      String q = query == null ? "" : query.trim();
      int mySearch = ++this.searchGeneration;
      this.error = null;
      this.status = q.isEmpty() ? "Загружаю новинки..." : "Поиск: " + q;
      Thread thread = new Thread(() -> {
         List<AniLibria.Release> found;

         try {
            found = q.isEmpty() ? this.api.latest(24) : this.api.search(q, 24);
         } catch (Throwable failure) {
            log("search failed: " + failure);
            if (this.searchGeneration == mySearch) {
               this.error = "AniLibria недоступен: " + shortMessage(failure);
               this.status = "Ошибка";
            }

            return;
         }

         if (this.searchGeneration != mySearch) {
            return;
         }

         if (found.isEmpty()) {
            this.error = "Ничего не найдено";
            this.status = "Ошибка";
            return;
         }

         this.results.clear();
         this.results.addAll(found);
         this.status = "Найдено: " + found.size();
      }, "voltage-anime-search");
      thread.setDaemon(true);
      thread.start();
   }

   /** Выбор тайтла: подтягиваем серии и запускаем первую. */
   public void selectRelease(int index) {
      List<AniLibria.Release> list = this.results();
      if (index < 0 || index >= list.size()) {
         return;
      }

      AniLibria.Release release = list.get(index);
      this.releaseIndex = index;
      this.selected = release;
      this.episodes = List.of();
      this.episodeIndex = -1;
      this.error = null;
      this.state = State.LOADING;
      this.status = "Загрузка серий: " + release.display();
      int mySearch = ++this.searchGeneration;
      Thread thread = new Thread(() -> {
         try {
            AniLibria.Release full = release;
            if (release.episodes().isEmpty()) {
               full = this.api.release(release.id());
            }

            if (this.searchGeneration != mySearch) {
               return;
            }

            this.selected = full;
            this.episodes = full.episodes();
            this.status = full.episodes().isEmpty() ? "Серий нет" : "Серий: " + full.episodes().size();
            if (full.episodes().isEmpty()) {
               this.error = "У этого тайтла нет серий для просмотра";
               this.state = State.ERROR;
               return;
            }

            this.playEpisode(0);
         } catch (Throwable failure) {
            log("release failed: " + failure);
            if (this.searchGeneration == mySearch) {
               this.error = "Не открылось: " + shortMessage(failure);
               this.status = "Ошибка";
               this.state = State.ERROR;
            }
         }
      }, "voltage-anime-release");
      thread.setDaemon(true);
      thread.start();
   }

   // ------------------------------------------------------------- серии

   public void playEpisode(int index) {
      if (this.episodes.isEmpty()) {
         return;
      }

      int target = Math.floorMod(index, this.episodes.size());
      this.episodeIndex = target;
      this.start(target, 0.0);
   }

   public void nextEpisode() {
      if (!this.episodes.isEmpty()) {
         this.playEpisode(this.episodeIndex + 1);
      }
   }

   public void previousEpisode() {
      if (!this.episodes.isEmpty()) {
         this.playEpisode(this.episodeIndex - 1);
      }
   }

   public void seek(double seconds) {
      if (!this.isActive() || this.episodeIndex < 0) {
         return;
      }

      double target = Math.max(0.0, Math.min(Math.max(1.0, this.durationSec), seconds));
      this.start(this.episodeIndex, target);
   }

   public void togglePause() {
      if (this.state == State.PLAYING) {
         this.paused = true;
         this.state = State.PAUSED;
         this.status = "Пауза";
         SourceDataLine current = this.line;
         if (current != null) {
            try {
               current.flush();
            } catch (Throwable ignored) {
            }
         }
      } else if (this.state == State.PAUSED) {
         this.paused = false;
         this.state = State.PLAYING;
         this.status = "Играет";
      }
   }

   public void setVolume(float value) {
      this.volume = Math.max(0.0F, Math.min(1.0F, value));
      this.applyVolume();
   }

   public void stop() {
      this.generation++;
      this.paused = false;
      this.kill(this.videoProcess);
      this.kill(this.audioProcess);
      this.videoProcess = null;
      this.audioProcess = null;
      this.closeLine();
      this.audioReady = false;
      this.audioBytes = 0L;
      this.positionSec = 0.0;
      this.basePosition = 0.0;
      this.frameW = 0;
      this.frameH = 0;
      this.queue = null;

      synchronized (this.frameLock) {
         this.pendingFrame = null;
      }

      this.state = State.IDLE;
      this.status = "Остановлено";
   }

   // ------------------------------------------------------------- запуск

   private void start(int index, double startSeconds) {
      this.generation++;
      this.kill(this.videoProcess);
      this.kill(this.audioProcess);
      this.closeLine();
      this.audioReady = false;
      this.audioBytes = 0L;
      this.paused = false;
      this.producerDone = false;
      this.startTimestamp = -1L;
      this.queue = null;
      int myGen = this.generation;
      AniLibria.Episode current = this.episode();
      if (current == null) {
         return;
      }

      String playlist = this.playlistFor(current, this.maxHeight);
      if (playlist == null) {
         this.error = "Для этой серии нет видеопотока";
         this.state = State.ERROR;
         return;
      }

      this.durationSec = current.duration() > 0 ? current.duration() : 0.0;
      this.basePosition = Math.max(0.0, startSeconds);
      this.positionSec = this.basePosition;
      this.clockStartNanos = System.nanoTime();
      this.error = null;
      this.state = State.LOADING;
      this.status = "Загрузка потока (" + this.maxHeight + "p)...";
      this.frameW = 0;
      this.frameH = 0;

      synchronized (this.frameLock) {
         this.pendingFrame = null;
      }

      Thread thread = new Thread(() -> this.runSession(playlist, this.basePosition, myGen), "voltage-anime-play");
      thread.setDaemon(true);
      thread.start();
   }

   private void runSession(String playlist, double startSeconds, int myGen) {
      try {
         this.runNative(playlist, startSeconds, myGen);
      } catch (Throwable failure) {
         log("native playback failed: " + failure);
         if (this.generation != myGen || this.frameSeq > 0L) {
            this.fail(myGen, "Декодер не запустился: " + shortMessage(failure));
            return;
         }

         try {
            this.runCli(playlist, startSeconds, myGen);
         } catch (Throwable cliFailure) {
            log("cli fallback failed: " + cliFailure);
            this.fail(myGen, "Декодер не запустился: " + shortMessage(failure));
         }
      }
   }

   // ------------------------------------------------------------- JavaCV

   private void runNative(String playlist, double startSeconds, int myGen) throws Exception {
      try {
         avutil.av_log_set_level(avutil.AV_LOG_ERROR);
      } catch (Throwable ignored) {
      }

      FFmpegFrameGrabber grabber = new FFmpegFrameGrabber(playlist);
      grabber.setOption("user_agent", UA);
      grabber.setOption("headers", REFERER);
      grabber.setOption("reconnect", "1");
      grabber.setOption("reconnect_streamed", "1");
      grabber.setOption("reconnect_delay_max", "3");
      grabber.setPixelFormat(avutil.AV_PIX_FMT_RGBA);
      grabber.setSampleFormat(avutil.AV_SAMPLE_FMT_S16);
      if (startSeconds > 1.0) {
         grabber.setOption("ss", String.format(Locale.ROOT, "%.3f", startSeconds));
      }

      grabber.start();
      Thread consumer = null;

      try {
         if (grabber.getLengthInTime() > 0L) {
            this.durationSec = grabber.getLengthInTime() / 1.0E6;
         }

         int width = grabber.getImageWidth();
         int height = grabber.getImageHeight();
         int rate = grabber.getSampleRate() > 0 ? grabber.getSampleRate() : AUDIO_RATE;
         int channels = grabber.getAudioChannels() > 0 ? grabber.getAudioChannels() : AUDIO_CHANNELS;
         int frameBytes = Math.max(1, width * height * 4);
         int capacity = (int)Math.max(6L, Math.min(256L, MAX_BUFFER_BYTES / frameBytes));
         BlockingQueue<Object> buffer = new LinkedBlockingQueue<>(capacity);
         this.queue = buffer;
         SourceDataLine audioLine = this.openLine(rate, channels);
         if (audioLine != null) {
            this.line = audioLine;
            this.audioReady = true;
            this.applyVolume();
         }

         consumer = new Thread(() -> this.consume(myGen, buffer, audioLine, rate, channels), "voltage-anime-audio");
         consumer.setDaemon(true);
         consumer.start();

         while (this.generation == myGen) {
            Frame frame = grabber.grab();
            if (frame == null) {
               break;
            }

            if (frame.image != null && frame.image.length > 0) {
               int w = frame.imageWidth;
               int h = frame.imageHeight;
               ByteBuffer pixels = (ByteBuffer)frame.image[0];
               int stride = frame.imageStride;
               byte[] data = new byte[w * h * 4];
               if (stride == w * 4) {
                  pixels.position(0);
                  pixels.limit(w * h * 4);
                  pixels.get(data);
               } else {
                  for (int y = 0; y < h; y++) {
                     pixels.position(y * stride);
                     pixels.get(data, y * w * 4, w * 4);
                  }
               }

               if (!this.offer(new VideoFrame(data, w, h, frame.timestamp), myGen)) {
                  break;
               }
            } else if (frame.samples != null && frame.samples.length > 0) {
               ByteBuffer samples = (ByteBuffer)frame.samples[0];
               int size = samples.remaining() > 0 ? samples.remaining() : samples.capacity();
               if (size <= 0) {
                  continue;
               }

               byte[] data = new byte[size];
               samples.position(0);
               samples.limit(size);
               samples.get(data);
               if (!this.offer(new AudioFrame(data), myGen)) {
                  break;
               }
            }
         }
      } finally {
         try {
            grabber.stop();
            grabber.release();
         } catch (Throwable ignored) {
         }
      }

      this.producerDone = true;
      if (consumer != null) {
         try {
            consumer.join(1500L);
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
         }
      }

      if (this.generation == myGen) {
         this.state = State.ENDED;
         this.status = "Конец серии";
         this.closeLine();
      }
   }

   private boolean offer(Object item, int myGen) {
      try {
         while (this.generation == myGen) {
            BlockingQueue<Object> buffer = this.queue;
            if (buffer == null) {
               return false;
            }

            if (buffer.offer(item, 100L, TimeUnit.MILLISECONDS)) {
               return true;
            }
         }
      } catch (InterruptedException interrupted) {
         Thread.currentThread().interrupt();
      }

      return false;
   }

   private void consume(int myGen, BlockingQueue<Object> buffer, SourceDataLine audioLine, int rate, int channels) {
      int frameSize = Math.max(1, channels * 2);
      long videoStart = -1L;
      long wallStart = System.nanoTime();

      while (this.generation == myGen) {
         if (this.paused) {
            sleepQuietly(15L);
            continue;
         }

         Object item;
         try {
            item = buffer.poll(150L, TimeUnit.MILLISECONDS);
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
         }

         if (item == null) {
            if (this.producerDone) {
               return;
            }

            continue;
         }

         if (item instanceof AudioFrame audio) {
            if (audioLine != null) {
               try {
                  audioLine.write(audio.pcm, 0, audio.pcm.length);
               } catch (Throwable ignored) {
               }

               this.audioBytes += audio.pcm.length;
               this.positionSec = this.basePosition + this.audioBytes / (double)(rate * frameSize);
            }
         } else if (item instanceof VideoFrame video) {
            if (videoStart < 0L) {
               videoStart = video.timestamp;
               this.startTimestamp = video.timestamp;
               wallStart = System.nanoTime();
            }

            if (audioLine == null) {
               long target = (video.timestamp - videoStart) * 1000L;
               long elapsed = System.nanoTime() - wallStart;
               long wait = target - elapsed;
               if (wait > 0L && wait < 1_000_000_000L) {
                  sleepQuietly(wait / 1_000_000L);
               }

               this.positionSec = this.basePosition + (video.timestamp - videoStart) / 1.0E6;
            }

            this.publish(video.rgba, video.width, video.height);
            if (this.state == State.LOADING) {
               this.state = State.PLAYING;
               this.status = "Играет";
            }
         }
      }
   }

   private void publish(byte[] rgba, int width, int height) {
      synchronized (this.frameLock) {
         this.pendingFrame = rgba;
         this.frameW = width;
         this.frameH = height;
         this.frameSeq++;
      }
   }

   // ------------------------------------------------------------- FFmpeg CLI (запасной путь)

   private void runCli(String playlist, double startSeconds, int myGen) throws Exception {
      String ffmpeg = findFfmpeg();
      if (ffmpeg == null) {
         this.fail(myGen, "Не удалось загрузить встроенный декодер FFmpeg");
         return;
      }

      int[] size = switch (this.maxHeight) {
         case 1080 -> new int[]{1920, 1080};
         case 720 -> new int[]{1280, 720};
         default -> new int[]{854, 480};
      };
      this.audioProcess = this.spawnAudio(ffmpeg, playlist, startSeconds);
      this.videoProcess = this.spawnVideo(ffmpeg, playlist, startSeconds, size[0], size[1]);
      if (this.audioProcess != null) {
         Thread audio = new Thread(() -> this.cliAudio(this.audioProcess, myGen), "voltage-anime-audio");
         audio.setDaemon(true);
         audio.start();
      }

      this.cliVideo(this.videoProcess, size[0], size[1], myGen);
      this.kill(this.audioProcess);
      if (this.generation == myGen) {
         this.state = State.ENDED;
         this.status = "Конец серии";
      }
   }

   private void cliVideo(Process process, int width, int height, int myGen) throws Exception {
      int length = width * height * 4;
      byte[] current = new byte[length];
      InputStream in = process.getInputStream();

      while (this.generation == myGen) {
         int read = 0;
         while (read < length) {
            int chunk = in.read(current, read, length - read);
            if (chunk < 0) {
               break;
            }

            read += chunk;
         }

         if (read < length) {
            break;
         }

         while (this.paused && this.generation == myGen) {
            sleepQuietly(15L);
         }

         byte[] frame = new byte[length];
         System.arraycopy(current, 0, frame, 0, length);
         this.publish(frame, width, height);
         if (this.state == State.LOADING) {
            this.state = State.PLAYING;
            this.status = "Играет";
         }
      }
   }

   private void cliAudio(Process process, int myGen) {
      SourceDataLine local = this.openLine(AUDIO_RATE, AUDIO_CHANNELS);
      if (local == null) {
         return;
      }

      this.line = local;
      this.audioReady = true;
      this.applyVolume();
      byte[] buffer = new byte[16384];

      try {
         InputStream in = process.getInputStream();

         while (this.generation == myGen) {
            while (this.paused && this.generation == myGen) {
               sleepQuietly(15L);
            }

            int read = in.read(buffer);
            if (read <= 0) {
               break;
            }

            local.write(buffer, 0, read);
            this.audioBytes += read;
            this.positionSec = this.basePosition + this.audioBytes / (double)(AUDIO_RATE * AUDIO_CHANNELS * 2);
         }
      } catch (Throwable failure) {
         log("cli audio failed: " + failure);
      }
   }

   private Process spawnVideo(String ffmpeg, String playlist, double startSeconds, int width, int height) throws Exception {
      List<String> command = this.cliCommand(ffmpeg, playlist, startSeconds);
      command.add("-map");
      command.add("0:v:0");
      command.add("-an");
      command.add("-sn");
      command.add("-dn");
      command.add("-vf");
      command.add("scale=" + width + ":" + height + ":force_original_aspect_ratio=decrease,pad=" + width + ":" + height + ":(ow-iw)/2:(oh-ih)/2");
      command.add("-pix_fmt");
      command.add("rgba");
      command.add("-f");
      command.add("rawvideo");
      command.add("pipe:1");
      ProcessBuilder builder = new ProcessBuilder(command);
      builder.redirectError(ProcessBuilder.Redirect.DISCARD);
      return builder.start();
   }

   private Process spawnAudio(String ffmpeg, String playlist, double startSeconds) {
      try {
         List<String> command = this.cliCommand(ffmpeg, playlist, startSeconds);
         command.add("-map");
         command.add("0:a:0?");
         command.add("-vn");
         command.add("-sn");
         command.add("-dn");
         command.add("-ac");
         command.add(String.valueOf(AUDIO_CHANNELS));
         command.add("-ar");
         command.add(String.valueOf(AUDIO_RATE));
         command.add("-f");
         command.add("s16le");
         command.add("pipe:1");
         ProcessBuilder builder = new ProcessBuilder(command);
         builder.redirectError(ProcessBuilder.Redirect.DISCARD);
         return builder.start();
      } catch (Throwable failure) {
         log("audio spawn failed: " + failure);
         return null;
      }
   }

   private List<String> cliCommand(String ffmpeg, String playlist, double startSeconds) {
      List<String> command = new ArrayList<>();
      command.add(ffmpeg);
      command.add("-hide_banner");
      command.add("-nostdin");
      command.add("-loglevel");
      command.add("error");
      command.add("-user_agent");
      command.add(UA);
      command.add("-headers");
      command.add(REFERER);
      command.add("-re");
      if (startSeconds > 1.0) {
         command.add("-ss");
         command.add(String.format(Locale.ROOT, "%.3f", startSeconds));
      }

      command.add("-i");
      command.add(playlist);
      return command;
   }

   // ------------------------------------------------------------- звук

   private SourceDataLine openLine(int rate, int channels) {
      try {
         AudioFormat format = new AudioFormat(rate, 16, channels, true, false);
         SourceDataLine created = AudioSystem.getSourceDataLine(format);
         created.open(format, Math.max(4096, rate * channels * 2 / 8));
         created.start();
         return created;
      } catch (Throwable failure) {
         log("audio line failed: " + failure);
         return null;
      }
   }

   private void applyVolume() {
      SourceDataLine current = this.line;
      if (current == null) {
         return;
      }

      try {
         FloatControl gain = (FloatControl)current.getControl(FloatControl.Type.MASTER_GAIN);
         float db = this.volume <= 0.001F ? gain.getMinimum() : (float)(20.0 * Math.log10(this.volume));
         gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
      } catch (Throwable ignored) {
      }
   }

   private void closeLine() {
      SourceDataLine current = this.line;
      this.line = null;
      if (current != null) {
         try {
            current.stop();
            current.close();
         } catch (Throwable ignored) {
         }
      }
   }

   // ------------------------------------------------------------- мелочи

   private String playlistFor(AniLibria.Episode episode, int height) {
      if (height >= 1080 && episode.hls1080() != null) {
         return episode.hls1080();
      }

      if (height >= 720 && episode.hls720() != null) {
         return episode.hls720();
      }

      if (episode.hls480() != null) {
         return episode.hls480();
      }

      return episode.hls720() != null ? episode.hls720() : episode.hls1080();
   }

   private void fail(int myGen, String message) {
      if (this.generation == myGen) {
         this.error = message;
         this.status = "Ошибка";
         this.state = State.ERROR;
      }
   }

   private void kill(Process process) {
      if (process == null) {
         return;
      }

      try {
         process.destroy();
         if (!process.waitFor(300L, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly();
         }
      } catch (Throwable ignored) {
      }
   }

   private static void sleepQuietly(long millis) {
      try {
         Thread.sleep(millis);
      } catch (InterruptedException interrupted) {
         Thread.currentThread().interrupt();
      }
   }

   private static String findFfmpeg() {
      String[] names = { "ffmpeg", "ffmpeg.exe" };
      String path = System.getenv("PATH");
      if (path != null) {
         for (String dir : path.split(File.pathSeparator)) {
            for (String name : names) {
               File file = new File(dir, name);
               if (file.isFile() && file.canExecute()) {
                  return file.getAbsolutePath();
               }
            }
         }
      }

      return null;
   }

   private static void log(String message) {
      System.err.println("[Anime] " + message);
   }

   private static String shortMessage(Throwable error) {
      String message = error.getMessage();
      if (message == null || message.isBlank()) {
         return error.getClass().getSimpleName();
      }

      return error.getClass().getSimpleName() + ": " + message;
   }

   private record VideoFrame(byte[] rgba, int width, int height, long timestamp) {
   }

   private record AudioFrame(byte[] pcm) {
   }
}
