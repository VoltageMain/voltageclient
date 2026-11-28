package dev.voltage.gui;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.anim.Motion;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.Nullable;

public final class QuickSearchModal {
   private final ClickGuiScreen parent;
   private boolean open;
   private String query = "";
   private final Animation openAnim = new Animation(0.0F);
   private final Animation selectionGlide = new Animation(0.0F);
   private final Animation clearButton = new Animation(0.0F);
   private final Map<Integer, Animation> hoverAnims = new HashMap<>();
   private final List<QuickSearchModal.SearchResult> results = new ArrayList<>();
   private int selectedIndex = 0;
   private float scroll = 0.0F;
   private float scrollTarget = 0.0F;
   private long queryChangedAtNanos = System.nanoTime();
   private static final float SEARCH_W = 280.0F;
   private static final float SEARCH_H = 30.0F;
   private static final float ROW_H = 26.0F;
   private static final int MAX_VISIBLE_ROWS = 8;

   public QuickSearchModal(ClickGuiScreen parent) {
      this.parent = parent;
   }

   public boolean isOpen() {
      return this.open;
   }

   public boolean isActive() {
      return this.open || this.openAnim.value() > 0.005F;
   }

   public float fade() {
      return Math.min(1.0F, this.openAnim.value() * 1.25F);
   }

   public void open() {
      if (!this.open) {
         this.open = true;
         this.query = "";
         this.selectedIndex = 0;
         this.scroll = 0.0F;
         this.scrollTarget = 0.0F;
         this.selectionGlide.set(0.0F);
         this.queryChangedAtNanos = System.nanoTime();
         this.updateResults();
      }
   }

   public void close() {
      if (this.open) {
         this.open = false;
      }
   }

   public void toggle() {
      if (this.open) {
         this.close();
      } else {
         this.open();
      }
   }

   public void updateResults() {
      this.queryChangedAtNanos = System.nanoTime();
      this.results.clear();
      String q = this.query.trim().toLowerCase(Locale.ROOT);
      String[] keywords = q.isEmpty() ? new String[0] : q.split("\\s+");
      List<Module> allModules = ClientCore.INSTANCE.modules().modules();
      if (keywords.length == 0) {
         for (Module m : allModules) {
            this.results
               .add(new QuickSearchModal.SearchResult(QuickSearchModal.ResultType.MODULE, m.name(), m.category().displayName(), m.category(), m, null));
         }
      } else {
         List<QuickSearchModal.SearchResult> highPriority = new ArrayList<>();
         List<QuickSearchModal.SearchResult> mediumPriority = new ArrayList<>();
         List<QuickSearchModal.SearchResult> lowPriority = new ArrayList<>();

         for (Module m : allModules) {
            String mName = m.name().toLowerCase(Locale.ROOT);
            String mDesc = m.description() != null ? m.description().toLowerCase(Locale.ROOT) : "";
            String mGroup = m.group() != null ? m.group().toLowerCase(Locale.ROOT) : "";
            String mCat = m.category().displayName().toLowerCase(Locale.ROOT);
            boolean moduleMatchesAll = true;

            for (String kw : keywords) {
               if (!mName.contains(kw) && !mDesc.contains(kw) && !mGroup.contains(kw) && !mCat.contains(kw)) {
                  moduleMatchesAll = false;
                  break;
               }
            }

            if (moduleMatchesAll) {
               if (!mName.equals(q) && !mName.startsWith(q)) {
                  mediumPriority.add(
                     new QuickSearchModal.SearchResult(QuickSearchModal.ResultType.MODULE, m.name(), m.category().displayName(), m.category(), m, null)
                  );
               } else {
                  highPriority.add(
                     new QuickSearchModal.SearchResult(QuickSearchModal.ResultType.MODULE, m.name(), m.category().displayName(), m.category(), m, null)
                  );
               }
            }

            for (Setting<?> s : m.settings()) {
               if (s.visible()) {
                  String sName = s.name().toLowerCase(Locale.ROOT);
                  String sSec = s.section() != null ? s.section().toLowerCase(Locale.ROOT) : "";
                  boolean settingMatches = true;

                  for (String kw : keywords) {
                     if (!sName.contains(kw) && !sSec.contains(kw) && !mName.contains(kw)) {
                        settingMatches = false;
                        break;
                     }
                  }

                  if (settingMatches) {
                     QuickSearchModal.ResultType type = QuickSearchModal.ResultType.BOOLEAN;
                     if (s instanceof SliderSetting) {
                        type = QuickSearchModal.ResultType.SLIDER;
                     } else if (s instanceof ModeSetting) {
                        type = QuickSearchModal.ResultType.MODE;
                     } else if (s instanceof MultiSetting) {
                        type = QuickSearchModal.ResultType.MULTI;
                     } else if (s instanceof ColorSetting) {
                        type = QuickSearchModal.ResultType.COLOR;
                     } else if (s instanceof BindSetting) {
                        type = QuickSearchModal.ResultType.BIND;
                     } else if (s instanceof ActionSetting) {
                        type = QuickSearchModal.ResultType.ACTION;
                     } else if (s instanceof TextSetting) {
                        type = QuickSearchModal.ResultType.TEXT;
                     }

                     if (sName.startsWith(q)) {
                        mediumPriority.add(new QuickSearchModal.SearchResult(type, s.name(), m.name(), m.category(), m, s));
                     } else {
                        lowPriority.add(new QuickSearchModal.SearchResult(type, s.name(), m.name(), m.category(), m, s));
                     }
                  }
               }
            }
         }

         this.results.addAll(highPriority);
         this.results.addAll(mediumPriority);
         this.results.addAll(lowPriority);
      }

      if (this.selectedIndex >= this.results.size()) {
         this.selectedIndex = Math.max(0, this.results.size() - 1);
      }
   }

   public void render(
      Renderer2D renderer,
      float winX,
      float winY,
      float winW,
      float winH,
      float scaledMouseX,
      float scaledMouseY,
      float screenW,
      float screenH,
      float partialTick
   ) {
      float animProgress = this.openAnim.update(this.open ? 1.0F : 0.0F, 16.0F);
      if (!(animProgress <= 0.005F)) {
         float eased = Easing.outBack(animProgress);
         float fade = Math.min(1.0F, animProgress * 1.25F);
         float barScale = 0.94F + 0.06F * eased;
         float searchW = Math.min(280.0F, winW - 32.0F) * barScale;
         float searchH = 30.0F;
         float searchX = winX + (winW - searchW) * 0.5F;
         float searchY = winY + 12.0F;
         int searchBg = ColorUtil.rgba(26, 29, 39, Math.round(210.0F * fade));
         renderer.overlayBlurRect(searchX, searchY, searchW, searchH, 9.0F, ClientSettings.blurStrength(), searchBg);
         renderer.rounded(searchX, searchY, searchW, searchH, 9.0F, ColorUtil.rgba(255, 255, 255, Math.round(18.0F * fade)));
         renderer.rounded(searchX + 1.0F, searchY + 1.0F, searchW - 2.0F, searchH - 2.0F, 8.0F, searchBg);
         float centerY = searchY + searchH * 0.5F;
         float iconDrift = Easing.clamp01(this.clearButton.update(this.query.isEmpty() ? 0.0F : 1.0F, 320.0F, 26.0F));
         this.drawSearchIcon(renderer, searchX + 11.0F + iconDrift * 1.2F, centerY, ColorUtil.rgba(160, 165, 180, Math.round(240.0F * fade)));
         float textX = searchX + 28.0F;
         boolean emptyQuery = this.query.isEmpty();
         String queryDisplay = emptyQuery ? (ClientSettings.language() == ClientSettings.Language.RUSSIAN ? "Поиск..." : "Search...") : this.query;
         float textAge = Math.min(1.0F, (float)(System.nanoTime() - this.queryChangedAtNanos) / 1.4E8F);
         int queryColor = emptyQuery
            ? ColorUtil.rgba(135, 140, 155, Math.round(180.0F * fade))
            : ColorUtil.rgba(250, 252, 255, Math.round(255.0F * fade * Easing.outCubic(textAge) + 255.0F * fade * (1.0F - Easing.outCubic(textAge)) * 0.35F));
         Fonts.REGULAR.draw(renderer, queryDisplay, textX, FontAlign.top(Fonts.REGULAR, 10.5F, centerY), 10.5F, queryColor);
         if (this.open) {
            float caretAlpha = 120.0F + 115.0F * (float)Math.sin(System.currentTimeMillis() * 0.006);
            float textWidth = emptyQuery ? 0.0F : Fonts.REGULAR.width(this.query, 10.5F);
            float caretX = textX + textWidth + 1.5F;
            renderer.rect(caretX, centerY - 6.0F, 1.5F, 12.0F, ColorUtil.rgba(255, 255, 255, Math.round(Math.max(40.0F, caretAlpha) * fade)));
         }

         float clearVis = Easing.clamp01(iconDrift);
         if (clearVis > 0.02F) {
            float clearX = searchX + searchW - 20.0F;
            boolean clearHover = scaledMouseX >= clearX - 6.0F
               && scaledMouseX <= clearX + 14.0F
               && scaledMouseY >= centerY - 10.0F
               && scaledMouseY <= centerY + 10.0F;
            int clearColor = clearHover ? Theme.ACCENT : ColorUtil.rgba(160, 165, 180, Math.round(220.0F * fade * clearVis));
            Fonts.MEDIUM
               .draw(
                  renderer, "x", clearX, FontAlign.top(Fonts.MEDIUM, 11.0F * (0.6F + 0.4F * clearVis), centerY), 11.0F * (0.6F + 0.4F * clearVis), clearColor
               );
         }

         int visibleCount = Math.min(this.results.size(), 8);
         if (visibleCount == 0 && !this.query.isEmpty()) {
            visibleCount = 1;
         }

         if (visibleCount != 0) {
            float dropdownX = searchX;
            float dropdownY = searchY + searchH + 5.0F;
            float dropdownW = searchW;
            float fullListH = Math.max(1, this.results.size()) * 26.0F + 10.0F;
            float targetDropdownH = Math.min(fullListH, visibleCount * 26.0F + 10.0F);
            float dropdownH = targetDropdownH * eased;
            if (!(dropdownH < 4.0F)) {
               renderer.shadow(dropdownX, dropdownY, dropdownW, dropdownH, 10.0F, 16.0F, ColorUtil.rgba(0, 0, 0, Math.round(110.0F * fade)));
               int dropdownBg = ColorUtil.rgba(24, 27, 36, Math.round(220.0F * fade));
               renderer.overlayBlurRect(dropdownX, dropdownY, dropdownW, dropdownH, 10.0F, ClientSettings.blurStrength(), dropdownBg);
               renderer.rounded(dropdownX, dropdownY, dropdownW, dropdownH, 10.0F, ColorUtil.rgba(255, 255, 255, Math.round(16.0F * fade)));
               renderer.rounded(dropdownX + 1.0F, dropdownY + 1.0F, dropdownW - 2.0F, dropdownH - 2.0F, 9.0F, dropdownBg);
               float listInnerPad = 5.0F;
               float listX = dropdownX + 4.0F;
               float listY = dropdownY + listInnerPad;
               float listW = dropdownW - 8.0F;
               float listH = dropdownH - listInnerPad * 2.0F;
               if (!(listH < 2.0F)) {
                  float totalListHeight = this.results.size() * 26.0F;
                  float maxScroll = Math.max(0.0F, totalListHeight - listH);
                  this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
                  this.scroll = this.scroll + (this.scrollTarget - this.scroll) * 0.28F;
                  if (this.results.isEmpty()) {
                     String noMatch = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? "Ничего не найдено" : "No results found";
                     float nmW = Fonts.REGULAR.width(noMatch, 9.5F);
                     Fonts.REGULAR
                        .draw(
                           renderer,
                           noMatch,
                           dropdownX + (dropdownW - nmW) * 0.5F,
                           FontAlign.top(Fonts.REGULAR, 9.5F, dropdownY + dropdownH * 0.5F),
                           9.5F,
                           ColorUtil.rgba(130, 135, 150, Math.round(190.0F * fade))
                        );
                  } else {
                     renderer.pushScissor(listX, listY, listW, listH);
                     float targetSelectionY = this.selectedIndex * 26.0F - this.scroll;
                     this.selectionGlide.spring(targetSelectionY, 185.0F, 19.0F);
                     float glideY = this.selectionGlide.value();
                     float cascadeAge = (float)(System.nanoTime() - this.queryChangedAtNanos) / 1.0E9F;

                     for (int i = 0; i < this.results.size(); i++) {
                        QuickSearchModal.SearchResult res = this.results.get(i);
                        float curRowY = listY + i * 26.0F - this.scroll;
                        if (!(curRowY + 26.0F < listY - 5.0F) && !(curRowY > listY + listH + 5.0F)) {
                           float rowReveal = Easing.outCubic(Motion.timedReveal(cascadeAge, i, 5.2F)) * fade;
                           float rowDropY = curRowY + (1.0F - rowReveal) * 6.0F;
                           boolean isSelected = i == this.selectedIndex;
                           boolean isHovered = scaledMouseX >= listX
                              && scaledMouseX <= listX + listW
                              && scaledMouseY >= curRowY
                              && scaledMouseY <= curRowY + 26.0F;
                           float hoverAnim = Easing.clamp01(
                              this.hoverAnims.computeIfAbsent(i, k -> new Animation(0.0F)).spring(isHovered && !isSelected ? 1.0F : 0.0F, 320.0F, 26.0F)
                           );
                           if (hoverAnim > 0.01F && !isSelected) {
                              renderer.rounded(
                                 listX + 2.0F,
                                 rowDropY + 1.0F,
                                 listW - 4.0F,
                                 24.0F,
                                 6.0F,
                                 ColorUtil.rgba(255, 255, 255, Math.round(8.0F * hoverAnim * rowReveal))
                              );
                           }

                           float rowCenterY = rowDropY + 13.0F;
                           float nameX = listX + 10.0F;
                           int titleColor = isSelected
                              ? ColorUtil.rgba(255, 255, 255, Math.round(255.0F * rowReveal))
                              : ColorUtil.lerp(
                                 ColorUtil.rgba(215, 220, 232, Math.round(220.0F * rowReveal)),
                                 ColorUtil.rgba(240, 243, 250, Math.round(240.0F * rowReveal)),
                                 hoverAnim
                              );
                           Fonts.REGULAR.draw(renderer, res.name(), nameX, FontAlign.top(Fonts.REGULAR, 10.0F, rowCenterY), 10.0F, titleColor);
                           if (res.type() != QuickSearchModal.ResultType.MODULE) {
                              float titleW = Fonts.REGULAR.width(res.name(), 10.0F);
                              float subX = nameX + titleW + 6.0F;
                              int subColor = ColorUtil.lerp(
                                 ColorUtil.rgba(120, 125, 140, Math.round(180.0F * rowReveal)),
                                 ColorUtil.rgba(180, 185, 200, Math.round(220.0F * rowReveal)),
                                 Math.max(hoverAnim, isSelected ? 1.0F : 0.0F)
                              );
                              Fonts.REGULAR.draw(renderer, res.parentName(), subX, FontAlign.top(Fonts.REGULAR, 8.0F, rowCenterY), 8.0F, subColor);
                           }

                           float rightX = listX + listW - 8.0F;
                           if (isSelected) {
                              String openHint = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? "ТАБ - Открыть" : "TAB - Open";
                              float hintW = Fonts.REGULAR.width(openHint, 8.0F);
                              float arrowX = rightX - 6.0F;
                              float hintX = arrowX - 4.0F - hintW;
                              Fonts.REGULAR
                                 .draw(
                                    renderer,
                                    openHint,
                                    hintX,
                                    FontAlign.top(Fonts.REGULAR, 8.0F, rowCenterY),
                                    8.0F,
                                    ColorUtil.rgba(145, 150, 165, Math.round(220.0F * rowReveal))
                                 );
                              this.drawMiniDoubleChevron(renderer, arrowX, rowCenterY, ColorUtil.rgba(145, 150, 165, Math.round(220.0F * rowReveal)));
                           } else {
                              this.drawRightValue(renderer, res, rightX, rowCenterY, rowReveal);
                           }
                        }
                     }

                     float pillAlpha = fade * this.rowRevealForPill(this.results, this.selectedIndex);
                     float pillY = listY + glideY;
                     if (pillAlpha > 0.02F && pillY >= listY - 26.0F && pillY <= listY + listH) {
                        renderer.rounded(listX + 2.0F, pillY + 1.0F, listW - 4.0F, 24.0F, 6.0F, ColorUtil.rgba(255, 255, 255, Math.round(18.0F * pillAlpha)));
                     }

                     renderer.popScissor();
                  }
               }
            }
         }
      }
   }

   private float rowRevealForPill(List<QuickSearchModal.SearchResult> results, int index) {
      if (index >= 0 && index < results.size()) {
         float cascadeAge = (float)(System.nanoTime() - this.queryChangedAtNanos) / 1.0E9F;
         return Motion.timedReveal(cascadeAge, index, 5.2F);
      } else {
         return 0.0F;
      }
   }

   private void drawSearchIcon(Renderer2D renderer, float x, float centerY, int color) {
      float r = 3.6F;
      float cx = x + r;
      float cy = centerY - 1.0F;
      renderer.circleOutline(cx, cy, r, 1.2F, color);
      float hx = cx + r * 0.707F;
      float hy = cy + r * 0.707F;
      renderer.rounded(hx, hy, 3.2F, 1.2F, 0.6F, color);
   }

   private void drawMiniDoubleChevron(Renderer2D renderer, float x, float centerY, int color) {
      float cyUp = centerY - 3.0F;
      renderer.rounded(x + 2.0F, cyUp - 1.5F, 1.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 1.0F, cyUp - 0.5F, 3.0F, 1.0F, 0.5F, color);
      renderer.rounded(x, cyUp + 0.5F, 5.0F, 1.0F, 0.5F, color);
      float cyDown = centerY + 3.0F;
      renderer.rounded(x, cyDown - 0.5F, 5.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 1.0F, cyDown + 0.5F, 3.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 2.0F, cyDown + 1.5F, 1.0F, 1.0F, 0.5F, color);
   }

   private void drawRightValue(Renderer2D renderer, QuickSearchModal.SearchResult res, float rightX, float centerY, float fade) {
      if (res.type() == QuickSearchModal.ResultType.COLOR && res.setting() instanceof ColorSetting colorSetting) {
         int color = colorSetting.get();
         float boxSize = 9.0F;
         renderer.rounded(rightX - boxSize, centerY - boxSize * 0.5F, boxSize, boxSize, 2.5F, ColorUtil.rgba(255, 255, 255, Math.round(50.0F * fade)));
         renderer.rounded(rightX - boxSize + 1.0F, centerY - boxSize * 0.5F + 1.0F, boxSize - 2.0F, boxSize - 2.0F, 2.0F, color);
      } else {
         String value = res.displayValue();
         if (!value.isEmpty()) {
            float valW = Fonts.REGULAR.width(value, 8.0F);
            float valX = rightX - valW;
            int textColor = ColorUtil.rgba(125, 130, 145, Math.round(180.0F * fade));
            Fonts.REGULAR.draw(renderer, value, valX, FontAlign.top(Fonts.REGULAR, 8.0F, centerY), 8.0F, textColor);
         }
      }
   }

   public boolean charTyped(CharacterEvent event) {
      if (!this.open) {
         return false;
      } else {
         String str = event.codepointAsString();
         if (!str.isEmpty() && event.codepoint() >= 32) {
            this.query = this.query + str;
            this.updateResults();
            this.selectedIndex = 0;
            this.scrollTarget = 0.0F;
            return true;
         } else {
            return false;
         }
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (!this.open) {
         return false;
      }

      int key = event.key();
      if (key == 256) {
         this.close();
         return true;
      }

      if (key == 258) {
         if (!this.results.isEmpty() && this.selectedIndex >= 0 && this.selectedIndex < this.results.size()) {
            this.executeResult(this.results.get(this.selectedIndex), true);
         } else {
            this.close();
         }

         return true;
      } else if (key == 86 && (event.modifiers() & 2) != 0) {
         String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
         if (clipboard != null && !clipboard.isEmpty()) {
            this.query = this.query + clipboard.replaceAll("[\\r\\n\\t]+", " ").trim();
            this.updateResults();
            this.selectedIndex = 0;
            this.scrollTarget = 0.0F;
         }

         return true;
      } else if (key == 259) {
         if (!this.query.isEmpty()) {
            if ((event.modifiers() & 2) != 0) {
               int spaceIdx = this.query.lastIndexOf(32);
               if (spaceIdx > 0) {
                  this.query = this.query.substring(0, spaceIdx).trim();
               } else {
                  this.query = "";
               }
            } else {
               int last = this.query.offsetByCodePoints(this.query.length(), -1);
               this.query = this.query.substring(0, last);
            }

            this.updateResults();
            this.selectedIndex = 0;
            this.scrollTarget = 0.0F;
         }

         return true;
      } else if (key == 265) {
         if (!this.results.isEmpty()) {
            this.selectedIndex = (this.selectedIndex - 1 + this.results.size()) % this.results.size();
            this.ensureSelectedVisible();
         }

         return true;
      } else if (key == 264) {
         if (!this.results.isEmpty()) {
            this.selectedIndex = (this.selectedIndex + 1) % this.results.size();
            this.ensureSelectedVisible();
         }

         return true;
      } else if (key == 257 || key == 32 && !this.query.isEmpty() && this.selectedIndex < this.results.size()) {
         if (!this.results.isEmpty() && this.selectedIndex >= 0 && this.selectedIndex < this.results.size()) {
            this.executeResult(this.results.get(this.selectedIndex), false);
         }

         return true;
      } else {
         return true;
      }
   }

   private void ensureSelectedVisible() {
      float itemY = this.selectedIndex * 26.0F;
      float listH = 208.0F;
      if (itemY < this.scrollTarget) {
         this.scrollTarget = itemY;
      } else if (itemY + 26.0F > this.scrollTarget + listH) {
         this.scrollTarget = itemY + 26.0F - listH;
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, double scaledX, double scaledY, float winX, float winY, float winW, float winH) {
      if (!this.open) {
         return false;
      }

      float searchW = Math.min(280.0F, winW - 32.0F);
      float searchH = 30.0F;
      float searchX = winX + (winW - searchW) * 0.5F;
      float searchY = winY + 12.0F;
      int visibleCount = Math.min(this.results.size(), 8);
      float dropdownX = searchX;
      float dropdownY = searchY + searchH + 5.0F;
      float dropdownW = searchW;
      float dropdownH = visibleCount * 26.0F + 10.0F;
      boolean inSearchBar = scaledX >= searchX && scaledX <= searchX + searchW && scaledY >= searchY && scaledY <= searchY + searchH;
      boolean inDropdown = scaledX >= dropdownX && scaledX <= dropdownX + dropdownW && scaledY >= dropdownY && scaledY <= dropdownY + dropdownH;
      if (!inSearchBar && !inDropdown) {
         this.close();
         return true;
      }

      if (!this.query.isEmpty() && inSearchBar) {
         float clearX = searchX + searchW - 20.0F;
         float centerY = searchY + searchH * 0.5F;
         if (scaledX >= clearX - 6.0F && scaledX <= clearX + 14.0F && scaledY >= centerY - 10.0F && scaledY <= centerY + 10.0F) {
            this.query = "";
            this.updateResults();
            this.selectedIndex = 0;
            this.scrollTarget = 0.0F;
            return true;
         }
      }

      if (inDropdown && !this.results.isEmpty()) {
         float listY = dropdownY + 5.0F;
         float relativeY = (float)scaledY - listY + this.scroll;
         int clickedIdx = (int)(relativeY / 26.0F);
         if (clickedIdx >= 0 && clickedIdx < this.results.size()) {
            this.selectedIndex = clickedIdx;
            QuickSearchModal.SearchResult res = this.results.get(clickedIdx);
            if (event.button() == 1) {
               this.executeResult(res, true);
            } else if (event.button() == 0) {
               this.executeResult(res, false);
            }

            return true;
         }
      }

      return true;
   }

   public boolean mouseScrolled(double scaledX, double scaledY, double amountY, float winX, float winY, float winW, float winH) {
      if (!this.open) {
         return false;
      } else {
         float searchW = Math.min(280.0F, winW - 32.0F);
         float searchH = 30.0F;
         float searchX = winX + (winW - searchW) * 0.5F;
         float searchY = winY + 12.0F;
         int visibleCount = Math.min(this.results.size(), 8);
         float dropdownX = searchX;
         float dropdownY = searchY + searchH + 5.0F;
         float dropdownW = searchW;
         float dropdownH = visibleCount * 26.0F + 10.0F;
         if (scaledX >= dropdownX && scaledX <= dropdownX + dropdownW && scaledY >= dropdownY && scaledY <= dropdownY + dropdownH) {
            float totalListHeight = this.results.size() * 26.0F;
            float maxScroll = Math.max(0.0F, totalListHeight - dropdownH + 10.0F);
            this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget - (float)amountY * 26.0F));
            return true;
         } else {
            return true;
         }
      }
   }

   public void executeResult(QuickSearchModal.SearchResult res, boolean openSettings) {
      if (openSettings) {
         this.close();
         this.parent.openModuleSettings(res.module());
      } else {
         switch (res.type()) {
            case MODULE:
               res.module().toggle();
               break;
            case BOOLEAN:
               if (res.setting() instanceof BooleanSetting bool) {
                  bool.toggle();
               }
               break;
            case SLIDER:
            case COLOR:
            case BIND:
            case ACTION:
            case TEXT:
               if (res.setting() instanceof ActionSetting action) {
                  action.run();
               } else {
                  this.close();
                  this.parent.openModuleSettings(res.module());
               }
               break;
            case MODE:
               if (res.setting() instanceof ModeSetting mode) {
                  mode.cycle(1);
               }
               break;
            case MULTI:
               if (res.setting() instanceof MultiSetting) {
                  this.close();
                  this.parent.openModuleSettings(res.module());
               }
         }

         try {
            if (!ClientCore.INSTANCE.configStorage().isLoading()) {
               ConfigStorage.saveActive();
            }
         } catch (Throwable var5) {
         }
      }
   }

   public enum ResultType {
      MODULE,
      BOOLEAN,
      SLIDER,
      MODE,
      MULTI,
      COLOR,
      BIND,
      ACTION,
      TEXT;
   }

   public record SearchResult(
      QuickSearchModal.ResultType type,
      String name,
      String parentName,
      Category category,
      Module module,
      @Nullable Setting<?> setting
   ) {
      public SearchResult {
      }

      public String displayValue() {
         if (this.type == QuickSearchModal.ResultType.MODULE) {
            return this.module.isEnabled() ? "ВКЛ" : "ВЫКЛ";
         } else if (this.setting == null) {
            return "";
         } else if (this.setting instanceof BooleanSetting bool) {
            return bool.get() ? "ВКЛ" : "ВЫКЛ";
         } else if (this.setting instanceof SliderSetting slider) {
            return String.format(Locale.US, "%.2f", slider.get());
         } else if (this.setting instanceof ModeSetting mode) {
            return mode.get();
         } else if (this.setting instanceof MultiSetting multi) {
            return multi.get().size() + " из " + multi.total();
         } else if (this.setting instanceof BindSetting bind) {
            return bind.label();
         } else if (this.setting instanceof ActionSetting) {
            return "Нажать";
         } else {
            return this.setting instanceof TextSetting text ? text.get() : "";
         }
      }
   }
}
