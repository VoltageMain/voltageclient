package dev.voltage.utils.client;

public final class TimerManager {
   private static volatile float timer = 1.0F;

   private TimerManager() {
   }

   public static void setTimer(float value) {
      timer = Math.max(0.05F, value);
   }

   public static void resetTimer() {
      timer = 1.0F;
   }

   public static float getTimer() {
      return timer;
   }

   public static float apply(float targetMillisPerTick) {
      return targetMillisPerTick / timer;
   }
}
