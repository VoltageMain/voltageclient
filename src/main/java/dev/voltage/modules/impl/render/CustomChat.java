package dev.voltage.modules.impl.render;

import com.mojang.brigadier.suggestion.Suggestion;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.mixin.ChatComponentAccessor;
import dev.voltage.mixin.ChatScreenAccessor;
import dev.voltage.mixin.ChatScreenSuggestionsAccessor;
import dev.voltage.mixin.CommandSuggestionsAccessor;
import dev.voltage.mixin.EditBoxAccessor;
import dev.voltage.mixin.SuggestionsListAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.CommandSuggestions.SuggestionsList;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage.Line;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerSkin;

public final class CustomChat extends Module {
   public static CustomChat INSTANCE;
   private static final float BASE_X = 4.0F;
   private static final float BASE_BOTTOM_MARGIN = 26.0F;
   private static final float PANEL_PAD_X = 5.0F;
   private static final float PANEL_PAD_Y = 3.5F;
   private static final float PANEL_GAP = 1.5F;
   private static final float FONT_SIZE = 8.2F;
   private static final float INPUT_FONT_SIZE = 8.5F;
   private static final float STYLE_SCALE = 1.0F;
   private static final float INPUT_HEIGHT = 16.5F;
   private static final float INPUT_PAD_X = 7.0F;
   private static final float INPUT_MARGIN = 4.0F;
   private static final float INPUT_MIN_WIDTH = 16.0F;
   private static final float HEAD_SIZE = 9.0F;
   private static final float HEAD_GAP = 3.5F;
   private static final float SUGGESTION_MAX = 8.0F;
   private static final long APPEAR_MS = 220L;
   private static final long VIS_MS = 180L;
   private static final float APPEAR_OFFSET_X = 10.0F;
   private static final float OPEN_OFFSET_Y = 8.0F;
   public final BooleanSetting showHeads = this.setting(new BooleanSetting("Головы игроков", "Основное", true));
   public final BooleanSetting customInput = this.setting(new BooleanSetting("Кастомный ввод", "Основное", true));
   public final BooleanSetting smoothAnim = this.setting(new BooleanSetting("Анимация", "Основное", true));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 8.5, 0.0, 30.0, 0.5));
   private final Map<String, CustomChat.ChatAnim> lineAnims = new HashMap<>();
   private final CustomChat.VisAnim openAnim = new CustomChat.VisAnim();
   private final List<CustomChat.RenderedLine> renderedLines = new ArrayList<>();
   private final Map<String, Boolean> seenMap = new HashMap<>();
   private final Map<Integer, Boolean> avatarShownMap = new HashMap<>();
   private static final String[] ASCII_CHAR_STRINGS = new String[128];

   public CustomChat() {
      super("CustomChat", "Кастомный чат с blur-панелью, SF-шрифтом и аватарами.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
      this.setEnabled(true);
   }

   public static boolean shouldUse() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static boolean shouldUseCustomInput() {
      return shouldUse() && INSTANCE.customInput.get();
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.options != null && mc.gui != null && mc.gui.hud != null) {
         if (!mc.gui.hud.isHidden()) {
            boolean focused = mc.gui.screen() instanceof ChatScreen;
            this.openAnim.update(focused);
            ChatComponent chat = mc.gui.hud.getChat();
            if (chat != null) {
               this.renderMessages(renderer, mc, chat, focused);
            }

            if (focused && this.customInput.get() && mc.gui.screen() instanceof ChatScreen chatScreen) {
               this.renderInputAndSuggestions(renderer, mc, chatScreen);
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      restoreChatInputColors();
      this.lineAnims.clear();
   }

   private static void restoreChatInputColors() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.gui.screen() instanceof ChatScreen chatScreen) {
         EditBox field = ((ChatScreenAccessor)chatScreen).voltage$getInput();
         if (field != null) {
            field.setTextColor(-2039584);
            field.setTextColorUneditable(-9408400);
         }
      }
   }

   private void renderMessages(Renderer2D renderer, Minecraft mc, ChatComponent chat, boolean focused) {
      ChatComponentAccessor accessor = (ChatComponentAccessor)chat;
      List<Line> trimmed = accessor.voltage$getTrimmedMessages();
      if (trimmed != null && !trimmed.isEmpty()) {
         int scrolled = accessor.voltage$getChatScrollbarPos();
         int linesPerPage = Math.max(1, chat.getLinesPerPage());
         int currentTick = mc.gui.hud.getGuiTicks();
         FontRenderer font = Fonts.SF_SEMIBOLD;
         float lineHeight = Math.max(11.0F, accessor.voltage$invokeGetLineHeight() * 1.0F + 1.0F);
         float chatScale = (float)Math.max(0.15, accessor.voltage$invokeGetScale()) * 1.0F;
         float openProgress = this.openAnim.get();
         long now = System.currentTimeMillis();
         int maxIndex = Math.min(trimmed.size(), scrolled + linesPerPage);
         this.renderedLines.clear();
         this.seenMap.clear();
         float maxTextWidth = 0.0F;

         for (int index = scrolled; index < maxIndex; index++) {
            if (index >= 0 && index < trimmed.size()) {
               Line line = trimmed.get(index);
               if (line != null && line.content() != null) {
                  String raw = sequenceToString(line.content());
                  if (!raw.isBlank()) {
                     int age = currentTick - line.addedTime();
                     float vanillaAlpha = focused ? 1.0F : messageOpacity(age);
                     if (!(vanillaAlpha <= 0.03F)) {
                        String key = line.addedTime() + "|" + raw;
                        this.seenMap.put(key, Boolean.TRUE);
                        CustomChat.ChatAnim anim = this.lineAnims.computeIfAbsent(key, k -> new CustomChat.ChatAnim(now));
                        float appear = this.smoothAnim.get() ? anim.progress(now) : 1.0F;
                        float alpha = vanillaAlpha * appear;
                        if (!(alpha <= 0.03F)) {
                           Identifier head = null;
                           if (this.showHeads.get()) {
                              head = resolveHead(mc, raw);
                           }

                           float headW = head != null ? 12.5F : 0.0F;
                           float textW = this.measureSequence(font, line.content(), 8.2F) + headW;
                           maxTextWidth = Math.max(maxTextWidth, textW);
                           this.renderedLines.add(new CustomChat.RenderedLine(line.content(), alpha, head, appear, line.addedTime(), raw));
                        }
                     }
                  }
               }
            }
         }

         this.cleanupAnims(this.seenMap, now);
         if (!this.renderedLines.isEmpty()) {
            Collections.reverse(this.renderedLines);
            this.avatarShownMap.clear();

            for (int i = 0; i < this.renderedLines.size(); i++) {
               CustomChat.RenderedLine line = this.renderedLines.get(i);
               if (line.head != null && this.avatarShownMap.putIfAbsent(line.addedTime, Boolean.TRUE) != null) {
                  this.renderedLines.set(i, line.withoutHead());
               }
            }

            float maxPanelWidth = accessor.voltage$invokeGetWidth() * 1.0F + 9.0F + 3.5F + 24.0F;
            float panelWidth = Math.min(maxPanelWidth, maxTextWidth + 10.0F + 10.0F + 12.0F);
            panelWidth = Math.max(80.0F, panelWidth);
            float panelHeight = 7.0F;

            for (int i = 0; i < this.renderedLines.size(); i++) {
               panelHeight += (lineHeight + 1.5F) * this.renderedLines.get(i).alpha;
            }

            int screenH = mc.getWindow().getGuiScaledHeight();
            float bottomExtra = openProgress * 28.5F;
            float panelY = screenH - 26.0F - bottomExtra - panelHeight * chatScale;
            float animatedY = panelY + (1.0F - openProgress) * 8.0F;
            float panelAlpha = focused ? Math.max(0.35F, openProgress) : 1.0F;
            float drawX = 4.0F;
            float drawY = animatedY;
            float drawW = panelWidth * chatScale;
            float drawH = panelHeight * chatScale;
            float radius = this.rounding.get().floatValue() * chatScale;
            int bg = ColorUtil.rgba(7, 7, 7, Math.round(190.0F * panelAlpha));
            renderer.blurRect(drawX, drawY, drawW, drawH, radius, bg);
            renderer.pushScissor(drawX + 1.0F, drawY + 1.0F, Math.max(1.0F, drawW - 2.0F), Math.max(1.0F, drawH - 2.0F));

            try {
               float y = drawY + 3.5F * chatScale;
               float scaledLineH = lineHeight * chatScale;
               float scaledFont = 8.2F * chatScale;
               float scaledHead = 9.0F * chatScale;
               float scaledHeadGap = 3.5F * chatScale;
               float padX = 5.0F * chatScale;

               for (CustomChat.RenderedLine line : this.renderedLines) {
                  float a = line.alpha * panelAlpha;
                  float effH = scaledLineH * line.alpha;
                  float contentX = padX + 2.0F + (1.0F - line.appear) * 10.0F * chatScale;
                  if (line.head != null) {
                     float headY = y + Math.max(0.0F, (effH - scaledHead) * 0.5F);
                     renderer.playerHead(line.head, drawX + contentX, headY, scaledHead, 3.5F * chatScale, a, 0.0F);
                     contentX += scaledHead + scaledHeadGap;
                  }

                  float textMax = Math.max(1.0F, drawW - contentX - padX);
                  renderer.pushScissor(drawX + contentX, y, textMax, Math.max(1.0F, effH));

                  try {
                     float midY = y + effH * 0.5F;
                     this.drawSequence(renderer, font, line.content, drawX + contentX, midY, scaledFont, a);
                  } finally {
                     renderer.popScissor();
                  }

                  y += effH + 1.5F * chatScale * line.alpha;
               }
            } finally {
               renderer.popScissor();
            }
         }
      }
   }

   private void renderInputAndSuggestions(Renderer2D renderer, Minecraft mc, ChatScreen chatScreen) {
      EditBox field = ((ChatScreenAccessor)chatScreen).voltage$getInput();
      if (field != null && field.isVisible()) {
         FontRenderer font = Fonts.SF_SEMIBOLD;
         float visibility = this.openAnim.get();
         if (!(visibility <= 0.02F)) {
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            EditBoxAccessor box = (EditBoxAccessor)field;
            String full = field.getValue();
            int first = Math.max(0, box.voltage$getDisplayPos());
            int cursor = Mth.clamp(field.getCursorPosition(), 0, full.length());
            int selA = Mth.clamp(box.voltage$getHighlightPos(), 0, full.length());
            int selB = cursor;
            int selMin = Math.min(selA, selB);
            int selMax = Math.max(selA, selB);
            String visible = first >= full.length() ? "" : full.substring(first);
            float inputH = 16.5F;
            float padX = 7.0F;
            float margin = 4.0F;
            float fontSize = 8.5F;
            String ghost = box.voltage$getSuggestion();
            float contentW = font.width(visible.isEmpty() ? " " : visible, fontSize);
            if (ghost != null && !ghost.isEmpty() && cursor == full.length()) {
               contentW += font.width(ghost, fontSize);
            }

            float desired = contentW + padX * 2.0F + 3.0F;
            float minW = 16.0F + padX;
            float maxW = sw - margin * 2.0F;
            float width = Mth.clamp(desired, minW, maxW);
            float x = margin;
            float y = sh - inputH - margin;
            float animY = y + (1.0F - visibility) * 8.0F;
            float radius = this.rounding.get().floatValue() * 1.0F;
            int bg = ColorUtil.rgba(7, 7, 7, Math.round(200.0F * visibility));
            renderer.blurRect(x, animY, width, inputH, radius, bg);
            float textX = x + padX;
            float midY = animY + inputH * 0.5F;
            renderer.pushScissor(x + 1.0F, animY, Math.max(1.0F, width - 2.0F), inputH);

            try {
               if (selMin != selMax && first < full.length()) {
                  int visStart = first;
                  int visEnd = first + visible.length();
                  int from = Mth.clamp(selMin, visStart, visEnd);
                  int to = Mth.clamp(selMax, visStart, visEnd);
                  if (to > from) {
                     String before = full.substring(first, from);
                     String selected = full.substring(from, to);
                     float sx = textX + font.width(before, fontSize);
                     float swSel = font.width(selected, fontSize);
                     renderer.rounded(
                        sx - 1.0F, animY + 3.0F, Math.max(1.0F, swSel + 2.0F), inputH - 6.0F, 3.5F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.32F * visibility)
                     );
                  }
               }

               if (!visible.isEmpty()) {
                  String prefix = ClientCore.INSTANCE.commandStorage().getPrefix();
                  if (prefix != null && !prefix.isEmpty() && full.startsWith(prefix) && first < prefix.length()) {
                     String visPrefix = prefix.substring(first);
                     float pw = font.width(visPrefix, fontSize);
                     FontAlign.drawAtMid(font, renderer, visPrefix, textX, midY, fontSize, ColorUtil.multiplyAlpha(Theme.ACCENT, visibility), 0.36F);
                     String rest = visible.substring(visPrefix.length());
                     if (!rest.isEmpty()) {
                        FontAlign.drawAtMid(font, renderer, rest, textX + pw, midY, fontSize, ColorUtil.multiplyAlpha(-1, visibility), 0.36F);
                     }
                  } else {
                     FontAlign.drawAtMid(font, renderer, visible, textX, midY, fontSize, ColorUtil.multiplyAlpha(-1, visibility), 0.36F);
                  }
               }

               if (ghost != null && !ghost.isEmpty() && cursor == full.length()) {
                  float ghostX = textX + font.width(visible, fontSize);
                  FontAlign.drawAtMid(font, renderer, ghost, ghostX, midY, fontSize, ColorUtil.rgba(160, 160, 170, Math.round(140.0F * visibility)), 0.36F);
               }
            } finally {
               renderer.popScissor();
            }

            if (field.isFocused() && (mc.gui.hud.getGuiTicks() / 6 & 1) == 0) {
               int caretIndex = Mth.clamp(cursor, first, first + visible.length());
               String beforeCursor = full.substring(first, caretIndex);
               float caretX = textX + font.width(beforeCursor, fontSize);
               renderer.rect(caretX, animY + 3.5F, 1.2F, inputH - 7.0F, ColorUtil.multiplyAlpha(-1, visibility));
            }

            this.renderSuggestions(renderer, mc, chatScreen, visibility, font);
         }
      }
   }

   private void renderSuggestions(Renderer2D renderer, Minecraft mc, ChatScreen chatScreen, float visibility, FontRenderer font) {
      CommandSuggestions suggestor = ((ChatScreenSuggestionsAccessor)chatScreen).voltage$getCommandSuggestions();
      if (suggestor != null) {
         SuggestionsList window = ((CommandSuggestionsAccessor)suggestor).voltage$getSuggestions();
         if (window != null) {
            SuggestionsListAccessor wa = (SuggestionsListAccessor)window;
            List<Suggestion> suggestions = wa.voltage$getSuggestionList();
            Rect2i area = wa.voltage$getRect();
            if (suggestions != null && !suggestions.isEmpty() && area != null) {
               int selection = wa.voltage$getCurrent();
               int start = wa.voltage$getOffset();
               int end = Math.min(suggestions.size(), start + 8);
               if (end > start) {
                  float fontSize = 8.5F;
                  float maxText = 0.0F;

                  for (int i = start; i < end; i++) {
                     maxText = Math.max(maxText, font.width(suggestions.get(i).getText(), fontSize));
                  }

                  float padH = 10.0F;
                  float rowH = 13.0F;
                  float width = Math.max(maxText + padH, area.getWidth());
                  float height = (end - start) * rowH + 4.0F;
                  float x = area.getX();
                  int sh = mc.getWindow().getGuiScaledHeight();
                  float y = sh - height - 30.5F;
                  float animY = y + (1.0F - visibility) * 8.0F;
                  float radius = this.rounding.get().floatValue() * 1.0F;
                  renderer.blurRect(x, animY, width, height, radius, ColorUtil.rgba(7, 7, 7, Math.round(210.0F * visibility)));
                  float drawY = animY + 2.0F;

                  for (int i = start; i < end; i++) {
                     boolean selected = i == selection;
                     if (selected) {
                        renderer.rounded(x + 2.0F, drawY, width - 4.0F, rowH, 3.5F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.45F * visibility));
                     }

                     String text = suggestions.get(i).getText();
                     int color = selected ? ColorUtil.multiplyAlpha(-1, visibility) : ColorUtil.rgba(220, 222, 230, Math.round(240.0F * visibility));
                     FontAlign.drawAtMid(font, renderer, text, x + 6.0F, drawY + rowH * 0.5F, fontSize, color, 0.36F);
                     drawY += rowH;
                  }
               }
            }
         }
      }
   }

   private static float messageOpacity(int age) {
      double progress = 1.0 - age / 200.0;
      progress = Math.max(0.0, Math.min(1.0, progress * 10.0));
      return (float)(progress * progress);
   }

   private static Identifier resolveHead(Minecraft mc, String rawMessage) {
      if (mc.getConnection() != null && rawMessage != null && !rawMessage.isBlank()) {
         String nick = extractLeadingNickname(rawMessage);
         if (nick != null) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
               if (info != null && info.getProfile() != null && info.getProfile().name() != null && info.getProfile().name().equalsIgnoreCase(nick)) {
                  return skinId(info);
               }
            }
         }

         String normalized = normalizeMessage(rawMessage).toLowerCase(Locale.ROOT);
         PlayerInfo best = null;
         int bestLen = -1;

         for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (info != null && info.getProfile() != null && info.getProfile().name() != null) {
               String name = info.getProfile().name();
               if (containsLeadingName(normalized, name) && name.length() > bestLen) {
                  bestLen = name.length();
                  best = info;
               }
            }
         }

         return best != null ? skinId(best) : null;
      } else {
         return null;
      }
   }

   private static Identifier skinId(PlayerInfo info) {
      try {
         PlayerSkin skin = info.getSkin();
         if (skin != null && skin.body() != null) {
            return skin.body().texturePath() != null ? skin.body().texturePath() : skin.body().id();
         }
      } catch (Throwable var2) {
      }

      return null;
   }

   private static String extractLeadingNickname(String input) {
      String normalized = normalizeMessage(input);
      if (normalized.isEmpty()) {
         return null;
      }

      int limit = Math.min(normalized.length(), 72);
      String best = null;

      for (int i = 0; i < limit; i++) {
         if (isNickChar(normalized.charAt(i))) {
            int end = i + 1;

            while (end < limit && isNickChar(normalized.charAt(end))) {
               end++;
            }

            String token = normalized.substring(i, end);
            if (isLikelyNick(token)) {
               best = token;
            }

            i = end;
         }
      }

      return best;
   }

   private static boolean containsLeadingName(String message, String name) {
      if (name != null && !name.isBlank()) {
         String lower = name.toLowerCase(Locale.ROOT);
         int limit = Math.min(message.length(), 48);

         for (int i = 0; i <= limit - lower.length(); i++) {
            if (message.regionMatches(i, lower, 0, lower.length())) {
               boolean startOk = i == 0 || !isNickChar(message.charAt(i - 1));
               boolean endOk = i + lower.length() >= message.length() || !isNickChar(message.charAt(i + lower.length()));
               if (startOk && endOk) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static String normalizeMessage(String input) {
      return input != null && !input.isBlank() ? input.replace(' ', ' ').replaceAll("^[\\s<\\[\\(«\"']+", "").trim() : "";
   }

   private static boolean isNickChar(char ch) {
      return ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z' || ch >= '0' && ch <= '9' || ch == '_';
   }

   private static boolean isLikelyNick(String token) {
      return token != null && token.length() >= 3 && token.length() <= 16 && !token.chars().allMatch(Character::isDigit);
   }

   private static String sequenceToString(FormattedCharSequence sequence) {
      StringBuilder sb = new StringBuilder();
      sequence.accept((index, style, codepoint) -> {
         sb.appendCodePoint(codepoint);
         return true;
      });
      return sb.toString();
   }

   private static String codepointToString(int cp) {
      return cp >= 0 && cp < 128 ? ASCII_CHAR_STRINGS[cp] : new String(Character.toChars(cp));
   }

   private static List<CustomChat.StyledGlyph> collectGlyphs(FormattedCharSequence sequence) {
      List<CustomChat.StyledGlyph> glyphs = new ArrayList<>();
      if (sequence == null) {
         return glyphs;
      }

      sequence.accept((index, style, codepoint) -> {
         glyphs.add(new CustomChat.StyledGlyph(codepoint, style != null ? style : Style.EMPTY));
         return true;
      });
      return glyphs;
   }

   private float measureSequence(FontRenderer font, FormattedCharSequence sequence, float size) {
      if (sequence == null) {
         return 0.0F;
      }

      float[] width = new float[1];
      sequence.accept((index, style, codepoint) -> {
         FontRenderer used = this.pickFont(font, style);
         float w = used.width(codepointToString(codepoint), size);
         if (style != null && style.isBold() && used == font) {
            w += size * 0.06F;
         }

         width[0] += w;
         return true;
      });
      return width[0];
   }

   private float glyphAdvance(FontRenderer font, CustomChat.StyledGlyph g, float size) {
      String s = g.asString();
      FontRenderer used = this.pickFont(font, g.style);
      float w = used.width(s, size);
      if (g.style.isBold() && used == font) {
         w += size * 0.06F;
      }

      return w;
   }

   private FontRenderer pickFont(FontRenderer base, Style style) {
      return style != null && style.isBold() && Fonts.SF_BOLD != null ? Fonts.SF_BOLD : base;
   }

   private void drawSequence(Renderer2D renderer, FontRenderer baseFont, FormattedCharSequence sequence, float x, float midY, float size, float alpha) {
      List<CustomChat.StyledGlyph> glyphs = collectGlyphs(sequence);
      if (!glyphs.isEmpty() && !(alpha <= 0.01F)) {
         float pen = x;
         int i = 0;

         while (i < glyphs.size()) {
            CustomChat.StyledGlyph first = glyphs.get(i);
            Style style = first.style;
            boolean bold = style.isBold();
            boolean italic = style.isItalic();
            boolean underline = style.isUnderlined();
            boolean strike = style.isStrikethrough();
            boolean obfuscated = style.isObfuscated();
            int rgb = extractRgb(style);
            if (!obfuscated) {
               StringBuilder batch = new StringBuilder();
               float batchStart = pen;
               float batchW = 0.0F;

               while (i < glyphs.size()) {
                  CustomChat.StyledGlyph g = glyphs.get(i);
                  if (!sameDrawStyle(style, g.style) || g.style.isObfuscated()) {
                     break;
                  }

                  batch.appendCodePoint(g.codepoint);
                  float adv = this.glyphAdvance(baseFont, g, size);
                  batchW += adv;
                  i++;
               }

               int color = applyAlpha(rgb, alpha);
               FontRenderer font = this.pickFont(baseFont, style);
               this.drawRun(renderer, font, batch.toString(), batchStart, midY, size, color, bold, italic, underline, strike, batchW);
               pen = batchStart + batchW;
            } else {
               CustomChat.StyledGlyph g = glyphs.get(i);
               float adv = this.glyphAdvance(baseFont, g, size);
               String text = randomObfuscated(g.codepoint);
               int color = applyAlpha(rgb, alpha);
               FontRenderer font = this.pickFont(baseFont, style);
               this.drawRun(renderer, font, text, pen, midY, size, color, bold, italic, underline, strike, adv);
               pen += adv;
               i++;
            }
         }
      }
   }

   private static boolean sameDrawStyle(Style a, Style b) {
      if (a == b) {
         return true;
      } else {
         return a != null && b != null
            ? extractRgb(a) == extractRgb(b)
               && a.isBold() == b.isBold()
               && a.isItalic() == b.isItalic()
               && a.isUnderlined() == b.isUnderlined()
               && a.isStrikethrough() == b.isStrikethrough()
               && a.isObfuscated() == b.isObfuscated()
            : false;
      }
   }

   private static int extractRgb(Style style) {
      if (style == null) {
         return 16777215;
      }

      TextColor textColor = style.getColor();
      return textColor == null ? 16777215 : textColor.getValue() & 16777215;
   }

   private static int applyAlpha(int rgb, float alpha) {
      return ColorUtil.withAlpha(0xFF000000 | rgb & 16777215, Math.round(255.0F * ColorUtil.clamp01(alpha)));
   }

   private void drawRun(
      Renderer2D renderer,
      FontRenderer font,
      String text,
      float x,
      float midY,
      float size,
      int color,
      boolean bold,
      boolean italic,
      boolean underline,
      boolean strike,
      float width
   ) {
      if (text != null && !text.isEmpty()) {
         float top = FontAlign.top(font, size, midY, 0.36F);
         float drawX = italic ? x + size * 0.04F : x;
         font.draw(renderer, text, drawX, top, size, color);
         if (bold && font != Fonts.SF_BOLD) {
            font.draw(renderer, text, drawX + Math.max(0.55F, size * 0.07F), top, size, color);
         }

         if (underline || strike) {
            float lineH = Math.max(0.8F, size * 0.09F);
            float runW = width > 0.0F ? width : font.width(text, size);
            if (underline) {
               renderer.rect(x, midY + size * 0.38F, runW, lineH, color);
            }

            if (strike) {
               renderer.rect(x, midY - size * 0.05F, runW, lineH, color);
            }
         }
      }
   }

   private static String randomObfuscated(int codepoint) {
      String pool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
      int idx = (int)((System.nanoTime() / 50000L + codepoint * 31L) % "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".length());
      if (idx < 0) {
         idx = -idx;
      }

      return String.valueOf(
         "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
            .charAt(idx % "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".length())
      );
   }

   private void cleanupAnims(Map<String, Boolean> seen, long now) {
      this.lineAnims.entrySet().removeIf(e -> !seen.containsKey(e.getKey()) && now - e.getValue().createdAt > 5000L);
   }

   static {
      for (int i = 0; i < 128; i++) {
         ASCII_CHAR_STRINGS[i] = String.valueOf((char)i);
      }
   }

   private record ChatAnim(long createdAt) {
      private ChatAnim {
      }

      float progress(long now) {
         float t = Mth.clamp((float)(now - this.createdAt) / 220.0F, 0.0F, 1.0F);
         return 1.0F - (float)Math.pow(1.0F - t, 3.0);
      }
   }

   private static final class RenderedLine {
      final FormattedCharSequence content;
      final float alpha;
      final Identifier head;
      final float appear;
      final int addedTime;
      final String raw;

      RenderedLine(FormattedCharSequence content, float alpha, Identifier head, float appear, int addedTime, String raw) {
         this.content = content;
         this.alpha = alpha;
         this.head = head;
         this.appear = appear;
         this.addedTime = addedTime;
         this.raw = raw;
      }

      CustomChat.RenderedLine withoutHead() {
         return new CustomChat.RenderedLine(this.content, this.alpha, null, this.appear, this.addedTime, this.raw);
      }
   }

   private record StyledGlyph(int codepoint, Style style) {
      private StyledGlyph {
      }

      String asString() {
         return CustomChat.codepointToString(this.codepoint);
      }
   }

   private static final class VisAnim {
      private float value;
      private float start;
      private float target;
      private long startTime;

      void update(boolean visible) {
         float t = visible ? 1.0F : 0.0F;
         float current = this.compute(System.currentTimeMillis());
         if (t != this.target) {
            this.start = current;
            this.target = t;
            this.startTime = System.currentTimeMillis();
         }

         this.value = current;
      }

      float get() {
         this.value = this.compute(System.currentTimeMillis());
         return this.value;
      }

      private float compute(long now) {
         if (this.startTime == 0L) {
            return this.target;
         }

         float t = Mth.clamp((float)(now - this.startTime) / 180.0F, 0.0F, 1.0F);
         float eased = 1.0F - (float)Math.pow(1.0F - t, 3.0);
         return this.start + (this.target - this.start) * eased;
      }
   }
}
