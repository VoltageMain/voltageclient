package dev.voltage.api.events;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HolyEventsTracker {
   private static final String HW_EVENTS_URL = "https://api.holyworld.me/v1/events";
   private static final String FT_EVENTS_URL = "https://api.funtime.su/method/events-info";
   private static final String FT_SERVERS_URL = "https://api.funtime.su/method/servers-info";
   private static final String FT_TOKEN = "b8dbfb7.0db72ca12636a26a28d561fedd20bfde";
   private static final long REFRESH_MS = 6000L;
   private static final long MIN_INTERVAL_MS = 1500L;
   private static final long RATE_LIMIT_BACKOFF_MS = 15000L;
   public static final List<String> HW_TYPE_ORDER = List.of(
      "SNOWQUARRY", "SHIP", "PARCELS", "GOLDEN_FORTRESS", "CUBE", "CONTAINER", "CARGO", "MINE", "BOSS", "POSTAL", "JAYCOB"
   );
   public static final Map<String, String> HW_FALLBACK_NAMES = Map.ofEntries(
      Map.entry("SNOWQUARRY", "Цветочная поляна"),
      Map.entry("SHIP", "Таинственный корабль"),
      Map.entry("PARCELS", "Посылка"),
      Map.entry("GOLDEN_FORTRESS", "Золотая лихорадка"),
      Map.entry("CUBE", "Кубик"),
      Map.entry("CONTAINER", "Контейнер"),
      Map.entry("CARGO", "Ценный груз"),
      Map.entry("MINE", "Смертельная шахта"),
      Map.entry("BOSS", "Босс"),
      Map.entry("POSTAL", "Почта"),
      Map.entry("JAYCOB", "Опытный Тыпо")
   );
   public static final Map<String, String> HW_DESCRIPTIONS = Map.ofEntries(
      Map.entry("SNOWQUARRY", "Цветочная локация с ценными ресурсами"),
      Map.entry("SHIP", "Корабль с редкими сундуками"),
      Map.entry("PARCELS", "Случайный сброс ценного лута"),
      Map.entry("GOLDEN_FORTRESS", "Золотая лихорадка с ценными наградами"),
      Map.entry("CUBE", "Таинственный кубик с наградами"),
      Map.entry("CONTAINER", "Контейнер с уникальным лутом"),
      Map.entry("CARGO", "Сброс военного снаряжения"),
      Map.entry("MINE", "Опасная шахта с ценными рудами"),
      Map.entry("BOSS", "Могущественный босс с топ лутом"),
      Map.entry("POSTAL", "Почтовая доставка ресурсов"),
      Map.entry("JAYCOB", "Странствующий торговец Опытный Тыпо")
   );
   public static final List<String> FT_TYPE_ORDER = List.of(
      "AIRDROP", "MYST_BEACON", "BEACON", "DEATH_CHEST", "VOLCANO", "METEOR_RAIN", "ALTAR", "GEYSER", "HELL_MINE"
   );
   public static final Map<String, String> FT_FALLBACK_NAMES = Map.ofEntries(
      Map.entry("AIRDROP", "АирДроп"),
      Map.entry("MYST_BEACON", "Мистический маяк"),
      Map.entry("BEACON", "Маяк убийца"),
      Map.entry("DEATH_CHEST", "Сундук смерти"),
      Map.entry("VOLCANO", "Вулкан"),
      Map.entry("METEOR_RAIN", "Метеоритный дождь"),
      Map.entry("ALTAR", "Алтарь нежити"),
      Map.entry("GEYSER", "Гейзер"),
      Map.entry("HELL_MINE", "Адская шахта")
   );
   public static final Map<String, String> FT_DESCRIPTIONS = Map.ofEntries(
      Map.entry("AIRDROP", "Сброс ценного груза на координатах"),
      Map.entry("MYST_BEACON", "Захват мистического маяка"),
      Map.entry("BEACON", "Опасный маяк с ценными наградами"),
      Map.entry("DEATH_CHEST", "Мистический сундук в опасной зоне"),
      Map.entry("VOLCANO", "Извержение вулкана с ресурсами"),
      Map.entry("METEOR_RAIN", "Падение метеоритов с космическими рудами"),
      Map.entry("ALTAR", "Древний алтарь с испытаниями"),
      Map.entry("GEYSER", "Водный гейзер с артефактами"),
      Map.entry("HELL_MINE", "Опасная адская шахта с топ ресурсами")
   );
   public static final HolyEventsTracker INSTANCE = new HolyEventsTracker();
   private static final ExecutorService HTTP = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "Voltage-Events-HTTP");
      thread.setDaemon(true);
      return thread;
   });
   private final AtomicBoolean fetching = new AtomicBoolean();
   private volatile HolyEventsTracker.ServerType currentServer = HolyEventsTracker.ServerType.HOLYWORLD;
   private volatile List<HolyEventsTracker.EventEntry> hwCachedEvents = List.of();
   private volatile List<HolyEventsTracker.EventEntry> ftCachedEvents = List.of();
   private volatile List<String> cachedFtServers = List.of();
   private volatile long lastFetchTime = 0L;
   private volatile long lastRequestSentTime = 0L;
   private volatile long rateLimitBackoffUntil = 0L;
   private volatile boolean initialized = false;

   private HolyEventsTracker() {
      List<HolyEventsTracker.EventEntry> hwInit = new ArrayList<>();

      for (String type : HW_TYPE_ORDER) {
         hwInit.add(new HolyEventsTracker.EventEntry(type, HW_FALLBACK_NAMES.getOrDefault(type, type), HW_DESCRIPTIONS.getOrDefault(type, ""), List.of()));
      }

      this.hwCachedEvents = List.copyOf(hwInit);
      List<HolyEventsTracker.EventEntry> ftInit = new ArrayList<>();

      for (String type : FT_TYPE_ORDER) {
         ftInit.add(new HolyEventsTracker.EventEntry(type, FT_FALLBACK_NAMES.getOrDefault(type, type), FT_DESCRIPTIONS.getOrDefault(type, ""), List.of()));
      }

      this.ftCachedEvents = List.copyOf(ftInit);
   }

   public HolyEventsTracker.ServerType currentServer() {
      return this.currentServer;
   }

   public void toggleServer() {
      this.currentServer = this.currentServer == HolyEventsTracker.ServerType.HOLYWORLD
         ? HolyEventsTracker.ServerType.FUNTIME
         : HolyEventsTracker.ServerType.HOLYWORLD;
      this.lastFetchTime = 0L;
      this.requestRefresh();
   }

   public List<HolyEventsTracker.EventEntry> getEvents() {
      long now = System.currentTimeMillis();
      if (!this.initialized || now - this.lastFetchTime >= 6000L) {
         this.requestRefresh();
      }

      return this.currentServer == HolyEventsTracker.ServerType.HOLYWORLD ? this.hwCachedEvents : this.ftCachedEvents;
   }

   public void requestRefresh() {
      long now = System.currentTimeMillis();
      if (now >= this.rateLimitBackoffUntil) {
         if (now - this.lastRequestSentTime >= 1500L) {
            if (this.fetching.compareAndSet(false, true)) {
               this.lastFetchTime = now;
               this.lastRequestSentTime = now;
               this.initialized = true;
               HolyEventsTracker.ServerType target = this.currentServer;
               HTTP.execute(() -> {
                  try {
                     if (target == HolyEventsTracker.ServerType.HOLYWORLD) {
                        String json = httpGet("https://api.holyworld.me/v1/events", null);
                        List<HolyEventsTracker.EventEntry> parsed = parseHwEvents(json);
                        if (!parsed.isEmpty()) {
                           this.hwCachedEvents = parsed;
                        }
                     } else {
                        Map<String, String> headers = Map.of("Authorization-Token", "b8dbfb7.0db72ca12636a26a28d561fedd20bfde");
                        if (this.cachedFtServers.isEmpty()) {
                           try {
                              String srvJson = httpGet("https://api.funtime.su/method/servers-info", headers);
                              List<String> list = parseFtServers(srvJson);
                              if (!list.isEmpty()) {
                                 this.cachedFtServers = list;
                              }
                           } catch (Exception var20) {
                           }
                        }

                        List<String> servers = this.cachedFtServers;
                        if (servers.isEmpty()) {
                           List<String> fb = new ArrayList<>();

                           for (int i = 1; i <= 50; i++) {
                              fb.add("anarchy" + i);
                           }

                           servers = fb;
                        }

                        Map<String, HolyEventsTracker.MutableEntry> map = new LinkedHashMap<>();

                        for (String type : FT_TYPE_ORDER) {
                           map.put(type, new HolyEventsTracker.MutableEntry(type, FT_FALLBACK_NAMES.getOrDefault(type, type)));
                        }

                        for (int i = 0; i < servers.size(); i += 30) {
                           int end = Math.min(i + 30, servers.size());
                           List<String> batch = servers.subList(i, end);
                           String srvParam = String.join(",", batch);
                           String url = "https://api.funtime.su/method/events-info?event-type=all&server-type=" + srvParam;

                           try {
                              String json = httpGet(url, headers);
                              parseFtEventsBatch(json, map);
                           } catch (HolyEventsTracker.RateLimitException rle) {
                              throw rle;
                           } catch (Exception var19) {
                           }
                        }

                        List<HolyEventsTracker.EventEntry> result = new ArrayList<>();

                        for (HolyEventsTracker.MutableEntry m : map.values()) {
                           result.add(new HolyEventsTracker.EventEntry(m.type, m.name, FT_DESCRIPTIONS.getOrDefault(m.type, ""), new ArrayList<>(m.servers)));
                        }

                        result.sort(Comparator.<HolyEventsTracker.EventEntry>comparingInt(ex -> {
                           int index = FT_TYPE_ORDER.indexOf(ex.id());
                           return index < 0 ? Integer.MAX_VALUE : index;
                        }).thenComparing(HolyEventsTracker.EventEntry::displayName));
                        if (!result.isEmpty()) {
                           this.ftCachedEvents = List.copyOf(result);
                        }
                     }
                  } catch (HolyEventsTracker.RateLimitException e) {
                     this.rateLimitBackoffUntil = System.currentTimeMillis() + 15000L;
                  } catch (Exception var22) {
                  } finally {
                     this.fetching.set(false);
                  }
               });
            }
         }
      }
   }

   public boolean isFetching() {
      return this.fetching.get();
   }

   private static String httpGet(String url, Map<String, String> headers) throws Exception {
      HttpURLConnection connection = (HttpURLConnection)URI.create(url).toURL().openConnection();
      connection.setRequestMethod("GET");
      connection.setConnectTimeout(6000);
      connection.setReadTimeout(6000);
      connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
      if (headers != null) {
         for (Entry<String, String> h : headers.entrySet()) {
            connection.setRequestProperty(h.getKey(), h.getValue());
         }
      }

      try {
         int code = connection.getResponseCode();
         if (code == 402) {
            throw new HolyEventsTracker.RateLimitException();
         }

         try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();

            String line;
            while ((line = reader.readLine()) != null) {
               out.append(line);
            }

            return out.toString();
         }
      } finally {
         connection.disconnect();
      }
   }

   private static List<String> parseFtServers(String json) {
      try {
         JsonObject root = JsonParser.parseString(json).getAsJsonObject();
         if (root.has("response") && root.get("response").isJsonArray()) {
            List<String> list = new ArrayList<>();

            for (JsonElement e : root.getAsJsonArray("response")) {
               if (e.isJsonPrimitive()) {
                  list.add(e.getAsString());
               }
            }

            return list;
         }
      } catch (Exception var5) {
      }

      return List.of();
   }

   private static void parseFtEventsBatch(String json, Map<String, HolyEventsTracker.MutableEntry> map) {
      try {
         JsonObject root = JsonParser.parseString(json).getAsJsonObject();
         if (!root.has("response") || !root.get("response").isJsonArray()) {
            return;
         }

         for (JsonElement itemElem : root.getAsJsonArray("response")) {
            if (itemElem.isJsonObject()) {
               JsonObject srvObj = itemElem.getAsJsonObject();
               String srvName = string(srvObj, "server", "");
               int srvNum = serverNumber(srvName);
               if (srvNum > 0 && srvObj.has("events") && srvObj.get("events").isJsonArray()) {
                  for (JsonElement evElem : srvObj.getAsJsonArray("events")) {
                     if (evElem.isJsonObject()) {
                        JsonObject evObj = evElem.getAsJsonObject();
                        String rawId = string(evObj, "id", "");
                        if (!rawId.isBlank()) {
                           String typeKey = matchFtId(rawId);
                           String displayName = FT_FALLBACK_NAMES.getOrDefault(typeKey, rawId);
                           HolyEventsTracker.MutableEntry entry = map.computeIfAbsent(typeKey, k -> new HolyEventsTracker.MutableEntry(typeKey, displayName));
                           entry.servers.add(srvNum);
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception var15) {
      }
   }

   private static List<HolyEventsTracker.EventEntry> parseHwEvents(String json) {
      JsonObject root = JsonParser.parseString(json).getAsJsonObject();
      Map<String, HolyEventsTracker.MutableEntry> map = new LinkedHashMap<>();

      for (String type : HW_TYPE_ORDER) {
         map.put(type, new HolyEventsTracker.MutableEntry(type, HW_FALLBACK_NAMES.getOrDefault(type, type)));
      }

      for (Entry<String, JsonElement> server : root.entrySet()) {
         if (server.getValue().isJsonArray()) {
            int number = serverNumber(server.getKey());
            if (number > 0) {
               for (JsonElement element : server.getValue().getAsJsonArray()) {
                  if (element.isJsonObject()) {
                     JsonObject obj = element.getAsJsonObject();
                     String type = string(obj, "id", "UNKNOWN");
                     JsonObject meta = obj.has("metadata") && obj.get("metadata").isJsonObject() ? obj.getAsJsonObject("metadata") : new JsonObject();
                     String name = string(meta, "displayName", HW_FALLBACK_NAMES.getOrDefault(type, type));
                     HolyEventsTracker.MutableEntry entry = map.computeIfAbsent(type, k -> new HolyEventsTracker.MutableEntry(type, name));
                     if (entry.name == null || entry.name.isBlank() || entry.name.equals(entry.type)) {
                        entry.name = name;
                     }

                     entry.servers.add(number);
                  }
               }
            }
         }
      }

      List<HolyEventsTracker.EventEntry> result = new ArrayList<>();

      for (HolyEventsTracker.MutableEntry m : map.values()) {
         result.add(new HolyEventsTracker.EventEntry(m.type, m.name, HW_DESCRIPTIONS.getOrDefault(m.type, ""), new ArrayList<>(m.servers)));
      }

      result.sort(Comparator.<HolyEventsTracker.EventEntry>comparingInt(e -> {
         int index = HW_TYPE_ORDER.indexOf(e.id());
         return index < 0 ? Integer.MAX_VALUE : index;
      }).thenComparing(HolyEventsTracker.EventEntry::displayName));
      return List.copyOf(result);
   }

   private static String matchFtId(String rawId) {
      String lower = rawId.toLowerCase(Locale.ROOT);
      if (lower.contains("airdrop") || lower.contains("аир")) {
         return "AIRDROP";
      } else if (lower.contains("myst_beacon") || lower.contains("myst")) {
         return "MYST_BEACON";
      } else if (lower.contains("beacon") || lower.contains("маяк")) {
         return "BEACON";
      } else if (lower.contains("deathchest") || lower.contains("death") || lower.contains("смерт")) {
         return "DEATH_CHEST";
      } else if (lower.contains("vulkan") || lower.contains("volcano") || lower.contains("вулкан")) {
         return "VOLCANO";
      } else if (lower.contains("meteor") || lower.contains("метеор")) {
         return "METEOR_RAIN";
      } else if (lower.contains("altar") || lower.contains("алтар")) {
         return "ALTAR";
      } else if (lower.contains("geyser") || lower.contains("гейзер")) {
         return "GEYSER";
      } else {
         return !lower.contains("hellm") && !lower.contains("шахт") && !lower.contains("mine") ? rawId.toUpperCase(Locale.ROOT) : "HELL_MINE";
      }
   }

   private static int serverNumber(String key) {
      if (key != null && !key.isBlank()) {
         int split = key.lastIndexOf(95);
         if (split >= 0 && split + 1 < key.length()) {
            try {
               return Integer.parseInt(key.substring(split + 1));
            } catch (NumberFormatException var6) {
            }
         }

         StringBuilder digits = new StringBuilder();

         for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (Character.isDigit(c)) {
               digits.append(c);
            }
         }

         if (!digits.isEmpty()) {
            try {
               return Integer.parseInt(digits.toString());
            } catch (NumberFormatException var5) {
            }
         }

         return 0;
      } else {
         return 0;
      }
   }

   private static String string(JsonObject object, String key, String fallback) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : fallback;
   }

   public record EventEntry(
      String id, String displayName, String description, List<Integer> servers
   ) {
      public EventEntry {
      }
   }

   private static final class MutableEntry {
      private final String type;
      private String name;
      private final Set<Integer> servers = new TreeSet<>();

      private MutableEntry(String type, String name) {
         this.type = type;
         this.name = name;
      }
   }

   private static final class RateLimitException extends Exception {
   }

   public enum ServerType {
      HOLYWORLD("HW", "HolyWorld"),
      FUNTIME("FT", "FunTime");

      private final String code;
      private final String displayName;

      ServerType(String code, String displayName) {
         this.code = code;
         this.displayName = displayName;
      }

      public String code() {
         return this.code;
      }

      public String displayName() {
         return this.displayName;
      }
   }
}
