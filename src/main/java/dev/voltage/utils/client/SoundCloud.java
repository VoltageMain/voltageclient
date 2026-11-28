package dev.voltage.utils.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Клиент SoundCloud без регистрации: сам достаёт client_id со страницы,
 * ищет треки, резолвит ссылки и отдаёт список потоков
 * (progressive MP3 в приоритете, потом HLS/AAC).
 */
public final class SoundCloud {
   public enum Kind {
      /** HLS с AAC (fMP4). */
      AAC,
      /** Progressive MP3. */
      MP3,
      /** Цельный MP4 с AAC-дорожкой (YouTube itag 18). */
      M4A
   }

   /** Один вариант потока трека. */
   public record Stream(String url, String authorization, Kind kind, String preset) {
   }

   public record Track(String title, String artist, int seconds, String artwork, List<Stream> streams) {
      public String display() {
         return this.artist + " - " + this.title;
      }
   }

   private static final String UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";
   private static final Pattern CLIENT_ID = Pattern.compile("client_id[^A-Za-z0-9]{1,8}([A-Za-z0-9]{32})");
   private static final Pattern ASSET = Pattern.compile("https://a-v2\\.sndcdn\\.com/assets/[A-Za-z0-9_.-]+\\.js");

   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(8))
      .followRedirects(HttpClient.Redirect.ALWAYS)
      .build();

   private volatile String clientId;

   public String clientId() throws Exception {
      String cached = this.clientId;
      if (cached != null) {
         return cached;
      }

      String html = this.get("https://soundcloud.com/");
      Set<String> assets = new LinkedHashSet<>();
      Matcher matcher = ASSET.matcher(html);

      while (matcher.find() && assets.size() < 12) {
         assets.add(matcher.group());
      }

      if (assets.isEmpty()) {
         throw new IOException("soundcloud assets not found");
      }

      // Скрипты качаем параллельно: client_id обычно лежит в одном из них.
      ExecutorService pool = Executors.newFixedThreadPool(Math.min(8, assets.size()));
      List<CompletableFuture<String>> tasks = new ArrayList<>();

      for (String asset : assets) {
         tasks.add(CompletableFuture.supplyAsync(() -> {
            try {
               Matcher id = CLIENT_ID.matcher(this.get(asset));
               return id.find() ? id.group(1) : null;
            } catch (Exception error) {
               return null;
            }
         }, pool));
      }

      String found = null;

      for (CompletableFuture<String> task : tasks) {
         try {
            String value = task.get(8L, TimeUnit.SECONDS);
            if (value != null) {
               found = value;
               break;
            }
         } catch (Exception ignored) {
         }
      }

      pool.shutdownNow();

      if (found == null) {
         throw new IOException("soundcloud client_id not found");
      }

      this.clientId = found;
      return this.clientId;
   }

   public void refreshClientId() {
      this.clientId = null;
   }

   public List<Track> search(String query) throws Exception {
      return this.search(query, 20);
   }

   public List<Track> search(String query, int limit) throws Exception {
      String url = "https://api-v2.soundcloud.com/search/tracks?limit=" + limit
         + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
         + "&client_id=" + this.clientId();
      JsonObject root = JsonParser.parseString(this.get(url)).getAsJsonObject();
      JsonArray collection = root.getAsJsonArray("collection");
      List<Track> tracks = new ArrayList<>();

      if (collection == null) {
         return tracks;
      }

      for (JsonElement element : collection) {
         Track track = this.toTrack(element.getAsJsonObject());
         if (track != null) {
            tracks.add(track);
         }
      }

      return tracks;
   }

   /** Резолвит ссылку на трек или плейлист SoundCloud. */
   public List<Track> resolveLink(String link) throws Exception {
      String url = "https://api-v2.soundcloud.com/resolve?url=" + URLEncoder.encode(link, StandardCharsets.UTF_8) + "&client_id=" + this.clientId();
      JsonObject root = JsonParser.parseString(this.get(url)).getAsJsonObject();
      List<Track> tracks = new ArrayList<>();
      String kind = root.has("kind") ? root.get("kind").getAsString() : "track";

      if ("track".equals(kind)) {
         Track track = this.toTrack(root);
         if (track != null) {
            tracks.add(track);
         }

         return tracks;
      }

      JsonArray collection = root.has("tracks") ? root.getAsJsonArray("tracks") : null;
      if (collection != null) {
         for (JsonElement element : collection) {
            Track track = this.toTrack(element.getAsJsonObject());
            if (track != null) {
               tracks.add(track);
            }
         }
      }

      return tracks;
   }

   private Track toTrack(JsonObject object) {
      JsonObject media = object.has("media") && object.get("media").isJsonObject() ? object.getAsJsonObject("media") : null;
      JsonArray transcodings = media != null && media.has("transcodings") ? media.getAsJsonArray("transcodings") : null;
      if (transcodings == null) {
         return null;
      }

      List<Stream> streams = this.pickStreams(transcodings);
      if (streams.isEmpty()) {
         return null;
      }

      String title = object.has("title") ? object.get("title").getAsString() : "?";
      String artist = object.has("user") ? object.getAsJsonObject("user").get("username").getAsString() : "?";
      int seconds = object.has("duration") ? object.get("duration").getAsInt() / 1000 : 0;
      String authorization = object.has("track_authorization") ? object.get("track_authorization").getAsString() : null;
      String artwork = object.has("artwork_url") && !object.get("artwork_url").isJsonNull() ? object.get("artwork_url").getAsString() : null;

      if (artwork == null && object.has("user") && object.getAsJsonObject("user").has("avatar_url")) {
         JsonElement avatar = object.getAsJsonObject("user").get("avatar_url");
         artwork = avatar.isJsonNull() ? null : avatar.getAsString();
      }

      if (artwork != null) {
         artwork = artwork.replace("-large", "-t500x500");
      }

      List<Stream> withAuth = new ArrayList<>(streams.size());

      for (Stream stream : streams) {
         withAuth.add(new Stream(stream.url(), authorization, stream.kind(), stream.preset()));
      }

      return new Track(title, artist, seconds, artwork, List.copyOf(withAuth));
   }

   /**
    * Порядок как у десктопных клиентов: сначала progressive mp3 (один GET, без
    * разбора fMP4), потом HLS AAC 160k, потом 96k, потом abr.
    */
   private List<Stream> pickStreams(JsonArray transcodings) {
      List<ScoredStream> candidates = new ArrayList<>();

      for (JsonElement element : transcodings) {
         JsonObject object = element.getAsJsonObject();
         if (!object.has("format") || !object.has("url")) {
            continue;
         }

         boolean snipped = object.has("snipped") && object.get("snipped").getAsBoolean();
         if (snipped) {
            continue;
         }

         String preset = object.has("preset") ? object.get("preset").getAsString() : "";
         String protocol = object.getAsJsonObject("format").get("protocol").getAsString();
         int score;

         if ("progressive".equals(protocol) && preset.startsWith("mp3")) {
            score = 50;
         } else if ("hls".equals(protocol) && "aac_160k".equals(preset)) {
            score = 40;
         } else if ("hls".equals(protocol) && "aac_96k".equals(preset)) {
            score = 30;
         } else if ("hls".equals(protocol) && preset.startsWith("aac")) {
            score = 20;
         } else if ("hls".equals(protocol) && "abr_sq".equals(preset)) {
            score = 10;
         } else {
            continue;
         }

         Kind kind = "progressive".equals(protocol) ? Kind.MP3 : Kind.AAC;
         candidates.add(new ScoredStream(score, new Stream(object.get("url").getAsString(), null, kind, preset)));
      }

      candidates.sort((a, b) -> Integer.compare(b.score(), a.score()));
      List<Stream> result = new ArrayList<>(candidates.size());

      for (ScoredStream candidate : candidates) {
         result.add(candidate.stream());
      }

      return result;
   }

   /** Резолвит транскодинг в прямой URL (m3u8 для HLS, mp3 для progressive). */
   public String resolve(Stream stream) throws Exception {
      String url = stream.url()
         + (stream.url().contains("?") ? "&" : "?")
         + "client_id=" + this.clientId()
         + (stream.authorization() == null || stream.authorization().isEmpty()
            ? ""
            : "&track_authorization=" + URLEncoder.encode(stream.authorization(), StandardCharsets.UTF_8));
      JsonObject object = JsonParser.parseString(this.get(url)).getAsJsonObject();
      if (!object.has("url")) {
         throw new IOException("no stream url");
      }

      return object.get("url").getAsString();
   }

   public String get(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Accept", "*/*")
         .header("Referer", "https://soundcloud.com/")
         .timeout(Duration.ofSeconds(15))
         .GET()
         .build();
      HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
         if (response.statusCode() == 401 || response.statusCode() == 403) {
            this.clientId = null;
         }

         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   public byte[] bytes(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Referer", "https://soundcloud.com/")
         .timeout(Duration.ofSeconds(60))
         .GET()
         .build();
      HttpResponse<byte[]> response = this.http.send(request, HttpResponse.BodyHandlers.ofByteArray());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   /** Скачивание с Range-заголовком: googlevideo иначе режет скорость до ~30 КБ/с. */
   public byte[] bytesRanged(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Range", "bytes=0-")
         .timeout(Duration.ofSeconds(120))
         .GET()
         .build();
      HttpResponse<byte[]> response = this.http.send(request, HttpResponse.BodyHandlers.ofByteArray());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   public InputStream open(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Referer", "https://soundcloud.com/")
         .timeout(Duration.ofSeconds(25))
         .GET()
         .build();
      HttpResponse<InputStream> response = this.http.send(request, HttpResponse.BodyHandlers.ofInputStream());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   private record ScoredStream(int score, Stream stream) {
   }
}
