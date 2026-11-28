package dev.voltage.utils.chat;

import dev.voltage.gui.theme.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

public final class ChatUtils {
   private ChatUtils() {
   }

   public static void sendMessage(String message) {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.isSameThread()) {
         mc.execute(() -> sendMessage(message));
      } else if (mc.player == null) {
         System.out.println("[Voltage] " + message);
      } else {
         MutableComponent text = Component.empty();
         String prefix = "Voltage";
         text.append(Component.literal(prefix).withStyle(Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(Theme.ACCENT))));
         text.append(Component.literal(" » ").withStyle(Style.EMPTY.withBold(false).withColor(TextColor.fromRgb(-3618616))));
         text.append(format(message));
         mc.player.sendSystemMessage(text);
      }
   }

   public static MutableComponent format(String text) {
      if (text != null && !text.isEmpty()) {
         MutableComponent root = Component.empty();
         Style currentStyle = Style.EMPTY;
         StringBuilder buffer = new StringBuilder();
         boolean themeAccent = false;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               if (buffer.length() > 0) {
                  appendFormattedSegment(root, buffer, currentStyle, themeAccent);
                  buffer.setLength(0);
               }

               char code = Character.toLowerCase(text.charAt(i + 1));
               i++;
               ChatFormatting formatting = ChatFormatting.getByCode(code);
               if (formatting != null) {
                  currentStyle = currentStyle.applyLegacyFormat(formatting);
                  themeAccent = code == 'b';
               }
            } else {
               buffer.append(c);
            }
         }

         if (buffer.length() > 0) {
            appendFormattedSegment(root, buffer, currentStyle, themeAccent);
         }

         return root;
      } else {
         return Component.empty();
      }
   }

   private static void appendFormattedSegment(MutableComponent root, StringBuilder buffer, Style style, boolean themeAccent) {
      String segment = buffer.toString();
      if (!themeAccent) {
         root.append(Component.literal(segment).withStyle(style));
      } else {
         root.append(Component.literal(segment).withStyle(style.withColor(TextColor.fromRgb(Theme.ACCENT))));
      }
   }
}
