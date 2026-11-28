package dev.voltage.utils.combat;

/**
 * Порт mio ElapsedTimer: миллисекундный таймер с явным сбросом.
 */
public final class ElapsedTimer {
   private long lastResetMillis = -1L;

   public long elapsedMillis() {
      return System.currentTimeMillis() - this.lastResetMillis;
   }

   public void reset() {
      this.lastResetMillis = System.currentTimeMillis();
   }

   public void setTime(long timestampMillis) {
      this.lastResetMillis = timestampMillis;
   }

   public boolean hasElapsed(long millis) {
      return System.currentTimeMillis() - this.lastResetMillis >= millis;
   }

   public boolean hasElapsedAndReset(long millis) {
      boolean elapsed = this.hasElapsed(millis);
      if (elapsed) {
         this.reset();
      }

      return elapsed;
   }

   public void clear() {
      this.lastResetMillis = -1L;
   }
}
