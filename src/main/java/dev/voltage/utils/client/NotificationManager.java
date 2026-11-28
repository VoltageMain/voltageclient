package dev.voltage.utils.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class NotificationManager {
   public static final long DURATION_MS = 2500L;
   public static final long FADE_IN_MS = 160L;
   public static final long FADE_OUT_MS = 220L;
   private static final List<NotificationManager.Entry> entries = new CopyOnWriteArrayList<>();

   public static void push(String moduleName, String categoryIcon, boolean enabled) {
      if (moduleName != null && !moduleName.isEmpty()) {
         long now = System.currentTimeMillis();
         NotificationManager.Kind kind = enabled ? NotificationManager.Kind.ON : NotificationManager.Kind.OFF;
         entries.add(0, new NotificationManager.Entry(moduleName, categoryIcon, enabled, null, kind, now));
      }
   }

   public static void pushCustom(String text, String categoryIcon) {
      if (text != null && !text.isEmpty()) {
         entries.add(0, new NotificationManager.Entry(null, categoryIcon, false, text, NotificationManager.Kind.INFO, System.currentTimeMillis()));
      }
   }

   public static void push(String text, NotificationManager.Kind kind) {
      if (text != null && !text.isEmpty()) {
         entries.add(0, new NotificationManager.Entry(null, null, kind == NotificationManager.Kind.ON, text, kind, System.currentTimeMillis()));
      }
   }

   public static void push(String text, NotificationManager.Kind kind, String accentText) {
      if (text != null && !text.isEmpty()) {
         entries.add(0, new NotificationManager.Entry(null, null, kind == NotificationManager.Kind.ON, text, kind, accentText, System.currentTimeMillis()));
      }
   }

   public static void notify(String text, NotificationManager.Kind kind) {
      if (text != null && !text.isEmpty()) {
         push(stripFormatting(text), kind);
      }
   }

   public static void success(String text) {
      notify(text, NotificationManager.Kind.ON);
   }

   public static void fail(String text) {
      notify(text, NotificationManager.Kind.OFF);
   }

   public static void cooldown(String text) {
      notify(text, NotificationManager.Kind.COOLDOWN);
   }

   public static void info(String text) {
      notify(text, NotificationManager.Kind.INFO);
   }

   private static String stripFormatting(String text) {
      return text != null && !text.isEmpty() ? text.replaceAll("§.", "").trim() : text;
   }

   public static List<NotificationManager.Entry> getActive() {
      long now = System.currentTimeMillis();
      long totalLife = 2880L;
      entries.removeIf(e -> !e.sticky && (e.dismissing && now - e.dismissTime > 220L || now - e.startTime > totalLife));
      return entries;
   }

   public static void removeSticky(String text) {
      if (text != null) {
         entries.removeIf(e -> e.sticky && text.equals(e.displayText()));
      }
   }

   public static void clearSticky() {
      entries.removeIf(e -> e.sticky);
   }

   public static NotificationManager.Entry stickyPreview(String text, NotificationManager.Kind kind) {
      NotificationManager.Entry e = new NotificationManager.Entry(
         null, null, false, text, kind != null ? kind : NotificationManager.Kind.INFO, null, System.currentTimeMillis(), true
      );
      entries.removeIf(x -> x.sticky);
      entries.add(0, e);
      return e;
   }

   public static class Entry {
      public final String moduleName;
      public final String categoryIcon;
      public final boolean enabled;
      public final String customText;
      public final NotificationManager.Kind kind;
      public final String accentText;
      public final long startTime;
      public final boolean sticky;
      public boolean dismissing = false;
      public long dismissTime = 0L;
      public float animY = Float.NaN;
      public float lastAlpha = 1.0F;
      public float appearT = Float.NaN;

      public void dismiss(long now) {
         if (!this.dismissing) {
            this.dismissing = true;
            this.dismissTime = now;
         }
      }

      public Entry(String moduleName, String categoryIcon, boolean enabled, String customText, NotificationManager.Kind kind, long startTime) {
         this(moduleName, categoryIcon, enabled, customText, kind, null, startTime, false);
      }

      public Entry(String moduleName, String categoryIcon, boolean enabled, String customText, NotificationManager.Kind kind, String accentText, long startTime) {
         this(moduleName, categoryIcon, enabled, customText, kind, accentText, startTime, false);
      }

      public Entry(
         String moduleName,
         String categoryIcon,
         boolean enabled,
         String customText,
         NotificationManager.Kind kind,
         String accentText,
         long startTime,
         boolean sticky
      ) {
         this.moduleName = moduleName;
         this.categoryIcon = categoryIcon;
         this.enabled = enabled;
         this.customText = customText;
         this.kind = kind != null ? kind : NotificationManager.Kind.INFO;
         this.accentText = accentText;
         this.startTime = startTime;
         this.sticky = sticky;
      }

      public boolean isCustom() {
         return this.customText != null && !this.customText.isEmpty() && this.kind != NotificationManager.Kind.ON && this.kind != NotificationManager.Kind.OFF;
      }

      public String displayText() {
         if (this.customText == null
            || this.customText.isEmpty()
            || (this.kind == NotificationManager.Kind.ON || this.kind == NotificationManager.Kind.OFF) && this.moduleName != null) {
            if (this.moduleName == null || this.kind != NotificationManager.Kind.ON && this.kind != NotificationManager.Kind.OFF && this.customText != null) {
               return this.customText != null ? this.customText : (this.moduleName != null ? this.moduleName : "");
            } else {
               return "«" + this.moduleName + "» " + (this.enabled ? "включён!" : "выключен!");
            }
         } else {
            return this.customText;
         }
      }

      public String accentPart() {
         if (this.accentText != null && !this.accentText.isEmpty()) {
            return this.accentText;
         } else if (this.moduleName != null && this.kind == NotificationManager.Kind.ON) {
            return "включён!";
         } else {
            return this.moduleName != null && this.kind == NotificationManager.Kind.OFF ? "выключен!" : null;
         }
      }
   }

   public enum Kind {
      ON,
      OFF,
      INFO,
      COOLDOWN,
      INFORMATION,
      PICKUP;
   }
}
