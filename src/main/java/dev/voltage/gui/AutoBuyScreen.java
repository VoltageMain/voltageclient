package dev.voltage.gui;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.player.AutoBuy;
import dev.voltage.modules.impl.player.autobuy.AutoBuyController;
import dev.voltage.modules.impl.player.autobuy.AutoBuyItem;
import dev.voltage.modules.impl.player.autobuy.AutoBuyStorage;
import dev.voltage.modules.impl.player.autobuy.HolyPriceParser;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.NotificationManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public final class AutoBuyScreen extends Screen {
   private static final float WINDOW_W = 600.0F;
   private static final float WINDOW_H = 360.0F;
   private static final float WINDOW_RADIUS = 13.0F;
   private static final float GRID_SLOT_SIZE = 27.0F;
   private static final float GRID_SLOT_GAP = 5.0F;
   private static final float GRID_SLOT_RADIUS = 5.0F;
   private static final int GRID_COLS = 10;
   private static final String[] CATEGORIES = new String[]{"Все", "Сферы", "Талисманы", "Infinity", "Расходники", "Кастомные"};
   private final Animation openAnim = new Animation(0.0F);
   private final Map<String, Animation> animations = new HashMap<>();
   private int currentTab = 0;
   private int selectedCategoryIndex = 0;
   private float scrollY = 0.0F;
   private float targetScrollY = 0.0F;
   private String searchText = "";
   private boolean isSearching = false;
   private int selectedItemGlobalIndex = 0;
   private boolean isEditingPrice = false;
   private String editingPriceText = "";
   private boolean isEditingPayTarget = false;
   private String editingPayTargetText = "";
   private int hoveredTab = -1;
   private int hoveredCategory = -1;
   private int hoveredSlotIndex = -1;
   private boolean hoveredInspectorToggle = false;
   private boolean hoveredPriceBox = false;
   private boolean hoveredDiscountRow = false;
   private boolean hoveredDeleteBtn = false;
   private boolean hoveredAddHand = false;
   private boolean hoveredParseAh = false;
   private boolean hoveredToggleAll = false;
   private boolean hoveredMasterToggle = false;

   public AutoBuyScreen() {
      super(Component.literal("AutoBuy"));
   }

   private Animation anim(String key) {
      return this.animations.computeIfAbsent(key, k -> new Animation(0.0F));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean isInGameUi() {
      return true;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      float sw = this.width;
      float sh = this.height;
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      float progress = Easing.outCubic(this.openAnim.update(1.0F, 12.0F));
      progress = Math.min(1.0F, Math.max(0.0F, progress));
      float winW = 600.0F;
      float winH = 360.0F;
      float winX = (sw - winW) * 0.5F;
      float winY = (sh - winH) * 0.5F;
      if (progress < 0.999F) {
         Matrix3x2fStack pose = renderer.poseStack();
         pose.pushMatrix();
         float cx = winX + winW * 0.5F;
         float cy = winY + winH * 0.5F;
         pose.translate(cx, cy);
         float s = 0.92F + 0.08F * progress;
         pose.scale(s, s);
         pose.translate(-cx, -cy);
      }

      int mainBg = ColorUtil.multiplyAlpha(Theme.WINDOW, progress);
      int borderCol = ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress);
      int shadowCol = ColorUtil.multiplyAlpha(Theme.PANEL_SHADOW, progress);
      renderer.glassShadow(winX, winY, winW, winH, 13.0F, 16.0F, shadowCol);
      renderer.blurRect(false, winX, winY, winW, winH, 13.0F, 10.0F, mainBg);
      renderer.rounded(winX, winY, winW, winH, 13.0F, borderCol);
      this.renderHeader(renderer, winX, winY, winW, mouseX, mouseY, progress);
      renderer.rect(winX + 12.0F, winY + 34.0F, winW - 24.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      if (this.currentTab == 0) {
         this.renderItemsTab(renderer, winX, winY + 35.0F, winW, winH - 35.0F, mouseX, mouseY, progress);
      } else {
         this.renderSettingsTab(renderer, winX, winY + 35.0F, winW, winH - 35.0F, mouseX, mouseY, progress);
      }

      this.renderTooltips(renderer, mouseX, mouseY, progress);
   }

   private void renderHeader(Renderer2D renderer, float winX, float winY, float winW, int mouseX, int mouseY, float progress) {
      float headerY = winY + 8.0F;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, "voltage", winX + 16.0F, headerY + 9.0F, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
      float titleW = Fonts.MEDIUM.width("voltage", 9.5F);
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, "autobuy", winX + 16.0F + titleW + 6.0F, headerY + 9.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      float tabsCenterX = winX + winW * 0.47F;
      float tabBtnW = 28.0F;
      float tabBtnH = 20.0F;
      float tabGap = 8.0F;
      this.hoveredTab = -1;
      float tab0X = tabsCenterX - tabBtnW - tabGap * 0.5F;
      boolean h0 = mouseX >= tab0X && mouseX <= tab0X + tabBtnW && mouseY >= headerY && mouseY <= headerY + tabBtnH;
      if (h0) {
         this.hoveredTab = 0;
      }

      if (this.currentTab == 0) {
         renderer.rounded(tab0X, headerY, tabBtnW, tabBtnH, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
         renderer.rect(tab0X + 4.0F, headerY + tabBtnH - 2.0F, tabBtnW - 8.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
      } else if (h0) {
         renderer.rounded(tab0X, headerY, tabBtnW, tabBtnH, 4.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
      }

      int tab0Col = this.currentTab == 0 ? Theme.ACCENT : (h0 ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
      float icon0W = Fonts.VOLTAGE_ICONS.width("A", 12.0F);
      FontAlign.drawAtMid(
         Fonts.VOLTAGE_ICONS,
         renderer,
         "A",
         tab0X + (tabBtnW - icon0W) * 0.5F,
         headerY + tabBtnH * 0.5F,
         12.0F,
         ColorUtil.multiplyAlpha(tab0Col, progress),
         0.31F
      );
      float tab1X = tabsCenterX + tabGap * 0.5F;
      boolean h1 = mouseX >= tab1X && mouseX <= tab1X + tabBtnW && mouseY >= headerY && mouseY <= headerY + tabBtnH;
      if (h1) {
         this.hoveredTab = 1;
      }

      if (this.currentTab == 1) {
         renderer.rounded(tab1X, headerY, tabBtnW, tabBtnH, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
         renderer.rect(tab1X + 4.0F, headerY + tabBtnH - 2.0F, tabBtnW - 8.0F, 2.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
      } else if (h1) {
         renderer.rounded(tab1X, headerY, tabBtnW, tabBtnH, 4.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
      }

      int tab1Col = this.currentTab == 1 ? Theme.ACCENT : (h1 ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
      float icon1W = Fonts.VOLTAGE_ICONS.width("K", 11.5F);
      FontAlign.drawAtMid(
         Fonts.VOLTAGE_ICONS,
         renderer,
         "K",
         tab1X + (tabBtnW - icon1W) * 0.5F,
         headerY + tabBtnH * 0.5F,
         11.5F,
         ColorUtil.multiplyAlpha(tab1Col, progress),
         0.31F
      );
      String secTag = "auto-buy section";
      float secTagW = Fonts.REGULAR.width(secTag, 7.5F);
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, secTag, winX + winW - secTagW - 46.0F, headerY + 9.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      boolean isModuleActive = AutoBuy.INSTANCE != null && AutoBuy.INSTANCE.isEnabled();
      float masterTogX = winX + winW - 37.0F;
      float masterTogY = headerY + 2.0F;
      float masterTogW = 23.0F;
      float masterTogH = 14.0F;
      this.hoveredMasterToggle = mouseX >= masterTogX && mouseX <= masterTogX + masterTogW && mouseY >= masterTogY && mouseY <= masterTogY + masterTogH;
      this.drawToggle(renderer, masterTogX, masterTogY + masterTogH * 0.5F, isModuleActive, "master_autobuy", progress);
   }

   private void renderItemsTab(Renderer2D renderer, float winX, float winY, float winW, float winH, int mouseX, int mouseY, float progress) {
      float leftW = 315.0F;
      float leftX = winX + 14.0F;
      float leftY = winY + 6.0F;
      float catY = leftY;
      float catH = 18.0F;
      float curCatX = leftX;
      this.hoveredCategory = -1;

      for (int i = 0; i < CATEGORIES.length; i++) {
         String cat = CATEGORIES[i];
         float txtW = Fonts.MEDIUM.width(cat, 7.5F);
         float pillW = txtW + 8.0F;
         boolean isSel = i == this.selectedCategoryIndex;
         boolean isH = mouseX >= curCatX && mouseX <= curCatX + pillW && mouseY >= catY && mouseY <= catY + catH;
         if (isH) {
            this.hoveredCategory = i;
         }

         if (isSel) {
            renderer.rounded(curCatX, catY, pillW, catH, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress));
         } else if (isH) {
            renderer.rounded(curCatX, catY, pillW, catH, 4.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
         }

         int catColor = isSel
            ? ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
            : (isH ? ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress) : ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, cat, curCatX + 4.0F, catY, catH, 7.5F, catColor);
         curCatX += pillW + 3.0F;
      }

      float searchX = curCatX + 4.0F;
      float searchW = leftX + leftW - searchX;
      if (searchW > 35.0F) {
         renderer.rounded(searchX, catY, searchW, catH, 4.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
         String sDisplay = this.isSearching ? this.searchText + "_" : (this.searchText.isEmpty() ? "Поиск..." : this.searchText);
         int sCol = !this.isSearching && this.searchText.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY;
         FontAlign.drawInBox(Fonts.REGULAR, renderer, sDisplay, searchX + 5.0F, catY, catH, 7.0F, ColorUtil.multiplyAlpha(sCol, progress));
      }

      List<AutoBuyItem> allItems = AutoBuyStorage.INSTANCE.getItems();
      List<AutoBuyItem> filtered = this.getFilteredItems(allItems);
      float gridX = leftX;
      float gridY = catY + catH + 8.0F;
      float gridH = 202.0F;
      this.scrollY = this.scrollY + (this.targetScrollY - this.scrollY) * 0.3F;
      renderer.pushScissor((int)gridX, (int)gridY, (int)leftW, (int)gridH);
      this.hoveredSlotIndex = -1;
      float step = 32.0F;
      int totalItems = filtered.size();

      for (int i = 0; i < totalItems; i++) {
         AutoBuyItem item = filtered.get(i);
         int col = i % 10;
         int row = i / 10;
         float sx = gridX + col * step;
         float sy = gridY + row * step - this.scrollY;
         if (!(sy + 27.0F < gridY - 10.0F) && !(sy > gridY + gridH + 10.0F)) {
            boolean isHovered = mouseX >= sx && mouseX <= sx + 27.0F && mouseY >= sy && mouseY <= sy + 27.0F && mouseY >= gridY && mouseY <= gridY + gridH;
            if (isHovered) {
               this.hoveredSlotIndex = i;
            }

            int globalIdx = allItems.indexOf(item);
            boolean isSelected = globalIdx == this.selectedItemGlobalIndex;
            int slotBg = isHovered ? ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress) : ColorUtil.rgba(255, 255, 255, item.isEnabled() ? 14 : 6);
            int border = isSelected
               ? ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
               : (item.isEnabled() ? ColorUtil.rgba(52, 211, 153, 100) : ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress));
            renderer.rounded(sx, sy, 27.0F, 27.0F, 5.0F, border);
            renderer.rounded(sx + 0.5F, sy + 0.5F, 26.0F, 26.0F, 5.0F, slotBg);
            ItemStack preview = item.getPreviewStack();
            if (!preview.isEmpty()) {
               renderer.itemOnly(preview, sx + 5.5F, sy + 5.5F, 1.0F);
            }

            if (item.isEnabled()) {
               renderer.circle(sx + 27.0F - 3.5F, sy + 3.5F, 1.5F, ColorUtil.multiplyAlpha(-13315175, progress));
            }
         }
      }

      renderer.popScissor();
      float btmY = winY + winH - 26.0F;
      float btmH = 18.0F;
      float btn1W = 74.0F;
      this.hoveredAddHand = mouseX >= leftX && mouseX <= leftX + btn1W && mouseY >= btmY && mouseY <= btmY + btmH;
      renderer.rounded(
         leftX,
         btmY,
         btn1W,
         btmH,
         4.0F,
         this.hoveredAddHand ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
      );
      FontAlign.drawInBox(
         Fonts.MEDIUM,
         renderer,
         "+ Из руки",
         leftX + 8.0F,
         btmY,
         btmH,
         7.5F,
         ColorUtil.multiplyAlpha(this.hoveredAddHand ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY, progress)
      );
      float btn2X = leftX + btn1W + 6.0F;
      float btn2W = 98.0F;
      this.hoveredParseAh = mouseX >= btn2X && mouseX <= btn2X + btn2W && mouseY >= btmY && mouseY <= btmY + btmH;
      renderer.rounded(
         btn2X, btmY, btn2W, btmH, 4.0F, this.hoveredParseAh ? ColorUtil.multiplyAlpha(-15293622, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
      );
      FontAlign.drawInBox(
         Fonts.MEDIUM, renderer, "Спарсить рынок", btn2X + 8.0F, btmY, btmH, 7.5F, ColorUtil.multiplyAlpha(this.hoveredParseAh ? -1 : -13315175, progress)
      );
      float btn3X = btn2X + btn2W + 6.0F;
      float btn3W = 86.0F;
      this.hoveredToggleAll = mouseX >= btn3X && mouseX <= btn3X + btn3W && mouseY >= btmY && mouseY <= btmY + btmH;
      renderer.rounded(
         btn3X,
         btmY,
         btn3W,
         btmH,
         4.0F,
         this.hoveredToggleAll ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
      );
      FontAlign.drawInBox(
         Fonts.MEDIUM,
         renderer,
         "Вкл/Выкл все",
         btn3X + 8.0F,
         btmY,
         btmH,
         7.5F,
         ColorUtil.multiplyAlpha(this.hoveredToggleAll ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY, progress)
      );
      float dividerX = leftX + leftW + 12.0F;
      renderer.rect(dividerX, winY + 42.0F, 1.0F, winH - 52.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      float inspX = dividerX + 14.0F;
      float inspY = leftY;
      float inspW = winW - (inspX - winX) - 16.0F;
      this.renderInspector(renderer, inspX, inspY, inspW, winH - 52.0F, mouseX, mouseY, progress);
   }

   private void renderInspector(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float progress) {
      List<AutoBuyItem> allItems = AutoBuyStorage.INSTANCE.getItems();
      if (!allItems.isEmpty() && this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < allItems.size()) {
         AutoBuyItem item = allItems.get(this.selectedItemGlobalIndex);
         this.hoveredInspectorToggle = false;
         this.hoveredPriceBox = false;
         this.hoveredDiscountRow = false;
         this.hoveredDeleteBtn = false;
         ItemStack preview = item.getPreviewStack();
         if (!preview.isEmpty()) {
            renderer.rounded(x, y, 32.0F, 32.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.FIELD, progress));
            renderer.itemOnly(preview, x + 8.0F, y + 8.0F, 1.0F);
         }

         float textX = x + 38.0F;
         float textW = w - 70.0F;
         String name = item.getName().replaceAll("§.", "");
         if (Fonts.MEDIUM.width(name, 9.0F) > textW) {
            while (Fonts.MEDIUM.width(name + "..", 9.0F) > textW && name.length() > 2) {
               name = name.substring(0, name.length() - 1);
            }

            name = name + "..";
         }

         FontAlign.drawAtMid(Fonts.MEDIUM, renderer, name, textX, y + 10.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, item.getCategory(), textX, y + 22.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
         float togW = 23.0F;
         float togH = 14.0F;
         float togX = x + w - togW;
         float togY = y + (32.0F - togH) * 0.5F;
         this.hoveredInspectorToggle = mouseX >= togX && mouseX <= togX + togW && mouseY >= togY && mouseY <= togY + togH;
         this.drawToggle(renderer, togX, togY + togH * 0.5F, item.isEnabled(), "item:" + item.getName(), progress);
         float cardY = y + 42.0F;
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Лимит цены скупки:", x, cardY + 7.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
         float boxW = w;
         float boxH = 22.0F;
         float boxY = cardY + 14.0F;
         this.hoveredPriceBox = mouseX >= x && mouseX <= x + boxW && mouseY >= boxY && mouseY <= boxY + boxH;
         renderer.rounded(
            x,
            boxY,
            boxW,
            boxH,
            4.0F,
            this.isEditingPrice ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
         );
         String priceDisplay;
         if (this.isEditingPrice) {
            priceDisplay = this.editingPriceText + "_";
         } else if (item.getMaxPrice() > 0.0) {
            priceDisplay = HolyPriceParser.formatPrice((long)item.getMaxPrice());
         } else {
            priceDisplay = "0$ (по рынку -" + (int)item.getMinDiscount() + "%)";
         }

         int priceCol = this.isEditingPrice ? Theme.TEXT_PRIMARY : (item.getMaxPrice() > 0.0 ? -13315175 : Theme.TEXT_MUTED);
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, priceDisplay, x + 8.0F, boxY, boxH, 8.0F, ColorUtil.multiplyAlpha(priceCol, progress));
         float discY = boxY + boxH + 8.0F;
         this.hoveredDiscountRow = mouseX >= x && mouseX <= x + w && mouseY >= discY && mouseY <= discY + 16.0F;
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Скидка от рынка:", x, discY + 6.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
         String discVal = "-" + (int)item.getMinDiscount() + "% (клик для смены)";
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            discVal,
            x + w - Fonts.MEDIUM.width(discVal, 8.0F),
            discY + 6.0F,
            8.0F,
            ColorUtil.multiplyAlpha(this.hoveredDiscountRow ? -10443270 : -13058568, progress)
         );
         float mktY = discY + 20.0F;
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Текущий рынок (мин):", x, mktY + 6.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress));
         String mktVal = item.getMarketPrice() > 0.0 ? HolyPriceParser.formatPrice((long)item.getMarketPrice()) : "Не спарсено";
         int mktCol = item.getMarketPrice() > 0.0 ? -13315175 : Theme.TEXT_MUTED;
         FontAlign.drawAtMid(
            Fonts.MEDIUM, renderer, mktVal, x + w - Fonts.MEDIUM.width(mktVal, 8.0F), mktY + 6.0F, 8.0F, ColorUtil.multiplyAlpha(mktCol, progress)
         );
         if (item.getCategory().equalsIgnoreCase("Кастомные")) {
            float delY = mktY + 28.0F;
            float delH = 20.0F;
            this.hoveredDeleteBtn = mouseX >= x && mouseX <= x + w && mouseY >= delY && mouseY <= delY + delH;
            renderer.rounded(
               x, delY, w, delH, 4.0F, this.hoveredDeleteBtn ? ColorUtil.multiplyAlpha(-1096636, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
            );
            String delText = "Удалить предмет";
            float dw = Fonts.MEDIUM.width(delText, 7.5F);
            FontAlign.drawInBox(
               Fonts.MEDIUM, renderer, delText, x + (w - dw) * 0.5F, delY, delH, 7.5F, ColorUtil.multiplyAlpha(this.hoveredDeleteBtn ? -1 : -495247, progress)
            );
         }
      } else {
         float midY = y + h * 0.4F;
         FontAlign.drawAtMid(Fonts.REGULAR, renderer, "Выберите предмет в сетке", x + 10.0F, midY, 8.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
      }
   }

   private void renderSettingsTab(Renderer2D renderer, float winX, float winY, float winW, float winH, int mouseX, int mouseY, float progress) {
      AutoBuy module = AutoBuy.INSTANCE;
      if (module != null) {
         float colW = (winW - 44.0F) * 0.5F;
         float col1X = winX + 16.0F;
         float col2X = col1X + colW + 12.0F;
         float rowY = winY + 10.0F;
         renderer.rounded(col1X, rowY, colW, 110.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD, progress));
         renderer.rounded(col1X, rowY, colW, 110.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD_BORDER, progress));
         FontAlign.drawAtMid(Fonts.MEDIUM, renderer, "Основное & Скупка", col1X + 10.0F, rowY + 12.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress));
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Базовая скидка от рынка:", col1X + 10.0F, rowY + 32.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            "-" + (int)module.getDefaultDiscount() + "%",
            col1X + colW - 35.0F,
            rowY + 32.0F,
            8.0F,
            ColorUtil.multiplyAlpha(-13058568, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Мин. прочность брони:", col1X + 10.0F, rowY + 54.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            "≥" + (int)module.getMinDurability() + " ед",
            col1X + colW - 55.0F,
            rowY + 54.0F,
            8.0F,
            ColorUtil.multiplyAlpha(-298619, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Авто-обновление (Изумруд):", col1X + 10.0F, rowY + 76.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         this.drawToggle(renderer, col1X + colW - 33.0F, rowY + 76.0F, module.isAutoRefresh(), "opt_refresh", progress);
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Режим: " + module.getMode(), col1X + 10.0F, rowY + 96.0F, 7.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         float sellCardY = rowY + 118.0F;
         renderer.rounded(col1X, sellCardY, colW, 90.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD, progress));
         renderer.rounded(col1X, sellCardY, colW, 90.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD_BORDER, progress));
         FontAlign.drawAtMid(
            Fonts.MEDIUM, renderer, "Авто-продажа (AutoSell)", col1X + 10.0F, sellCardY + 12.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
         );
         this.drawToggle(renderer, col1X + colW - 33.0F, sellCardY + 12.0F, module.isAutoSell(), "opt_sell", progress);
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Интервал авто-продажи:", col1X + 10.0F, sellCardY + 36.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            (int)module.getAutoSellInterval() + " мин",
            col1X + colW - 45.0F,
            sellCardY + 36.0F,
            8.0F,
            ColorUtil.multiplyAlpha(-13315175, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR,
            renderer,
            "Автоматически выставляет купленные",
            col1X + 10.0F,
            sellCardY + 56.0F,
            7.0F,
            ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR,
            renderer,
            "вещи по минимальной цене с учетом прочности.",
            col1X + 10.0F,
            sellCardY + 68.0F,
            7.0F,
            ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         renderer.rounded(col2X, rowY, colW, 110.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD, progress));
         renderer.rounded(col2X, rowY, colW, 110.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD_BORDER, progress));
         FontAlign.drawAtMid(
            Fonts.MEDIUM, renderer, "Авто-Pay (Перевод монет)", col2X + 10.0F, rowY + 12.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
         );
         this.drawToggle(renderer, col2X + colW - 33.0F, rowY + 12.0F, module.isAutoPay(), "opt_pay", progress);
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Ник получателя:", col2X + 10.0F, rowY + 34.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         float nickBoxW = colW - 20.0F;
         float nickBoxY = rowY + 44.0F;
         renderer.rounded(
            col2X + 10.0F,
            nickBoxY,
            nickBoxW,
            20.0F,
            4.0F,
            this.isEditingPayTarget ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress)
         );
         String targetDisp = this.isEditingPayTarget
            ? this.editingPayTargetText + "_"
            : (module.getAutoPayTarget().isEmpty() ? "Введите ник..." : module.getAutoPayTarget());
         int targetCol = !this.isEditingPayTarget && module.getAutoPayTarget().isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY;
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, targetDisp, col2X + 16.0F, nickBoxY, 20.0F, 8.0F, ColorUtil.multiplyAlpha(targetCol, progress));
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Интервал перевода:", col2X + 10.0F, rowY + 76.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            (int)module.getAutoPayInterval() + " мин (50% баланса)",
            col2X + colW - 100.0F,
            rowY + 76.0F,
            7.5F,
            ColorUtil.multiplyAlpha(-278748, progress)
         );
         float camCardY = rowY + 118.0F;
         renderer.rounded(col2X, camCardY, colW, 90.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD, progress));
         renderer.rounded(col2X, camCardY, colW, 90.0F, 6.0F, ColorUtil.multiplyAlpha(Theme.CARD_BORDER, progress));
         FontAlign.drawAtMid(
            Fonts.MEDIUM, renderer, "Камера и Анти-АФК", col2X + 10.0F, camCardY + 12.0F, 9.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
         );
         this.drawToggle(renderer, col2X + colW - 33.0F, camCardY + 12.0F, module.isCameraRotate(), "opt_camera", progress);
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Вращение камеры:", col2X + 10.0F, camCardY + 36.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            module.isCameraRotate() ? "Включено" : "Выключено",
            col2X + colW - 60.0F,
            camCardY + 36.0F,
            7.5F,
            ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, "Пауза между поворотами:", col2X + 10.0F, camCardY + 56.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.MEDIUM,
            renderer,
            String.format(Locale.US, "%.1f сек", module.getRotatePause()),
            col2X + colW - 48.0F,
            camCardY + 56.0F,
            7.5F,
            ColorUtil.multiplyAlpha(-13058568, progress)
         );
      }
   }

   private void renderTooltips(Renderer2D renderer, int mouseX, int mouseY, float progress) {
      if (this.currentTab == 0 && this.hoveredSlotIndex != -1) {
         List<AutoBuyItem> filtered = this.getFilteredItems(AutoBuyStorage.INSTANCE.getItems());
         if (this.hoveredSlotIndex >= 0 && this.hoveredSlotIndex < filtered.size()) {
            AutoBuyItem item = filtered.get(this.hoveredSlotIndex);
            String tip = item.getName().replaceAll("§.", "")
               + (item.getMaxPrice() > 0.0 ? " §a(" + HolyPriceParser.formatPrice((long)item.getMaxPrice()) + ")" : " §7(по скидке)")
               + (item.isEnabled() ? " §8[§2ВКЛ§8]" : " §8[§4ВЫКЛ§8]");
            this.drawTooltip(renderer, tip, mouseX, mouseY, progress);
         }
      }
   }

   private void drawToggle(Renderer2D renderer, float x, float centerY, boolean enabled, String key, float alphaProgress) {
      float progress = Easing.clamp01(this.anim(key).update(enabled ? 1.0F : 0.0F, 14.0F));
      float trackW = 23.0F;
      float trackH = 14.0F;
      float trackX = x;
      float trackY = centerY - trackH * 0.5F;
      float radius = trackH * 0.5F;
      int inactiveBg = ColorUtil.rgba(255, 255, 255, 30);
      int activeBg = Theme.ACCENT;
      int currentBg = ColorUtil.lerp(inactiveBg, activeBg, progress);
      renderer.trueRounded(trackX, trackY, trackW, trackH, radius, ColorUtil.multiplyAlpha(currentBg, alphaProgress));
      float pad = 2.0F;
      float knobH = trackH - pad * 2.0F;
      float travel = trackW - knobH - pad * 2.0F;
      float knobX = trackX + pad + progress * travel;
      float knobY = trackY + pad;
      renderer.trueRounded(knobX, knobY, knobH, knobH, knobH * 0.5F, ColorUtil.multiplyAlpha(-1, alphaProgress));
   }

   private void drawTooltip(Renderer2D renderer, String text, int mouseX, int mouseY, float progress) {
      float tipW = Fonts.REGULAR.width(text, 7.5F) + 12.0F;
      float tipH = 16.0F;
      float tipX = mouseX + 10.0F;
      float tipY = mouseY - 6.0F;
      if (tipX + tipW > this.width - 4.0F) {
         tipX = mouseX - tipW - 6.0F;
      }

      renderer.rounded(tipX, tipY, tipW, tipH, 4.0F, ColorUtil.multiplyAlpha(Theme.WINDOW, progress));
      renderer.rounded(tipX + 0.5F, tipY + 0.5F, tipW - 1.0F, tipH - 1.0F, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress));
      FontAlign.drawInBox(Fonts.REGULAR, renderer, text, tipX + 6.0F, tipY, tipH, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
   }

   private List<AutoBuyItem> getFilteredItems(List<AutoBuyItem> allItems) {
      List<AutoBuyItem> filtered = new ArrayList<>();
      String cat = CATEGORIES[this.selectedCategoryIndex];

      for (AutoBuyItem item : allItems) {
         if (cat.equals("Все")
            || (!cat.equalsIgnoreCase("Infinity") || item.getCategory().contains("Infinity") || item.getCategory().contains("Eternity"))
               && (cat.equalsIgnoreCase("Infinity") || item.getCategory().equalsIgnoreCase(cat))) {
            if (!this.searchText.isEmpty()) {
               String q = this.searchText.toLowerCase(Locale.ROOT);
               if (!item.getName().toLowerCase(Locale.ROOT).contains(q) && !item.getCategory().toLowerCase(Locale.ROOT).contains(q)) {
                  continue;
               }
            }

            filtered.add(item);
         }
      }

      return filtered;
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int btn = event.button();
      if (this.isEditingPrice) {
         this.applyPriceEdit();
         return true;
      }

      if (this.isEditingPayTarget) {
         this.isEditingPayTarget = false;
         return true;
      }

      if (this.hoveredTab != -1 && btn == 0) {
         this.currentTab = this.hoveredTab;
         return true;
      }

      if (this.hoveredMasterToggle && btn == 0) {
         if (AutoBuy.INSTANCE != null) {
            AutoBuy.INSTANCE.setEnabled(!AutoBuy.INSTANCE.isEnabled());
         }

         return true;
      } else {
         if (this.currentTab == 0) {
            if (this.hoveredCategory != -1 && btn == 0) {
               this.selectedCategoryIndex = this.hoveredCategory;
               this.targetScrollY = 0.0F;
               this.scrollY = 0.0F;
               return true;
            }

            if (this.hoveredSlotIndex != -1) {
               List<AutoBuyItem> filtered = this.getFilteredItems(AutoBuyStorage.INSTANCE.getItems());
               if (this.hoveredSlotIndex >= 0 && this.hoveredSlotIndex < filtered.size()) {
                  AutoBuyItem clicked = filtered.get(this.hoveredSlotIndex);
                  this.selectedItemGlobalIndex = AutoBuyStorage.INSTANCE.getItems().indexOf(clicked);
                  if (btn == 1) {
                     clicked.setEnabled(!clicked.isEnabled());
                     AutoBuyStorage.INSTANCE.save();
                  }

                  return true;
               }
            }

            if (this.hoveredInspectorToggle && btn == 0) {
               List<AutoBuyItem> items = AutoBuyStorage.INSTANCE.getItems();
               if (this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < items.size()) {
                  AutoBuyItem item = items.get(this.selectedItemGlobalIndex);
                  item.setEnabled(!item.isEnabled());
                  AutoBuyStorage.INSTANCE.save();
               }

               return true;
            }

            if (this.hoveredPriceBox && btn == 0) {
               List<AutoBuyItem> items = AutoBuyStorage.INSTANCE.getItems();
               if (this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < items.size()) {
                  AutoBuyItem item = items.get(this.selectedItemGlobalIndex);
                  this.isEditingPrice = true;
                  this.editingPriceText = item.getMaxPrice() > 0.0 ? String.valueOf((long)item.getMaxPrice()) : "";
               }

               return true;
            }

            if (this.hoveredDiscountRow && btn == 0) {
               List<AutoBuyItem> items = AutoBuyStorage.INSTANCE.getItems();
               if (this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < items.size()) {
                  AutoBuyItem item = items.get(this.selectedItemGlobalIndex);
                  double cur = item.getMinDiscount();
                  double next = cur >= 60.0 ? 10.0 : cur + 5.0;
                  item.setMinDiscount(next);
                  AutoBuyStorage.INSTANCE.save();
               }

               return true;
            }

            if (this.hoveredDeleteBtn && btn == 0) {
               List<AutoBuyItem> items = AutoBuyStorage.INSTANCE.getItems();
               if (this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < items.size()) {
                  items.remove(this.selectedItemGlobalIndex);
                  this.selectedItemGlobalIndex = Math.max(0, this.selectedItemGlobalIndex - 1);
                  AutoBuyStorage.INSTANCE.save();
                  NotificationManager.info("Предмет удален из AutoBuy");
               }

               return true;
            }

            if (this.hoveredAddHand && btn == 0) {
               Minecraft mc = Minecraft.getInstance();
               if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) {
                  AutoBuyStorage.INSTANCE.addCustomItem(mc.player.getMainHandItem(), 0.0, 30.0);
               } else {
                  NotificationManager.fail("Возьмите предмет в основную руку!");
               }

               return true;
            }

            if (this.hoveredParseAh && btn == 0) {
               AutoBuyController.INSTANCE.startFullMarketScan();
               return true;
            }

            if (this.hoveredToggleAll && btn == 0) {
               List<AutoBuyItem> filtered = this.getFilteredItems(AutoBuyStorage.INSTANCE.getItems());
               boolean anyDisabled = filtered.stream().anyMatch(i -> !i.isEnabled());

               for (AutoBuyItem item : filtered) {
                  item.setEnabled(anyDisabled);
               }

               AutoBuyStorage.INSTANCE.save();
               NotificationManager.info(anyDisabled ? "Все предметы включены" : "Все предметы выключены");
               return true;
            }
         }

         if (this.currentTab == 1 && btn == 0) {
            AutoBuy module = AutoBuy.INSTANCE;
            if (module != null) {
               float winX = (this.width - 600.0F) * 0.5F;
               float winY = (this.height - 360.0F) * 0.5F;
               float colW = 278.0F;
               float col1X = winX + 16.0F;
               float col2X = col1X + colW + 12.0F;
               float rowY = winY + 45.0F;
               if (mx >= col1X && mx <= col1X + colW && my >= rowY + 22.0F && my <= rowY + 42.0F) {
                  double cur = module.getDefaultDiscount();
                  double next = cur >= 50.0 ? 10.0 : cur + 5.0;
                  module.setDefaultDiscount(next);
                  return true;
               }

               if (mx >= col1X && mx <= col1X + colW && my >= rowY + 44.0F && my <= rowY + 64.0F) {
                  double cur = module.getMinDurability();
                  double next = cur >= 500.0 ? 0.0 : (cur == 0.0 ? 100.0 : (cur == 100.0 ? 200.0 : (cur == 200.0 ? 230.0 : (cur == 230.0 ? 350.0 : 500.0))));
                  module.setMinDurability(next);
                  return true;
               }

               if (mx >= col1X + colW - 36.0F && mx <= col1X + colW - 6.0F && my >= rowY + 68.0F && my <= rowY + 86.0F) {
                  module.setAutoRefresh(!module.isAutoRefresh());
                  return true;
               }

               float sellCardY = rowY + 118.0F;
               if (mx >= col1X + colW - 36.0F && mx <= col1X + colW - 6.0F && my >= sellCardY + 4.0F && my <= sellCardY + 22.0F) {
                  module.setAutoSell(!module.isAutoSell());
                  return true;
               }

               if (mx >= col2X + colW - 36.0F && mx <= col2X + colW - 6.0F && my >= rowY + 4.0F && my <= rowY + 22.0F) {
                  module.setAutoPay(!module.isAutoPay());
                  return true;
               }

               float nickBoxY = rowY + 44.0F;
               if (mx >= col2X + 10.0F && mx <= col2X + colW - 10.0F && my >= nickBoxY && my <= nickBoxY + 20.0F) {
                  this.isEditingPayTarget = true;
                  this.editingPayTargetText = module.getAutoPayTarget();
                  return true;
               }

               float camCardY = rowY + 118.0F;
               if (mx >= col2X + colW - 36.0F && mx <= col2X + colW - 6.0F && my >= camCardY + 4.0F && my <= camCardY + 22.0F) {
                  module.setCameraRotate(!module.isCameraRotate());
                  return true;
               }
            }
         }

         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.currentTab == 0) {
         List<AutoBuyItem> filtered = this.getFilteredItems(AutoBuyStorage.INSTANCE.getItems());
         int rows = (int)Math.ceil(filtered.size() / 10.0);
         float maxScroll = Math.max(0.0F, rows * 32.0F - 200.0F);
         this.targetScrollY = (float)Math.max(0.0, Math.min(maxScroll, this.targetScrollY - verticalAmount * 24.0));
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      }
   }

   public boolean charTyped(CharacterEvent event) {
      char c = (char)event.codepoint();
      if (this.isSearching && !Character.isISOControl(c)) {
         this.searchText = this.searchText + c;
         this.targetScrollY = 0.0F;
         this.scrollY = 0.0F;
         return true;
      }

      if (!this.isEditingPrice || !Character.isDigit(c) && c != 'm' && c != 'M' && c != 'k' && c != 'K' && c != '.') {
         if (this.isEditingPayTarget && !Character.isISOControl(c) && c != ' ') {
            this.editingPayTargetText = this.editingPayTargetText + c;
            if (AutoBuy.INSTANCE != null) {
               AutoBuy.INSTANCE.setAutoPayTarget(this.editingPayTargetText);
            }

            return true;
         } else {
            return super.charTyped(event);
         }
      } else {
         this.editingPriceText = this.editingPriceText + c;
         return true;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      if (key == 256) {
         if (this.isEditingPrice) {
            this.applyPriceEdit();
            return true;
         } else if (this.isEditingPayTarget) {
            this.isEditingPayTarget = false;
            return true;
         } else if (this.isSearching) {
            this.isSearching = false;
            return true;
         } else {
            this.onClose();
            return true;
         }
      } else {
         if (key == 257 || key == 335) {
            if (this.isEditingPrice) {
               this.applyPriceEdit();
               return true;
            }

            if (this.isEditingPayTarget) {
               this.isEditingPayTarget = false;
               return true;
            }

            if (this.isSearching) {
               this.isSearching = false;
               return true;
            }
         }

         if (key == 259) {
            if (this.isEditingPrice && !this.editingPriceText.isEmpty()) {
               this.editingPriceText = this.editingPriceText.substring(0, this.editingPriceText.length() - 1);
               return true;
            }

            if (this.isEditingPayTarget && !this.editingPayTargetText.isEmpty()) {
               this.editingPayTargetText = this.editingPayTargetText.substring(0, this.editingPayTargetText.length() - 1);
               if (AutoBuy.INSTANCE != null) {
                  AutoBuy.INSTANCE.setAutoPayTarget(this.editingPayTargetText);
               }

               return true;
            }

            if (this.isSearching && !this.searchText.isEmpty()) {
               this.searchText = this.searchText.substring(0, this.searchText.length() - 1);
               return true;
            }
         }

         return super.keyPressed(event);
      }
   }

   private void applyPriceEdit() {
      this.isEditingPrice = false;
      List<AutoBuyItem> items = AutoBuyStorage.INSTANCE.getItems();
      if (this.selectedItemGlobalIndex >= 0 && this.selectedItemGlobalIndex < items.size()) {
         AutoBuyItem item = items.get(this.selectedItemGlobalIndex);

         try {
            String clean = this.editingPriceText.trim().toLowerCase(Locale.ROOT);
            if (clean.isEmpty() || clean.equals("0")) {
               item.setMaxPrice(0.0);
            } else if (clean.endsWith("m")) {
               double val = Double.parseDouble(clean.replace("m", "").trim());
               item.setMaxPrice(val * 1000000.0);
            } else if (clean.endsWith("k")) {
               double val = Double.parseDouble(clean.replace("k", "").trim());
               item.setMaxPrice(val * 1000.0);
            } else {
               item.setMaxPrice(Double.parseDouble(clean));
            }

            AutoBuyStorage.INSTANCE.save();
            NotificationManager.success("Обновлен лимит цены: " + item.getName() + " -> " + HolyPriceParser.formatPrice((long)item.getMaxPrice()));
         } catch (Exception e) {
            NotificationManager.fail("Некорректный формат цены!");
         }
      }
   }

   private static void saveAutoBuyConfig() {
      try {
         if (!ClientCore.INSTANCE.configStorage().isLoading()) {
            ConfigStorage.saveActive();
         }
      } catch (Exception var1) {
      }
   }
}
