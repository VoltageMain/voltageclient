package dev.voltage.modules.impl.render.lyrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
   private static final Pattern LRC_PATTERN = Pattern.compile("\\[(\\d{1,2}):(\\d{2})\\.(\\d{2,3})\\](.*)");

   private LrcParser() {
   }

   public static List<LyricLine> parse(String lrcContent) {
      if (lrcContent != null && !lrcContent.isBlank()) {
         List<LyricLine> lines = new ArrayList<>();
         String[] rawLines = lrcContent.split("\\r?\\n");

         for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
               Matcher matcher = LRC_PATTERN.matcher(trimmed);
               if (matcher.matches()) {
                  try {
                     long minutes = Long.parseLong(matcher.group(1));
                     long seconds = Long.parseLong(matcher.group(2));
                     String fractionStr = matcher.group(3);
                     long millis = Long.parseLong(fractionStr);
                     if (fractionStr.length() == 2) {
                        millis *= 10L;
                     }

                     long totalTimeMs = minutes * 60000L + seconds * 1000L + millis;
                     String text = matcher.group(4).trim();
                     if (!text.isEmpty()) {
                        lines.add(new LyricLine(totalTimeMs, text));
                     }
                  } catch (NumberFormatException var19) {
                  }
               }
            }
         }

         Collections.sort(lines);
         return lines;
      } else {
         return Collections.emptyList();
      }
   }
}
