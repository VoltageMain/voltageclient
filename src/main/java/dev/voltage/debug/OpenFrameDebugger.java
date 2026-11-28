package dev.voltage.debug;

// Скриншотер отладочных кадров полностью вырезан: никаких Screenshot.takeScreenshot,
// никакой записи PNG на диск. Методы оставлены как no-op, чтобы вызывающий код
// компилировался без изменений.
public final class OpenFrameDebugger {
   private OpenFrameDebugger() {
   }

   public static boolean isEnabled() {
      return false;
   }

   public static void onGuiOpen() {
   }

   public static void endFrame() {
   }
}
