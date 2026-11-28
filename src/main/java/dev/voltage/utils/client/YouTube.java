package dev.voltage.utils.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * YouTube без ключа и без сторонних серверов: внутренний API (innertube) с
 * клиентом ANDROID_VR — он отдаёт прямые ссылки на дорожки без шифрования
 * подписи. Резерв — публичные Piped-инстансы.
 * <p>
 * Для звука берём audio/mp4 (itag 140, AAC), если его нет — muxed mp4 (itag 18).
 */
public final class YouTube {
   /** Готовое к скачиванию видео (muxed mp4). */
   public record VideoInfo(String title, String author, int seconds, String videoUrl, String audioUrl, int width, int height, String quality) {
   }

   private static final String KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w";
   private static final String VR_VERSION = "1.60.19";
   private static final String VR_UA = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12; GB) gzip";
   private static final String IOS_UA = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)";
   private static final String[] PIPED = {
      "https://api.piped.private.coffee",
      "https://pipedapi.ducks.party",
      "https://pipedapi.adminforge.de",
      "https://api.piped.projectsegfau.lt"
   };

   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(7))
      .followRedirects(HttpClient.Redirect.ALWAYS)
      .build();

   public List<SoundCloud.Track> search(String query, int limit) throws Exception {
      try {
         List<SoundCloud.Track> tracks = this.innertubeSearch(query, limit);
         if (!tracks.isEmpty()) {
            return tracks;
         }
      } catch (Exception error) {
         log("innertube search failed: " + error);
      }

      return this.pipedSearch(query, limit);
   }

   public String streamUrl(String videoId) throws Exception {
      try {
         String url = this.innertubeStream(videoId);
         if (url != null) {
            return url;
         }
      } catch (Exception error) {
         log("innertube stream failed: " + error);
      }

      return this.pipedStream(videoId);
   }

   // ------------------------------------------------------------- innertube

   private List<SoundCloud.Track> innertubeSearch(String query, int limit) throws Exception {
      JsonObject body = new JsonObject();
      body.add("context", this.clientContext("ANDROID_VR"));
      body.addProperty("query", query);
      JsonObject root = JsonParser.parseString(
            this.post("https://www.youtube.com/youtubei/v1/search?key=" + KEY + "&prettyPrint=false", body.toString(), VR_UA)
         )
         .getAsJsonObject();
      List<SoundCloud.Track> tracks = new ArrayList<>();
      this.collectVideos(root, tracks, limit);
      return tracks;
   }

   private void collectVideos(JsonElement element, List<SoundCloud.Track> out, int limit) {
      if (out.size() >= limit || element == null) {
         return;
      }

      if (element.isJsonArray()) {
         for (JsonElement child : element.getAsJsonArray()) {
            this.collectVideos(child, out, limit);
         }

         return;
      }

      if (!element.isJsonObject()) {
         return;
      }

      JsonObject object = element.getAsJsonObject();
      if (object.has("videoId") && object.has("title") && (object.has("lengthText") || object.has("lengthSeconds"))) {
         SoundCloud.Track track = this.toTrack(object);
         if (track != null) {
            out.add(track);
         }
      }

      for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
         if (out.size() >= limit) {
            return;
         }

         this.collectVideos(entry.getValue(), out, limit);
      }
   }

   private SoundCloud.Track toTrack(JsonObject object) {
      String id = object.get("videoId").getAsString();
      if (id.isEmpty()) {
         return null;
      }

      String title = text(object.get("title"));
      if (title == null) {
         return null;
      }

      String author = text(object.get("longBylineText"));
      if (author == null) {
         author = text(object.get("ownerText"));
      }

      if (author == null) {
         author = text(object.get("shortBylineText"));
      }

      if (author == null) {
         author = "YouTube";
      }

      int seconds = 0;
      if (object.has("lengthSeconds")) {
         try {
            seconds = Integer.parseInt(object.get("lengthSeconds").getAsString());
         } catch (Exception ignored) {
         }
      } else if (object.has("lengthText")) {
         seconds = parseDuration(text(object.get("lengthText")));
      }

      return new SoundCloud.Track(
         title,
         author,
         seconds,
         "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg",
         List.of(new SoundCloud.Stream("yt:" + id, null, SoundCloud.Kind.M4A, "yt_aac"))
      );
   }

   /** Видео + звук: muxed mp4 (если клиент отдал), иначе adaptive-дорожки с IOS. */
   public VideoInfo videoInfo(String videoId, int maxHeight) throws Exception {
      JsonObject vr = this.playerResponse(videoId, "ANDROID_VR");
      VideoInfo muxed = this.fromMuxed(vr, maxHeight);
      if (muxed != null) {
         return muxed;
      }

      JsonObject ios = this.playerResponse(videoId, "IOS");
      VideoInfo adaptive = this.fromAdaptive(ios, maxHeight);
      if (adaptive != null) {
         return adaptive;
      }

      throw new IOException("нет потоков (" + this.reason(vr) + " / " + this.reason(ios) + ")");
   }

   private VideoInfo fromMuxed(JsonObject root, int maxHeight) {
      JsonObject streaming = root.has("streamingData") ? root.getAsJsonObject("streamingData") : null;
      if (streaming == null || !streaming.has("formats")) {
         return null;
      }

      JsonObject best = null;
      int bestScore = Integer.MAX_VALUE;

      for (JsonElement element : streaming.getAsJsonArray("formats")) {
         JsonObject format = element.getAsJsonObject();
         String mime = format.has("mimeType") ? format.get("mimeType").getAsString() : "";
         if (!mime.startsWith("video/mp4") || !format.has("url") || !format.has("height")) {
            continue;
         }

         int height = format.get("height").getAsInt();
         int score = height <= maxHeight ? maxHeight - height : 100000 + height;
         if (best == null || score < bestScore) {
            best = format;
            bestScore = score;
         }
      }

      if (best == null) {
         return null;
      }

      String url = best.get("url").getAsString();
      return this.info(root, best, url, url);
   }

   private VideoInfo fromAdaptive(JsonObject root, int maxHeight) {
      JsonObject streaming = root.has("streamingData") ? root.getAsJsonObject("streamingData") : null;
      if (streaming == null || !streaming.has("adaptiveFormats")) {
         return null;
      }

      JsonObject video = null;
      int bestScore = Integer.MAX_VALUE;
      JsonObject audio = null;
      int bestBitrate = -1;

      for (JsonElement element : streaming.getAsJsonArray("adaptiveFormats")) {
         JsonObject format = element.getAsJsonObject();
         String mime = format.has("mimeType") ? format.get("mimeType").getAsString() : "";
         if (!format.has("url")) {
            continue;
         }

         if (mime.startsWith("video/mp4") && mime.contains("avc1") && format.has("height")) {
            int height = format.get("height").getAsInt();
            int score = height <= maxHeight ? maxHeight - height : 100000 + height;
            if (video == null || score < bestScore) {
               video = format;
               bestScore = score;
            }
         } else if (mime.startsWith("audio/mp4")) {
            int bitrate = format.has("bitrate") ? format.get("bitrate").getAsInt() : 0;
            if (bitrate > bestBitrate) {
               audio = format;
               bestBitrate = bitrate;
            }
         }
      }

      if (video == null || audio == null) {
         return null;
      }

      return this.info(root, video, video.get("url").getAsString(), audio.get("url").getAsString());
   }

   private VideoInfo info(JsonObject root, JsonObject video, String videoUrl, String audioUrl) {
      JsonObject details = root.has("videoDetails") ? root.getAsJsonObject("videoDetails") : null;
      String title = details != null && details.has("title") ? details.get("title").getAsString() : "YouTube";
      String author = details != null && details.has("author") ? details.get("author").getAsString() : "YouTube";
      int seconds = details != null && details.has("lengthSeconds") ? details.get("lengthSeconds").getAsInt() : 0;
      int width = video.has("width") ? video.get("width").getAsInt() : 0;
      int height = video.has("height") ? video.get("height").getAsInt() : 0;
      String quality = video.has("qualityLabel") ? video.get("qualityLabel").getAsString() : height + "p";
      return new VideoInfo(title, author, seconds, videoUrl, audioUrl, width, height, quality);
   }

   private String reason(JsonObject root) {
      if (root == null || !root.has("playabilityStatus")) {
         return "нет ответа";
      }

      JsonObject status = root.getAsJsonObject("playabilityStatus");
      String value = status.has("status") ? status.get("status").getAsString() : "?";
      if (status.has("reason")) {
         value = value + ": " + status.get("reason").getAsString();
      }

      return value;
   }

   private JsonObject playerResponse(String videoId, String client) throws Exception {
      JsonObject body = new JsonObject();
      body.add("context", this.clientContext(client));
      body.addProperty("videoId", videoId);
      body.addProperty("contentCheckOk", true);
      body.addProperty("racyCheckOk", true);
      return JsonParser.parseString(
            this.post("https://www.youtube.com/youtubei/v1/player?key=" + KEY + "&prettyPrint=false", body.toString(), this.clientUserAgent(client))
         )
         .getAsJsonObject();
   }

   private String innertubeStream(String videoId) throws Exception {
      for (String client : new String[]{"ANDROID_VR", "IOS"}) {
         JsonObject root = this.playerResponse(videoId, client);
         JsonObject streaming = root.has("streamingData") ? root.getAsJsonObject("streamingData") : null;
         if (streaming == null) {
            continue;
         }

         String best = null;
         int bestBitrate = -1;
         JsonArray adaptive = streaming.has("adaptiveFormats") ? streaming.getAsJsonArray("adaptiveFormats") : null;

         if (adaptive != null) {
            for (JsonElement element : adaptive) {
               JsonObject format = element.getAsJsonObject();
               String mime = format.has("mimeType") ? format.get("mimeType").getAsString() : "";
               if (!mime.startsWith("audio/mp4") || !format.has("url")) {
                  continue;
               }

               int bitrate = format.has("bitrate") ? format.get("bitrate").getAsInt() : 0;
               if (bitrate > bestBitrate) {
                  bestBitrate = bitrate;
                  best = format.get("url").getAsString();
               }
            }
         }

         if (best != null) {
            return best;
         }

         JsonArray formats = streaming.has("formats") ? streaming.getAsJsonArray("formats") : null;
         if (formats != null) {
            for (JsonElement element : formats) {
               JsonObject format = element.getAsJsonObject();
               String mime = format.has("mimeType") ? format.get("mimeType").getAsString() : "";
               if (mime.contains("mp4") && format.has("url")) {
                  return format.get("url").getAsString();
               }
            }
         }
      }

      return null;
   }

   private JsonObject clientContext(String client) {
      JsonObject entry = new JsonObject();
      entry.addProperty("clientName", client);
      if ("IOS".equals(client)) {
         entry.addProperty("clientVersion", "20.10.4");
         entry.addProperty("deviceMake", "Apple");
         entry.addProperty("deviceModel", "iPhone16,2");
         entry.addProperty("osName", "iPhone");
         entry.addProperty("osVersion", "18.3.2.22D82");
      } else {
         entry.addProperty("clientVersion", VR_VERSION);
         entry.addProperty("androidSdkVersion", 32);
         entry.addProperty("osName", "Android");
         entry.addProperty("osVersion", "12");
      }

      entry.addProperty("hl", "en");
      entry.addProperty("gl", "US");
      JsonObject context = new JsonObject();
      context.add("client", entry);
      return context;
   }

   private String clientUserAgent(String client) {
      return "IOS".equals(client) ? IOS_UA : VR_UA;
   }

   private String post(String url, String body, String userAgent) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("Content-Type", "application/json")
         .header("User-Agent", userAgent)
         .header("Accept-Language", "en-US,en;q=0.9")
         .timeout(Duration.ofSeconds(15))
         .POST(HttpRequest.BodyPublishers.ofString(body))
         .build();
      HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   // ------------------------------------------------------------- piped (резерв)

   private List<SoundCloud.Track> pipedSearch(String query, int limit) throws Exception {
      Exception last = null;

      for (String base : PIPED) {
         try {
            JsonObject root = JsonParser.parseString(
               this.get(base + "/search?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&filter=videos")
            ).getAsJsonObject();
            JsonArray items = root.getAsJsonArray("items");
            List<SoundCloud.Track> tracks = new ArrayList<>();

            if (items == null) {
               continue;
            }

            for (JsonElement element : items) {
               if (tracks.size() >= limit) {
                  break;
               }

               JsonObject item = element.getAsJsonObject();
               if (!"stream".equals(item.has("type") ? item.get("type").getAsString() : "")) {
                  continue;
               }

               String id = videoId(item.has("url") ? item.get("url").getAsString() : "");
               if (id == null) {
                  continue;
               }

               tracks.add(new SoundCloud.Track(
                  item.has("title") ? item.get("title").getAsString() : "?",
                  item.has("uploaderName") ? item.get("uploaderName").getAsString() : "YouTube",
                  item.has("duration") ? item.get("duration").getAsInt() : 0,
                  "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg",
                  List.of(new SoundCloud.Stream("yt:" + id, null, SoundCloud.Kind.M4A, "yt_mp4"))
               ));
            }

            if (!tracks.isEmpty()) {
               return tracks;
            }
         } catch (Exception error) {
            last = error;
         }
      }

      throw last == null ? new IOException("youtube search failed") : last;
   }

   private String pipedStream(String videoId) throws Exception {
      Exception last = null;

      for (String base : PIPED) {
         try {
            JsonObject root = JsonParser.parseString(this.get(base + "/streams/" + videoId)).getAsJsonObject();
            JsonArray videos = root.getAsJsonArray("videoStreams");
            if (videos == null) {
               continue;
            }

            String fallback = null;

            for (JsonElement element : videos) {
               JsonObject stream = element.getAsJsonObject();
               String mime = stream.has("mimeType") ? stream.get("mimeType").getAsString() : "";
               boolean videoOnly = stream.has("videoOnly") && stream.get("videoOnly").getAsBoolean();
               if (videoOnly || !mime.contains("mp4") || !stream.has("url")) {
                  continue;
               }

               String url = stream.get("url").getAsString();
               if (!url.startsWith("http")) {
                  continue;
               }

               if (stream.has("itag") && stream.get("itag").getAsInt() == 18) {
                  return url;
               }

               if (fallback == null) {
                  fallback = url;
               }
            }

            if (fallback != null) {
               return fallback;
            }
         } catch (Exception error) {
            last = error;
         }
      }

      throw last == null ? new IOException("youtube stream failed") : last;
   }

   // ------------------------------------------------------------- утилиты

   public static String videoId(String url) {
      if (url == null || url.isEmpty()) {
         return null;
      }

      if (url.startsWith("yt:")) {
         return url.substring(3);
      }

      int at = url.indexOf("v=");
      if (at >= 0) {
         String id = url.substring(at + 2);
         int amp = id.indexOf('&');
         return amp > 0 ? id.substring(0, amp) : id;
      }

      if (url.contains("youtu.be/")) {
         String id = url.substring(url.indexOf("youtu.be/") + 9);
         int cut = id.indexOf('?');
         return cut > 0 ? id.substring(0, cut) : id;
      }

      return null;
   }

   public static boolean isYouTubeLink(String text) {
      return text.contains("youtube.com/") || text.contains("youtu.be/");
   }

   private static String text(JsonElement element) {
      if (element == null || element.isJsonNull()) {
         return null;
      }

      if (element.isJsonPrimitive()) {
         return element.getAsString();
      }

      JsonObject object = element.getAsJsonObject();
      if (object.has("simpleText")) {
         return object.get("simpleText").getAsString();
      }

      if (object.has("runs")) {
         StringBuilder builder = new StringBuilder();
         for (JsonElement run : object.getAsJsonArray("runs")) {
            JsonObject part = run.getAsJsonObject();
            if (part.has("text")) {
               builder.append(part.get("text").getAsString());
            }
         }

         return builder.toString();
      }

      return null;
   }

   private static int parseDuration(String text) {
      if (text == null || text.isEmpty()) {
         return 0;
      }

      int total = 0;

      for (String part : text.split(":")) {
         try {
            total = total * 60 + Integer.parseInt(part.trim());
         } catch (Exception ignored) {
            return 0;
         }
      }

      return total;
   }

   private String get(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36")
         .header("Accept", "application/json")
         .timeout(Duration.ofSeconds(12))
         .GET()
         .build();
      HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   private static void log(String message) {
      System.err.println("[Music/YT] " + message);
   }
}
