package dev.voltage.modules.impl.misc;

import dev.voltage.core.ClientCore;
import dev.voltage.mixin.ChatScreenAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.utils.chat.ReplaceUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.ClickEvent.CopyToClipboard;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;

public class NameProtect extends Module {
   public static NameProtect INSTANCE;
   public static final ThreadLocal<Boolean> PATCHING = ThreadLocal.withInitial(() -> Boolean.FALSE);
   public final BooleanSetting friends = this.setting(new BooleanSetting("Скрывать друзей", "Основное", true));
   public final BooleanSetting hideLight = this.setting(new BooleanSetting("Скрывать лайт", "Основное", false));
   public final TextSetting lightText = this.setting(new TextSetting("Текст лайта", "Основное", "Лайт").visibleWhen(this.hideLight::get));
   public final BooleanSetting hideNumbers = this.setting(new BooleanSetting("Скрывать цифры", "Основное", false));
   public final TextSetting nickname = this.setting(new TextSetting("Никнейм", "Основное", "voltage"));
   public final BooleanSetting changeGroup = this.setting(new BooleanSetting("Заменять группу", "Основное", true));
   public final ModeSetting group = this.setting(
      new ModeSetting(
            "Группа", "Основное", "ETERNITY", "ETERNITY", "STINGER", "DRAGON", "KRAKEN", "WITHER", "GHAST", "MUSTANG", "GRIEFER", "Без группы", "Кастомная"
         )
         .visibleWhen(this.changeGroup::get)
   );
   public final TextSetting customGroup = this.setting(
      new TextSetting("Кастомная группа", "Основное", "§dETERNITY ").visibleWhen(() -> this.changeGroup.get() && this.group.is("Кастомная"))
   );
   public final ModeSetting star = this.setting(
      new ModeSetting("Звезда", "Основное", "Нет", "Нет", "Голубая", "Золотая", "Зеленая", "Красная", "Розовая").visibleWhen(this.changeGroup::get)
   );
   private static final int PATCH_CACHE_LIMIT = 512;
   private volatile String serverNick = null;
   private static final String[] GROUP_NAMES = new String[]{"ETERNITY", "STINGER", "DRAGON", "KRAKEN", "WITHER", "GHAST", "MUSTANG", "GRIEFER"};
   private static final Pattern LIGHT_PATTERN = Pattern.compile(
      "(?iU)(?:(?:соло|сопо|дуо|трио|клан|solo|duo|trio|clan)\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*)*(?:лайт|light)\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*#\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*\\d+"
   );
   private static final Map<Character, Character> GROUP_CHAR_ALIASES = Map.ofEntries(
      Map.entry('ᴀ', 'A'),
      Map.entry('ʙ', 'B'),
      Map.entry('ᴄ', 'C'),
      Map.entry('ᴅ', 'D'),
      Map.entry('ᴇ', 'E'),
      Map.entry('ꜰ', 'F'),
      Map.entry('ɢ', 'G'),
      Map.entry('ʜ', 'H'),
      Map.entry('ɪ', 'I'),
      Map.entry('ᴊ', 'J'),
      Map.entry('ᴋ', 'K'),
      Map.entry('ʟ', 'L'),
      Map.entry('ᴍ', 'M'),
      Map.entry('ɴ', 'N'),
      Map.entry('ᴏ', 'O'),
      Map.entry('ᴘ', 'P'),
      Map.entry('ǫ', 'Q'),
      Map.entry('ʀ', 'R'),
      Map.entry('ꜱ', 'S'),
      Map.entry('ᴛ', 'T'),
      Map.entry('ᴜ', 'U'),
      Map.entry('ᴠ', 'V'),
      Map.entry('ᴡ', 'W'),
      Map.entry('ʏ', 'Y'),
      Map.entry('ᴢ', 'Z'),
      Map.entry('ғ', 'F'),
      Map.entry('ѕ', 'S'),
      Map.entry('а', 'A'),
      Map.entry('А', 'A'),
      Map.entry('в', 'B'),
      Map.entry('В', 'B'),
      Map.entry('е', 'E'),
      Map.entry('Е', 'E'),
      Map.entry('к', 'K'),
      Map.entry('К', 'K'),
      Map.entry('м', 'M'),
      Map.entry('М', 'M'),
      Map.entry('н', 'H'),
      Map.entry('Н', 'H'),
      Map.entry('о', 'O'),
      Map.entry('О', 'O'),
      Map.entry('р', 'P'),
      Map.entry('Р', 'P'),
      Map.entry('с', 'C'),
      Map.entry('С', 'C'),
      Map.entry('т', 'T'),
      Map.entry('Т', 'T'),
      Map.entry('у', 'Y'),
      Map.entry('У', 'Y'),
      Map.entry('х', 'X'),
      Map.entry('Х', 'X')
   );
   private final Map<String, String> patchCache = Collections.synchronizedMap(new LinkedHashMap<String, String>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, String> eldest) {
         return this.size() > 512;
      }
   });
   private final Map<String, Component> capturedPrefixes = new ConcurrentHashMap<>();
   private long lastTabScanTime = 0L;

   public NameProtect() {
      super("NameProtect", "Скрывает никнеймы и заменяет донат-группы", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   public String getReplacementName() {
      String value = this.nickname.get();
      return value != null && !value.isBlank() ? value : "voltage";
   }

   public static String toHexCode(int rgb) {
      String hex = String.format(Locale.ROOT, "%06x", rgb & 16777215);
      return "§x§" + hex.charAt(0) + "§" + hex.charAt(1) + "§" + hex.charAt(2) + "§" + hex.charAt(3) + "§" + hex.charAt(4) + "§" + hex.charAt(5);
   }

   public static String toGradient(String text, int startRgb, int endRgb, boolean bold) {
      if (text != null && !text.isEmpty()) {
         int len = text.length();
         if (len <= 1) {
            return toHexCode(startRgb) + (bold ? "§l" : "") + text;
         }

         StringBuilder sb = new StringBuilder(len * 20);

         for (int i = 0; i < len; i++) {
            float ratio = (float)i / (len - 1);
            int r = Math.round((startRgb >> 16 & 0xFF) * (1.0F - ratio) + (endRgb >> 16 & 0xFF) * ratio);
            int g = Math.round((startRgb >> 8 & 0xFF) * (1.0F - ratio) + (endRgb >> 8 & 0xFF) * ratio);
            int b = Math.round((startRgb & 0xFF) * (1.0F - ratio) + (endRgb & 0xFF) * ratio);
            int rgb = (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
            sb.append(toHexCode(rgb));
            if (bold) {
               sb.append("§l");
            }

            sb.append(text.charAt(i));
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   public static MutableComponent toGradientComponent(String text, int startRgb, int endRgb, boolean bold) {
      MutableComponent comp = Component.empty();
      int len = text.length();
      if (len <= 1) {
         return Component.literal(text).withStyle(Style.EMPTY.withColor(startRgb).withBold(bold));
      }

      for (int i = 0; i < len; i++) {
         float ratio = (float)i / (len - 1);
         int r = Math.round((startRgb >> 16 & 0xFF) * (1.0F - ratio) + (endRgb >> 16 & 0xFF) * ratio);
         int g = Math.round((startRgb >> 8 & 0xFF) * (1.0F - ratio) + (endRgb >> 8 & 0xFF) * ratio);
         int b = Math.round((startRgb & 0xFF) * (1.0F - ratio) + (endRgb & 0xFF) * ratio);
         int rgb = (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
         comp.append(Component.literal(String.valueOf(text.charAt(i))).withStyle(Style.EMPTY.withColor(rgb).withBold(bold)));
      }

      return comp;
   }

   public static MutableComponent parseFormattedTextToComponent(String text) {
      if (text != null && !text.isEmpty()) {
         MutableComponent root = Component.empty();
         int len = text.length();
         StringBuilder currentText = new StringBuilder();
         Style currentStyle = Style.EMPTY;

         for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < len) {
               char code = Character.toLowerCase(text.charAt(i + 1));
               if (code == 'x'
                  && i + 13 < len
                  && text.charAt(i + 2) == 167
                  && text.charAt(i + 4) == 167
                  && text.charAt(i + 6) == 167
                  && text.charAt(i + 8) == 167
                  && text.charAt(i + 10) == 167
                  && text.charAt(i + 12) == 167) {
                  if (currentText.length() > 0) {
                     root.append(Component.literal(currentText.toString()).withStyle(currentStyle));
                     currentText.setLength(0);
                  }

                  try {
                     String hex = ""
                        + text.charAt(i + 3)
                        + text.charAt(i + 5)
                        + text.charAt(i + 7)
                        + text.charAt(i + 9)
                        + text.charAt(i + 11)
                        + text.charAt(i + 13);
                     int rgb = Integer.parseInt(hex, 16);
                     currentStyle = currentStyle.withColor(rgb);
                  } catch (Exception var10) {
                  }

                  i += 13;
               } else {
                  if (currentText.length() > 0) {
                     root.append(Component.literal(currentText.toString()).withStyle(currentStyle));
                     currentText.setLength(0);
                  }

                  ChatFormatting formatting = ChatFormatting.getByCode(code);
                  if (formatting != null) {
                     if (formatting == ChatFormatting.BOLD) {
                        currentStyle = currentStyle.withBold(true);
                     } else if (formatting == ChatFormatting.ITALIC) {
                        currentStyle = currentStyle.withItalic(true);
                     } else if (formatting == ChatFormatting.UNDERLINE) {
                        currentStyle = currentStyle.withUnderlined(true);
                     } else if (formatting == ChatFormatting.STRIKETHROUGH) {
                        currentStyle = currentStyle.withStrikethrough(true);
                     } else if (formatting == ChatFormatting.OBFUSCATED) {
                        currentStyle = currentStyle.withObfuscated(true);
                     } else if (formatting == ChatFormatting.RESET) {
                        currentStyle = Style.EMPTY;
                     } else {
                        currentStyle = Style.EMPTY.withColor(formatting);
                     }
                  }

                  i++;
               }
            } else {
               currentText.append(c);
            }
         }

         if (currentText.length() > 0) {
            root.append(Component.literal(currentText.toString()).withStyle(currentStyle));
         }

         return root;
      } else {
         return Component.empty();
      }
   }

   public static String componentToFormattedString(Component component) {
      if (component == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder();
      component.visit((style, text) -> {
         if (style != null) {
            TextColor color = style.getColor();
            if (color != null) {
               sb.append(toHexCode(color.getValue()));
            }

            if (style.isBold()) {
               sb.append("§l");
            }

            if (style.isItalic()) {
               sb.append("§o");
            }

            if (style.isUnderlined()) {
               sb.append("§n");
            }

            if (style.isStrikethrough()) {
               sb.append("§m");
            }

            if (style.isObfuscated()) {
               sb.append("§k");
            }
         }

         sb.append(text);
         return Optional.empty();
      }, Style.EMPTY);
      return sb.toString();
   }

   public static MutableComponent toCleanStyledComponent(Component comp) {
      if (comp == null) {
         return Component.empty();
      }

      String formatted = componentToFormattedString(comp);
      return formatted.contains("§") ? parseFormattedTextToComponent(formatted) : comp.copy();
   }

   public void captureFromChat(Component message) {
      if (message != null) {
         String plain = message.getString();
         String normalized = normalizeGroupText(plain);

         for (String grp : GROUP_NAMES) {
            if (this.indexOfIgnoreCase(normalized, grp, 0) != -1) {
               Component extracted = this.extractGroupStyled(message, grp);
               if (extracted != null && !extracted.getString().isEmpty()) {
                  this.capturedPrefixes.put(grp.toUpperCase(Locale.ROOT), extracted);
               }
            }
         }
      }
   }

   public static String normalizeGroupText(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder sb = new StringBuilder(text.length());

         for (int i = 0; i < text.length(); i++) {
            Character mapped = GROUP_CHAR_ALIASES.get(text.charAt(i));
            sb.append(mapped != null ? mapped : text.charAt(i));
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   private Component extractGroupStyled(Component root, String groupName) {
      if (root != null && groupName != null && !groupName.isEmpty()) {
         String formatted = componentToFormattedString(root);
         if (formatted != null && !formatted.isEmpty()) {
            List<NameProtect.StyledChar> chars = new ArrayList<>();
            StringBuilder normalized = new StringBuilder();
            int len = formatted.length();
            Style currentStyle = Style.EMPTY;

            for (int i = 0; i < len; i++) {
               char c = formatted.charAt(i);
               if (c == 167 && i + 1 < len) {
                  char code = Character.toLowerCase(formatted.charAt(i + 1));
                  if (code == 'x'
                     && i + 13 < len
                     && formatted.charAt(i + 2) == 167
                     && formatted.charAt(i + 4) == 167
                     && formatted.charAt(i + 6) == 167
                     && formatted.charAt(i + 8) == 167
                     && formatted.charAt(i + 10) == 167
                     && formatted.charAt(i + 12) == 167) {
                     try {
                        String hex = ""
                           + formatted.charAt(i + 3)
                           + formatted.charAt(i + 5)
                           + formatted.charAt(i + 7)
                           + formatted.charAt(i + 9)
                           + formatted.charAt(i + 11)
                           + formatted.charAt(i + 13);
                        int rgb = Integer.parseInt(hex, 16);
                        currentStyle = currentStyle.withColor(rgb);
                     } catch (Exception var13) {
                     }

                     i += 13;
                  } else {
                     ChatFormatting formatting = ChatFormatting.getByCode(code);
                     if (formatting != null) {
                        if (formatting == ChatFormatting.BOLD) {
                           currentStyle = currentStyle.withBold(true);
                        } else if (formatting == ChatFormatting.ITALIC) {
                           currentStyle = currentStyle.withItalic(true);
                        } else if (formatting == ChatFormatting.UNDERLINE) {
                           currentStyle = currentStyle.withUnderlined(true);
                        } else if (formatting == ChatFormatting.STRIKETHROUGH) {
                           currentStyle = currentStyle.withStrikethrough(true);
                        } else if (formatting == ChatFormatting.OBFUSCATED) {
                           currentStyle = currentStyle.withObfuscated(true);
                        } else if (formatting == ChatFormatting.RESET) {
                           currentStyle = Style.EMPTY;
                        } else {
                           currentStyle = Style.EMPTY.withColor(formatting);
                        }
                     }

                     i++;
                  }
               } else {
                  Character mapped = GROUP_CHAR_ALIASES.get(c);
                  char norm = mapped != null ? mapped : Character.toUpperCase(c);
                  chars.add(new NameProtect.StyledChar(c, currentStyle, norm));
                  normalized.append(norm);
               }
            }

            int idx = this.indexOfIgnoreCase(normalized.toString(), groupName, 0);
            if (idx == -1) {
               return null;
            }

            MutableComponent out = Component.empty();
            int end = Math.min(idx + groupName.length(), chars.size());

            for (int i = idx; i < end; i++) {
               NameProtect.StyledChar sc = chars.get(i);
               out.append(Component.literal(String.valueOf(sc.originalChar)).withStyle(sc.style));
            }

            return out;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public Component getRealPrefix(String targetGroup) {
      if (targetGroup != null && !targetGroup.isEmpty()) {
         String key = targetGroup.toUpperCase(Locale.ROOT);
         Component fromChat = this.capturedPrefixes.get(key);
         if (fromChat != null && !fromChat.getString().isEmpty()) {
            return fromChat;
         }

         long now = System.currentTimeMillis();
         if (now - this.lastTabScanTime > 1000L) {
            this.lastTabScanTime = now;
            Component fromTab = this.getRealPrefixFromTab(key);
            if (fromTab != null && !fromTab.getString().isEmpty()) {
               this.capturedPrefixes.put(key, fromTab);
               return fromTab;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public Component getRealPrefixFromTab(String targetGroup) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getConnection() != null && mc.getUser() != null) {
         String localName = mc.getUser().getName();

         List<PlayerInfo> players;
         try {
            players = new ArrayList<>(mc.getConnection().getOnlinePlayers());
         } catch (Exception e) {
            return null;
         }

         for (PlayerInfo info : players) {
            if (info != null && info.getProfile() != null) {
               String pName = info.getProfile().name();
               if (pName != null && !pName.equalsIgnoreCase(localName)) {
                  Component display = info.getTabListDisplayName();
                  if (display == null) {
                     PlayerTeam team = info.getTeam();
                     if (team != null) {
                        display = PlayerTeam.formatNameForTeam(team, Component.literal(pName));
                     }
                  }

                  if (display != null) {
                     String plain = display.getString();
                     if (this.indexOfIgnoreCase(normalizeGroupText(plain), targetGroup, 0) != -1) {
                        Component groupOnly = this.extractGroupStyled(display, targetGroup);
                        if (groupOnly != null && !groupOnly.getString().isEmpty()) {
                           return groupOnly;
                        }
                     }
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public MutableComponent patchTeamFormat(Team team, Component player) {
      if (team == null) {
         return null;
      }

      Component prefix = null;
      Component suffix = null;
      if (team instanceof PlayerTeam pt) {
         prefix = pt.getPlayerPrefix();
         suffix = pt.getPlayerSuffix();
      }

      String prefixStr = prefix != null ? prefix.getString() : "";
      String playerStr = player != null ? player.getString() : "";
      String suffixStr = suffix != null ? suffix.getString() : "";
      String combined = prefixStr + playerStr + suffixStr;
      MutableComponent vanillaFormatted = Component.empty()
         .append((Component)(prefix != null ? prefix : Component.empty()))
         .append((Component)(player != null ? player : Component.empty()))
         .append((Component)(suffix != null ? suffix : Component.empty()));
      if (this.changeGroup.get()) {
         Pattern groupPattern = Pattern.compile("(?iU)(.*?(?:Группа|Ранг|Group|Rank|Привилегия|Донат)[\\s:]+:?\\s*)(.*)$");
         Matcher m = groupPattern.matcher(combined);
         if (m.find()) {
            Component grpComp = this.getGroupGradientComponent();
            if (grpComp == null || grpComp.getString().isEmpty()) {
               grpComp = Component.literal("Игрок").withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY));
            }

            int colonIdx = combined.indexOf(58, m.start(1));
            int labelEnd = colonIdx != -1 ? colonIdx + 1 : m.end(1);
            MutableComponent out = substringComponent(vanillaFormatted, 0, labelEnd);
            if (!out.getString().endsWith(" ")) {
               out.append(Component.literal(" ").withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
            }

            out.append(grpComp);
            return out;
         }
      }

      Pattern nickPattern = Pattern.compile("(?iU)(.*?(?:Ник|Nick|Имя|Name)[\\s:]+:?\\s*)(.*)$");
      Matcher m = nickPattern.matcher(combined);
      if (m.find()) {
         String val = m.group(2).trim();
         if (!val.isEmpty()) {
            this.serverNick = val;
         }

         int colonIdx = combined.indexOf(58, m.start(1));
         int labelEnd = colonIdx != -1 ? colonIdx + 1 : m.end(1);
         MutableComponent out = substringComponent(vanillaFormatted, 0, labelEnd);
         if (!out.getString().endsWith(" ")) {
            out.append(Component.literal(" ").withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
         }

         out.append(Component.literal(this.getReplacementName()).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
         return out;
      } else {
         Component patched = this.patchScoreboardComponent(vanillaFormatted);
         return patched != null && patched != vanillaFormatted ? patched.copy() : null;
      }
   }

   public static MutableComponent substringComponent(Component source, int start, int end) {
      if (source != null && start < end) {
         MutableComponent result = Component.empty();
         int[] currentPos = new int[]{0};
         source.visit((style, text) -> {
            if (text != null && !text.isEmpty()) {
               int segLen = text.length();
               int segStart = currentPos[0];
               int segEnd = segStart + segLen;
               if (segEnd > start && segStart < end) {
                  int sliceStart = Math.max(0, start - segStart);
                  int sliceEnd = Math.min(segLen, end - segStart);
                  String sub = text.substring(sliceStart, sliceEnd);
                  result.append(Component.literal(sub).withStyle(style != null ? style : Style.EMPTY));
               }

               currentPos[0] += segLen;
               return currentPos[0] >= end ? Optional.of(Boolean.TRUE) : Optional.empty();
            } else {
               return Optional.empty();
            }
         }, Style.EMPTY);
         return result;
      } else {
         return Component.empty();
      }
   }

   public Component getGroupGradientComponent() {
      if (!this.changeGroup.get()) {
         return Component.empty();
      }

      String grpKey = this.group.get().toUpperCase(Locale.ROOT);

      return (Component)(switch (grpKey) {
         case "ETERNITY" -> toGradientComponent("ETERNITY", 16654508, 10356724, true);
         case "STINGER" -> toGradientComponent("STINGER", 16742144, 15597568, true);
         case "DRAGON" -> toGradientComponent("DRAGON", 12583167, 6684856, true);
         case "KRAKEN" -> toGradientComponent("KRAKEN", 65365, 52343, true);
         case "WITHER" -> toGradientComponent("WITHER", 16757504, 16729088, true);
         case "GHAST" -> toGradientComponent("GHAST", 65535, 39423, true);
         case "MUSTANG" -> toGradientComponent("MUSTANG", 16776960, 16755200, true);
         case "GRIEFER" -> toGradientComponent("GRIEFER", 16731469, 11730944, true);
         case "КАСТОМНАЯ", "CUSTOM" -> parseFormattedTextToComponent(this.customGroup.get() != null ? this.customGroup.get().trim() : "");
         case "БЕЗ ГРУППЫ", "NONE", "PLAYER", "ИГРОК" -> Component.empty();
         default -> {
            Component real = this.getRealPrefix(grpKey);
            yield real != null && !real.getString().isEmpty()
               ? real
               : Component.literal(this.group.get()).withStyle(Style.EMPTY.withColor(16733695).withBold(true));
         }
      });
   }

   public String getGroupGradientName() {
      if (!this.changeGroup.get()) {
         return "";
      }

      String grpKey = this.group.get().toUpperCase(Locale.ROOT);

      return switch (grpKey) {
         case "ETERNITY" -> toGradient("ETERNITY", 16654508, 10356724, true);
         case "STINGER" -> toGradient("STINGER", 16742144, 15597568, true);
         case "DRAGON" -> toGradient("DRAGON", 12583167, 6684856, true);
         case "KRAKEN" -> toGradient("KRAKEN", 65365, 52343, true);
         case "WITHER" -> toGradient("WITHER", 16757504, 16729088, true);
         case "GHAST" -> toGradient("GHAST", 65535, 39423, true);
         case "MUSTANG" -> toGradient("MUSTANG", 16776960, 16755200, true);
         case "GRIEFER" -> toGradient("GRIEFER", 16731469, 11730944, true);
         case "КАСТОМНАЯ", "CUSTOM" -> {
            String val = this.customGroup.get();
            yield val != null ? val.trim() : "";
         }
         case "БЕЗ ГРУППЫ", "NONE", "PLAYER", "ИГРОК" -> "Игрок";
         default -> {
            Component real = this.getRealPrefix(grpKey);
            yield real != null && !real.getString().isEmpty() ? componentToFormattedString(real).trim() : "§d" + this.group.get();
         }
      };
   }

   public String getGroupPrefix() {
      if (this.changeGroup.get() && !this.group.is("Без группы")) {
         String name = this.getGroupGradientName();
         if (!name.isEmpty() && !"Игрок".equals(name)) {
            return name.endsWith(" ") ? name : name + " ";
         } else {
            return "";
         }
      } else {
         return "";
      }
   }

   public String getStarPrefix() {
      if (!this.changeGroup.get()) {
         return "";
      }

      return switch (this.star.get().toLowerCase(Locale.ROOT)) {
         case "голубая", "blue", "cyan", "aqua" -> "§b★ ";
         case "золотая", "gold", "yellow" -> "§6★ ";
         case "зеленая", "зелёная", "green", "lime" -> "§a★ ";
         case "красная", "red" -> "§c★ ";
         case "розовая", "pink", "purple" -> "§d★ ";
         default -> "";
      };
   }

   public Component getStarComponent() {
      if (!this.changeGroup.get()) {
         return Component.empty();
      }

      int starColor = switch (this.star.get().toLowerCase(Locale.ROOT)) {
         case "голубая", "blue", "cyan", "aqua" -> 5636095;
         case "золотая", "gold", "yellow" -> 16755200;
         case "зеленая", "зелёная", "green", "lime" -> 5635925;
         case "красная", "red" -> 16733525;
         case "розовая", "pink", "purple" -> 16733695;
         default -> -1;
      };
      return starColor == -1 ? Component.empty() : Component.literal("★ ").withStyle(Style.EMPTY.withColor(starColor));
   }

   public String getFullPrefix() {
      if (!this.changeGroup.get()) {
         return "";
      } else {
         String grpKey = this.group.get().toUpperCase(Locale.ROOT);
         Component real = this.getRealPrefix(grpKey);
         if (real != null && !real.getString().isEmpty()) {
            String formatted = componentToFormattedString(real);
            return formatted.endsWith(" ") ? formatted : formatted + " ";
         } else {
            return this.getStarPrefix() + this.getGroupPrefix();
         }
      }
   }

   public String getFullReplacementName() {
      String prefix = this.getFullPrefix();
      if (prefix.isEmpty()) {
         return this.getReplacementName();
      } else {
         return prefix.endsWith(" ") ? prefix + "§f" + this.getReplacementName() : prefix + " §f" + this.getReplacementName();
      }
   }

   public MutableComponent getFullReplacementComponent() {
      MutableComponent comp = Component.empty();
      if (this.changeGroup.get()) {
         String grpKey = this.group.get().toUpperCase(Locale.ROOT);
         Component real = this.getRealPrefix(grpKey);
         if (real != null && !real.getString().isEmpty()) {
            comp.append(real);
            if (!real.getString().endsWith(" ")) {
               comp.append(Component.literal(" "));
            }
         } else {
            Component starComp = this.getStarComponent();
            if (!starComp.getString().isEmpty()) {
               comp.append(starComp);
            }

            Component grpComp = this.getGroupGradientComponent();
            if (!grpComp.getString().isEmpty()) {
               comp.append(grpComp);
               comp.append(Component.literal(" "));
            }
         }
      }

      comp.append(Component.literal(this.getReplacementName()).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
      return comp;
   }

   public boolean shouldHideLight() {
      return this.hideLight.get();
   }

   public String patch(String text) {
      if (text != null && !text.isEmpty()) {
         if (!Boolean.TRUE.equals(PATCHING.get()) && this.shouldPatch()) {
            PATCHING.set(Boolean.TRUE);

            try {
               String cacheKey = this.getPatchCacheKey(text);
               String cached = this.patchCache.get(cacheKey);
               if (cached != null) {
                  return cached;
               }

               String out = text;
               Minecraft mc = Minecraft.getInstance();
               String localName = mc.getUser() != null ? mc.getUser().getName() : null;
               String replNick = this.getReplacementName();
               if (localName != null && !localName.isEmpty()) {
                  if (this.changeGroup.get()) {
                     String prefixRegex = "(?i)(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|★|✪|✦|✸|☤|✫|✧|☣|❅|❂|\ud83d\udd31|\ud83d\udcb0|Ⓜ|Ⓢ|Ⓟ|Ⓗ|⚒|♚|\\[|\\(|\\s)+(?:ETERNITY|STINGER|DRAGON|KRAKEN|WITHER|GHAST|MUSTANG|GRIEFER|SPONSOR|PLAYER|ИГРОК|MEDIA|YT|HELPER|D\\.HELPER|MODER|D\\.MODER|ST\\.MODER|ADMIN|ML\\.ADMIN|OWNER|DEV|VAMPIRE|OVERLORD|COBRA|IMPERATOR|MAGISTER|HERO|AVENGER|TITAN|HYDRA|TIGER|BULL|BUNNY|GOD|PEGAS|ᴇᴛᴇʀɴɪᴛʏ|ꜱᴛɪɴɢᴇʀ|ᴅʀᴀɢᴏɴ|ᴋʀᴀᴋᴇɴ|ᴡɪᴛʜᴇʀ|ɢʜᴀꜱᴛ|ᴍᴜꜱᴛᴀɴɢ|ɢʀɪᴇꜰᴇʀ|ꜱᴘᴏɴꜱᴏʀ)+(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\]|\\)|\\s)*"
                        + Pattern.quote(localName);
                     String fullRepl = this.getFullReplacementName();
                     out = out.replaceAll(prefixRegex, Matcher.quoteReplacement(fullRepl));
                     out = this.replaceIgnoreCase(out, localName, replNick);
                  } else {
                     out = this.replaceIgnoreCase(out, localName, replNick);
                  }
               }

               if (this.serverNick != null && !this.serverNick.isEmpty() && !this.serverNick.equalsIgnoreCase(localName)) {
                  out = this.replaceIgnoreCase(out, this.serverNick, replNick);
               }

               if (this.friends.get() && ClientCore.INSTANCE.friendStorage() != null) {
                  for (String friend : ClientCore.INSTANCE.friendStorage().getFriends()) {
                     if (friend != null && !friend.isEmpty()) {
                        out = this.replaceIgnoreCase(out, friend, replNick);
                     }
                  }
               }

               out = this.patchGrief(out);
               this.patchCache.put(cacheKey, out);
               return out;
            } catch (Exception e) {
               return text;
            } finally {
               PATCHING.set(Boolean.FALSE);
            }
         } else {
            return text;
         }
      } else {
         return text == null ? "" : text;
      }
   }

   public String patchIncomingText(String text) {
      return this.patch(text);
   }

   public Component patchScoreboardComponent(Component text) {
      if (text == null) {
         return Component.empty();
      }

      if (!Boolean.TRUE.equals(PATCHING.get()) && this.shouldPatch()) {
         PATCHING.set(Boolean.TRUE);

         try {
            String raw = text.getString();
            Pattern groupPattern = Pattern.compile("(?iU)(.*?(?:Группа|Ранг|Group|Rank|Привилегия|Донат)[\\s:]+:?\\s*)(.*)$");
            Matcher groupMatcher = groupPattern.matcher(raw);
            if (groupMatcher.find()) {
               Component grpComp = (Component)(this.changeGroup.get()
                  ? this.getGroupGradientComponent()
                  : Component.literal(groupMatcher.group(2)).withStyle(styleAtIndex(text, groupMatcher.start(2))));
               if (grpComp == null || grpComp.getString().isEmpty()) {
                  grpComp = Component.literal("Игрок").withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY));
               }

               int colonIdx = raw.indexOf(58, groupMatcher.start(1));
               int labelEnd = colonIdx != -1 ? colonIdx + 1 : groupMatcher.end(1);
               MutableComponent out = substringComponent(text, 0, labelEnd);
               if (!out.getString().endsWith(" ")) {
                  out.append(Component.literal(" ").withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
               }

               out.append(grpComp);
               return out;
            } else {
               Pattern nickPattern = Pattern.compile("(?iU)(.*?(?:Ник|Nick|Имя|Name)[\\s:]+:?\\s*)(.*)$");
               Matcher nickMatcher = nickPattern.matcher(raw);
               if (nickMatcher.find()) {
                  String val = nickMatcher.group(2).trim();
                  if (!val.isEmpty()) {
                     this.serverNick = val;
                  }

                  int colonIdx = raw.indexOf(58, nickMatcher.start(1));
                  int labelEnd = colonIdx != -1 ? colonIdx + 1 : nickMatcher.end(1);
                  MutableComponent out = substringComponent(text, 0, labelEnd);
                  if (!out.getString().endsWith(" ")) {
                     out.append(Component.literal(" ").withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
                  }

                  out.append(Component.literal(this.getReplacementName()).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
                  return out;
               } else {
                  return this.patchText(text);
               }
            }
         } catch (Exception e) {
            return text;
         } finally {
            PATCHING.set(Boolean.FALSE);
         }
      } else {
         return text;
      }
   }

   private static Style styleAtIndex(Component root, int index) {
      if (root != null && index >= 0) {
         int[] pos = new int[]{0};
         Style[] found = new Style[]{null};
         root.visit((style, text) -> {
            if (text != null) {
               int len = text.length();
               if (pos[0] + len > index) {
                  found[0] = style != null ? style : Style.EMPTY;
                  return Optional.of(found[0]);
               }

               pos[0] += len;
            }

            return Optional.empty();
         }, Style.EMPTY);
         return found[0] != null ? found[0] : Style.EMPTY;
      } else {
         return Style.EMPTY;
      }
   }

   public Component patchText(Component text) {
      if (text == null) {
         return Component.empty();
      }

      if (!Boolean.TRUE.equals(PATCHING.get()) && this.shouldPatch()) {
         PATCHING.set(Boolean.TRUE);

         try {
            Component output = text;
            Minecraft mc = Minecraft.getInstance();
            String localName = mc.getUser() != null ? mc.getUser().getName() : null;
            if (localName != null && !localName.isEmpty()) {
               if (this.changeGroup.get()) {
                  String prefixRegex = "(?i)(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|★|✪|✦|✸|☤|✫|✧|☣|❅|❂|\ud83d\udd31|\ud83d\udcb0|Ⓜ|Ⓢ|Ⓟ|Ⓗ|⚒|♚|\\[|\\(|\\s)+(?:ETERNITY|STINGER|DRAGON|KRAKEN|WITHER|GHAST|MUSTANG|GRIEFER|SPONSOR|PLAYER|ИГРОК|MEDIA|YT|HELPER|D\\.HELPER|MODER|D\\.MODER|ST\\.MODER|ADMIN|ML\\.ADMIN|OWNER|DEV|VAMPIRE|OVERLORD|COBRA|IMPERATOR|MAGISTER|HERO|AVENGER|TITAN|HYDRA|TIGER|BULL|BUNNY|GOD|PEGAS|ᴇᴛᴇʀɴɪᴛʏ|ꜱᴛɪɴɢᴇʀ|ᴅʀᴀɢᴏɴ|ᴋʀᴀᴋᴇɴ|ᴡɪᴛʜᴇʀ|ɢʜᴀꜱᴛ|ᴍᴜꜱᴛᴀɴɢ|ɢʀɪᴇꜰᴇʀ|ꜱᴘᴏɴꜱᴏʀ)+(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\]|\\)|\\s)*"
                     + Pattern.quote(localName);
                  output = ReplaceUtils.replaceRegex(output, prefixRegex, this.getFullReplacementName());
                  output = ReplaceUtils.replace(output, localName, this.getReplacementName());
               } else {
                  output = ReplaceUtils.replace(output, localName, this.getReplacementName());
               }
            }

            if (this.serverNick != null && !this.serverNick.isEmpty() && !this.serverNick.equalsIgnoreCase(localName)) {
               output = ReplaceUtils.replace(output, this.serverNick, this.getReplacementName());
            }

            if (this.friends.get() && ClientCore.INSTANCE.friendStorage() != null) {
               String friendRepl = this.getReplacementName();

               for (String friend : ClientCore.INSTANCE.friendStorage().getFriends()) {
                  if (friend != null && !friend.isEmpty()) {
                     output = ReplaceUtils.replace(output, friend, friendRepl);
                  }
               }
            }

            return this.patchComponentGrief(output);
         } catch (Exception e) {
            return text;
         } finally {
            PATCHING.set(Boolean.FALSE);
         }
      } else {
         return text;
      }
   }

   public Component patchComponentGrief(Component text) {
      if (text == null) {
         return Component.empty();
      }

      Component out = text;
      if (this.hideLight.get()) {
         String replacement = this.lightText.get();
         if (replacement == null || replacement.isBlank()) {
            replacement = "Лайт";
         }

         out = ReplaceUtils.replaceRegex(
            out,
            "(?i)(?:(?:соло|сопо|дуо|трио|клан|solo|duo|trio|clan)\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*)*(?:лайт|light)\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*#\\s*(?:§[0-9a-fk-orx]|&[0-9a-fk-orx])*\\d+",
            replacement
         );
      }

      if (this.hideNumbers.get()) {
         out = ReplaceUtils.replaceRegex(out, "(?i)анархия(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|[-#\\s])*\\d+", "Анархия");
         out = ReplaceUtils.replaceRegex(out, "(?i)(?:грф|гриф)(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|[-#\\s])*\\d+", "ГРФ");
         out = ReplaceUtils.replaceRegex(out, "#(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\s)*\\d+", "#");
         out = ReplaceUtils.replaceRegex(out, "№(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\s)*\\d+", "№");
      }

      out = ReplaceUtils.replaceRegex(out, "(?i)t\\.me/StarikZako", "t.me/Voltage");
      return ReplaceUtils.replaceRegex(out, "(?i)@?StarikZako", "@Voltage");
   }

   public Component patchTabDisplayName(PlayerInfo playerInfo, Component original) {
      if (this.shouldPatch() && playerInfo != null) {
         Minecraft mc = Minecraft.getInstance();
         String realName = playerInfo.getProfile() != null ? playerInfo.getProfile().name() : null;
         if (realName != null && !realName.isEmpty()) {
            boolean isLocal = mc.getUser() != null && realName.equalsIgnoreCase(mc.getUser().getName())
               || mc.player != null && playerInfo.getProfile().id() != null && playerInfo.getProfile().id().equals(mc.player.getUUID());
            boolean isFriend = !isLocal
               && this.friends.get()
               && ClientCore.INSTANCE.friendStorage() != null
               && ClientCore.INSTANCE.friendStorage().isFriend(realName);
            if (!isLocal && !isFriend) {
               return original;
            }

            if (isLocal) {
               MutableComponent tabEntry = Component.empty();
               if (this.changeGroup.get()) {
                  Component starComp = this.getStarComponent();
                  if (!starComp.getString().isEmpty()) {
                     tabEntry.append(starComp);
                  }

                  Component groupComp = this.getGroupGradientComponent();
                  if (!groupComp.getString().isEmpty()) {
                     tabEntry.append(groupComp);
                     tabEntry.append(Component.literal(" "));
                  }
               }

               tabEntry.append(Component.literal(this.getReplacementName()).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE)));
               Component suffix = this.extractTabSuffix(original, realName);
               if (suffix != null) {
                  tabEntry.append(suffix);
               }

               return tabEntry;
            } else {
               String friendRepl = this.getReplacementName();
               return (Component)(original != null
                  ? ReplaceUtils.replace(original, realName, friendRepl)
                  : Component.literal(friendRepl).withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)));
            }
         } else {
            return original;
         }
      } else {
         return original;
      }
   }

   private Component extractTabSuffix(Component original, String realName) {
      if (original == null) {
         return null;
      }

      String fullString = original.getString();
      int idx = this.indexOfIgnoreCase(fullString, realName, 0);
      if (idx == -1) {
         return null;
      }

      int afterName = idx + realName.length();
      if (afterName >= fullString.length()) {
         return null;
      }

      String suffixText = fullString.substring(afterName);
      if (suffixText.isBlank()) {
         return null;
      }

      MutableComponent suffixComp = this.extractSuffixRecursive(original, realName, new boolean[]{false});
      return suffixComp != null && !suffixComp.getString().isEmpty() ? suffixComp : Component.literal(suffixText);
   }

   private MutableComponent extractSuffixRecursive(Component current, String realName, boolean[] foundName) {
      if (current == null) {
         return null;
      }

      MutableComponent result = Component.empty();
      ComponentContents content = current.getContents();
      if (foundName[0]) {
         MutableComponent copy = MutableComponent.create(content);
         copy.setStyle(current.getStyle());
         result.append(copy);
      } else if (content instanceof PlainTextContents literal) {
         String text = literal.text();
         int idx = this.indexOfIgnoreCase(text, realName, 0);
         if (idx != -1) {
            foundName[0] = true;
            int after = idx + realName.length();
            if (after < text.length()) {
               String sub = text.substring(after);
               MutableComponent afterText = Component.literal(sub);
               afterText.setStyle(current.getStyle());
               result.append(afterText);
            }
         }
      }

      for (Component sibling : current.getSiblings()) {
         MutableComponent sibSuffix = this.extractSuffixRecursive(sibling, realName, foundName);
         if (sibSuffix != null) {
            result.append(sibSuffix);
         }
      }

      return result.getSiblings().isEmpty() && result.getString().isEmpty() && !foundName[0] ? null : result;
   }

   private String replaceIgnoreCase(String text, String target, String replacement) {
      if (text != null && target != null && !target.isEmpty()) {
         int firstIndex = this.indexOfIgnoreCase(text, target, 0);
         if (firstIndex < 0) {
            return text;
         }

         StringBuilder out = new StringBuilder(text.length() + replacement.length());
         int from = 0;

         for (int index = firstIndex; index >= 0; index = this.indexOfIgnoreCase(text, target, from)) {
            out.append(text, from, index).append(replacement);
            from = index + target.length();
         }

         out.append(text, from, text.length());
         return out.toString();
      } else {
         return text;
      }
   }

   private int indexOfIgnoreCase(String text, String target, int from) {
      if (text != null && target != null) {
         int max = text.length() - target.length();

         for (int i = Math.max(0, from); i <= max; i++) {
            if (text.regionMatches(true, i, target, 0, target.length())) {
               return i;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   private String patchGrief(String text) {
      if (text == null) {
         return text;
      }

      String out = text;
      if (this.hideLight.get()) {
         String replacement = this.lightText.get();
         if (replacement == null || replacement.isBlank()) {
            replacement = "Лайт";
         }

         out = LIGHT_PATTERN.matcher(out).replaceAll(Matcher.quoteReplacement(replacement));
      }

      if (this.hideNumbers.get()) {
         out = out.replaceAll("(?i)анархия(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|[-#\\s])*\\d+", "Анархия");
         out = out.replaceAll("(?i)(?:грф|гриф)(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|[-#\\s])*\\d+", "ГРФ");
         out = out.replaceAll("#(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\s)*\\d+", "#");
         out = out.replaceAll("№(?:§[0-9a-fk-orx]|&[0-9a-fk-orx]|\\s)*\\d+", "№");
      }

      out = out.replaceAll("(?i)t\\.me/StarikZako", "t.me/Voltage");
      return out.replaceAll("(?i)@?StarikZako", "@Voltage");
   }

   private String getPatchCacheKey(String text) {
      Minecraft mc = Minecraft.getInstance();
      String username = mc != null && mc.getUser() != null ? mc.getUser().getName() : "";
      int friendsHash = 0;
      if (this.friends.get() && ClientCore.INSTANCE.friendStorage() != null) {
         List<String> friendList = ClientCore.INSTANCE.friendStorage().getFriends();
         friendsHash = friendList.hashCode();
      }

      return username
         + this.getReplacementName()
         + this.friends.get()
         + this.hideLight.get()
         + this.hideNumbers.get()
         + this.lightText.get()
         + this.changeGroup.get()
         + this.group.get()
         + this.customGroup.get()
         + this.star.get()
         + friendsHash
         + text;
   }

   private boolean shouldPatch() {
      Minecraft mc = Minecraft.getInstance();
      return this.isEnabled() && mc != null && mc.player != null && mc.level != null && !this.isFriendRemoveInputActive();
   }

   private boolean isFriendRemoveInputActive() {
      Minecraft mc = Minecraft.getInstance();
      if (!(mc.gui.screen() instanceof ChatScreen)) {
         return false;
      }

      ChatScreen chatScreen = (ChatScreen)mc.gui.screen();
      EditBox chatField = ((ChatScreenAccessor)chatScreen).voltage$getInput();
      if (chatField == null) {
         return false;
      }

      String input = chatField.getValue();
      if (input == null) {
         return false;
      }

      String normalized = input.trim().toLowerCase(Locale.ROOT);
      String prefix = ClientCore.INSTANCE.commandStorage() != null ? ClientCore.INSTANCE.commandStorage().getPrefix().toLowerCase(Locale.ROOT) : ".";
      return normalized.startsWith(prefix + "friend remove");
   }

   public Component patchChatText(Component text) {
      if (text == null) {
         return Component.empty();
      }

      if (!Boolean.TRUE.equals(PATCHING.get()) && this.shouldPatch()) {
         PATCHING.set(Boolean.TRUE);

         try {
            this.captureFromChat(text);
            Minecraft mc = Minecraft.getInstance();
            String playerRealName = mc != null && mc.getUser() != null ? mc.getUser().getName() : null;
            MutableComponent playerReplacement = this.getFullReplacementComponent();
            List<String> friendList = null;
            if (this.friends.get() && ClientCore.INSTANCE.friendStorage() != null) {
               friendList = ClientCore.INSTANCE.friendStorage().getFriends();
            }

            String friendReplacement = this.getReplacementName() + " [F]";
            return this.replaceChatRecursive(text, playerRealName, playerReplacement, friendList, friendReplacement);
         } catch (Exception e) {
            return text;
         } finally {
            PATCHING.set(Boolean.FALSE);
         }
      } else {
         return text;
      }
   }

   private Component replaceChatRecursive(
      Component current, String playerRealName, MutableComponent playerReplacement, List<String> friends, String friendReplacement
   ) {
      if (current == null) {
         return null;
      }

      ComponentContents content = current.getContents();
      MutableComponent copy;
      if (content instanceof PlainTextContents literal) {
         String literalString = literal.text();
         List<NameProtect.Occurrence> occurrences = new ArrayList<>();
         if (playerRealName != null && !playerRealName.isEmpty()) {
            int index = 0;

            while (true) {
               int idx = this.indexOfIgnoreCase(literalString, playerRealName, index);
               if (idx == -1) {
                  break;
               }

               NameProtect.Occurrence occ = new NameProtect.Occurrence();
               occ.start = idx;
               occ.end = idx + playerRealName.length();
               occ.isPlayer = true;
               occ.realName = playerRealName;
               occurrences.add(occ);
               index = occ.end;
            }
         }

         if (friends != null) {
            for (String friend : friends) {
               if (friend != null && !friend.isEmpty()) {
                  int index = 0;

                  while (true) {
                     int idx = this.indexOfIgnoreCase(literalString, friend, index);
                     if (idx == -1) {
                        break;
                     }

                     NameProtect.Occurrence occ = new NameProtect.Occurrence();
                     occ.start = idx;
                     occ.end = idx + friend.length();
                     occ.isPlayer = false;
                     occ.realName = friend;
                     occurrences.add(occ);
                     index = occ.end;
                  }
               }
            }
         }

         occurrences.sort((o1, o2) -> o1.start != o2.start ? Integer.compare(o1.start, o2.start) : Integer.compare(o2.end - o2.start, o1.end - o1.start));
         List<NameProtect.Occurrence> cleanOccurrences = new ArrayList<>();
         int lastEnd = 0;

         for (NameProtect.Occurrence occ : occurrences) {
            if (occ.start >= lastEnd) {
               cleanOccurrences.add(occ);
               lastEnd = occ.end;
            }
         }

         if (cleanOccurrences.isEmpty()) {
            copy = MutableComponent.create(content);
            copy.setStyle(current.getStyle());
         } else {
            copy = Component.empty();
            copy.setStyle(current.getStyle());
            int currentPos = 0;

            for (NameProtect.Occurrence occ : cleanOccurrences) {
               if (occ.start > currentPos) {
                  String part = literalString.substring(currentPos, occ.start);
                  MutableComponent partText = Component.literal(part);
                  partText.setStyle(current.getStyle());
                  copy.append(partText);
               }

               MutableComponent replacedSegment;
               if (occ.isPlayer) {
                  replacedSegment = playerReplacement.copy();
                  Style occStyle = replacedSegment.getStyle()
                     .withHoverEvent(new ShowText(Component.literal("Ты")))
                     .withClickEvent(new CopyToClipboard(occ.realName));
                  replacedSegment.setStyle(occStyle);
               } else {
                  replacedSegment = Component.literal(friendReplacement);
                  Style occStyle = current.getStyle()
                     .withColor(ChatFormatting.GREEN)
                     .withHoverEvent(new ShowText(Component.literal("Друг")))
                     .withClickEvent(new CopyToClipboard(occ.realName));
                  replacedSegment.setStyle(occStyle);
               }

               copy.append(replacedSegment);
               currentPos = occ.end;
            }

            if (currentPos < literalString.length()) {
               String part = literalString.substring(currentPos);
               MutableComponent partText = Component.literal(part);
               partText.setStyle(current.getStyle());
               copy.append(partText);
            }
         }
      } else {
         copy = MutableComponent.create(content);
         copy.setStyle(current.getStyle());
      }

      for (Component sibling : current.getSiblings()) {
         copy.append(this.replaceChatRecursive(sibling, playerRealName, playerReplacement, friends, friendReplacement));
      }

      return copy;
   }

   private static final class Occurrence {
      int start;
      int end;
      boolean isPlayer;
      String realName;
   }

   private static final class StyledChar {
      final char originalChar;
      final Style style;
      final char normalizedChar;

      StyledChar(char originalChar, Style style, char normalizedChar) {
         this.originalChar = originalChar;
         this.style = style;
         this.normalizedChar = normalizedChar;
      }
   }
}
