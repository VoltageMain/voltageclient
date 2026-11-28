package dev.voltage.utils.client;

import dev.voltage.mixin.BossHealthOverlayAccessor;
import dev.voltage.utils.math.TimerUtils;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class ServerUtil {
   private static final TimerUtils pvpWatch = new TimerUtils();
   private static String server = "Vanilla";
   private static int anarchy = -1;
   private static final Pattern PVP_TIMER_PATTERN = Pattern.compile("(\\d+)\\s*(?:сек(?:унд[ыа]?)?|sec(?:onds?)?|с|s)?", 2);

   private ServerUtil() {
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.getConnection() != null) {
         server = resolveServer(mc);
         anarchy = resolveAnarchy(mc, server);
         if (inPvp(mc)) {
            pvpWatch.reset();
         }
      } else {
         server = "Vanilla";
         anarchy = -1;
      }
   }

   public static String getServer() {
      return server;
   }

   public static int getAnarchy() {
      return anarchy;
   }

   public static boolean isPvp() {
      return !pvpWatch.finished(500L);
   }

   public static boolean isFunTime() {
      return "FunTime".equals(server);
   }

   public static boolean isSpookyTime() {
      return "SpookyTime".equals(server);
   }

   public static boolean isCopyTime() {
      return isFunTime() || isSpookyTime() || "CopyTime".equals(server);
   }

   public static boolean isHolyWorld() {
      return "HolyWorld".equals(server);
   }

   public static boolean isReallyWorld() {
      return "ReallyWorld".equals(server);
   }

   public static boolean isSupported() {
      return isHolyWorld() || isReallyWorld() || isSpookyTime() || isFunTime() || isCopyTime();
   }

   private static String resolveServer(Minecraft mc) {
      ServerData data = mc.getCurrentServer();
      String ip = data != null && data.ip != null ? data.ip.toLowerCase(Locale.ROOT) : "";
      String brand = mc.getConnection().serverBrand();
      brand = brand != null ? brand.toLowerCase(Locale.ROOT) : "";
      if (brand.contains("botfilter")) {
         return "FunTime";
      }

      if (brand.contains("spooky") && brand.contains("core")) {
         return "SpookyTime";
      }

      if (ip.contains("funtime") || ip.contains("skytime") || ip.contains("space-times") || ip.contains("funsky")) {
         return "CopyTime";
      }

      if (brand.contains("holyworld") || brand.contains("vk.com/idwok")) {
         return "HolyWorld";
      }

      if (ip.contains("reallyworld")) {
         return "ReallyWorld";
      }

      if (mc.level != null) {
         Objective objective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
         if (objective != null) {
            String title = objective.getDisplayName().getString();
            if (title != null) {
               String lower = title.toLowerCase(Locale.ROOT);
               if (title.equals("HolyWorld.me") || title.equals("HolyWorld") || lower.contains("holyworld")) {
                  return "HolyWorld";
               }

               if (title.contains("Анархия-") || lower.contains("anarchy")) {
                  if (brand.contains("spooky")) {
                     return "SpookyTime";
                  }

                  return "FunTime";
               }
            }
         }
      }

      return "Vanilla";
   }

   private static int resolveAnarchy(Minecraft mc, String currentServer) {
      if (mc.level == null) {
         return -1;
      }

      Scoreboard scoreboard = mc.level.getScoreboard();
      Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
      if (objective == null) {
         return -1;
      }

      return switch (currentServer) {
         case "FunTime", "SpookyTime", "CopyTime" -> parseFunTimeAnarchy(scoreboard, objective);
         case "HolyWorld" -> parseHolyWorldAnarchy(scoreboard, objective);
         case "ReallyWorld" -> parseReallyWorldAnarchy(objective);
         default -> -1;
      };
   }

   private static int parseFunTimeAnarchy(Scoreboard scoreboard, Objective objective) {
      String title = objective.getDisplayName().getString();
      int fromTitle = parseAfterMarker(title, "Анархия-");
      if (fromTitle > 0) {
         return fromTitle;
      }

      for (PlayerScoreEntry entry : sortedEntries(scoreboard, objective)) {
         String text = decorate(scoreboard, entry);
         int value = parseAfterMarker(text, "Анархия-");
         if (value > 0) {
            return value;
         }
      }

      return -1;
   }

   private static int parseHolyWorldAnarchy(Scoreboard scoreboard, Objective objective) {
      List<PlayerScoreEntry> entries = sortedEntries(scoreboard, objective);
      if (!entries.isEmpty()) {
         String last = decorate(scoreboard, entries.get(entries.size() - 1));
         int value = parseAfterHash(last);
         if (value > 0) {
            return value;
         }
      }

      for (PlayerScoreEntry entry : entries) {
         String text = decorate(scoreboard, entry);
         if (!text.isEmpty() && !text.contains("Клан:") && !text.contains("Трио:")) {
            int value = parseAfterHash(text);
            if (value > 0) {
               return value;
            }
         }
      }

      return -1;
   }

   private static int parseReallyWorldAnarchy(Objective objective) {
      return parseAfterHash(objective.getDisplayName().getString());
   }

   private static List<PlayerScoreEntry> sortedEntries(Scoreboard scoreboard, Objective objective) {
      return scoreboard.listPlayerScores(objective)
         .stream()
         .filter(e -> e != null && !e.isHidden())
         .sorted(Comparator.comparingInt(PlayerScoreEntry::value).reversed())
         .toList();
   }

   private static String decorate(Scoreboard scoreboard, PlayerScoreEntry entry) {
      Component base = entry.display() != null ? entry.display() : entry.ownerName();
      if (base == null) {
         base = Component.literal(entry.owner() != null ? entry.owner() : "");
      }

      PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
      return team == null ? base.getString() : PlayerTeam.formatNameForTeam(team, base).getString();
   }

   private static int parseAfterMarker(String text, String marker) {
      if (text != null && text.contains(marker)) {
         String[] parts = text.split(marker, 2);
         return parts.length < 2 ? -1 : parseLeadingInt(parts[1].trim());
      } else {
         return -1;
      }
   }

   private static int parseAfterHash(String text) {
      if (text == null) {
         return -1;
      }

      int idx = text.indexOf(35);
      return idx >= 0 && idx + 1 < text.length() ? parseLeadingInt(text.substring(idx + 1).trim()) : -1;
   }

   public static int parseLeadingInt(String s) {
      if (s != null && !s.isEmpty()) {
         StringBuilder num = new StringBuilder();

         for (char c : s.toCharArray()) {
            if (Character.isDigit(c)) {
               num.append(c);
            } else if (num.length() > 0) {
               break;
            }
         }

         if (num.isEmpty()) {
            return -1;
         }

         try {
            return Integer.parseInt(num.toString());
         } catch (NumberFormatException e) {
            return -1;
         }
      } else {
         return -1;
      }
   }

   public static boolean isPvpBossbar(String rawText) {
      if (rawText != null && !rawText.isBlank()) {
         String text = rawText.toLowerCase(Locale.ROOT);
         if (text.contains("разбойник") || text.contains("рейд") || text.contains("набег")) {
            return false;
         }

         if (!text.contains("окончен")
            && !text.contains("завершен")
            && !text.contains("вы вышли")
            && !text.contains("конец")
            && !text.contains("не в бою")
            && !text.contains("прошел")) {
            boolean hasKeyword = text.contains("pvp")
               || text.contains("пвп")
               || text.contains("режим боя")
               || text.contains("в бою")
               || text.contains("до конца боя")
               || text.contains("combat");
            if (!hasKeyword
               && (text.contains("бой") || text.contains("боя"))
               && !text.contains("отбой")
               && !text.contains("любой")
               && !text.contains("сбой")
               && !text.contains("прибой")) {
               hasKeyword = true;
            }

            if (!hasKeyword) {
               return false;
            }

            Matcher matcher = PVP_TIMER_PATTERN.matcher(text);
            if (matcher.find()) {
               try {
                  long sec = Long.parseLong(matcher.group(1));
                  return sec > 0L;
               } catch (NumberFormatException var6) {
               }
            }

            return text.contains("режим боя") || text.contains("в бою") || text.contains("pvp") || text.contains("пвп");
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean inPvp(Minecraft mc) {
      if (mc.gui != null && mc.gui.hud != null) {
         BossHealthOverlay overlay = mc.gui.hud.getBossOverlay();
         if (overlay == null) {
            return false;
         }

         Map<?, LerpingBossEvent> events = ((BossHealthOverlayAccessor)overlay).voltage$getEvents();
         if (events != null && !events.isEmpty()) {
            for (LerpingBossEvent event : events.values()) {
               String name = event.getName().getString();
               if (isPvpBossbar(name)) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
