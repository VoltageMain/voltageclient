package dev.voltage.utils.chat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

public class ReplaceUtils {
   public static Component replace(Component input, String target, String replacement) {
      return (Component)(input != null && target != null && replacement != null ? replaceRecursive(input, target, replacement) : input);
   }

   private static MutableComponent replaceRecursive(Component current, String target, String replacement) {
      ComponentContents content = current.getContents();
      MutableComponent copy;
      if (content instanceof PlainTextContents literal) {
         Pattern pattern = Pattern.compile(Pattern.quote(target), 2);
         String replaced = pattern.matcher(literal.text()).replaceAll(Matcher.quoteReplacement(replacement));
         copy = Component.literal(replaced);
      } else {
         copy = MutableComponent.create(content);
      }

      copy.setStyle(current.getStyle());

      for (Component sibling : current.getSiblings()) {
         copy.append(replaceRecursive(sibling, target, replacement));
      }

      return copy;
   }

   public static Component replaceRegex(Component input, String regex, String replacement) {
      return (Component)(input != null && regex != null && replacement != null ? replaceRegexRecursive(input, regex, replacement) : input);
   }

   private static MutableComponent replaceRegexRecursive(Component current, String regex, String replacement) {
      ComponentContents content = current.getContents();
      MutableComponent copy;
      if (content instanceof PlainTextContents literal) {
         Pattern pattern = Pattern.compile(regex, 2);
         String replaced = pattern.matcher(literal.text()).replaceAll(Matcher.quoteReplacement(replacement));
         copy = Component.literal(replaced);
      } else {
         copy = MutableComponent.create(content);
      }

      copy.setStyle(current.getStyle());

      for (Component sibling : current.getSiblings()) {
         copy.append(replaceRegexRecursive(sibling, regex, replacement));
      }

      return copy;
   }

   public static String replaceSymbols(String string) {
      return string.replaceAll("Ⓜ", ChatFormatting.BLUE + "MODER")
         .replaceAll("Ⓢ", ChatFormatting.BLUE + "ST.MODER")
         .replaceAll("ⓂⓅ", ChatFormatting.LIGHT_PURPLE + "MODER+")
         .replaceAll("Ⓟ", ChatFormatting.GRAY + "PLAYER")
         .replaceAll("Ⓗ", ChatFormatting.YELLOW + "HELPER")
         .replaceAll("✉", "@")
         .replaceAll("⚔", "|")
         .replaceAll("♞", ChatFormatting.YELLOW + "PEGAS")
         .replaceAll("☄", ChatFormatting.YELLOW + "GOD")
         .replaceAll("♚", ChatFormatting.AQUA + "Ml.admin")
         .replaceAll("⚒", ChatFormatting.RED + "Y" + ChatFormatting.WHITE + "T")
         .replaceAll("ⓓ", ChatFormatting.BLUE + "D.MODER")
         .replaceAll("ⓗ", ChatFormatting.YELLOW + "D.HELPER")
         .replaceAll("✟", ChatFormatting.RED + "VAMPIRE")
         .replaceAll("✸", ChatFormatting.AQUA + "OVERLORD")
         .replaceAll("☤", ChatFormatting.GREEN + "COBRA")
         .replaceAll("✦", ChatFormatting.LIGHT_PURPLE + "DRAGON")
         .replaceAll("✪", ChatFormatting.RED + "IMPERATOR")
         .replaceAll("✫", ChatFormatting.GOLD + "MAGISTER")
         .replaceAll("✧", ChatFormatting.BLUE + "HERO")
         .replaceAll("☣", ChatFormatting.GREEN + "AVENGER")
         .replaceAll("❅", ChatFormatting.WHITE + "RABBIT")
         .replaceAll("❂", ChatFormatting.YELLOW + "TITAN")
         .replaceAll("\ud83d\udd31", ChatFormatting.DARK_GREEN + "HYDRA")
         .replaceAll("\ud83d\udc2f", ChatFormatting.GOLD + "TIGER")
         .replaceAll("\ud83d\udc02", ChatFormatting.DARK_PURPLE + "BULL")
         .replaceAll("\ud83d\udc07", ChatFormatting.BLACK + "BUNNY")
         .replaceAll("\ud83d\udcb0", ChatFormatting.YELLOW + "SPONSOR")
         .replaceAll("\ud83d\udd25", "@")
         .replaceAll("ᴀ", "A")
         .replaceAll("ʙ", "B")
         .replaceAll("ᴄ", "C")
         .replaceAll("ᴅ", "D")
         .replaceAll("ᴇ", "E")
         .replaceAll("ꜰ", "F")
         .replaceAll("ɢ", "G")
         .replaceAll("ʜ", "H")
         .replaceAll("ɪ", "I")
         .replaceAll("ᴊ", "J")
         .replaceAll("ᴋ", "K")
         .replaceAll("ʟ", "L")
         .replaceAll("ᴍ", "M")
         .replaceAll("ɴ", "N")
         .replaceAll("ѕ", "S")
         .replaceAll("s", "S")
         .replaceAll("ᴏ", "O")
         .replaceAll("ᴘ", "P")
         .replaceAll("ǫ", "Q")
         .replaceAll("ʀ", "R")
         .replaceAll("ᴛ", "T")
         .replaceAll("ᴜ", "U")
         .replaceAll("ᴠ", "V")
         .replaceAll("ᴡ", "W")
         .replaceAll("ғ", "F")
         .replaceAll("x", "X")
         .replaceAll("ʏ", "Y")
         .replaceAll("ᴢ", "Z");
   }

   public static Component replaceSymbols(Component text) {
      if (text.getString().contains("Ⓜ")) {
         text = replace(text, "Ⓜ", ChatFormatting.BLUE + "MODER");
      }

      if (text.getString().contains("Ⓢ")) {
         text = replace(text, "Ⓢ", ChatFormatting.BLUE + "ST.MODER");
      }

      if (text.getString().contains("ⓂⓅ")) {
         text = replace(text, "ⓂⓅ", ChatFormatting.LIGHT_PURPLE + "MODER+");
      }

      if (text.getString().contains("Ⓟ")) {
         text = replace(text, "Ⓟ", ChatFormatting.GRAY + "PLAYER");
      }

      if (text.getString().contains("Ⓗ")) {
         text = replace(text, "Ⓗ", ChatFormatting.YELLOW + "HELPER");
      }

      if (text.getString().contains("✉")) {
         text = replace(text, "✉", "@");
      }

      if (text.getString().contains("⚔")) {
         text = replace(text, "⚔", "|");
      }

      if (text.getString().contains("♚")) {
         text = replace(text, "♚", ChatFormatting.AQUA + "Ml.admin");
      }

      if (text.getString().contains("⚒")) {
         text = replace(text, "⚒", ChatFormatting.RED + "Y" + ChatFormatting.WHITE + "T");
      }

      if (text.getString().contains("ⓓ")) {
         text = replace(text, "ⓓ", ChatFormatting.BLUE + "D.MODER");
      }

      if (text.getString().contains("ⓗ")) {
         text = replace(text, "ⓗ", ChatFormatting.YELLOW + "D.HELPER");
      }

      if (text.getString().contains("✟")) {
         text = replace(text, "✟", ChatFormatting.RED + "DRACULA");
      }

      if (text.getString().contains("✸")) {
         text = replace(text, "✸", ChatFormatting.AQUA + "OVERLORD");
      }

      if (text.getString().contains("☤")) {
         text = replace(text, "☤", ChatFormatting.GREEN + "COBRA");
      }

      if (text.getString().contains("✦")) {
         text = replace(text, "✦", ChatFormatting.LIGHT_PURPLE + "DRAGON");
      }

      if (text.getString().contains("✪")) {
         text = replace(text, "✪", ChatFormatting.RED + "IMPERATOR");
      }

      if (text.getString().contains("✫")) {
         text = replace(text, "✫", ChatFormatting.GOLD + "MAGISTER");
      }

      if (text.getString().contains("✧")) {
         text = replace(text, "✧", ChatFormatting.BLUE + "HERO");
      }

      if (text.getString().contains("☣")) {
         text = replace(text, "☣", ChatFormatting.GREEN + "AVENGER");
      }

      if (text.getString().contains("❅")) {
         text = replace(text, "❅", ChatFormatting.WHITE + "RABBIT");
      }

      if (text.getString().contains("❂")) {
         text = replace(text, "❂", ChatFormatting.YELLOW + "TITAN");
      }

      if (text.getString().contains("\ud83d\udd31")) {
         text = replace(text, "\ud83d\udd31", ChatFormatting.DARK_GREEN + "HYDRA");
      }

      if (text.getString().contains("\ud83d\udc2f")) {
         text = replace(text, "\ud83d\udc2f", ChatFormatting.GOLD + "TIGER");
      }

      if (text.getString().contains("\ud83d\udc02")) {
         text = replace(text, "\ud83d\udc02", ChatFormatting.DARK_PURPLE + "BULL");
      }

      if (text.getString().contains("\ud83d\udc07")) {
         text = replace(text, "\ud83d\udc07", ChatFormatting.BLACK + "BUNNY");
      }

      if (text.getString().contains("\ud83d\udcb0")) {
         text = replace(text, "\ud83d\udcb0", ChatFormatting.YELLOW + "SPONSOR");
      }

      if (text.getString().contains("\ud83d\udd25")) {
         text = replace(text, "\ud83d\udd25", "@");
      }

      if (text.getString().contains("ᴀ")) {
         text = replace(text, "ᴀ", "A");
      }

      if (text.getString().contains("ʙ")) {
         text = replace(text, "ʙ", "B");
      }

      if (text.getString().contains("ᴄ")) {
         text = replace(text, "ᴄ", "C");
      }

      if (text.getString().contains("ᴅ")) {
         text = replace(text, "ᴅ", "D");
      }

      if (text.getString().contains("ᴇ")) {
         text = replace(text, "ᴇ", "E");
      }

      if (text.getString().contains("ꜰ")) {
         text = replace(text, "ꜰ", "F");
      }

      if (text.getString().contains("ɢ")) {
         text = replace(text, "ɢ", "G");
      }

      if (text.getString().contains("ʜ")) {
         text = replace(text, "ʜ", "H");
      }

      if (text.getString().contains("ɪ")) {
         text = replace(text, "ɪ", "I");
      }

      if (text.getString().contains("ᴊ")) {
         text = replace(text, "ᴊ", "J");
      }

      if (text.getString().contains("ᴋ")) {
         text = replace(text, "ᴋ", "K");
      }

      if (text.getString().contains("ʟ")) {
         text = replace(text, "ʟ", "L");
      }

      if (text.getString().contains("ᴍ")) {
         text = replace(text, "ᴍ", "M");
      }

      if (text.getString().contains("ɴ")) {
         text = replace(text, "ɴ", "N");
      }

      if (text.getString().contains("ѕ")) {
         text = replace(text, "ѕ", "S");
      }

      if (text.getString().contains("s")) {
         text = replace(text, "s", "S");
      }

      if (text.getString().contains("ᴏ")) {
         text = replace(text, "ᴏ", "O");
      }

      if (text.getString().contains("ᴘ")) {
         text = replace(text, "ᴘ", "P");
      }

      if (text.getString().contains("ǫ")) {
         text = replace(text, "ǫ", "Q");
      }

      if (text.getString().contains("ʀ")) {
         text = replace(text, "ʀ", "R");
      }

      if (text.getString().contains("ᴛ")) {
         text = replace(text, "ᴛ", "T");
      }

      if (text.getString().contains("ᴜ")) {
         text = replace(text, "ᴜ", "U");
      }

      if (text.getString().contains("ᴠ")) {
         text = replace(text, "ᴠ", "V");
      }

      if (text.getString().contains("ᴡ")) {
         text = replace(text, "ᴡ", "W");
      }

      if (text.getString().contains("ғ")) {
         text = replace(text, "ғ", "F");
      }

      if (text.getString().contains("x")) {
         text = replace(text, "x", "X");
      }

      if (text.getString().contains("ʏ")) {
         text = replace(text, "ʏ", "Y");
      }

      if (text.getString().contains("ᴢ")) {
         text = replace(text, "ᴢ", "Z");
      }

      return text;
   }
}
