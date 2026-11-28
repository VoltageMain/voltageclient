package dev.voltage.utils.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.AudioDevice;
import javazoom.jl.player.advanced.AdvancedPlayer;
import org.jcodec.codecs.aac.AACDecoder;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.AudioBuffer;
import org.jcodec.common.model.Packet;
import org.jcodec.containers.mp4.demuxer.AbstractMP4DemuxerTrack;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;

/**
 * Музыка: поиск треков в SoundCloud и воспроизведение полного трека.
 * <p>
 * Порядок как у десктопных клиентов SoundCloud: сначала progressive MP3
 * (просто качаем поток и декодируем JLayer), если его нет — HLS с AAC:
 * качаем m3u8, init-сегмент (берём AudioSpecificConfig из esds), затем
 * m4s-сегменты, вытаскиваем сэмплы из trun и декодируем JCodec.
 * <p>
 * Всё в фоновых потоках, состояние доступно для GUI (статус, ошибка, позиция).
 */
public final class MusicStreamer {
   public static final MusicStreamer INSTANCE = new MusicStreamer();

   private static final String UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36";
   private static final int[] RATES = {96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350};

   /** Источник поиска. */
   public enum Source {
      SOUNDCLOUD("SoundCloud"),
      YOUTUBE("YouTube");

      private final String label;

      Source(String label) {
         this.label = label;
      }

      public String label() {
         return this.label;
      }
   }

   private final SoundCloud soundCloud = new SoundCloud();
   private final YouTube youTube = new YouTube();
   private volatile Source source = Source.SOUNDCLOUD;
   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(8))
      .followRedirects(HttpClient.Redirect.ALWAYS)
      .build();

   private final List<SoundCloud.Track> queue = new CopyOnWriteArrayList<>();
   private final java.util.Set<String> fallbackTried = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private volatile int index = -1;
   private volatile float volume = 0.7F;
   private volatile boolean autoNext = true;
   private volatile boolean paused;
   private volatile boolean active;
   private volatile String status = "Готово";
   private volatile String error;
   private volatile long playedFrames;
   private volatile long resumeFrame;
   private volatile double positionSec;
   private volatile double durationSec;
   private volatile int generation;
   private volatile int searchGeneration;
   private volatile SourceDataLine line;
   private volatile AdvancedPlayer player;
   private volatile int sampleRate = 44100;
   private volatile int channels = 2;

   private MusicStreamer() {
   }

   // ------------------------------------------------------------- состояние

   public List<SoundCloud.Track> results() {
      return new ArrayList<>(this.queue);
   }

   public int currentIndex() {
      return this.index;
   }

   public SoundCloud.Track current() {
      int i = this.index;
      return i >= 0 && i < this.queue.size() ? this.queue.get(i) : null;
   }

   public boolean isPaused() {
      return this.paused;
   }

   public boolean isActive() {
      return this.active;
   }

   public String status() {
      return this.status;
   }

   public String error() {
      return this.error;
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

   public Source source() {
      return this.source;
   }

   public void setSource(Source value) {
      if (value != null && value != this.source) {
         this.source = value;
      }
   }

   // ------------------------------------------------------------- поиск

   public void searchAsync(String query) {
      String q = query == null ? "" : query.trim();
      if (q.isEmpty()) {
         this.error = "Пустой запрос";
         this.status = "Ошибка";
         return;
      }

      int mySearch = ++this.searchGeneration;
      Source source = this.source;
      boolean link = q.startsWith("http") || q.contains("soundcloud.com/") || YouTube.isYouTubeLink(q);
      this.status = link ? "Открываю ссылку..." : "Поиск: " + q + " (" + source.label() + ")";
      this.error = null;
      Thread thread = new Thread(() -> {
         List<SoundCloud.Track> found;

         if (link) {
            try {
               found = this.resolveLink(q);
            } catch (Throwable error) {
               log("link resolve failed: " + error);
               if (this.searchGeneration == mySearch) {
                  this.error = "Ссылка не открылась: " + shortMessage(error);
                  this.status = "Ошибка";
               }

               return;
            }

            if (this.searchGeneration == mySearch) {
               if (found.isEmpty()) {
                  this.error = "По ссылке ничего не найдено";
                  this.status = "Ошибка";
                  return;
               }

               this.queue.clear();
               this.queue.addAll(found);
               this.index = 0;
               this.status = "Загружено: " + found.size();
               this.playIndex(0);
            }

            return;
         }

         try {
            found = source == Source.YOUTUBE ? this.youTube.search(q, 20) : this.soundCloud.search(q);
         } catch (Throwable first) {
            log("search failed: " + first);
            this.soundCloud.refreshClientId();

            try {
               found = source == Source.YOUTUBE ? this.youTube.search(q, 20) : this.soundCloud.search(q);
            } catch (Throwable second) {
               log("search retry failed: " + second);
               try {
                  found = this.fallbackSearch(q);
               } catch (Throwable third) {
                  log("deezer fallback failed: " + third);
                  if (this.searchGeneration == mySearch) {
                     this.error = source.label() + " недоступен: " + shortMessage(second);
                     this.status = "Ошибка";
                  }

                  return;
               }
            }
         }

         if (this.searchGeneration != mySearch) {
            return;
         }

         if (found.isEmpty()) {
            this.error = "Ничего не найдено";
            this.status = "Ошибка";
            return;
         }

         this.queue.clear();
         this.queue.addAll(found);
         this.index = 0;
         this.status = "Найдено: " + found.size();
         this.playIndex(0);
      }, "voltage-music-search");
      thread.setDaemon(true);
      thread.start();
   }

   /** Ссылка: SoundCloud-трек/плейлист или YouTube-видео. */
   private List<SoundCloud.Track> resolveLink(String link) throws Exception {
      if (YouTube.isYouTubeLink(link)) {
         String id = YouTube.videoId(link);
         if (id == null) {
            throw new IllegalStateException("не разобрал ссылку YouTube");
         }

         List<SoundCloud.Track> single = new ArrayList<>(1);
         single.add(new SoundCloud.Track(
            "YouTube " + id,
            "YouTube",
            0,
            "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg",
            List.of(new SoundCloud.Stream("yt:" + id, null, SoundCloud.Kind.M4A, "yt_mp4"))
         ));
         return single;
      }

      String url = link.startsWith("http") ? link : "https://" + link;
      return this.soundCloud.resolveLink(url);
   }

   /** Резерв: Deezer отдаёт только 30-секундные превью, но хоть что-то. */
   private List<SoundCloud.Track> fallbackSearch(String query) throws Exception {
      String url = "https://api.deezer.com/search?limit=10&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .timeout(Duration.ofSeconds(10))
         .GET()
         .build();
      HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
      JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
      JsonArray data = root.getAsJsonArray("data");
      List<SoundCloud.Track> tracks = new ArrayList<>();

      if (data == null) {
         return tracks;
      }

      for (JsonElement element : data) {
         JsonObject object = element.getAsJsonObject();
         if (!object.has("preview")) {
            continue;
         }

         String preview = object.get("preview").getAsString();
         if (preview == null || preview.isBlank()) {
            continue;
         }

         String title = object.has("title") ? object.get("title").getAsString() : "?";
         String artist = object.has("artist") ? object.getAsJsonObject("artist").get("name").getAsString() : "?";
         int seconds = object.has("duration") ? object.get("duration").getAsInt() : 0;
         String artwork = null;
         if (object.has("album") && object.get("album").isJsonObject() && object.getAsJsonObject("album").has("cover_medium")) {
            artwork = object.getAsJsonObject("album").get("cover_medium").getAsString();
         }

         tracks.add(new SoundCloud.Track(
            title,
            artist,
            seconds,
            artwork,
            List.of(new SoundCloud.Stream(preview, null, SoundCloud.Kind.MP3, "deezer_preview"))
         ));
      }

      return tracks;
   }

   // ------------------------------------------------------------- управление

   public void playIndex(int newIndex) {
      if (this.queue.isEmpty()) {
         return;
      }

      int size = this.queue.size();
      int target = Math.floorMod(newIndex, size);
      this.index = target;
      this.start(this.queue.get(target), 0L);
   }

   public void next() {
      if (this.queue.isEmpty()) {
         return;
      }

      this.playIndex(this.index + 1);
   }

   public void previous() {
      if (this.queue.isEmpty()) {
         return;
      }

      this.playIndex(this.index - 1);
   }

   public void setVolume(float value) {
      this.volume = Math.max(0.0F, Math.min(1.0F, value));
      this.applyVolume();
   }

   public void setAutoNext(boolean value) {
      this.autoNext = value;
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

   // ------------------------------------------------------------- запуск

   private void start(SoundCloud.Track track, long startFrame) {
      this.stopInternal();
      this.paused = false;
      this.active = true;
      this.error = null;
      this.playedFrames = startFrame;
      this.resumeFrame = startFrame;
      this.positionSec = 0.0;
      this.durationSec = track.seconds();
      this.status = "Загрузка: " + track.display();
      int myGeneration = ++this.generation;

      Thread thread = new Thread(() -> {
         Throwable failure = null;

         for (SoundCloud.Stream stream : track.streams()) {
            if (this.generation != myGeneration) {
               return;
            }

            try {
               this.status = "Играет: " + track.display();

               if (stream.kind() == SoundCloud.Kind.MP3) {
                  this.playProgressive(stream, startFrame, myGeneration);
               } else if (stream.kind() == SoundCloud.Kind.M4A) {
                  this.playMp4(stream, startFrame, myGeneration);
               } else {
                  this.playHls(stream, startFrame, myGeneration);
               }

               failure = null;
               break;
            } catch (Throwable error) {
               failure = error;
               log("stream " + stream.preset() + " failed: " + error);
               this.closeLine();
            }
         }

         boolean current = this.generation == myGeneration;
         this.closeLine();
         this.active = false;

         if (!current) {
            return;
         }

         if (failure != null) {
            // YouTube часто просит логин/не отдаёт звук — ищем тот же трек на SoundCloud.
            if (!track.streams().isEmpty()
               && track.streams().get(0).kind() == SoundCloud.Kind.M4A
               && this.fallbackTried.add(track.display())) {
               this.status = "YouTube не отдал поток, ищу на SoundCloud...";

               try {
                  List<SoundCloud.Track> alternative = this.soundCloud.search(track.title() + " " + track.artist(), 5);
                  if (!alternative.isEmpty() && this.generation == myGeneration) {
                     this.queue.set(this.index, alternative.get(0));
                     this.playIndex(this.index);
                     return;
                  }
               } catch (Throwable error) {
                  log("soundcloud fallback failed: " + error);
               }
            }

            this.error = "Поток не открылся: " + shortMessage(failure);
            this.status = "Ошибка";
            return;
         }

         this.status = "Трек закончился";

         if (this.autoNext && !this.paused) {
            this.next();
         }
      }, "voltage-music-play");
      thread.setDaemon(true);
      thread.start();
   }

   public void stop() {
      this.generation++;
      this.paused = false;
      this.active = false;
      this.resumeFrame = 0L;
      this.playedFrames = 0L;
      this.positionSec = 0.0;
      this.status = "Остановлено";
      this.stopInternal();
   }

   private void stopInternal() {
      AdvancedPlayer current = this.player;
      this.player = null;
      if (current != null) {
         try {
            current.stop();
            current.close();
         } catch (Throwable ignored) {
         }
      }

      this.closeLine();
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

   public void togglePause() {
      if (this.paused) {
         SoundCloud.Track track = this.current();
         this.paused = false;
         if (track != null) {
            this.start(track, this.resumeFrame);
         }

         return;
      }

      if (!this.active) {
         return;
      }

      this.paused = true;
      this.resumeFrame = this.playedFrames;
      this.generation++;
      this.active = false;
      this.status = "Пауза";
      this.stopInternal();
   }

   // ------------------------------------------------------------- MP3

   private void playProgressive(SoundCloud.Stream stream, long startFrame, int myGeneration) throws Exception {
      String url = this.soundCloud.resolve(stream);

      try (InputStream raw = this.soundCloud.open(url)) {
         BufferedInputStream input = new BufferedInputStream(raw, 65536);
         LineDevice device = new LineDevice(this.volume, startFrame);
         AdvancedPlayer advanced = new AdvancedPlayer(input, device);
         this.player = advanced;
         advanced.play(0, Integer.MAX_VALUE);
      } finally {
         this.player = null;
      }
   }

   // ------------------------------------------------------------- MP4 (YouTube)

   /**
    * YouTube-поток: качаем muxed mp4 (itag 18), достаём из него AAC-дорожку
    * через MP4Demuxer и декодируем так же, как HLS-сегменты.
    */
   private void playMp4(SoundCloud.Stream stream, long startFrame, int myGeneration) throws Exception {
      String url = stream.url().startsWith("yt:") ? this.youTube.streamUrl(stream.url().substring(3)) : this.soundCloud.resolve(stream);
      this.status = "Скачивание трека...";
      byte[] data = stream.url().startsWith("yt:") ? this.soundCloud.bytesRanged(url) : this.soundCloud.bytes(url);
      if (this.generation != myGeneration) {
         return;
      }

      byte[] asc = extractAsc(data);
      int[] info = ascInfo(asc);
      int rate = info[0];
      int channelCount = info[1];
      this.sampleRate = rate;
      this.channels = channelCount;
      File file = File.createTempFile("voltage-music", ".mp4");

      try {
         Files.write(file.toPath(), data);
         AudioFormat format = new AudioFormat(rate, 16, channelCount, true, false);
         SourceDataLine output = this.openLine(format);
         this.line = output;
         this.applyVolume();
         this.status = "Играет: " + (this.current() == null ? "" : this.current().display());
         AACDecoder decoder = new AACDecoder(ByteBuffer.wrap(asc));
         SeekableByteChannel channel = NIOUtils.readableChannel(file);

         try {
            MP4Demuxer demuxer = MP4Demuxer.createMP4Demuxer(channel);
            List<org.jcodec.common.DemuxerTrack> audioTracks = demuxer.getAudioTracks();
            if (audioTracks.isEmpty()) {
               throw new IllegalStateException("нет аудиодорожки");
            }

            AbstractMP4DemuxerTrack track = (AbstractMP4DemuxerTrack)audioTracks.get(0);
            long frames = 0L;
            Packet packet;

            while (this.generation == myGeneration && (packet = track.nextFrame()) != null) {
               ByteBuffer input = packet.getData().duplicate();

               try {
                  AudioBuffer buffer = decoder.decodeFrame(input, ByteBuffer.allocate(16384));
                  if (buffer == null) {
                     continue;
                  }

                  ByteBuffer pcm = buffer.getData();
                  int bytes = pcm.remaining();
                  int framesInBuffer = bytes / Math.max(1, channelCount * 2);
                  byte[] chunk = new byte[bytes];
                  pcm.get(chunk);
                  int skip = 0;

                  if (frames < startFrame) {
                     skip = (int)Math.min(bytes, (startFrame - frames) * channelCount * 2);
                  }

                  if (skip < bytes) {
                     output.write(chunk, skip, bytes - skip);
                  }

                  frames += framesInBuffer;
                  this.playedFrames = frames;
                  this.resumeFrame = frames;
                  this.positionSec = frames / (double)rate;
               } catch (Throwable error) {
                  log("mp4 frame: " + error);
               }
            }
         } finally {
            channel.close();
         }
      } finally {
         file.delete();
      }
   }

   // ------------------------------------------------------------- HLS + AAC

   private void playHls(SoundCloud.Stream stream, long startFrame, int myGeneration) throws Exception {
      String playlistUrl = this.soundCloud.resolve(stream);
      String playlist = this.soundCloud.get(playlistUrl);
      String base = playlistUrl.substring(0, playlistUrl.lastIndexOf('/') + 1);
      String init = null;
      List<String> segments = new ArrayList<>();

      for (String rawLine : playlist.split("\n")) {
         String value = rawLine.trim();
         if (value.startsWith("#EXT-X-MAP:")) {
            int at = value.indexOf("URI=\"");
            if (at >= 0) {
               init = value.substring(at + 5, value.indexOf('"', at + 5));
            }
         } else if (!value.isEmpty() && !value.startsWith("#")) {
            segments.add(value);
         }
      }

      if (init == null || segments.isEmpty()) {
         throw new IllegalStateException("плохой плейлист");
      }

      byte[] initData = this.soundCloud.bytes(absolute(base, init));
      if (indexOf(initData, "enca".getBytes(StandardCharsets.ISO_8859_1)) >= 0) {
         throw new IllegalStateException("защищённый поток (DRM)");
      }

      byte[] asc = extractAsc(initData);
      int[] info = ascInfo(asc);
      int rate = info[0];
      int channelCount = info[1];
      this.sampleRate = rate;
      this.channels = channelCount;
      AudioFormat format = new AudioFormat(rate, 16, channelCount, true, false);
      SourceDataLine output = this.openLine(format);
      this.line = output;
      this.applyVolume();

      AACDecoder decoder = new AACDecoder(ByteBuffer.wrap(asc));
      long frames = 0L;
      int failures = 0;

      for (String segment : segments) {
         if (this.generation != myGeneration) {
            return;
         }

         byte[] data;

         try {
            data = this.soundCloud.bytes(absolute(base, segment));
         } catch (Exception error) {
            if (++failures > 3) {
               throw error;
            }

            continue;
         }

         failures = 0;
         frames = this.decodeSegment(data, decoder, output, frames, startFrame, channelCount, rate);
         this.playedFrames = frames;
         this.resumeFrame = frames;
      }
   }

   private SourceDataLine openLine(AudioFormat format) throws Exception {
      try {
         SourceDataLine output = (SourceDataLine)AudioSystem.getSourceDataLine(format);
         output.open(format, 65536);
         output.start();
         return output;
      } catch (Exception first) {
         log("line " + format + " failed: " + first);
         AudioFormat fallback = new AudioFormat(44100.0F, 16, 2, true, false);
         SourceDataLine output = (SourceDataLine)AudioSystem.getSourceDataLine(fallback);
         output.open(fallback, 65536);
         output.start();
         this.sampleRate = 44100;
         this.channels = 2;
         return output;
      }
   }

   private long decodeSegment(byte[] data, AACDecoder decoder, SourceDataLine output, long frames, long startFrame, int channelCount, int rate) {
      int length = data.length;
      int moofStart = -1;
      int dataOffset = -1;
      int mdatStart = -1;
      int[] sizes = null;
      int defaultSize = 0;
      int position = 0;

      while (position + 8 <= length) {
         int size = be32(data, position);
         String type = new String(data, position + 4, 4, StandardCharsets.ISO_8859_1);
         if (size == 1) {
            size = (int)be64(data, position + 8);
         }

         if (size < 8) {
            break;
         }

         if ("moof".equals(type)) {
            moofStart = position;
            int cursor = position + 8;
            int end = Math.min(length, position + size);
            while (cursor + 8 <= end) {
               int childSize = be32(data, cursor);
               String childType = new String(data, cursor + 4, 4, StandardCharsets.ISO_8859_1);
               if (childSize < 8) {
                  break;
               }

               if ("traf".equals(childType)) {
                  int inner = cursor + 8;
                  int innerEnd = Math.min(end, cursor + childSize);
                  while (inner + 8 <= innerEnd) {
                     int boxSize = be32(data, inner);
                     String boxType = new String(data, inner + 4, 4, StandardCharsets.ISO_8859_1);
                     if (boxSize < 8) {
                        break;
                     }

                     if ("tfhd".equals(boxType)) {
                        int flags = be32(data, inner + 8) & 0xFFFFFF;
                        int offset = inner + 12;
                        if ((flags & 0x1) != 0) {
                           offset += 8;
                        }

                        if ((flags & 0x2) != 0) {
                           offset += 4;
                        }

                        if ((flags & 0x8) != 0) {
                           offset += 4;
                        }

                        if ((flags & 0x10) != 0) {
                           defaultSize = be32(data, offset);
                        }
                     } else if ("trun".equals(boxType)) {
                        int flags = be32(data, inner + 8) & 0xFFFFFF;
                        int count = be32(data, inner + 12);
                        int offset = inner + 16;
                        if ((flags & 0x1) != 0) {
                           dataOffset = be32(data, offset);
                           offset += 4;
                        }

                        if ((flags & 0x4) != 0) {
                           offset += 4;
                        }

                        int[] parsed = new int[Math.max(0, count)];
                        for (int k = 0; k < count; k++) {
                           if ((flags & 0x100) != 0) {
                              offset += 4;
                           }

                           if ((flags & 0x200) != 0) {
                              parsed[k] = be32(data, offset);
                              offset += 4;
                           }

                           if ((flags & 0x400) != 0) {
                              offset += 4;
                           }

                           if ((flags & 0x800) != 0) {
                              offset += 4;
                           }
                        }

                        sizes = parsed;
                     }

                     inner += boxSize;
                  }
               }

               cursor += childSize;
            }
         } else if ("mdat".equals(type)) {
            mdatStart = position + 8;
         }

         position += size;
      }

      if (sizes == null || sizes.length == 0) {
         return frames;
      }

      int start = dataOffset >= 0 && moofStart >= 0 ? moofStart + dataOffset : mdatStart;
      if (start < 0 || start > length) {
         return frames;
      }

      int offset = start;
      for (int size : sizes) {
         int sample = size > 0 ? size : defaultSize;
         if (sample <= 0 || offset + sample > length) {
            break;
         }

         try {
            ByteBuffer input = ByteBuffer.wrap(data, offset, sample).slice();
            AudioBuffer buffer = decoder.decodeFrame(input, ByteBuffer.allocate(16384));
            offset += sample;
            if (buffer == null) {
               continue;
            }

            ByteBuffer pcm = buffer.getData();
            int bytes = pcm.remaining();
            int framesInBuffer = bytes / Math.max(1, channelCount * 2);
            if (frames + framesInBuffer <= startFrame) {
               frames += framesInBuffer;
               continue;
            }

            byte[] chunk = new byte[bytes];
            pcm.get(chunk);
            int skip = 0;
            if (frames < startFrame) {
               skip = (int)((startFrame - frames) * channelCount * 2);
            }

            if (skip < bytes) {
               output.write(chunk, skip, bytes - skip);
            }

            frames += framesInBuffer;
            this.positionSec = frames / (double)rate;
         } catch (Throwable error) {
            offset += sample;
         }
      }

      return frames;
   }

   private static String absolute(String base, String url) {
      return url.startsWith("http") ? url : base + url;
   }

   /** Достаёт AudioSpecificConfig из esds в init.mp4. */
   static byte[] extractAsc(byte[] data) {
      int esds = indexOf(data, "esds".getBytes(StandardCharsets.ISO_8859_1));
      if (esds < 0) {
         return new byte[]{0x12, 0x10};
      }

      for (int i = esds; i < Math.min(data.length - 2, esds + 64); i++) {
         if ((data[i] & 0xFF) != 0x05) {
            continue;
         }

         int p = i + 1;
         int size = 0;
         for (int k = 0; k < 4 && p < data.length; k++) {
            int b = data[p++] & 0xFF;
            size = (size << 7) | (b & 0x7F);
            if ((b & 0x80) == 0) {
               break;
            }
         }

         if (size > 0 && size <= 8 && p + size <= data.length) {
            byte[] asc = new byte[size];
            System.arraycopy(data, p, asc, 0, size);
            return asc;
         }
      }

      return new byte[]{0x12, 0x10};
   }

   static int[] ascInfo(byte[] asc) {
      int bits = ((asc[0] & 0xFF) << 8) | (asc.length > 1 ? asc[1] & 0xFF : 0);
      int frequencyIndex = (bits >> 7) & 0x0F;
      int channelCount = (bits >> 3) & 0x0F;
      int rate = frequencyIndex >= 0 && frequencyIndex < RATES.length ? RATES[frequencyIndex] : 44100;
      return new int[]{rate, channelCount <= 0 ? 2 : channelCount};
   }

   private static int indexOf(byte[] data, byte[] needle) {
      outer:
      for (int i = 0; i + needle.length <= data.length; i++) {
         for (int k = 0; k < needle.length; k++) {
            if (data[i + k] != needle[k]) {
               continue outer;
            }
         }

         return i;
      }

      return -1;
   }

   private static int be32(byte[] data, int offset) {
      return ((data[offset] & 0xFF) << 24) | ((data[offset + 1] & 0xFF) << 16) | ((data[offset + 2] & 0xFF) << 8) | (data[offset + 3] & 0xFF);
   }

   private static long be64(byte[] data, int offset) {
      return ((long)be32(data, offset) << 32) | (be32(data, offset + 4) & 0xFFFFFFFFL);
   }

   private static void log(String message) {
      System.err.println("[Music] " + message);
   }

   private static String shortMessage(Throwable error) {
      String message = error.getMessage();
      if (message == null || message.isBlank()) {
         return error.getClass().getSimpleName();
      }

      return error.getClass().getSimpleName() + ": " + message;
   }

   // ------------------------------------------------------------- вывод MP3

   private final class LineDevice implements AudioDevice {
      private SourceDataLine deviceLine;
      private volatile float deviceVolume;
      private volatile long frames;
      private final long skipUntil;

      LineDevice(float deviceVolume, long skipUntil) {
         this.deviceVolume = deviceVolume;
         this.skipUntil = skipUntil;
      }

      @Override
      public void open(Decoder decoder) throws JavaLayerException {
         try {
            int rate = decoder.getOutputFrequency();
            int channelCount = decoder.getOutputChannels();
            if (rate <= 0) {
               rate = 44100;
            }

            if (channelCount <= 0) {
               channelCount = 2;
            }

            MusicStreamer.this.sampleRate = rate;
            MusicStreamer.this.channels = channelCount;
            AudioFormat format = new AudioFormat(rate, 16, channelCount, true, false);
            this.deviceLine = MusicStreamer.this.openLine(format);
            MusicStreamer.this.line = this.deviceLine;
            MusicStreamer.this.applyVolume();
         } catch (Exception error) {
            throw new JavaLayerException("line: " + error.getMessage(), error);
         }
      }

      @Override
      public void write(short[] samples, int offset, int length) throws JavaLayerException {
         if (this.deviceLine == null) {
            throw new JavaLayerException("line is not open");
         }

         int channelCount = Math.max(1, this.deviceLine.getFormat().getChannels());
         int framesInChunk = length / channelCount;
         int start = 0;
         if (this.frames < this.skipUntil) {
            long skipFrames = Math.min(framesInChunk, this.skipUntil - this.frames);
            start = (int)skipFrames * channelCount;
            this.frames += skipFrames;
            length -= start;
            if (length <= 0) {
               return;
            }
         }

         byte[] bytes = new byte[length * 2];
         for (int i = 0; i < length; i++) {
            short sample = samples[offset + start + i];
            bytes[i * 2] = (byte)(sample & 0xFF);
            bytes[i * 2 + 1] = (byte)((sample >> 8) & 0xFF);
         }

         this.deviceLine.write(bytes, 0, bytes.length);
         this.frames += length / channelCount;
         MusicStreamer.this.playedFrames = this.frames;
         MusicStreamer.this.resumeFrame = this.frames;
         MusicStreamer.this.positionSec = this.frames / (double)MusicStreamer.this.sampleRate;
      }

      @Override
      public void close() {
         if (this.deviceLine != null) {
            try {
               this.deviceLine.drain();
               this.deviceLine.close();
            } catch (Throwable ignored) {
            }

            this.deviceLine = null;
         }
      }

      @Override
      public void flush() {
         if (this.deviceLine != null) {
            this.deviceLine.flush();
         }
      }

      @Override
      public int getPosition() {
         return (int)Math.min(Integer.MAX_VALUE, this.frames);
      }

      @Override
      public boolean isOpen() {
         return this.deviceLine != null && this.deviceLine.isOpen();
      }
   }
}
