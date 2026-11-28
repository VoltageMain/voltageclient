package dev.voltage.utils.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Минимальный клиент Telegram Bot API: long polling getUpdates и отправка
 * сообщений/фото. Без внешних библиотек — только HttpClient и Gson.
 */
public final class TelegramBot {
   public interface Handler {
      /** Возвращает текст ответа или null, если отвечать не нужно. */
      String onMessage(long chatId, String text);

      /** Нажатие кнопки. Возвращает текст ответа или null, если модуль ответил сам. */
      default String onCallback(long chatId, String data, int messageId) {
         return null;
      }
   }

   private static final String API = "https://api.telegram.org/bot";

   private final String token;
   private final Handler handler;
   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build();

   private volatile boolean running;
   private volatile long offset;
   private volatile String lastError;
   private Thread thread;

   public TelegramBot(String token, Handler handler) {
      this.token = token;
      this.handler = handler;
   }

   public String lastError() {
      return this.lastError;
   }

   public void start() {
      if (this.running) {
         return;
      }

      this.running = true;
      this.thread = new Thread(this::loop, "voltage-telegram");
      this.thread.setDaemon(true);
      this.thread.start();
   }

   public void stop() {
      this.running = false;
      Thread current = this.thread;
      this.thread = null;
      if (current != null) {
         current.interrupt();
      }
   }

   public boolean isRunning() {
      return this.running;
   }

   /** Имя бота для статуса. */
   public String username() {
      try {
         JsonObject result = this.call("getMe", "", 15);
         if (result != null && result.has("result")) {
            JsonObject me = result.getAsJsonObject("result");
            if (me.has("username")) {
               return me.get("username").getAsString();
            }
         }
      } catch (Throwable ignored) {
      }

      return null;
   }

   /** Встроенное меню команд бота (кнопка "/" в чате). */
   public boolean setCommands(com.google.gson.JsonArray commands) {
      try {
         com.google.gson.JsonObject body = new com.google.gson.JsonObject();
         body.add("commands", commands);
         HttpRequest request = HttpRequest.newBuilder(URI.create(API + this.token + "/setMyCommands"))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(20))
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();
         HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
         JsonObject parsed = JsonParser.parseString(response.body()).getAsJsonObject();
         return parsed.has("ok") && parsed.get("ok").getAsBoolean();
      } catch (Throwable failure) {
         this.lastError = failure.getMessage();
         return false;
      }
   }

   public boolean sendMessage(long chatId, String text) {
      return this.sendMessage(chatId, text, null);
   }

   public boolean sendMessage(long chatId, String text, com.google.gson.JsonObject markup) {
      if (text == null || text.isBlank()) {
         return false;
      }

      boolean ok = true;
      for (String chunk : split(text, 3800)) {
         String payload = "chat_id=" + chatId + "&disable_web_page_preview=true&text=" + encode(chunk);
         if (markup != null) {
            payload = payload + "&reply_markup=" + encode(markup.toString());
         }
         try {
            JsonObject response = this.call("sendMessage", payload, 20);
            ok &= response != null && response.has("ok") && response.get("ok").getAsBoolean();
         } catch (Throwable failure) {
            this.lastError = failure.getMessage();
            return false;
         }
      }

      return ok;
   }

   /** Режем длинные сообщения по границе строки — лимит Telegram 4096 символов. */
   private static java.util.List<String> split(String text, int limit) {
      java.util.List<String> parts = new java.util.ArrayList<>();
      String rest = text;

      while (rest.length() > limit) {
         int cut = rest.lastIndexOf('\n', limit);
         if (cut < limit / 2) {
            cut = limit;
         }

         parts.add(rest.substring(0, cut));
         rest = rest.substring(cut).stripLeading();
      }

      if (!rest.isEmpty()) {
         parts.add(rest);
      }

      return parts;
   }

   public boolean sendPhoto(long chatId, byte[] png, String caption) {
      String boundary = "----voltage" + System.nanoTime();
      ByteArrayOutputStream body = new ByteArrayOutputStream(png.length + 1024);

      try {
         write(body, "--" + boundary + "\r\n");
         write(body, "Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n" + chatId + "\r\n");
         if (caption != null && !caption.isBlank()) {
            write(body, "--" + boundary + "\r\n");
            write(body, "Content-Disposition: form-data; name=\"caption\"\r\n\r\n" + caption + "\r\n");
         }

         write(body, "--" + boundary + "\r\n");
         write(body, "Content-Disposition: form-data; name=\"photo\"; filename=\"screen.png\"\r\n");
         write(body, "Content-Type: image/png\r\n\r\n");
         body.write(png);
         write(body, "\r\n--" + boundary + "--\r\n");

         HttpRequest request = HttpRequest.newBuilder(URI.create(API + this.token + "/sendPhoto"))
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .timeout(Duration.ofSeconds(40))
            .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
            .build();
         HttpResponse<String> response = this.http.send(request, HttpResponse.BodyHandlers.ofString());
         JsonObject parsed = JsonParser.parseString(response.body()).getAsJsonObject();
         return parsed.has("ok") && parsed.get("ok").getAsBoolean();
      } catch (Throwable failure) {
         this.lastError = failure.getMessage();
         return false;
      }
   }

   /** Ответ на нажатие кнопки — убирает крутилку в клиенте Telegram. */
   public void answerCallback(String callbackId, String text) {
      try {
         String payload = "callback_query_id=" + encode(callbackId);
         if (text != null && !text.isBlank()) {
            payload = payload + "&text=" + encode(text);
         }

         this.call("answerCallbackQuery", payload, 15);
      } catch (Throwable ignored) {
      }
   }

   /** Правка сообщения с кнопками (чтобы список модулей обновлялся на месте). */
   public boolean editMessage(long chatId, int messageId, String text, com.google.gson.JsonObject markup) {
      if (text == null || text.isBlank()) {
         return false;
      }

      try {
         String payload = "chat_id=" + chatId + "&message_id=" + messageId + "&text=" + encode(cut(text, 3900));
         if (markup != null) {
            payload = payload + "&reply_markup=" + encode(markup.toString());
         }

         JsonObject response = this.call("editMessageText", payload, 20);
         return response != null && response.has("ok") && response.get("ok").getAsBoolean();
      } catch (Throwable failure) {
         this.lastError = failure.getMessage();
         return false;
      }
   }

   private static String cut(String text, int limit) {
      return text.length() <= limit ? text : text.substring(0, limit);
   }

   private void loop() {
      while (this.running) {
         try {
            JsonObject response = this.call("getUpdates", "offset=" + this.offset + "&timeout=25&allowed_updates=%5B%22message%22%2C%22callback_query%22%5D", 45);
            this.lastError = null;
            if (response == null || !response.has("result")) {
               Thread.sleep(1000L);
               continue;
            }

            JsonArray updates = response.getAsJsonArray("result");

            for (JsonElement element : updates) {
               if (!this.running) {
                  break;
               }

               if (!element.isJsonObject()) {
                  continue;
               }

               JsonObject update = element.getAsJsonObject();
               if (update.has("update_id")) {
                  this.offset = Math.max(this.offset, update.get("update_id").getAsLong() + 1L);
               }

               if (update.has("callback_query") && update.get("callback_query").isJsonObject()) {
                  JsonObject callback = update.getAsJsonObject("callback_query");
                  String callbackId = callback.has("id") ? callback.get("id").getAsString() : "";
                  String data = callback.has("data") && !callback.get("data").isJsonNull() ? callback.get("data").getAsString() : "";
                  if (!callback.has("message") || !callback.get("message").isJsonObject()) {
                     continue;
                  }

                  JsonObject message = callback.getAsJsonObject("message");
                  if (!message.has("chat") || !message.getAsJsonObject("chat").has("id")) {
                     continue;
                  }

                  long chatId = message.getAsJsonObject("chat").get("id").getAsLong();
                  int messageId = message.has("message_id") ? message.get("message_id").getAsInt() : 0;
                  this.answerCallback(callbackId, null);
                  String reply;
                  try {
                     reply = this.handler.onCallback(chatId, data, messageId);
                  } catch (Throwable failure) {
                     reply = "Ошибка: " + failure;
                  }

                  if (reply != null && !reply.isBlank()) {
                     this.sendMessage(chatId, reply);
                  }

                  continue;
               }

               if (!update.has("message") || !update.get("message").isJsonObject()) {
                  continue;
               }

               JsonObject message = update.getAsJsonObject("message");
               if (!message.has("chat") || !message.getAsJsonObject("chat").has("id")) {
                  continue;
               }

               long chatId = message.getAsJsonObject("chat").get("id").getAsLong();
               String text = message.has("text") && !message.get("text").isJsonNull() ? message.get("text").getAsString() : "";
               String reply;

               try {
                  reply = this.handler.onMessage(chatId, text);
               } catch (Throwable failure) {
                  reply = "Ошибка: " + failure;
               }

               if (reply != null && !reply.isBlank()) {
                  this.sendMessage(chatId, reply);
               }
            }
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
         } catch (Throwable failure) {
            this.lastError = failure.getMessage();
            try {
               Thread.sleep(3000L);
            } catch (InterruptedException interrupted) {
               Thread.currentThread().interrupt();
               return;
            }
         }
      }
   }

   private JsonObject call(String method, String payload, int timeoutSeconds) throws Exception {
      HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(API + this.token + "/" + method))
         .timeout(Duration.ofSeconds(timeoutSeconds));
      if (payload == null || payload.isEmpty()) {
         builder = builder.GET();
      } else {
         builder = builder
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
      }

      HttpResponse<String> response = this.http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
      if (response.body() == null || response.body().isBlank()) {
         return null;
      }

      JsonObject parsed = JsonParser.parseString(response.body()).getAsJsonObject();
      if (parsed.has("ok") && !parsed.get("ok").getAsBoolean()) {
         String description = parsed.has("description") ? parsed.get("description").getAsString() : "telegram error";
         throw new IllegalStateException(description);
      }

      return parsed;
   }

   private static void write(ByteArrayOutputStream out, String value) throws Exception {
      out.write(value.getBytes(StandardCharsets.UTF_8));
   }

   private static String encode(String value) {
      return URLEncoder.encode(value, StandardCharsets.UTF_8);
   }
}
