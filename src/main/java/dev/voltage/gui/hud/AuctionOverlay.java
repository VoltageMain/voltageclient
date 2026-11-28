package dev.voltage.gui.hud;

import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.player.AutoBuy;
import dev.voltage.modules.impl.player.autobuy.AutoBuyHistoryEntry;
import dev.voltage.modules.impl.player.autobuy.AutoBuyStorage;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

public final class AuctionOverlay {
   private static float topBarX = 0.0F;
   private static float topBarY = 0.0F;
   private static float topBarW = 184.0F;
   private static float topBarH = 26.0F;
   private static float onBtnX = 0.0F;
   private static float onBtnY = 0.0F;
   private static float onBtnW = 34.0F;
   private static float onBtnH = 18.0F;
   private static float offBtnX = 0.0F;
   private static float offBtnY = 0.0F;
   private static float offBtnW = 34.0F;
   private static float offBtnH = 18.0F;
   private static float gearBtnX = 0.0F;
   private static float gearBtnY = 0.0F;
   private static float gearBtnW = 20.0F;
   private static float gearBtnH = 18.0F;

   public static boolean isAuctionScreen(AbstractContainerScreen<?> screen) {
      if (screen != null && screen.getMenu() instanceof ChestMenu) {
         String title = screen.getTitle().getString().toLowerCase();
         return title.contains("аукцион") || title.contains("auction") || title.contains("поиск");
      } else {
         return false;
      }
   }

   public static void render(
      Renderer2D renderer, AbstractContainerScreen<?> screen, int leftPos, int topPos, int imageWidth, int imageHeight, int mouseX, int mouseY, float progress
   ) {
      if (isAuctionScreen(screen)) {
         boolean isEnabled = AutoBuy.INSTANCE != null && AutoBuy.INSTANCE.isEnabled();
         topBarW = 196.0F;
         topBarH = 26.0F;
         topBarX = leftPos + (imageWidth - topBarW) * 0.5F;
         topBarY = topPos - topBarH - 6.0F;
         int winBg = ColorUtil.multiplyAlpha(ColorUtil.rgba(10, 12, 16, 215), progress);
         int borderCol = ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress);
         int shadowCol = ColorUtil.multiplyAlpha(Theme.PANEL_SHADOW, progress);
         renderer.glassShadow(topBarX, topBarY, topBarW, topBarH, 6.0F, 10.0F, shadowCol);
         renderer.blurRect(false, topBarX, topBarY, topBarW, topBarH, 6.0F, 8.0F, winBg);
         renderer.rounded(topBarX, topBarY, topBarW, topBarH, 6.0F, borderCol);
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, "AutoBuy", topBarX + 10.0F, topBarY, topBarH, 9.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
         onBtnW = 34.0F;
         onBtnH = 18.0F;
         onBtnX = topBarX + 74.0F;
         onBtnY = topBarY + (topBarH - onBtnH) * 0.5F;
         boolean hOn = mouseX >= onBtnX && mouseX <= onBtnX + onBtnW && mouseY >= onBtnY && mouseY <= onBtnY + onBtnH;
         int onBg = isEnabled ? (hOn ? -15293622 : -14498466) : (hOn ? 1612080436 : 1075209524);
         int onText = isEnabled ? -1 : -11870592;
         renderer.rounded(onBtnX, onBtnY, onBtnW, onBtnH, 4.0F, ColorUtil.multiplyAlpha(onBg, progress));
         float onW = Fonts.MEDIUM.width("ON", 8.0F);
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, "ON", onBtnX + (onBtnW - onW) * 0.5F, onBtnY, onBtnH, 8.0F, ColorUtil.multiplyAlpha(onText, progress));
         offBtnW = 34.0F;
         offBtnH = 18.0F;
         offBtnX = onBtnX + onBtnW + 4.0F;
         offBtnY = onBtnY;
         boolean hOff = mouseX >= offBtnX && mouseX <= offBtnX + offBtnW && mouseY >= offBtnY && mouseY <= offBtnY + offBtnH;
         int offBg = !isEnabled ? (hOff ? -2349530 : -1096636) : (hOff ? 1620646683 : 1083775771);
         int offText = !isEnabled ? -1 : -495247;
         renderer.rounded(offBtnX, offBtnY, offBtnW, offBtnH, 4.0F, ColorUtil.multiplyAlpha(offBg, progress));
         float offW = Fonts.MEDIUM.width("OFF", 8.0F);
         FontAlign.drawInBox(
            Fonts.MEDIUM, renderer, "OFF", offBtnX + (offBtnW - offW) * 0.5F, offBtnY, offBtnH, 8.0F, ColorUtil.multiplyAlpha(offText, progress)
         );
         gearBtnW = 22.0F;
         gearBtnH = 18.0F;
         gearBtnX = offBtnX + offBtnW + 6.0F;
         gearBtnY = onBtnY;
         boolean hGear = mouseX >= gearBtnX && mouseX <= gearBtnX + gearBtnW && mouseY >= gearBtnY && mouseY <= gearBtnY + gearBtnH;
         int gearBg = hGear ? ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress);
         renderer.rounded(gearBtnX, gearBtnY, gearBtnW, gearBtnH, 4.0F, gearBg);
         float gearW = Fonts.MAIN_MENU_ICONS.width("E", 9.0F);
         FontAlign.drawInBox(
            Fonts.MAIN_MENU_ICONS,
            renderer,
            "E",
            gearBtnX + (gearBtnW - gearW) * 0.5F,
            gearBtnY - 0.5F,
            gearBtnH,
            9.0F,
            ColorUtil.multiplyAlpha(hGear ? Theme.ACCENT : Theme.TEXT_SECONDARY, progress)
         );
         renderHistorySidebar(renderer, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY, progress);
      }
   }

   private static void renderHistorySidebar(
      Renderer2D renderer, int leftPos, int topPos, int imageWidth, int imageHeight, int mouseX, int mouseY, float progress
   ) {
      List<AutoBuyHistoryEntry> history = AutoBuyStorage.INSTANCE.getHistory();
      if (!history.isEmpty()) {
         float sideW = 162.0F;
         float sideH = imageHeight;
         float sideX = leftPos + imageWidth + 6.0F;
         float sideY = topPos;
         Minecraft mc = Minecraft.getInstance();
         if (sideX + sideW > mc.getWindow().getGuiScaledWidth() - 4.0F) {
            sideX = leftPos - sideW - 6.0F;
         }

         if (sideX < 4.0F) {
            sideX = 4.0F;
         }

         int winBg = ColorUtil.multiplyAlpha(ColorUtil.rgba(10, 12, 16, 215), progress);
         int borderCol = ColorUtil.multiplyAlpha(Theme.WINDOW_BORDER, progress);
         int shadowCol = ColorUtil.multiplyAlpha(Theme.PANEL_SHADOW, progress);
         renderer.glassShadow(sideX, sideY, sideW, sideH, 8.0F, 12.0F, shadowCol);
         renderer.blurRect(false, sideX, sideY, sideW, sideH, 8.0F, 8.0F, winBg);
         renderer.rounded(sideX, sideY, sideW, sideH, 8.0F, borderCol);
         FontAlign.drawInBox(Fonts.MEDIUM, renderer, "Покупки", sideX + 10.0F, sideY + 4.0F, 16.0F, 9.0F, ColorUtil.multiplyAlpha(-13315175, progress));
         String countStr = "(" + history.size() + ")";
         float cW = Fonts.REGULAR.width(countStr, 7.5F);
         FontAlign.drawInBox(
            Fonts.REGULAR, renderer, countStr, sideX + sideW - cW - 10.0F, sideY + 4.0F, 16.0F, 7.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
         renderer.rect(sideX + 8.0F, sideY + 22.0F, sideW - 16.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
         float itemStartY = sideY + 26.0F;
         float rowH = 26.0F;
         int maxRows = (int)((sideH - 30.0F) / rowH);

         for (int i = 0; i < Math.min(history.size(), maxRows); i++) {
            AutoBuyHistoryEntry entry = history.get(i);
            float ry = itemStartY + i * rowH;
            float rx = sideX + 4.0F;
            float rw = sideW - 8.0F;
            boolean isHovered = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + rowH;
            if (isHovered) {
               renderer.rounded(rx, ry, rw, rowH - 2.0F, 4.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
            }

            ItemStack stack = entry.getStack();
            if (!stack.isEmpty()) {
               renderer.itemOnly(stack, rx + 4.0F, ry + 2.0F, 0.9F);
            }

            float textX = rx + 24.0F;
            float maxTextW = rw - 28.0F;
            String name = entry.getDisplayName().replaceAll("§.", "");
            if (Fonts.MEDIUM.width(name, 7.5F) > maxTextW) {
               while (Fonts.MEDIUM.width(name + "..", 7.5F) > maxTextW && name.length() > 2) {
                  name = name.substring(0, name.length() - 1);
               }

               name = name + "..";
            }

            FontAlign.drawAtMid(Fonts.MEDIUM, renderer, name, textX, ry + 7.0F, 7.5F, ColorUtil.multiplyAlpha(-13315175, progress));
            String count = entry.getCountText();
            FontAlign.drawAtMid(Fonts.REGULAR, renderer, count, textX, ry + 16.5F, 7.0F, ColorUtil.multiplyAlpha(-6511697, progress));
            float cntW = Fonts.REGULAR.width(count, 7.0F);
            String price = entry.getFormattedPrice();
            FontAlign.drawAtMid(Fonts.MEDIUM, renderer, price, textX + cntW + 6.0F, ry + 16.5F, 7.0F, ColorUtil.multiplyAlpha(-1, progress));
            if (entry.getPing() > 0) {
               String pingStr = entry.getPing() + "ms";
               float pingW = Fonts.REGULAR.width(pingStr, 6.5F);
               FontAlign.drawAtMid(Fonts.REGULAR, renderer, pingStr, rx + rw - pingW - 4.0F, ry + 16.5F, 6.5F, ColorUtil.multiplyAlpha(-9967367, progress));
            }
         }
      }
   }

   public static boolean handleMouseClick(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.gui.screen() instanceof AbstractContainerScreen<?> containerScreen && isAuctionScreen(containerScreen)) {
         if (mouseX >= onBtnX && mouseX <= onBtnX + onBtnW && mouseY >= onBtnY && mouseY <= onBtnY + onBtnH) {
            if (AutoBuy.INSTANCE != null && !AutoBuy.INSTANCE.isEnabled()) {
               AutoBuy.INSTANCE.setEnabled(true);
            }

            return true;
         }

         if (mouseX >= offBtnX && mouseX <= offBtnX + offBtnW && mouseY >= offBtnY && mouseY <= offBtnY + offBtnH) {
            if (AutoBuy.INSTANCE != null && AutoBuy.INSTANCE.isEnabled()) {
               AutoBuy.INSTANCE.setEnabled(false);
            }

            return true;
         }

         if (mouseX >= gearBtnX && mouseX <= gearBtnX + gearBtnW && mouseY >= gearBtnY && mouseY <= gearBtnY + gearBtnH) {
            if (AutoBuy.INSTANCE != null) {
               AutoBuy.INSTANCE.openScreen();
            }

            return true;
         }
      }

      return false;
   }
}
