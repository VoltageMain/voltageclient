package dev.voltage.gui;

import dev.voltage.render.Renderer2D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class VoltageMainMenuScreen extends MenuSceneScreen {
   private static final String[] LABELS = new String[]{"Singleplayer", "Multiplayer", "Accounts", "Exit", "Settings"};
   private static final String[] ICONS = new String[]{"D", "C", "B", "A", "E"};
   private int selected;
   private boolean keyboardNavigation;

   public VoltageMainMenuScreen() {
      super("voltage");
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   private MenuSceneScreen.Box row(int i) {
      return i < 3 ? new MenuSceneScreen.Box(28.0F, 138 + i * 28, 176.0F, 22.0F) : new MenuSceneScreen.Box(28 + (i - 3) * 90, 222.0F, 86.0F, 22.0F);
   }

   public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float tick) {
      Renderer2D r = this.scene(g, x, y);
      text(r, "Welcome to voltage", 28.0F, 89.0F + (1.0F - this.fade) * 7.0F, 13.0F, -1447447, this.fade);
      text(r, "Total control is now in your hands. Switch profiles instantly. Break", 28.0F, 104.0F, 8.0F, -7171185, this.fade);
      text(r, "the rules and own the game.", 28.0F, 114.0F, 8.0F, -7171185, this.fade);

      for (int i = 0; i < LABELS.length; i++) {
         this.button(r, "menu" + i, LABELS[i], ICONS[i], this.row(i), i == 0, i + 1);
      }
   }

   private void activate(int i) {
      switch (i) {
         case 0:
            this.minecraft.setScreenAndShow(new SelectWorldScreen(this));
            break;
         case 1:
            this.minecraft.setScreenAndShow(new JoinMultiplayerScreen(this));
            break;
         case 2:
            this.minecraft.setScreenAndShow(new AltManagerScreen(this));
            break;
         case 3:
            this.minecraft.stop();
            break;
         case 4:
            this.minecraft.setScreenAndShow(new OptionsScreen(this, this.minecraft.options, false));
      }
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
      this.keyboardNavigation = false;
      if (e.button() != 0) {
         return super.mouseClicked(e, twice);
      }

      double x = e.x() / this.uiScale();
      double y = e.y() / this.uiScale();

      for (int i = 0; i < 5; i++) {
         if (this.row(i).hit(x, y)) {
            this.activate(i);
            return true;
         }
      }

      return super.mouseClicked(e, twice);
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() != 258 && e.key() != 264 && e.key() != 265) {
         if (e.key() != 257 && e.key() != 335) {
            return super.keyPressed(e);
         }

         this.activate(this.selected);
         return true;
      } else {
         int step = e.key() != 265 && (e.modifiers() & 1) == 0 ? 1 : -1;
         this.selected = this.keyboardNavigation ? Math.floorMod(this.selected + step, 5) : 0;
         this.keyboardNavigation = true;
         return true;
      }
   }
}
