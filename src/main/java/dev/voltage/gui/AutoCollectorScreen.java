package dev.voltage.gui;

import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.player.AutoCollector;
import dev.voltage.modules.impl.player.collector.AutoCollectorTask;
import dev.voltage.modules.impl.player.collector.CollectorPreset;
import dev.voltage.modules.impl.player.collector.CollectorSlotConfig;
import dev.voltage.modules.impl.player.collector.CollectorStorage;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.NotificationManager;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

public final class AutoCollectorScreen extends Screen {
   private static final float WINDOW_W = 570.0F;
   private static final float WINDOW_H = 295.0F;
   private static final float WINDOW_RADIUS = 13.0F;
   private static final float SIDEBAR_W = 160.0F;
   private static final float SLOT_SIZE = 25.0F;
   private static final float SLOT_GAP = 4.0F;
   private static final float SLOT_RADIUS = 4.0F;
   private final Animation openAnim = new Animation(0.0F);
   private int hoveredPresetIndex = -1;
   private int hoveredSlotIndex = -1;
   private int hoveredActionButton = -1;
   private boolean hoveredNewPreset = false;
   private boolean hoveredTitle = false;
   private boolean isRenaming = false;
   private String renameText = "";

   public AutoCollectorScreen() {
      super(Component.literal("AutoCollector"));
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
      float winW = 570.0F;
      float winH = 295.0F;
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
      renderer.glassShadow(winX, winY, winW, winH, 13.0F, 14.0F, shadowCol);
      renderer.blurRect(false, winX, winY, winW, winH, 13.0F, 9.0F, mainBg);
      renderer.rounded(winX, winY, winW, winH, 13.0F, borderCol);
      float sidebarX = winX;
      float sidebarY = winY;
      float sidebarW = 160.0F;
      float sidebarH = winH;
      FontAlign.drawAtMid(Fonts.MEDIUM, renderer, "Пресеты", sidebarX + 16.0F, sidebarY + 22.0F, 11.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress));
      List<CollectorPreset> presets = CollectorStorage.INSTANCE.getPresets();
      int activeIdx = CollectorStorage.INSTANCE.getSelectedIndex();
      float listY = sidebarY + 44.0F;
      float rowH = 24.0F;
      float rowPad = 8.0F;
      this.hoveredPresetIndex = -1;

      for (int i = 0; i < presets.size(); i++) {
         CollectorPreset preset = presets.get(i);
         float ry = listY + i * rowH;
         if (ry + rowH > sidebarY + sidebarH - 34.0F) {
            break;
         }

         float rx = sidebarX + rowPad;
         float rw = sidebarW - rowPad * 2.0F;
         boolean isSelected = i == activeIdx;
         boolean isHovered = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + rowH;
         if (isHovered) {
            this.hoveredPresetIndex = i;
         }

         if (isSelected) {
            renderer.rounded(rx, ry, rw, rowH, 5.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress));
         } else if (isHovered) {
            renderer.rounded(rx, ry, rw, rowH, 5.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
         }

         int nameColor = isSelected
            ? ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
            : (isHovered ? ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress) : ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress));
         String name = preset.getName();
         if (Fonts.MEDIUM.width(name, 8.5F) > rw - 32.0F) {
            while (Fonts.MEDIUM.width(name + "..", 8.5F) > rw - 32.0F && name.length() > 2) {
               name = name.substring(0, name.length() - 1);
            }

            name = name + "..";
         }

         FontAlign.drawInBox(Fonts.MEDIUM, renderer, name, rx + 8.0F, ry, rowH, 8.5F, nameColor);
         String countStr = String.valueOf(preset.totalItemCount());
         int countColor = ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress);
         float countW = Fonts.REGULAR.width(countStr, 8.0F);
         FontAlign.drawInBox(Fonts.REGULAR, renderer, countStr, rx + rw - countW - 8.0F, ry, rowH, 8.0F, countColor);
      }

      float newBtnX = sidebarX + rowPad;
      float newBtnY = sidebarY + sidebarH - 30.0F;
      float newBtnW = sidebarW - rowPad * 2.0F;
      float newBtnH = 20.0F;
      this.hoveredNewPreset = mouseX >= newBtnX && mouseX <= newBtnX + newBtnW && mouseY >= newBtnY && mouseY <= newBtnY + newBtnH;
      if (this.hoveredNewPreset) {
         renderer.rounded(newBtnX, newBtnY, newBtnW, newBtnH, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
      }

      float newTextW = Fonts.MEDIUM.width("Новый пресет", 8.5F);
      FontAlign.drawInBox(
         Fonts.MEDIUM, renderer, "Новый пресет", newBtnX + (newBtnW - newTextW) * 0.5F, newBtnY, newBtnH, 8.5F, ColorUtil.multiplyAlpha(Theme.ACCENT, progress)
      );
      renderer.rect(sidebarX + sidebarW, winY + 14.0F, 1.0F, winH - 28.0F, ColorUtil.multiplyAlpha(Theme.DIVIDER, progress));
      CollectorPreset activePreset = CollectorStorage.INSTANCE.getActivePreset();
      float rightX = sidebarX + sidebarW + 16.0F;
      float rightW = winW - sidebarW - 32.0F;
      this.hoveredActionButton = -1;
      this.hoveredTitle = false;
      if (activePreset != null) {
         float headerY = winY + 12.0F;
         float headerH = 22.0F;
         String displayName = this.isRenaming ? this.renameText + "_" : activePreset.getName();
         float titleW = Fonts.MEDIUM.width(displayName, 10.5F);
         this.hoveredTitle = !this.isRenaming && mouseX >= rightX && mouseX <= rightX + titleW + 12.0F && mouseY >= headerY && mouseY <= headerY + headerH;
         if (this.isRenaming) {
            renderer.rounded(rightX - 3.0F, headerY + 1.0F, titleW + 16.0F, headerH - 2.0F, 3.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, progress));
         } else if (this.hoveredTitle) {
            renderer.rounded(rightX - 3.0F, headerY + 1.0F, titleW + 6.0F, headerH - 2.0F, 3.0F, ColorUtil.multiplyAlpha(Theme.ROW_HOVER, progress));
         }

         FontAlign.drawInBox(
            Fonts.MEDIUM,
            renderer,
            displayName,
            rightX,
            headerY,
            headerH,
            10.5F,
            this.isRenaming
               ? ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress)
               : (this.hoveredTitle ? ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress) : ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress))
         );
         float btnSize = 18.0F;
         float btnGap = 8.0F;
         float btn3X = rightX + rightW - btnSize;
         float btn2X = btn3X - btnSize - btnGap;
         float btn1X = btn2X - btnSize - btnGap;
         float btnY = headerY + 2.0F;
         boolean hPlus = mouseX >= btn1X && mouseX <= btn1X + btnSize && mouseY >= btnY && mouseY <= btnY + btnSize;
         if (hPlus) {
            this.hoveredActionButton = 0;
            renderer.rounded(btn1X - 2.0F, btnY - 2.0F, btnSize + 4.0F, btnSize + 4.0F, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
         }

         renderer.image(
            "textures/icons/collector/plus.svg",
            btn1X,
            btnY,
            btnSize,
            btnSize,
            hPlus ? ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress) : ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         AutoCollectorTask task = AutoCollector.INSTANCE != null ? AutoCollector.INSTANCE.getCurrentTask() : null;
         boolean isRunning = task != null && task.isRunning();
         boolean hPlay = mouseX >= btn2X && mouseX <= btn2X + btnSize && mouseY >= btnY && mouseY <= btnY + btnSize;
         if (hPlay) {
            this.hoveredActionButton = 1;
            renderer.rounded(btn2X - 2.0F, btnY - 2.0F, btnSize + 4.0F, btnSize + 4.0F, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
         }

         if (isRunning) {
            renderer.image("textures/icons/collector/stop.svg", btn2X, btnY, btnSize, btnSize, hPlay ? -1096636 : -495247);
         } else {
            renderer.image(
               "textures/icons/collector/play.svg",
               btn2X,
               btnY,
               btnSize,
               btnSize,
               hPlay ? ColorUtil.multiplyAlpha(Theme.ACCENT, progress) : ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
            );
         }

         boolean hTrash = mouseX >= btn3X && mouseX <= btn3X + btnSize && mouseY >= btnY && mouseY <= btnY + btnSize;
         if (hTrash) {
            this.hoveredActionButton = 2;
            renderer.rounded(btn3X - 2.0F, btnY - 2.0F, btnSize + 4.0F, btnSize + 4.0F, 4.0F, ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT, progress));
         }

         renderer.image(
            "textures/icons/collector/trash.svg", btn3X, btnY, btnSize, btnSize, hTrash ? -1096636 : ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         float gridY = headerY + headerH + 12.0F;
         float gridStep = 29.0F;
         this.hoveredSlotIndex = -1;

         for (int a = 0; a < 4; a++) {
            float sx = rightX + a * gridStep;
            float sy = gridY;
            this.renderSlot(renderer, activePreset, a, sx, sy, mouseX, mouseY, progress, this.getArmorGhostIcon(a));
         }

         float offhandX = rightX + 5.0F * gridStep;
         float offhandY = gridY;
         this.renderSlot(renderer, activePreset, 4, offhandX, offhandY, mouseX, mouseY, progress, "textures/icons/collector/shield.svg");

         for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
               int slotIdx = 5 + row * 9 + col;
               float sx = rightX + col * gridStep;
               float sy = gridY + (row + 1) * gridStep;
               this.renderSlot(renderer, activePreset, slotIdx, sx, sy, mouseX, mouseY, progress, null);
            }
         }

         for (int col = 0; col < 9; col++) {
            int slotIdx = 32 + col;
            float sx = rightX + col * gridStep;
            float sy = gridY + 4.0F * gridStep;
            this.renderSlot(renderer, activePreset, slotIdx, sx, sy, mouseX, mouseY, progress, null);
         }
      } else {
         float emptyY = winY + winH * 0.45F;
         String empty1 = "Нет активного пресета";
         String empty2 = "Нажмите «Новый пресет» слева, чтобы создать раскладку";
         float w1 = Fonts.MEDIUM.width(empty1, 10.0F);
         float w2 = Fonts.REGULAR.width(empty2, 8.0F);
         FontAlign.drawAtMid(
            Fonts.MEDIUM, renderer, empty1, rightX + (rightW - w1) * 0.5F, emptyY, 10.0F, ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, progress)
         );
         FontAlign.drawAtMid(
            Fonts.REGULAR, renderer, empty2, rightX + (rightW - w2) * 0.5F, emptyY + 16.0F, 8.0F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
         );
      }

      String hintText = "ЛКМ - назначить, ПКМ - половина, Колесо - количество, Shift+ЛКМ - убрать";
      float hintW = Fonts.REGULAR.width(hintText, 6.5F);
      FontAlign.drawAtMid(
         Fonts.REGULAR, renderer, hintText, winX + (winW - hintW) * 0.5F, winY + winH - 10.0F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress)
      );
      if (this.hoveredActionButton != -1) {
         String tip = switch (this.hoveredActionButton) {
            case 0 -> "Сохранить текущий инвентарь в пресет";
            case 1 -> {
               if (AutoCollector.INSTANCE != null && AutoCollector.INSTANCE.getCurrentTask() != null && AutoCollector.INSTANCE.getCurrentTask().isRunning()) {
                  yield "Остановить авто-скупку";
               }

               yield "Запустить авто-скупку и раскладку";
            }
            default -> "Удалить этот пресет";
         };
         this.drawTooltip(renderer, tip, mouseX, mouseY, progress);
      } else if (this.hoveredSlotIndex != -1 && activePreset != null) {
         CollectorSlotConfig cfg = activePreset.getSlot(this.hoveredSlotIndex);
         if (cfg != null && !cfg.isEmpty()) {
            ItemStack stack = cfg.getStack();
            String tip = (!cfg.getCustomName().isEmpty() ? cfg.getCustomName() : stack.getHoverName().getString()) + " §7(x" + cfg.getCount() + ")";
            this.drawTooltip(renderer, tip, mouseX, mouseY, progress);
         }
      }

      if (progress < 0.999F) {
         renderer.poseStack().popMatrix();
      }
   }

   private String getArmorGhostIcon(int index) {
      return switch (index) {
         case 0 -> "textures/icons/collector/helmet.svg";
         case 1 -> "textures/icons/collector/chestplate.svg";
         case 2 -> "textures/icons/collector/leggings.svg";
         case 3 -> "textures/icons/collector/boots.svg";
         default -> null;
      };
   }

   private void renderSlot(Renderer2D renderer, CollectorPreset preset, int slotIdx, float x, float y, int mouseX, int mouseY, float progress, String ghostIcon) {
      boolean isHovered = mouseX >= x && mouseX <= x + 25.0F && mouseY >= y && mouseY <= y + 25.0F;
      if (isHovered) {
         this.hoveredSlotIndex = slotIdx;
      }

      int slotBg = isHovered ? ColorUtil.multiplyAlpha(Theme.CARD_HOVER, progress) : ColorUtil.multiplyAlpha(Theme.FIELD, progress);
      int slotBorder = isHovered ? ColorUtil.multiplyAlpha(Theme.ACCENT, progress) : ColorUtil.multiplyAlpha(Theme.FIELD_BORDER, progress);
      renderer.rounded(x, y, 25.0F, 25.0F, 4.0F, slotBg);
      renderer.rounded(x + 0.5F, y + 0.5F, 24.0F, 24.0F, 4.0F, slotBorder);
      renderer.rounded(x + 1.0F, y + 1.0F, 23.0F, 23.0F, 3.5F, slotBg);
      CollectorSlotConfig cfg = preset.getSlot(slotIdx);
      if (cfg != null && !cfg.isEmpty()) {
         ItemStack stack = cfg.getStack();
         if (!stack.isEmpty()) {
            float itemPad = 4.5F;
            renderer.itemOnly(stack, x + itemPad, y + itemPad, 1.0F);
            if (cfg.getCount() > 1) {
               String countStr = String.valueOf(cfg.getCount());
               float cw = Fonts.REGULAR.width(countStr, 6.5F);
               FontAlign.drawAtMid(
                  Fonts.REGULAR, renderer, countStr, x + 25.0F - cw - 2.0F, y + 25.0F - 4.0F, 6.5F, ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, progress)
               );
            }
         }
      } else if (ghostIcon != null) {
         float iconSize = 14.0F;
         float iconPad = (25.0F - iconSize) * 0.5F;
         renderer.image(ghostIcon, x + iconPad, y + iconPad, iconSize, iconSize, ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, progress * 0.45F));
      }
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

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int btn = event.button();
      if (this.isRenaming) {
         this.applyRename();
         return true;
      }

      if (this.hoveredTitle && btn == 0) {
         CollectorPreset active = CollectorStorage.INSTANCE.getActivePreset();
         if (active != null) {
            this.isRenaming = true;
            this.renameText = active.getName();
         }

         return true;
      } else {
         if (this.hoveredPresetIndex != -1 && btn == 0) {
            CollectorStorage.INSTANCE.setSelectedIndex(this.hoveredPresetIndex);
            CollectorStorage.INSTANCE.save();
            return true;
         }

         if (this.hoveredNewPreset && btn == 0) {
            CollectorPreset created = CollectorStorage.INSTANCE.createNewPreset("");
            NotificationManager.info("Создан новый пресет: " + created.getName());
            return true;
         }

         if (this.hoveredActionButton != -1 && btn == 0) {
            CollectorPreset active = CollectorStorage.INSTANCE.getActivePreset();
            if (active == null) {
               return true;
            }

            switch (this.hoveredActionButton) {
               case 0:
                  active.captureFromPlayer(Minecraft.getInstance());
                  CollectorStorage.INSTANCE.save();
                  NotificationManager.success("Раскладка инвентаря сохранена в пресет!");
                  break;
               case 1:
                  if (AutoCollector.INSTANCE != null) {
                     AutoCollector.INSTANCE.toggleCollection(active);
                  }
                  break;
               case 2:
                  int idx = CollectorStorage.INSTANCE.getSelectedIndex();
                  CollectorStorage.INSTANCE.deletePreset(idx);
                  NotificationManager.info("Пресет удален");
            }

            return true;
         } else {
            if (this.hoveredSlotIndex != -1) {
               CollectorPreset active = CollectorStorage.INSTANCE.getActivePreset();
               if (active != null) {
                  CollectorSlotConfig cfg = active.getSlot(this.hoveredSlotIndex);
                  Minecraft mc = Minecraft.getInstance();
                  boolean shiftDown = GLFW.glfwGetKey(mc.getWindow().handle(), 340) == 1 || GLFW.glfwGetKey(mc.getWindow().handle(), 344) == 1;
                  if (shiftDown && btn == 0) {
                     cfg.clear();
                     CollectorStorage.INSTANCE.save();
                     return true;
                  }

                  if (btn == 0) {
                     if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) {
                        ItemStack held = mc.player.getMainHandItem();
                        cfg.setItemId(BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
                        cfg.setCount(held.getCount());
                        cfg.setCustomName(held.has(DataComponents.CUSTOM_NAME) ? held.getHoverName().getString() : "");
                     } else if (!cfg.isEmpty()) {
                        cfg.setCount(cfg.getCount() + 1);
                     }

                     CollectorStorage.INSTANCE.save();
                     return true;
                  }

                  if (btn == 1) {
                     if (!cfg.isEmpty()) {
                        int current = cfg.getCount();
                        if (current <= 1) {
                           cfg.clear();
                        } else {
                           cfg.setCount(Math.max(1, current / 2));
                        }

                        CollectorStorage.INSTANCE.save();
                     }

                     return true;
                  }
               }
            }

            return super.mouseClicked(event, doubleClick);
         }
      }
   }

   public boolean mouseScrolled(double mx, double my, double amountX, double amountY) {
      if (this.hoveredSlotIndex != -1 && amountY != 0.0) {
         CollectorPreset active = CollectorStorage.INSTANCE.getActivePreset();
         if (active != null) {
            CollectorSlotConfig cfg = active.getSlot(this.hoveredSlotIndex);
            if (cfg != null && !cfg.isEmpty()) {
               int delta = amountY > 0.0 ? 1 : -1;
               int maxStack = cfg.getStack().isEmpty() ? 64 : cfg.getStack().getMaxStackSize();
               int newCount = Math.max(1, Math.min(maxStack, cfg.getCount() + delta));
               cfg.setCount(newCount);
               CollectorStorage.INSTANCE.save();
               return true;
            }
         }
      }

      return super.mouseScrolled(mx, my, amountX, amountY);
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.isRenaming) {
         if (event.key() == 257 || event.key() == 335) {
            this.applyRename();
            return true;
         } else if (event.key() == 256) {
            this.isRenaming = false;
            return true;
         } else if (event.key() == 259 && !this.renameText.isEmpty()) {
            this.renameText = this.renameText.substring(0, this.renameText.length() - 1);
            return true;
         } else {
            return true;
         }
      } else if (event.key() == 256) {
         this.onClose();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }

   public boolean charTyped(CharacterEvent event) {
      if (this.isRenaming) {
         String s = event.codepointAsString();
         if (!s.isEmpty() && this.renameText.length() < 24) {
            this.renameText = this.renameText + s;
            return true;
         }
      }

      return super.charTyped(event);
   }

   private void applyRename() {
      if (this.isRenaming) {
         this.isRenaming = false;
         CollectorPreset active = CollectorStorage.INSTANCE.getActivePreset();
         if (active != null && !this.renameText.trim().isEmpty()) {
            active.setName(this.renameText.trim());
            CollectorStorage.INSTANCE.save();
         }
      }
   }
}
