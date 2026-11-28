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

/**
 * AniLibria — официальный API студии озвучки: русские дубли, без регистрации.
 * Отдаёт каталог, поиск, список серий и HLS-ссылки (480/720/1080).
 */
public final class AniLibria {
   public static final String SITE = "https://anilibria.top";

   private static final String UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";

   public record Episode(int ordinal, String name, int duration, String hls480, String hls720, String hls1080) {
      public String hls(int maxHeight) {
         if (maxHeight >= 720 && this.hls720 != null) {
            return this.hls720;
         }

         return this.hls480 != null ? this.hls480 : this.hls720;
      }
   }

   public record Release(
      int id,
      String title,
      String original,
      int year,
      String type,
      int episodesTotal,
      String poster,
      String description,
      List<Episode> episodes
   ) {
      public String display() {
         return this.title == null ? "?" : this.title;
      }
   }

   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(8))
      .followRedirects(HttpClient.Redirect.ALWAYS)
      .build();

   public List<Release> search(String query, int limit) throws Exception {
      String url = SITE + "/api/v1/app/search/releases?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&limit=" + limit;
      JsonElement root = JsonParser.parseString(this.get(url));
      return this.parseList(root);
   }

   public List<Release> latest(int limit) throws Exception {
      return this.parseList(JsonParser.parseString(this.get(SITE + "/api/v1/anime/releases/latest?limit=" + limit)));
   }

   public Release release(int id) throws Exception {
      JsonObject object = JsonParser.parseString(this.get(SITE + "/api/v1/anime/releases/" + id)).getAsJsonObject();
      return this.parseRelease(object);
   }

   /** Плейлист HLS: список сегментов по порядку. */
   public List<String> segments(String playlistUrl) throws Exception {
      String body = this.get(playlistUrl);
      String base = playlistUrl.substring(0, playlistUrl.lastIndexOf('/') + 1);
      List<String> out = new ArrayList<>();

      for (String raw : body.split("\\n")) {
         String line = raw.trim();
         if (line.isEmpty() || line.startsWith("#")) {
            continue;
         }

         out.add(line.startsWith("http") ? line : base + line);
      }

      return out;
   }

   /** Длительности сегментов из #EXTINF. */
   public List<Double> durations(String playlistUrl) throws Exception {
      String body = this.get(playlistUrl);
      List<Double> out = new ArrayList<>();

      for (String raw : body.split("\\n")) {
         String line = raw.trim();
         if (!line.startsWith("#EXTINF:")) {
            continue;
         }

         int comma = line.indexOf(',');
         String value = comma > 0 ? line.substring(8, comma) : line.substring(8);

         try {
            out.add(Double.parseDouble(value.trim()));
         } catch (NumberFormatException ignored) {
            out.add(0.0);
         }
      }

      return out;
   }

   private List<Release> parseList(JsonElement root) {
      List<Release> out = new ArrayList<>();
      if (root == null || !root.isJsonArray()) {
         return out;
      }

      for (JsonElement element : root.getAsJsonArray()) {
         if (element.isJsonObject()) {
            Release release = this.parseRelease(element.getAsJsonObject());
            if (release != null) {
               out.add(release);
            }
         }
      }

      return out;
   }

   private Release parseRelease(JsonObject object) {
      if (object == null || !object.has("id")) {
         return null;
      }

      int id = this.number(object, "id");
      if (id <= 0) {
         return null;
      }
      String title = null;
      String original = null;
      if (object.has("name") && object.get("name").isJsonObject()) {
         JsonObject name = object.getAsJsonObject("name");
         title = this.text(name, "main");
         original = this.text(name, "english");
      }

      int year = this.number(object, "year");
      String type = null;
      if (object.has("type") && object.get("type").isJsonObject()) {
         type = this.text(object.getAsJsonObject("type"), "description");
      }

      int total = this.number(object, "episodes_total");
      String poster = null;
      if (object.has("poster") && object.get("poster").isJsonObject()) {
         JsonObject art = object.getAsJsonObject("poster");
         poster = this.text(art, "src");
         if (poster == null) {
            poster = this.text(art, "preview");
         }

         if (poster != null) {
            poster = poster.startsWith("http") ? poster : SITE + poster;
         }
      }

      String description = this.text(object, "description");
      List<Episode> episodes = new ArrayList<>();
      if (object.has("episodes") && object.get("episodes").isJsonArray()) {
         for (JsonElement element : object.getAsJsonArray("episodes")) {
            if (!element.isJsonObject()) {
               continue;
            }

            JsonObject episode = element.getAsJsonObject();
            int ordinal = this.number(episode, "ordinal");
            int duration = this.number(episode, "duration");
            episodes.add(
               new Episode(
                  ordinal,
                  this.text(episode, "name"),
                  duration,
                  this.text(episode, "hls_480"),
                  this.text(episode, "hls_720"),
                  this.text(episode, "hls_1080")
               )
            );
         }
      }

      episodes.sort((a, b) -> Integer.compare(a.ordinal(), b.ordinal()));
      return new Release(id, title, original, year, type, total, poster, description, episodes);
   }

   private int number(JsonObject object, String key) {
      if (!object.has(key)) {
         return 0;
      }

      JsonElement value = object.get(key);
      if (value == null || value.isJsonNull() || !value.isJsonPrimitive()) {
         return 0;
      }

      try {
         return value.getAsInt();
      } catch (RuntimeException ignored) {
         return 0;
      }
   }

   private String text(JsonObject object, String key) {
      if (!object.has(key) || object.get(key).isJsonNull()) {
         return null;
      }

      JsonElement value = object.get(key);
      return value.isJsonPrimitive() ? value.getAsString() : null;
   }

   private String get(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Accept", "application/json, text/plain, */*")
         .timeout(Duration.ofSeconds(20))
         .GET()
         .build();
      HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }

   public byte[] bytes(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", UA)
         .header("Referer", SITE + "/")
         .timeout(Duration.ofSeconds(30))
         .GET()
         .build();
      HttpResponse<byte[]> response = this.http.send(request, HttpResponse.BodyHandlers.ofByteArray());
      if (response.statusCode() >= 400) {
         throw new IOException("http " + response.statusCode());
      }

      return response.body();
   }
}
