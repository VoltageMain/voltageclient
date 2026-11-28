package dev.voltage.modules.impl.player.autobuy;

import dev.voltage.utils.chat.ChatUtils;

// Telegram RAT полностью вырезан: никакого сетевого опроса, никаких удалённых
// команд (/on /off /sell /screen /restart), никакой отправки скриншотов.
// Методы оставлены как no-op/local-only заглушки, чтобы вызывающий код
// (AutoBuyController, Voltage) компилировался без изменений, а уведомления
// показывались локально в чат игры вместо отправки в Telegram.
public final class TelegramAutoBuyBot {
   public static final TelegramAutoBuyBot INSTANCE = new TelegramAutoBuyBot();

   private TelegramAutoBuyBot() {
   }

   public synchronized void tick() {
   }

   public synchronized void shutdown() {
   }

   public void sendScreen() {
   }

   public void sendMessage(String message) {
      if (message != null && !message.isBlank()) {
         ChatUtils.sendMessage(message);
      }
   }

   public void notifyPurchase(String itemName, int count, long price, int ping) {
      // Раньше сюда прикладывался скриншот экрана и уходил в Telegram.
      // Теперь только локальное сообщение в чат, без скриншотов и без сети.
      String caption = "Куплено: " + itemName + " (x" + count + ")"
         + "\nЦена: " + HolyPriceParser.formatPrice(price)
         + "\nПинг: " + (ping > 0 ? ping + " мс" : "—");
      ChatUtils.sendMessage(caption);
   }
}
