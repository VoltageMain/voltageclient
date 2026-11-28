package dev.voltage.gui;

import dev.voltage.modules.impl.misc.Saper;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public final class SaperScreen extends Screen {
   private static final int ROWS = 10;
   private static final int COLUMNS = 10;
   private static final int MINES = 10;
   private static final float WINDOW_W = 274.0F;
   private static final float WINDOW_H = 336.0F;
   private static final float CELL = 23.0F;
   private static final float GRID_X = 13.0F;
   private static final float GRID_Y = 96.0F;
   private static final float FACE_X = 120.0F;
   private static final float FACE_Y = 50.0F;
   private static final float FACE_SIZE = 34.0F;
   private static final int BLACK = ColorUtil.rgba(0, 0, 0, 255);
   private static final int DARK = ColorUtil.rgba(64, 64, 64, 255);
   private static final int SHADOW = ColorUtil.rgba(128, 128, 128, 255);
   private static final int PANEL = ColorUtil.rgba(192, 192, 192, 255);
   private static final int LIGHT = ColorUtil.rgba(255, 255, 255, 255);
   private static final int BLUE_TOP = ColorUtil.rgba(0, 0, 174, 255);
   private static final int BLUE_BOTTOM = ColorUtil.rgba(0, 0, 128, 255);
   private static final int REVEALED = ColorUtil.rgba(190, 190, 190, 255);
   private static final int HOVER = ColorUtil.rgba(205, 205, 205, 255);
   private static final int RED = ColorUtil.rgba(220, 0, 0, 255);
   private static final int RED_DARK = ColorUtil.rgba(115, 0, 0, 255);
   private static final int YELLOW = ColorUtil.rgba(255, 224, 0, 255);
   private static final int[] NUMBER_COLORS = new int[]{
      0,
      ColorUtil.rgba(0, 0, 255, 255),
      ColorUtil.rgba(0, 128, 0, 255),
      ColorUtil.rgba(255, 0, 0, 255),
      ColorUtil.rgba(0, 0, 128, 255),
      ColorUtil.rgba(128, 0, 0, 255),
      ColorUtil.rgba(0, 128, 128, 255),
      ColorUtil.rgba(0, 0, 0, 255),
      ColorUtil.rgba(96, 96, 96, 255)
   };
   private final Saper module;
   private final SaperScreen.Cell[][] cells = new SaperScreen.Cell[10][10];
   private final Random random = new Random();
   private SaperScreen.GameState state = SaperScreen.GameState.PLAYING;
   private boolean firstClick = true;
   private int flags;
   private int hitRow = -1;
   private int hitColumn = -1;
   private long startedAt;
   private long finishedAt;
   private int hoveredRow = -1;
   private int hoveredColumn = -1;
   private float windowX;
   private float windowY;
   private float uiScale = 1.0F;

   public SaperScreen(Saper module) {
      super(Component.literal("Сапёр"));
      this.module = module;
      this.reset();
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

   public void tick() {
      super.tick();
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.layout();
      this.updateHover(mouseX, mouseY);
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      renderer.rect(0.0F, 0.0F, this.width, this.height, ColorUtil.rgba(0, 0, 0, 205));
      Matrix3x2fStack pose = renderer.poseStack();
      pose.pushMatrix();
      pose.translate(this.windowX, this.windowY);
      pose.scale(this.uiScale);
      this.drawWindow(renderer);
      pose.popMatrix();
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      this.layout();
      float x = this.localX(event.x());
      float y = this.localY(event.y());
      if (in(x, y, 252.0F, 7.0F, 14.0F, 14.0F)) {
         this.onClose();
         return true;
      }

      if (event.button() == 0 && in(x, y, 120.0F, 50.0F, 34.0F, 34.0F)) {
         this.reset();
         return true;
      }

      if (in(x, y, 13.0F, 96.0F, 230.0F, 230.0F) && this.state == SaperScreen.GameState.PLAYING) {
         int column = (int)((x - 13.0F) / 23.0F);
         int row = (int)((y - 96.0F) / 23.0F);
         if (row >= 0 && row < 10 && column >= 0 && column < 10) {
            if (event.button() == 1) {
               this.toggleFlag(row, column);
            } else if (event.button() == 0) {
               this.reveal(row, column);
            }

            return true;
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (event.key() == 256) {
         this.onClose();
         return true;
      } else {
         return true;
      }
   }

   public void onClose() {
      super.onClose();
      if (this.module.isEnabled()) {
         this.module.setEnabled(false);
      }
   }

   private void drawWindow(Renderer2D r) {
      r.rect(0.0F, 0.0F, 274.0F, 336.0F, BLACK);
      r.rect(1.0F, 1.0F, 272.0F, 334.0F, LIGHT);
      r.rect(3.0F, 3.0F, 268.0F, 330.0F, PANEL);
      r.gradient(5.0F, 5.0F, 264.0F, 16.0F, 0.0F, BLUE_TOP, BLUE_TOP, BLUE_BOTTOM, BLUE_BOTTOM);
      FontAlign.drawAtMid(Fonts.MEDIUM, r, "Сапёр", 10.0F, 13.0F, 9.0F, LIGHT);
      this.drawTitleClose(r);
      FontAlign.drawAtMid(Fonts.REGULAR, r, "Игра", 10.0F, 31.0F, 8.0F, BLACK);
      FontAlign.drawAtMid(Fonts.REGULAR, r, "Помощь", 42.0F, 31.0F, 8.0F, BLACK);
      this.drawRaised(r, 9.0F, 45.0F, 256.0F, 44.0F);
      this.drawSunken(r, 17.0F, 52.0F, 52.0F, 29.0F);
      this.drawSunken(r, 205.0F, 52.0F, 52.0F, 29.0F);
      this.drawDigital(r, 18.0F, 55.0F, this.flagsLeft());
      this.drawDigital(r, 206.0F, 55.0F, this.elapsedSeconds());
      this.drawRaised(r, 120.0F, 50.0F, 34.0F, 34.0F);
      this.drawFace(r, 137.0F, 67.0F);
      this.drawRaised(r, 9.0F, 92.0F, 256.0F, 238.0F);
      this.drawBoard(r);
   }

   private void drawTitleClose(Renderer2D r) {
      this.drawRaised(r, 252.0F, 7.0F, 14.0F, 14.0F);
      FontAlign.drawAtMid(Fonts.MEDIUM, r, "x", 255.0F, 14.0F, 9.0F, BLACK);
   }

   private void drawBoard(Renderer2D r) {
      for (int row = 0; row < 10; row++) {
         for (int column = 0; column < 10; column++) {
            SaperScreen.Cell cell = this.cells[row][column];
            float x = 13.0F + column * 23.0F;
            float y = 96.0F + row * 23.0F;
            if (cell.revealed) {
               this.drawRevealedCell(r, cell, x, y, row, column);
            } else {
               this.drawCoveredCell(r, x, y, row == this.hoveredRow && column == this.hoveredColumn && this.state == SaperScreen.GameState.PLAYING);
               if (cell.flagged) {
                  this.drawFlag(r, x, y);
               }
            }
         }
      }
   }

   private void drawCoveredCell(Renderer2D r, float x, float y, boolean hovered) {
      int base = hovered ? HOVER : PANEL;
      r.rect(x, y, 23.0F, 23.0F, base);
      r.rect(x, y, 23.0F, 2.0F, LIGHT);
      r.rect(x, y, 2.0F, 23.0F, LIGHT);
      r.rect(x + 23.0F - 2.0F, y, 2.0F, 23.0F, SHADOW);
      r.rect(x, y + 23.0F - 2.0F, 23.0F, 2.0F, DARK);
   }

   private void drawRevealedCell(Renderer2D r, SaperScreen.Cell cell, float x, float y, int row, int column) {
      r.rect(x, y, 23.0F, 23.0F, SHADOW);
      r.rect(x + 1.0F, y + 1.0F, 21.0F, 21.0F, row == this.hitRow && column == this.hitColumn ? ColorUtil.rgba(255, 80, 80, 255) : REVEALED);
      if (cell.mine) {
         this.drawMine(r, x, y);
      } else if (cell.adjacent > 0) {
         String value = Integer.toString(cell.adjacent);
         float size = 15.0F;
         float textWidth = Fonts.SF_BOLD.width(value, size);
         FontAlign.drawAtMid(
            Fonts.SF_BOLD, r, value, x + 11.5F - textWidth * 0.5F, y + 11.5F, size, NUMBER_COLORS[Math.min(cell.adjacent, NUMBER_COLORS.length - 1)]
         );
      }
   }

   private void drawFlag(Renderer2D r, float x, float y) {
      float px = x + 7.0F;
      float py = y + 4.0F;
      r.rect(px + 4.0F, py, 2.0F, 14.0F, BLACK);
      r.rect(px + 3.0F, py + 13.0F, 8.0F, 2.0F, BLACK);
      r.rect(px, py + 15.0F, 13.0F, 2.0F, BLACK);
      r.rect(px, py + 1.0F, 8.0F, 3.0F, RED);
      r.rect(px, py + 4.0F, 6.0F, 3.0F, RED);
      r.rect(px, py + 7.0F, 4.0F, 3.0F, RED);
   }

   private void drawMine(Renderer2D r, float x, float y) {
      r.rounded(x + 6.0F, y + 6.0F, 11.0F, 11.0F, 4.0F, BLACK);
      r.rect(x + 10.0F, y + 4.0F, 3.0F, 15.0F, BLACK);
      r.rect(x + 4.0F, y + 10.0F, 15.0F, 3.0F, BLACK);
      r.rect(x + 8.0F, y + 8.0F, 3.0F, 3.0F, LIGHT);
   }

   private void drawFace(Renderer2D r, float cx, float cy) {
      r.rounded(cx - 9.0F, cy - 9.0F, 18.0F, 18.0F, 9.0F, YELLOW);
      r.rounded(cx - 7.0F, cy - 5.0F, 3.0F, 4.0F, 1.0F, BLACK);
      r.rounded(cx + 4.0F, cy - 5.0F, 3.0F, 4.0F, 1.0F, BLACK);
      if (this.state == SaperScreen.GameState.LOST) {
         r.rect(cx - 6.0F, cy + 5.0F, 13.0F, 2.0F, BLACK);
         r.rect(cx - 5.0F, cy + 4.0F, 2.0F, 2.0F, BLACK);
         r.rect(cx + 4.0F, cy + 4.0F, 2.0F, 2.0F, BLACK);
      } else if (this.state == SaperScreen.GameState.WON) {
         r.rect(cx - 6.0F, cy + 3.0F, 13.0F, 2.0F, BLACK);
         r.rect(cx - 4.0F, cy + 5.0F, 9.0F, 2.0F, BLACK);
      } else {
         r.rect(cx - 5.0F, cy + 5.0F, 2.0F, 2.0F, BLACK);
         r.rect(cx - 3.0F, cy + 7.0F, 7.0F, 2.0F, BLACK);
         r.rect(cx + 4.0F, cy + 5.0F, 2.0F, 2.0F, BLACK);
      }
   }

   private void drawDigital(Renderer2D r, float x, float y, int value) {
      String text;
      if (value < 0) {
         text = "-" + String.format(Locale.ROOT, "%02d", Math.min(99, Math.abs(value)));
      } else {
         text = String.format(Locale.ROOT, "%03d", Math.min(999, value));
      }

      if (text.length() > 3) {
         text = text.substring(text.length() - 3);
      }

      r.rect(x, y, 50.0F, 23.0F, BLACK);

      for (int i = 0; i < 3; i++) {
         this.drawDigit(r, x + 3.0F + i * 16.0F, y, text.charAt(i));
      }
   }

   private void drawDigit(Renderer2D r, float x, float y, char digit) {
      int mask;
      if (digit == '-') {
         mask = 64;
      } else {
         int number = digit - '0';
         int[] masks = new int[]{63, 6, 91, 79, 102, 109, 125, 7, 127, 111};
         mask = masks[Math.max(0, Math.min(9, number))];
      }

      int inactive = ColorUtil.rgba(74, 0, 0, 255);
      this.drawSegment(r, x, y, 0, (mask & 1) != 0, inactive);
      this.drawSegment(r, x, y, 1, (mask & 2) != 0, inactive);
      this.drawSegment(r, x, y, 2, (mask & 4) != 0, inactive);
      this.drawSegment(r, x, y, 3, (mask & 8) != 0, inactive);
      this.drawSegment(r, x, y, 4, (mask & 16) != 0, inactive);
      this.drawSegment(r, x, y, 5, (mask & 32) != 0, inactive);
      this.drawSegment(r, x, y, 6, (mask & 64) != 0, inactive);
   }

   private void drawSegment(Renderer2D r, float x, float y, int segment, boolean active, int inactive) {
      int color = active ? RED : inactive;
      switch (segment) {
         case 0:
            r.rect(x + 2.0F, y, 8.0F, 2.0F, color);
            break;
         case 1:
            r.rect(x + 10.0F, y + 2.0F, 2.0F, 8.0F, color);
            break;
         case 2:
            r.rect(x + 10.0F, y + 13.0F, 2.0F, 8.0F, color);
            break;
         case 3:
            r.rect(x + 2.0F, y + 21.0F, 8.0F, 2.0F, color);
            break;
         case 4:
            r.rect(x, y + 13.0F, 2.0F, 8.0F, color);
            break;
         case 5:
            r.rect(x, y + 2.0F, 2.0F, 8.0F, color);
            break;
         case 6:
            r.rect(x + 2.0F, y + 10.0F, 8.0F, 2.0F, color);
      }
   }

   private void drawRaised(Renderer2D r, float x, float y, float w, float h) {
      r.rect(x, y, w, h, PANEL);
      r.rect(x, y, w, 2.0F, LIGHT);
      r.rect(x, y, 2.0F, h, LIGHT);
      r.rect(x + w - 2.0F, y, 2.0F, h, SHADOW);
      r.rect(x, y + h - 2.0F, w, 2.0F, DARK);
   }

   private void drawSunken(Renderer2D r, float x, float y, float w, float h) {
      r.rect(x, y, w, h, DARK);
      r.rect(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, SHADOW);
      r.rect(x + 2.0F, y + 2.0F, w - 4.0F, h - 4.0F, BLACK);
   }

   private void reset() {
      for (int row = 0; row < 10; row++) {
         for (int column = 0; column < 10; column++) {
            this.cells[row][column] = new SaperScreen.Cell();
         }
      }

      this.state = SaperScreen.GameState.PLAYING;
      this.firstClick = true;
      this.flags = 0;
      this.hitRow = -1;
      this.hitColumn = -1;
      this.startedAt = 0L;
      this.finishedAt = 0L;
   }

   private void prepareMines(int safeRow, int safeColumn) {
      List<Integer> available = new ArrayList<>();

      for (int row = 0; row < 10; row++) {
         for (int column = 0; column < 10; column++) {
            if (Math.abs(row - safeRow) > 1 || Math.abs(column - safeColumn) > 1) {
               available.add(row * 10 + column);
            }
         }
      }

      Collections.shuffle(available, this.random);

      for (int i = 0; i < 10; i++) {
         int position = available.get(i);
         this.cells[position / 10][position % 10].mine = true;
      }

      for (int row = 0; row < 10; row++) {
         for (int column = 0; column < 10; column++) {
            this.cells[row][column].adjacent = this.adjacentMines(row, column);
         }
      }

      this.firstClick = false;
      this.startedAt = System.nanoTime();
   }

   private void reveal(int row, int column) {
      SaperScreen.Cell cell = this.cells[row][column];
      if (!cell.revealed && !cell.flagged) {
         if (this.firstClick) {
            this.prepareMines(row, column);
         }

         if (cell.mine) {
            cell.revealed = true;
            this.hitRow = row;
            this.hitColumn = column;
            this.state = SaperScreen.GameState.LOST;
            this.finishedAt = System.nanoTime();
            this.revealAllMines();
         } else {
            this.floodReveal(row, column);
            if (this.revealedSafeCells() == 90) {
               this.state = SaperScreen.GameState.WON;
               this.finishedAt = System.nanoTime();

               for (int r = 0; r < 10; r++) {
                  for (int c = 0; c < 10; c++) {
                     if (this.cells[r][c].mine && !this.cells[r][c].flagged) {
                        this.cells[r][c].flagged = true;
                        this.flags++;
                     }
                  }
               }
            }
         }
      }
   }

   private void floodReveal(int row, int column) {
      if (row >= 0 && row < 10 && column >= 0 && column < 10) {
         SaperScreen.Cell cell = this.cells[row][column];
         if (!cell.revealed && !cell.flagged && !cell.mine) {
            cell.revealed = true;
            if (cell.adjacent == 0) {
               for (int rowOffset = -1; rowOffset <= 1; rowOffset++) {
                  for (int columnOffset = -1; columnOffset <= 1; columnOffset++) {
                     if (rowOffset != 0 || columnOffset != 0) {
                        this.floodReveal(row + rowOffset, column + columnOffset);
                     }
                  }
               }
            }
         }
      }
   }

   private void toggleFlag(int row, int column) {
      SaperScreen.Cell cell = this.cells[row][column];
      if (!cell.revealed) {
         cell.flagged = !cell.flagged;
         this.flags = this.flags + (cell.flagged ? 1 : -1);
      }
   }

   private void revealAllMines() {
      for (SaperScreen.Cell[] row : this.cells) {
         for (SaperScreen.Cell cell : row) {
            if (cell.mine) {
               cell.revealed = true;
            }
         }
      }
   }

   private int adjacentMines(int row, int column) {
      int count = 0;

      for (int rowOffset = -1; rowOffset <= 1; rowOffset++) {
         for (int columnOffset = -1; columnOffset <= 1; columnOffset++) {
            if (rowOffset != 0 || columnOffset != 0) {
               int nextRow = row + rowOffset;
               int nextColumn = column + columnOffset;
               if (nextRow >= 0 && nextRow < 10 && nextColumn >= 0 && nextColumn < 10 && this.cells[nextRow][nextColumn].mine) {
                  count++;
               }
            }
         }
      }

      return count;
   }

   private int revealedSafeCells() {
      int count = 0;

      for (SaperScreen.Cell[] row : this.cells) {
         for (SaperScreen.Cell cell : row) {
            if (cell.revealed && !cell.mine) {
               count++;
            }
         }
      }

      return count;
   }

   private int flagsLeft() {
      return 10 - this.flags;
   }

   private int elapsedSeconds() {
      if (this.startedAt == 0L) {
         return 0;
      }

      long end = this.state == SaperScreen.GameState.PLAYING ? System.nanoTime() : this.finishedAt;
      return (int)Math.min(999L, Math.max(0L, (end - this.startedAt) / 1000000000L));
   }

   private void layout() {
      float availableWidth = Math.max(1.0F, this.width - 16.0F);
      float availableHeight = Math.max(1.0F, this.height - 16.0F);
      this.uiScale = Math.min(1.0F, Math.min(availableWidth / 274.0F, availableHeight / 336.0F));
      this.windowX = (this.width - 274.0F * this.uiScale) * 0.5F;
      this.windowY = (this.height - 336.0F * this.uiScale) * 0.5F;
   }

   private float localX(double screenX) {
      return (float)((screenX - this.windowX) / this.uiScale);
   }

   private float localY(double screenY) {
      return (float)((screenY - this.windowY) / this.uiScale);
   }

   private void updateHover(double screenX, double screenY) {
      this.layout();
      float x = this.localX(screenX);
      float y = this.localY(screenY);
      if (in(x, y, 13.0F, 96.0F, 230.0F, 230.0F)) {
         this.hoveredColumn = (int)((x - 13.0F) / 23.0F);
         this.hoveredRow = (int)((y - 96.0F) / 23.0F);
      } else {
         this.hoveredRow = -1;
         this.hoveredColumn = -1;
      }
   }

   private static boolean in(float x, float y, float left, float top, float width, float height) {
      return x >= left && x <= left + width && y >= top && y <= top + height;
   }

   private static final class Cell {
      boolean mine;
      boolean revealed;
      boolean flagged;
      int adjacent;
   }

   private enum GameState {
      PLAYING,
      WON,
      LOST;
   }
}
