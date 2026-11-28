package dev.voltage.modules.impl.misc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.utils.client.TelegramBot;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.item.ItemStack;

/**
 * Telegram — удалённое управление клиентом через своего бота.
 * <p>
 * Токен от @BotFather, {@code /start <пароль>} привязывает чат. Дальше бот
 * выполняет команды, заходит на сервера, показывает инвентарь, статус, включает
 * модули и присылает скриншоты.
 */
public final class Telegram extends Module {
   public static Telegram INSTANCE;

   private static final String HELP = """
      Команды:
      /menu — кнопки управления
      /status — сервер, ХП, координаты, пинг
      /pos — координаты
      /inv — инвентарь
      /server — текущий сервер
      /join <ip[:port]> — зайти на сервер
      /leave — выйти в меню
      /say <текст> — написать в чат
      /cmd <команда> — выполнить команду
      /mods — список модулей
      /on <модуль> · /off <модуль>
      /screen — скриншот окна""";

   private final TextSetting token = this.setting(new TextSetting("Токен", "Основное", ""));
   private final TextSetting password = this.setting(new TextSetting("Пароль", "Основное", "voltage"));
   private final TextSetting chat = this.setting(new TextSetting("Chat ID", "Основное", ""));
   private final BooleanSetting allowChat = this.setting(new BooleanSetting("Чат и команды", "Разрешения", true));
   private final BooleanSetting allowModules = this.setting(new BooleanSetting("Модули", "Разрешения", true));
   private final BooleanSetting allowServers = this.setting(new BooleanSetting("Сервера", "Разрешения", true));
   private final BooleanSetting allowScreens = this.setting(new BooleanSetting("Скриншоты", "Разрешения", true));

   private volatile TelegramBot bot;
   private volatile String runningToken = "";
   private volatile CompletableFuture<Shot> pendingShot;

   public Telegram() {
      super("Telegram", "Управление клиентом через своего телеграм-бота", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.restart();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.shutdown();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      String current = this.token.get() == null ? "" : this.token.get().trim();
      if (!current.equals(this.runningToken)) {
         this.restart();
      }
   }

   // ------------------------------------------------------------- бот

   private void restart() {
      this.shutdown();
      String value = this.token.get() == null ? "" : this.token.get().trim();
      this.runningToken = value;
      if (value.isEmpty()) {
         return;
      }

      TelegramBot created = new TelegramBot(value, new TelegramBot.Handler() {
         @Override
         public String onMessage(long chatId, String text) {
            return Telegram.this.handle(chatId, text);
         }

         @Override
         public String onCallback(long chatId, String data, int messageId) {
            return Telegram.this.handleCallback(chatId, data, messageId);
         }
      });
      this.bot = created;
      created.start();
      Thread menu = new Thread(() -> created.setCommands(this.commandMenu()), "voltage-telegram-menu");
      menu.setDaemon(true);
      menu.start();
   }

   private void shutdown() {
      TelegramBot current = this.bot;
      this.bot = null;
      this.runningToken = this.token.get() == null ? "" : this.token.get().trim();
      if (current != null) {
         current.stop();
      }
   }

   /** Меню команд в самом Telegram: появляется по "/" в чате с ботом. */
   private JsonArray commandMenu() {
      JsonArray list = new JsonArray();
      this.addCommand(list, "start", "Привязать чат по паролю");
      this.addCommand(list, "status", "Сервер, ХП, координаты, пинг");
      this.addCommand(list, "pos", "Координаты игрока");
      this.addCommand(list, "inv", "Инвентарь и броня");
      this.addCommand(list, "server", "Текущий сервер");
      this.addCommand(list, "join", "Зайти на сервер: ip[:port]");
      this.addCommand(list, "leave", "Выйти в меню");
      this.addCommand(list, "say", "Написать в чат сервера");
      this.addCommand(list, "cmd", "Выполнить команду сервера");
      this.addCommand(list, "mods", "Список модулей");
      this.addCommand(list, "on", "Включить модуль");
      this.addCommand(list, "off", "Выключить модуль");
      this.addCommand(list, "screen", "Скриншот окна игры");
      this.addCommand(list, "help", "Показать список команд");
      return list;
   }

   private void addCommand(JsonArray list, String command, String description) {
      JsonObject item = new JsonObject();
      item.addProperty("command", command);
      item.addProperty("description", description);
      list.add(item);
   }

   private boolean authorized(long chatId) {
      String stored = this.chat.get();
      return stored != null && !stored.isBlank() && stored.trim().equals(String.valueOf(chatId));
   }

   private String handle(long chatId, String raw) {
      String text = raw == null ? "" : raw.trim();
      if (text.isEmpty()) {
         return null;
      }

      String lower = text.toLowerCase(Locale.ROOT);
      if (!this.authorized(chatId)) {
         if (!lower.startsWith("/start")) {
            return "Нет доступа. /start <пароль>";
         }

         String pass = text.length() > 6 ? text.substring(6).trim() : "";
         if (!pass.isEmpty() && pass.equals(this.password.get())) {
            this.chat.set(String.valueOf(chatId));
            return "Доступ разрешён. /help — список команд";
         }

         return "Неверный пароль. /start <пароль>";
      }

      if (lower.startsWith("/start")) {
         return this.menu(chatId);
      }

      if (lower.startsWith("/menu")) {
         return this.menu(chatId);
      }

      if (lower.startsWith("/help")) {
         return HELP;
      }

      if (lower.startsWith("/status")) {
         return this.onClient(this::statusText);
      }

      if (lower.startsWith("/pos")) {
         return this.onClient(this::positionText);
      }

      if (lower.startsWith("/inv")) {
         return this.onClient(this::inventoryText);
      }

      if (lower.startsWith("/server")) {
         return this.onClient(this::serverText);
      }

      if (lower.startsWith("/join")) {
         if (!this.allowServers.get()) {
            return "Вход на сервера выключен";
         }

         String arg = text.length() > 5 ? text.substring(5).trim() : "";
         if (arg.isEmpty()) {
            return "Формат: /join play.example.com:25565";
         }

         return this.joinServer(arg);
      }

      if (lower.startsWith("/leave")) {
         if (!this.allowServers.get()) {
            return "Выход с сервера выключен";
         }

         return this.leaveServer();
      }

      if (lower.startsWith("/say")) {
         if (!this.allowChat.get()) {
            return "Отправка в чат выключена";
         }

         String arg = text.length() > 4 ? text.substring(4).trim() : "";
         if (arg.isEmpty()) {
            return "Формат: /say текст";
         }

         return this.onClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() == null) {
               return "Не подключён к серверу";
            }

            mc.getConnection().sendChat(arg);
            return "Отправлено";
         });
      }

      if (lower.startsWith("/cmd")) {
         if (!this.allowChat.get()) {
            return "Команды выключены";
         }

         String arg = text.length() > 4 ? text.substring(4).trim() : "";
         if (arg.isEmpty()) {
            return "Формат: /cmd команда";
         }

         String command = arg.startsWith("/") ? arg.substring(1) : arg;
         return this.onClient(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() == null) {
               return "Не подключён к серверу";
            }

            mc.getConnection().sendCommand(command);
            return "/" + command;
         });
      }

      if (lower.startsWith("/mods")) {
         return this.onClient(this::modulesText);
      }

      if (lower.startsWith("/on") || lower.startsWith("/off")) {
         if (!this.allowModules.get()) {
            return "Управление модулями выключено";
         }

         boolean enable = lower.startsWith("/on");
         int offset = enable ? 3 : 4;
         String arg = text.length() > offset ? text.substring(offset).trim() : "";
         if (arg.isEmpty()) {
            return "Формат: " + (enable ? "/on" : "/off") + " <модуль>";
         }

         return this.onClient(() -> this.setModule(arg, enable));
      }

      if (lower.startsWith("/screen")) {
         if (!this.allowScreens.get()) {
            return "Скриншоты выключены";
         }

         return this.sendScreenshot(chatId);
      }

      if (text.startsWith("/")) {
         return "Неизвестная команда. /help";
      }

      return "Неизвестная команда. /help";
   }

   // ------------------------------------------------------------- кнопки

   private static final String MENU_TEXT = "Управление voltage\nВыбери действие:";
   private static final int MODULES_PER_PAGE = 10;

   private static JsonObject button(String text, String data) {
      JsonObject item = new JsonObject();
      item.addProperty("text", text);
      item.addProperty("callback_data", data);
      return item;
   }

   private static JsonArray row(JsonObject... buttons) {
      JsonArray line = new JsonArray();
      for (JsonObject button : buttons) {
         line.add(button);
      }

      return line;
   }

   private static JsonObject keyboard(JsonArray rows) {
      JsonObject markup = new JsonObject();
      markup.add("inline_keyboard", rows);
      return markup;
   }

   private static int number(String value) {
      try {
         return Integer.parseInt(value.trim());
      } catch (RuntimeException ignored) {
         return -1;
      }
   }

   private JsonObject mainMenu() {
      JsonArray rows = new JsonArray();
      rows.add(row(button("Статус", "status"), button("Инвентарь", "inv")));
      rows.add(row(button("Скриншот", "screen"), button("Сервер", "server")));
      rows.add(row(button("Модули", "mods"), button("Позиция", "pos")));
      rows.add(row(button("Выйти в меню", "leave"), button("Закрыть", "close")));
      return keyboard(rows);
   }

   private String menu(long chatId) {
      TelegramBot api = this.bot;
      if (api == null) {
         return "Бот не запущен";
      }

      api.sendMessage(chatId, MENU_TEXT, this.mainMenu());
      return null;
   }

   private String handleCallback(long chatId, String data, int messageId) {
      if (!this.authorized(chatId)) {
         return "Нет доступа. /start <пароль>";
      }

      TelegramBot api = this.bot;
      if (api == null) {
         return "Бот не запущен";
      }

      String action = data == null ? "" : data.trim();
      if (action.isEmpty() || action.equals("menu")) {
         api.editMessage(chatId, messageId, MENU_TEXT, this.mainMenu());
         return null;
      }

      if (action.equals("close")) {
         api.editMessage(chatId, messageId, "Меню закрыто. /menu — открыть снова", null);
         return null;
      }

      if (action.equals("status")) {
         api.editMessage(chatId, messageId, this.onClient(this::statusText), this.mainMenu());
         return null;
      }

      if (action.equals("inv")) {
         api.editMessage(chatId, messageId, this.onClient(this::inventoryText), this.mainMenu());
         return null;
      }

      if (action.equals("server")) {
         api.editMessage(chatId, messageId, this.onClient(this::serverText), this.mainMenu());
         return null;
      }

      if (action.equals("screen")) {
         return this.sendScreenshot(chatId);
      }

      if (action.equals("pos")) {
         api.editMessage(chatId, messageId, this.onClient(this::positionText), this.mainMenu());
         return null;
      }

      if (action.equals("leave")) {
         JsonArray rows = new JsonArray();
         rows.add(row(button("Да, выйти", "leave!"), button("Отмена", "menu")));
         api.editMessage(chatId, messageId, "Выйти на главный экран?", keyboard(rows));
         return null;
      }

      if (action.equals("leave!")) {
         api.editMessage(chatId, messageId, this.leaveServer(), this.mainMenu());
         return null;
      }

      if (action.startsWith("mods")) {
         int colon = action.indexOf(':');
         int page = colon > 0 ? number(action.substring(colon + 1)) : 0;
         Panel panel = this.buildModules(page);
         api.editMessage(chatId, messageId, panel.text(), panel.markup());
         return null;
      }

      if (action.startsWith("m:")) {
         String[] parts = action.split(":");
         if (parts.length < 3) {
            return null;
         }

         if (!this.allowModules.get()) {
            return "Управление модулями выключено";
         }

         int page = number(parts[1]);
         int index = number(parts[2]);
         String result = this.onClient(() -> this.toggleModule(index));
         if (result == null || result.startsWith("Модуль не найден")) {
            api.sendMessage(chatId, result == null ? "Модуль не найден" : result);
            return null;
         }

         Panel panel = this.buildModules(page);
         api.editMessage(chatId, messageId, panel.text(), panel.markup());
         return null;
      }

      return null;
   }

   private Panel buildModules(int page) {
      List<Module> all = ClientCore.INSTANCE.modules().modules();
      int pages = Math.max(1, (all.size() + MODULES_PER_PAGE - 1) / MODULES_PER_PAGE);
      int current = Math.max(0, Math.min(page, pages - 1));
      JsonArray rows = new JsonArray();
      int from = current * MODULES_PER_PAGE;
      int to = Math.min(all.size(), from + MODULES_PER_PAGE);

      for (int i = from; i < to; i += 2) {
         JsonArray line = new JsonArray();
         for (int j = i; j < Math.min(to, i + 2); j++) {
            Module module = all.get(j);
            line.add(button((module.isEnabled() ? "[+] " : "[-] ") + module.name(), "m:" + current + ":" + j));
         }

         rows.add(line);
      }

      JsonArray nav = new JsonArray();
      nav.add(button("<", "mods:" + Math.max(0, current - 1)));
      nav.add(button("Меню", "menu"));
      nav.add(button(">", "mods:" + Math.min(pages - 1, current + 1)));
      rows.add(nav);

      String text = "Модули " + (current + 1) + "/" + pages + "\nНажми, чтобы включить или выключить";
      return new Panel(text, keyboard(rows));
   }

   private record Panel(String text, JsonObject markup) {
   }

   private String toggleModule(int index) {
      List<Module> all = ClientCore.INSTANCE.modules().modules();
      if (index < 0 || index >= all.size()) {
         return "Модуль не найден";
      }

      Module module = all.get(index);
      module.setEnabled(!module.isEnabled());
      return module.name() + (module.isEnabled() ? " включен" : " выключен");
   }

   // ------------------------------------------------------------- команды

   private String statusText() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return "Не в мире";
      }

      ServerData server = mc.getCurrentServer();
      StringBuilder builder = new StringBuilder();
      builder.append("Сервер: ").append(server != null && server.ip != null ? server.ip : "одиночная игра");
      builder.append("\nHP: ").append(fmt(mc.player.getHealth())).append("  Еда: ").append(mc.player.getFoodData().getFoodLevel());
      builder.append("\nКоординаты: ").append(coords(mc));
      builder.append("\nМир: ").append(mc.level.dimension().identifier());
      if (mc.getConnection() != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         if (info != null) {
            builder.append("\nПинг: ").append(info.getLatency()).append(" ms");
         }
      }

      long frameNs = mc.getFrameTimeNs();
      if (frameNs > 0L) {
         builder.append("\nFPS: ").append(1000000000L / frameNs);
      }

      return builder.toString();
   }

   private String positionText() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return "Не в мире";
      }

      return "Координаты: " + coords(mc);
   }

   private String coords(Minecraft mc) {
      return String.format(Locale.ROOT, "%.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
   }

   private String serverText() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return "Не в мире";
      }

      ServerData server = mc.getCurrentServer();
      if (server == null) {
         return "Одиночная игра";
      }

      return server.name + "\n" + server.ip;
   }

   private String inventoryText() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return "Не в мире";
      }

      StringBuilder builder = new StringBuilder("Инвентарь:");
      int shown = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.isEmpty()) {
            continue;
         }

         builder.append("\n").append(i < 9 ? "[" + (i + 1) + "] " : "").append(name(stack)).append(" x").append(stack.getCount());
         shown++;
      }

      ItemStack offhand = mc.player.getOffhandItem();
      if (!offhand.isEmpty()) {
         builder.append("\nОффхенд: ").append(name(offhand)).append(" x").append(offhand.getCount());
         shown++;
      }

      for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
         if (!slot.isArmor()) {
            continue;
         }

         ItemStack stack = mc.player.getItemBySlot(slot);
         if (!stack.isEmpty()) {
            builder.append("\n").append(name(stack));
            shown++;
         }
      }

      return shown == 0 ? "Пусто" : builder.toString();
   }

   private static String name(ItemStack stack) {
      String text = stack.getHoverName().getString();
      return text.length() > 40 ? text.substring(0, 40) : text;
   }

   private String modulesText() {
      StringBuilder builder = new StringBuilder("Модули:");
      List<Module> all = ClientCore.INSTANCE.modules().modules();
      for (Module module : all) {
         builder.append("\n").append(module.isEnabled() ? "[+] " : "[-] ").append(module.name());
      }

      return builder.toString();
   }

   private String setModule(String query, boolean enable) {
      List<Module> all = ClientCore.INSTANCE.modules().modules();
      Module found = null;
      for (Module module : all) {
         if (module.name().equalsIgnoreCase(query)) {
            found = module;
            break;
         }
      }

      if (found == null) {
         String needle = query.toLowerCase(Locale.ROOT);
         for (Module module : all) {
            if (module.name().toLowerCase(Locale.ROOT).startsWith(needle)) {
               found = module;
               break;
            }
         }
      }

      if (found == null) {
         return "Модуль не найден: " + query;
      }

      found.setEnabled(enable);
      return found.name() + (enable ? " включен" : " выключен");
   }

   private String joinServer(String address) {
      Minecraft mc = Minecraft.getInstance();
      CompletableFuture<String> result = new CompletableFuture<>();
      mc.execute(() -> {
         try {
            ServerAddress parsed = ServerAddress.parseString(address);
            ServerData data = new ServerData(address, address, ServerData.Type.OTHER);
            net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), mc, parsed, data, false, null);
            result.complete("Подключаюсь: " + parsed);
         } catch (Throwable failure) {
            result.complete("Ошибка подключения: " + failure);
         }
      });

      try {
         return result.get(5L, TimeUnit.SECONDS);
      } catch (Throwable failure) {
         return "Ошибка подключения: " + failure;
      }
   }

   private String leaveServer() {
      Minecraft mc = Minecraft.getInstance();
      CompletableFuture<String> result = new CompletableFuture<>();
      mc.execute(() -> {
         try {
            if (mc.level == null) {
               result.complete("И так не в мире");
               return;
            }

            mc.disconnect(new TitleScreen(), false);
            result.complete("Вышел в меню");
         } catch (Throwable failure) {
            result.complete("Ошибка выхода: " + failure);
         }
      });

      try {
         return result.get(5L, TimeUnit.SECONDS);
      } catch (Throwable failure) {
         return "Ошибка выхода: " + failure;
      }
   }

   private String sendScreenshot(long chatId) {
      Shot shot = this.takeScreenshot();
      if (shot == null) {
         return "Не удалось снять экран (игра не рендерит кадр)";
      }

      TelegramBot current = this.bot;
      if (current == null) {
         return "Бот не запущен";
      }

      try {
         byte[] png = encodePng(shot);
         boolean sent = current.sendPhoto(chatId, png, "voltage " + shot.width() + "x" + shot.height());
         return sent ? null : "Не удалось отправить фото";
      } catch (Throwable failure) {
         return "Ошибка скриншота: " + failure;
      }
   }

   // ------------------------------------------------------------- скриншот

   /** Вызывается из GameRendererMixin в конце кадра (рендер-поток). */
   public static void onFrame() {
      Telegram module = INSTANCE;
      if (module != null) {
         module.captureFrame();
      }
   }

   private Shot takeScreenshot() {
      CompletableFuture<Shot> future = new CompletableFuture<>();
      this.pendingShot = future;

      try {
         return future.get(4L, TimeUnit.SECONDS);
      } catch (Throwable failure) {
         return null;
      } finally {
         this.pendingShot = null;
      }
   }

   private void captureFrame() {
      CompletableFuture<Shot> request = this.pendingShot;
      if (request == null || request.isDone()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.gameRenderer == null || mc.gameRenderer.mainRenderTarget() == null) {
         request.complete(null);
         return;
      }

      try {
         Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try {
               int width = image.getWidth();
               int height = image.getHeight();
               byte[] data = new byte[width * height * 4];
               ByteBuffer buffer = image.getPixelBytes();
               buffer.position(0);
               buffer.limit(width * height * 4);
               buffer.get(data);
               request.complete(new Shot(width, height, data));
            } catch (Throwable failure) {
               request.complete(null);
            } finally {
               image.close();
            }
         });
      } catch (Throwable failure) {
         request.complete(null);
      }
   }

   private static byte[] encodePng(Shot shot) throws Exception {
      int width = shot.width();
      int height = shot.height();
      byte[] rgba = shot.rgba();
      int[] pixels = new int[width * height];

      for (int i = 0, offset = 0; i < pixels.length; i++, offset += 4) {
         int r = rgba[offset] & 255;
         int g = rgba[offset + 1] & 255;
         int b = rgba[offset + 2] & 255;
         int a = rgba[offset + 3] & 255;
         pixels[i] = a << 24 | r << 16 | g << 8 | b;
      }

      BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
      image.setRGB(0, 0, width, height, pixels, 0, width);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      ImageIO.write(image, "png", out);
      return out.toByteArray();
   }

   private String onClient(java.util.function.Supplier<String> action) {
      Minecraft mc = Minecraft.getInstance();
      CompletableFuture<String> result = new CompletableFuture<>();
      mc.execute(() -> {
         try {
            result.complete(action.get());
         } catch (Throwable failure) {
            result.complete("Ошибка: " + failure);
         }
      });

      try {
         return result.get(5L, TimeUnit.SECONDS);
      } catch (Throwable failure) {
         return "Клиент не ответил";
      }
   }

   private static String fmt(float value) {
      return String.format(Locale.ROOT, "%.1f", value);
   }

   public record Shot(int width, int height, byte[] rgba) {
   }
}
