package dev.voltage.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;

final class MicrosoftAuth {
   private static final String CLIENT_ID = "54fd49e4-2103-4044-9603-2b028c814ec3";
   private static final String REDIRECT = "http://localhost:59125/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something";
   private static final String PATH = URI.create(
         "http://localhost:59125/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something"
      )
      .getPath();

   static boolean start(Screen parent) {
      try {
         HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 59125), 0);
         CompletableFuture<String> code = new CompletableFuture<>();
         String state = UUID.randomUUID().toString().replace("-", "");
         server.createContext(PATH, exchange -> {
            String q = exchange.getRequestURI().getRawQuery();
            String c = param(q, "code");
            if (!state.equals(param(q, "state"))) {
               c = null;
            }

            String body = "Authentication complete. You can return to Minecraft.";
            exchange.sendResponseHeaders(200, body.length());
            exchange.getResponseBody().write(body.getBytes(StandardCharsets.UTF_8));
            exchange.close();
            if (c != null) {
               code.complete(c);
            } else {
               code.completeExceptionally(new IllegalStateException("No authorization code"));
            }

            server.stop(0);
         });
         server.start();
         String url = "https://login.live.com/oauth20_authorize.srf?client_id=54fd49e4-2103-4044-9603-2b028c814ec3&response_type=code&scope=XboxLive.signin%20XboxLive.offline_access&redirect_uri="
            + URLEncoder.encode(
               "http://localhost:59125/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something",
               StandardCharsets.UTF_8
            )
            + "&prompt=select_account&state="
            + state;
         Util.getPlatform().openUri(url);
         CompletableFuture.runAsync(() -> finish(code.join()));
         return true;
      } catch (Throwable t) {
         return false;
      }
   }

   private static void finish(String code) {
      try {
         HttpClient h = HttpClient.newHttpClient();
         String form = "client_id=54fd49e4-2103-4044-9603-2b028c814ec3&code="
            + URLEncoder.encode(code, StandardCharsets.UTF_8)
            + "&grant_type=authorization_code&redirect_uri="
            + URLEncoder.encode(
               "http://localhost:59125/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something",
               StandardCharsets.UTF_8
            )
            + "&scope=XboxLive.signin%20XboxLive.offline_access";
         HttpRequest req = HttpRequest.newBuilder(URI.create("https://login.live.com/oauth20_token.srf"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(BodyPublishers.ofString(form))
            .build();
         JsonObject tok = JsonParser.parseString(h.send(req, BodyHandlers.ofString()).body()).getAsJsonObject();
         String access = tok.get("access_token").getAsString();
         HttpRequest x = HttpRequest.newBuilder(URI.create("https://user.auth.xboxlive.com/user/authenticate"))
            .header("Content-Type", "application/json")
            .POST(
               BodyPublishers.ofString(
                  "{\"Properties\":{\"AuthMethod\":\"RPS\",\"SiteName\":\"user.auth.xboxlive.com\",\"RpsTicket\":\"d="
                     + access
                     + "\"},\"RelyingParty\":\"http://auth.xboxlive.com\",\"TokenType\":\"JWT\"}"
               )
            )
            .build();
         JsonObject xbox = JsonParser.parseString(h.send(x, BodyHandlers.ofString()).body()).getAsJsonObject();
         String xt = xbox.get("Token").getAsString();
         String uhs = xbox.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
         HttpRequest xs = HttpRequest.newBuilder(URI.create("https://xsts.auth.xboxlive.com/xsts/authorize"))
            .header("Content-Type", "application/json")
            .POST(
               BodyPublishers.ofString(
                  "{\"Properties\":{\"SandboxId\":\"RETAIL\",\"UserTokens\":[\""
                     + xt
                     + "\"]},\"RelyingParty\":\"rp://api.minecraftservices.com/\",\"TokenType\":\"JWT\"}"
               )
            )
            .build();
         JsonObject xsts = JsonParser.parseString(h.send(xs, BodyHandlers.ofString()).body()).getAsJsonObject();
         String st = xsts.get("Token").getAsString();
         String suhs = xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
         HttpRequest mt = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/authentication/login_with_xbox"))
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString("{\"identityToken\":\"XBL3.0 x=" + suhs + ";" + st + "\"}"))
            .build();
         String mcToken = JsonParser.parseString(h.send(mt, BodyHandlers.ofString()).body()).getAsJsonObject().get("access_token").getAsString();
         HttpRequest p = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
            .header("Authorization", "Bearer " + mcToken)
            .GET()
            .build();
         JsonObject profile = JsonParser.parseString(h.send(p, BodyHandlers.ofString()).body()).getAsJsonObject();
         String name = profile.get("name").getAsString();
         Minecraft.getInstance().execute(() -> AccountManager.INSTANCE.add(name));
      } catch (Throwable var19) {
      }
   }

   private static String param(String q, String key) {
      if (q == null) {
         return null;
      }

      for (String p : q.split("&")) {
         String[] a = p.split("=", 2);
         if (a.length == 2 && a[0].equals(key)) {
            return URLDecoder.decode(a[1], StandardCharsets.UTF_8);
         }
      }

      return null;
   }
}
