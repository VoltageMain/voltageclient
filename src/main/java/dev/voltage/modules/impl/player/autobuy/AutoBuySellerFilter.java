package dev.voltage.modules.impl.player.autobuy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class AutoBuySellerFilter {
   private static final String RESOURCE_PATH = "/assets/voltage/autobuy/blocked_sellers.txt";
   private static final Pattern NICK_PATTERN = Pattern.compile("^([\\p{L}\\p{N}_]{1,32})(?=$|\\s)");
   private static final Pattern SELLER_LINE_PATTERN = Pattern.compile("(?i)^(?:продавец|seller)\\s*[:：]\\s*([\\p{L}\\p{N}_]{1,32})(?=$|\\s)");
   private static volatile Set<String> blockedSellers;

   private AutoBuySellerFilter() {
   }

   public static boolean isBlockedSeller(ItemStack stack) {
      String seller = readSellerNick(stack);
      if (seller.isEmpty()) {
         return false;
      }

      String normalizedSeller = normalizeNick(seller);
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         String ownNick = mc.player.getGameProfile().name();
         if (ownNick != null && normalizedSeller.equals(normalizeNick(ownNick))) {
            return true;
         }
      }

      return getBlockedSellers().contains(normalizedSeller);
   }

   private static String readSellerNick(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
         if (lore == null) {
            return "";
         }

         for (Component component : lore.lines()) {
            String line = stripFormatting(component.getString()).trim();
            Matcher matcher = SELLER_LINE_PATTERN.matcher(line);
            if (matcher.find()) {
               return matcher.group(1);
            }
         }

         return "";
      } else {
         return "";
      }
   }

   private static Set<String> getBlockedSellers() {
      Set<String> cached = blockedSellers;
      if (cached != null) {
         return cached;
      }

      synchronized (AutoBuySellerFilter.class) {
         if (blockedSellers != null) {
            return blockedSellers;
         }

         Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("voltage").resolve("autobuy-sellers.txt");

         try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) {
               try (InputStream resource = AutoBuySellerFilter.class.getResourceAsStream("/assets/voltage/autobuy/blocked_sellers.txt")) {
                  if (resource != null) {
                     Files.copy(resource, file);
                  } else {
                     Files.createFile(file);
                  }
               }
            }

            blockedSellers = readNickFile(file);
         } catch (IOException exception) {
            blockedSellers = readBundledNickFile();
         }

         return blockedSellers;
      }
   }

   private static Set<String> readNickFile(Path file) throws IOException {
      Set<String> names = new HashSet<>();

      for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
         addNick(names, line);
      }

      return Set.copyOf(names);
   }

   private static Set<String> readBundledNickFile() {
      Set<String> names = new HashSet<>();

      try (InputStream resource = AutoBuySellerFilter.class.getResourceAsStream("/assets/voltage/autobuy/blocked_sellers.txt")) {
         if (resource != null) {
            for (String line : new String(resource.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
               addNick(names, line);
            }

            return Set.copyOf(names);
         } else {
            return Set.of();
         }
      } catch (IOException ignored) {
         return Set.of();
      }
   }

   private static void addNick(Set<String> names, String line) {
      String value = line == null ? "" : line.trim();
      if (!value.isEmpty() && !value.startsWith("#")) {
         Matcher matcher = NICK_PATTERN.matcher(value);
         if (matcher.matches()) {
            names.add(normalizeNick(matcher.group(1)));
         }
      }
   }

   private static String normalizeNick(String nick) {
      return stripFormatting(nick).trim().toLowerCase(Locale.ROOT);
   }

   private static String stripFormatting(String text) {
      return text == null ? "" : text.replaceAll("(?i)[§&][0-9a-fk-orx]", "");
   }
}
