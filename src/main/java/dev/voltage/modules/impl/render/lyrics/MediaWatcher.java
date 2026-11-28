package dev.voltage.modules.impl.render.lyrics;

import by.bonenaut7.mediatransport4j.api.MediaSession;
import by.bonenaut7.mediatransport4j.api.MediaTransport;
import java.util.List;

public final class MediaWatcher {
   private static final long POLL_INTERVAL_MS = 250L;
   private static volatile boolean started = false;
   private static volatile MediaWatcher.Snapshot snapshot;
   private static volatile String lastError = "не запущен";
   private static Thread thread;

   private MediaWatcher() {
   }

   public static synchronized void ensureStarted() {
      if (!started) {
         started = true;
         lastError = "";
         thread = new Thread(MediaWatcher::run, "MediaWatcher");
         thread.setDaemon(true);
         thread.start();
      }
   }

   public static synchronized void stop() {
      started = false;
      thread = null;
      snapshot = null;
      lastError = "остановлен";
   }

   public static MediaWatcher.Snapshot latest() {
      return snapshot;
   }

   public static String lastError() {
      return lastError;
   }

   private static void run() {
      boolean attemptedInit = false;

      while (started) {
         if (!attemptedInit) {
            try {
               MediaTransport.init();
            } catch (Throwable t) {
               lastError = "init: " + describe(t);
            }

            attemptedInit = true;
         }

         try {
            List<MediaSession> sessions = MediaTransport.getMediaSessions();
            if (sessions != null && !sessions.isEmpty()) {
               snapshot = readSession(sessions.get(0));
               lastError = "";
            } else {
               snapshot = null;
               lastError = "нет активных медиа-сессий";
            }
         } catch (Throwable t) {
            snapshot = null;
            lastError = describe(t);
            attemptedInit = false;
         }

         sleepQuiet(250L);
      }
   }

   private static MediaWatcher.Snapshot readSession(MediaSession session) {
      String title = session.getTitle() != null ? session.getTitle() : "";
      String artist = session.getArtist() != null ? session.getArtist() : "";
      long positionMs = normalizeToMs(session.getPosition());
      MediaWatcher.Status status = session.isPlaying() ? MediaWatcher.Status.PLAYING : MediaWatcher.Status.PAUSED;
      return new MediaWatcher.Snapshot(title.trim(), artist.trim(), status, Math.max(0L, positionMs));
   }

   private static long normalizeToMs(long value) {
      return value > 0L && value < 10000L ? value * 1000L : value;
   }

   private static void sleepQuiet(long ms) {
      try {
         Thread.sleep(ms);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }

   private static String describe(Throwable t) {
      String msg = t.getMessage();
      return t.getClass().getSimpleName() + (msg != null ? ": " + msg : "");
   }

   public record Snapshot(String title, String artist, MediaWatcher.Status status, long positionMs) {
      public Snapshot {
      }
   }

   public enum Status {
      PLAYING,
      PAUSED;
   }
}
