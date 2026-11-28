package dev.voltage.gui;

import dev.voltage.core.AccountManager;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

public final class AltManagerScreen extends MenuSceneScreen {
   private static final MenuSceneScreen.Box INPUT = new MenuSceneScreen.Box(28.0F, 142.0F, 166.0F, 21.0F);
   private static final MenuSceneScreen.Box ADD = new MenuSceneScreen.Box(196.0F, 142.0F, 22.0F, 21.0F);
   private static final MenuSceneScreen.Box COPY = new MenuSceneScreen.Box(220.0F, 142.0F, 22.0F, 21.0F);
   private static final MenuSceneScreen.Box RANDOM = new MenuSceneScreen.Box(244.0F, 142.0F, 22.0F, 21.0F);
   private static final MenuSceneScreen.Box MICROSOFT = new MenuSceneScreen.Box(28.0F, 169.0F, 238.0F, 21.0F);
   private static final MenuSceneScreen.Box BACK = new MenuSceneScreen.Box(229.0F, 88.0F, 37.0F, 18.0F);
   private final Screen parent;
   private String input = "";
   private String message = "";
   private String pendingDelete = "";
   private boolean focused = true;
   private boolean selectAll;
   private long messageUntil;
   private float scroll;
   private float targetScroll;
   private int keyboardFocus;

   public AltManagerScreen(Screen parent) {
      super("voltage / AltManager");
      this.parent = parent;
   }

   @Override
   protected void init() {
      super.init();
      AccountManager.INSTANCE.synchronizeWithIas();
      this.scroll = this.targetScroll = 0.0F;
      this.pendingDelete = "";
   }

   public void onClose() {
      this.minecraft.setScreenAndShow(this.parent);
   }

   private float listHeight() {
      return Math.max(26.0F, this.height / this.uiScale() - 224.0F);
   }

   private float maxScroll() {
      return Math.max(0.0F, (AccountManager.INSTANCE.accounts().size() + 1) / 2 * 26 - this.listHeight());
   }

   private MenuSceneScreen.Box card(int i) {
      return new MenuSceneScreen.Box(28 + i % 2 * 123, 198 + i / 2 * 26 - this.scroll, 115.0F, 22.0F);
   }

   public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float tick) {
      Renderer2D r = this.scene(g, x, y);
      this.targetScroll = Math.max(0.0F, Math.min(this.maxScroll(), this.targetScroll));
      this.scroll = Math.max(0.0F, Math.min(this.maxScroll(), this.scroll));
      this.scroll = this.scroll + (this.targetScroll - this.scroll) * (1.0F - (float)Math.exp(-this.dt * 16.0F));
      text(r, "AltManager", 28.0F, 96.0F + (1.0F - this.fade) * 7.0F, 13.0F, -1447447, this.fade);
      text(r, "Manage and switch between multiple Minecraft accounts", 28.0F, 111.0F, 8.0F, -7171185, this.fade);
      text(r, "instantly. Microsoft and offline profiles in one place.", 28.0F, 121.0F, 8.0F, -7171185, this.fade);
      float bh = this.animate("back", BACK.hit(this.mx, this.my) || this.keyboardFocus == 5);
      ttf(r, Fonts.SVG_ICONS, "A", BACK.x() + 4.0F, 97.0F, 8.0F, ColorUtil.lerp(-7171185, -1447447, bh), this.fade);
      text(r, "Back", BACK.x() + 13.0F, 97.0F, 7.0F, ColorUtil.lerp(-7171185, -1447447, bh), this.fade);
      r.blurRect(INPUT.x(), INPUT.y(), INPUT.w(), INPUT.h(), 5.0F, 10.0F, ColorUtil.multiplyAlpha(839452421, this.fade));
      r.rounded(INPUT.x(), INPUT.y(), INPUT.w(), INPUT.h(), 5.0F, ColorUtil.multiplyAlpha(554239749, this.fade));
      ttf(r, Fonts.ALT_ICONS, "A", 39.0F, 152.5F, 9.0F, -7171185, this.fade);
      if (this.selectAll && !this.input.isEmpty()) {
         r.rounded(49.0F, 146.0F, Fonts.REGULAR.width(this.input, 7.0F) + 2.0F, 13.0F, 1.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.3F));
      }

      text(r, this.input.isEmpty() ? "Enter username" : this.input, 50.0F, 152.5F, 7.0F, this.input.isEmpty() ? -7171185 : -1447447, this.fade);
      if (this.focused && System.currentTimeMillis() / 500L % 2L == 0L) {
         float cx = 50.0F + Fonts.REGULAR.width(this.input, 7.0F);
         r.rect(cx, 148.0F, 0.65F, 9.0F, ColorUtil.multiplyAlpha(-1447447, this.fade));
      }

      this.mini(r, "add", ADD, 1);
      this.mini(r, "copy", COPY, 2);
      this.mini(r, "random", RANDOM, 3);
      float mh = this.animate("microsoft", MICROSOFT.hit(this.mx, this.my) || this.keyboardFocus == 4);
      r.rounded(28.0F, 169.0F, 238.0F, 21.0F, 5.0F, ColorUtil.multiplyAlpha(ColorUtil.lerp(-1710621, -1, mh), this.appear(1)));
      float tx = 147.0F - Fonts.REGULAR.width("Microsoft", 7.0F) * 0.5F + 5.0F;
      ttf(r, Fonts.SVG_ICONS, "D", tx - 4.5F, 179.5F, 9.0F, -14539998, this.appear(1));
      text(r, "Microsoft", tx, 179.5F, 7.0F, -14539998, this.appear(1));
      List<AccountManager.Account> accounts = AccountManager.INSTANCE.accounts();
      r.pushScissor(28.0F, 198.0F, 238.0F, this.listHeight());

      for (int i = 0; i < accounts.size(); i++) {
         MenuSceneScreen.Box box = this.card(i);
         if (!(box.y() + box.h() < 198.0F) && !(box.y() > 198.0F + this.listHeight())) {
            AccountManager.Account a = accounts.get(i);
            boolean active = a.username().equalsIgnoreCase(this.minecraft.getUser().getName());
            float over = this.animate("account:" + a.username(), box.hit(this.mx, this.my));
            float ap = this.appear(Math.min(i / 2 + 2, 7));
            float selection = this.animate("selected:" + a.username(), active);
            int neutral = ColorUtil.lerp(889718533, 1462578214, over);
            r.blurRect(box.x(), box.y(), box.w(), box.h(), 5.0F, 10.0F, ColorUtil.multiplyAlpha(neutral, ap));
            int bg = ColorUtil.lerp(neutral, Theme.ACCENT, selection);
            r.rounded(box.x(), box.y(), box.w(), box.h(), 4.0F, ColorUtil.multiplyAlpha(bg, ap));
            r.playerHead(this.skinForUsername(a.username()), box.x() + 4.0F, box.y() + 3.0F, 16.0F, 3.0F, ap, 0.0F);
            r.pushScissor(box.x() + 23.0F, box.y(), 65.0F, 22.0F);
            text(r, a.username(), box.x() + 23.0F, box.y() + 11.0F, 7.0F, active ? -1447447 : ColorUtil.lerp(-7171185, -1447447, over), ap);
            r.popScissor();
            ttf(
               r,
               Fonts.SVG_ICONS,
               "G",
               box.x() + 93.5F,
               box.y() + 11.0F,
               8.0F,
               a.favorite() ? Theme.ACCENT : -1447447,
               ap * (a.favorite() ? 1.0F : 0.25F + over * 0.55F)
            );
            ttf(
               r,
               Fonts.SVG_ICONS,
               "H",
               box.x() + 106.5F,
               box.y() + 11.0F,
               8.0F,
               this.pendingDelete.equals(a.username()) ? -32640 : -1447447,
               ap * (0.2F + over * 0.65F)
            );
         }
      }

      if (accounts.isEmpty()) {
         text(r, "Your next adventure starts here.", 36.0F, 217.0F, 8.0F, -1447447, this.fade);
         text(r, "Enter a name above or sign in with Microsoft.", 36.0F, 232.0F, 7.0F, -7171185, this.fade);
      }

      r.popScissor();
      if (this.maxScroll() > 0.0F) {
         float h = this.listHeight();
         float thumb = Math.max(18.0F, h * h / (h + this.maxScroll()));
         r.rounded(270.0F, 198.0F, 2.0F, h, 1.0F, 637534207);
         r.rounded(270.0F, 198.0F + (h - thumb) * this.scroll / this.maxScroll(), 2.0F, thumb, 1.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, 0.65F));
      }

      if (System.currentTimeMillis() < this.messageUntil) {
         text(r, this.message, 28.0F, this.sh - 16.0F, 7.0F, -1447447, this.fade);
      } else {
         text(r, accounts.size() + " profiles  /  Enter to add  /  Scroll to browse", 28.0F, this.sh - 16.0F, 7.0F, -7171185, this.fade * 0.6F);
      }
   }

   private void mini(Renderer2D r, String glyph, MenuSceneScreen.Box b, int focus) {
      float h = this.animate(glyph, b.hit(this.mx, this.my) || this.keyboardFocus == focus);
      r.blurRect(b.x(), b.y(), b.w(), b.h(), 5.0F, 10.0F, ColorUtil.lerp(604637190, 1194274344, h));
      r.rounded(b.x(), b.y(), b.w(), b.h(), 5.0F, ColorUtil.lerp(403310598, 942616104, h));

      String icon = switch (glyph) {
         case "add" -> "E";
         case "random" -> "F";
         default -> "C";
      };
      ttf(r, Fonts.SVG_ICONS, icon, b.x() + b.w() * 0.5F, b.y() + b.h() * 0.5F, 8.0F, ColorUtil.lerp(-7171185, -1447447, h), this.fade);
   }

   private Identifier skinForUsername(String username) {
      try {
         if (this.minecraft.getConnection() != null) {
            for (PlayerInfo info : this.minecraft.getConnection().getOnlinePlayers()) {
               if (info != null && info.getProfile() != null && info.getProfile().name() != null && info.getProfile().name().equalsIgnoreCase(username)) {
                  PlayerSkin skin = info.getSkin();
                  if (skin != null && skin.body() != null) {
                     return skin.body().texturePath() != null ? skin.body().texturePath() : skin.body().id();
                  }
               }
            }
         }
      } catch (Throwable var5) {
      }

      UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
      return DefaultPlayerSkin.get(id).body().id();
   }

   private void info(String s) {
      this.message = s;
      this.messageUntil = System.currentTimeMillis() + 3500L;
   }

   private void add() {
      if (!this.input.matches("[A-Za-z0-9_]{1,16}")) {
         this.info("Use 1-16 letters, numbers or underscores.");
      } else {
         AccountManager.INSTANCE.add(this.input);
         this.info("Selected " + this.input);
         this.input = "";
         this.selectAll = false;
         this.targetScroll = this.maxScroll();
      }
   }

   private void action(int index) {
      switch (index) {
         case 0:
         case 1:
            this.add();
            break;
         case 2:
            this.minecraft.keyboardHandler.setClipboard(this.input.isEmpty() ? this.minecraft.getUser().getName() : this.input);
            this.info("Username copied");
            break;
         case 3:
            AccountManager.INSTANCE.addRandom();
            this.targetScroll = this.maxScroll();
            this.info("Random profile added");
            break;
         case 4:
            if (!AccountManager.INSTANCE.openMicrosoftLogin(this)) {
               this.info("Microsoft sign-in requires the In-Game Account Switcher mod.");
            }
            break;
         case 5:
            this.onClose();
      }
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
      double x = e.x() / this.uiScale();
      double y = e.y() / this.uiScale();
      if (e.button() != 0 && e.button() != 1) {
         return super.mouseClicked(e, twice);
      }

      if (INPUT.hit(x, y)) {
         this.focused = true;
         this.keyboardFocus = 0;
         return true;
      }

      this.focused = false;
      this.selectAll = false;
      MenuSceneScreen.Box[] controls = new MenuSceneScreen.Box[]{INPUT, ADD, COPY, RANDOM, MICROSOFT, BACK};

      for (int i = 1; i < controls.length; i++) {
         if (controls[i].hit(x, y) && e.button() == 0) {
            this.keyboardFocus = i;
            this.action(i);
            return true;
         }
      }

      if (new MenuSceneScreen.Box(28.0F, 198.0F, 238.0F, this.listHeight()).hit(x, y)) {
         List<AccountManager.Account> accounts = AccountManager.INSTANCE.accounts();

         for (int i = 0; i < accounts.size(); i++) {
            MenuSceneScreen.Box b = this.card(i);
            if (b.hit(x, y)) {
               String name = accounts.get(i).username();
               if (e.button() == 1) {
                  this.minecraft.keyboardHandler.setClipboard(name);
                  this.info("Copied " + name);
               } else if (x >= b.x() + 101.0F) {
                  if (this.pendingDelete.equals(name) && System.currentTimeMillis() < this.messageUntil) {
                     AccountManager.INSTANCE.remove(name);
                     this.pendingDelete = "";
                     this.info("Profile removed");
                  } else {
                     this.pendingDelete = name;
                     this.info("Click the same cross again to remove " + name);
                  }
               } else if (x >= b.x() + 87.0F) {
                  AccountManager.INSTANCE.toggleFavorite(name);
               } else {
                  AccountManager.INSTANCE.login(name);
                  this.info("Selected " + name);
                  this.pendingDelete = "";
               }

               return true;
            }
         }
      }

      return super.mouseClicked(e, twice);
   }

   public boolean mouseScrolled(double x, double y, double ax, double ay) {
      if (new MenuSceneScreen.Box(28.0F, 198.0F, 245.0F, this.listHeight()).hit(x / this.uiScale(), y / this.uiScale())) {
         this.targetScroll = Math.max(0.0F, Math.min(this.maxScroll(), this.targetScroll - (float)ay * 32.0F));
         return true;
      } else {
         return super.mouseScrolled(x, y, ax, ay);
      }
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() == 256) {
         this.onClose();
         return true;
      }

      if (e.key() == 258) {
         this.keyboardFocus = Math.floorMod(this.keyboardFocus + ((e.modifiers() & 1) != 0 ? -1 : 1), 6);
         this.focused = this.keyboardFocus == 0;
         return true;
      }

      if (e.key() != 257 && e.key() != 335) {
         if (this.focused) {
            boolean ctrl = (e.modifiers() & 2) != 0;
            if (ctrl && e.key() == 65) {
               this.selectAll = true;
               return true;
            }

            if (ctrl && e.key() == 67) {
               this.minecraft.keyboardHandler.setClipboard(this.input);
               return true;
            }

            if (ctrl && e.key() == 86) {
               String clean = this.minecraft.keyboardHandler.getClipboard().replaceAll("[^A-Za-z0-9_]", "");
               String next = (this.selectAll ? "" : this.input) + clean;
               this.input = next.substring(0, Math.min(16, next.length()));
               this.selectAll = false;
               return true;
            }

            if (e.key() == 259) {
               this.input = this.selectAll ? "" : this.input.substring(0, Math.max(0, this.input.length() - 1));
               this.selectAll = false;
               return true;
            }
         }

         return super.keyPressed(e);
      } else {
         this.action(this.keyboardFocus);
         return true;
      }
   }

   public boolean charTyped(CharacterEvent e) {
      if (this.focused) {
         String c = e.codepointAsString();
         if (c.matches("[A-Za-z0-9_]")) {
            if (this.selectAll) {
               this.input = "";
            }

            if (this.input.length() < 16) {
               this.input = this.input + c;
            }

            this.selectAll = false;
         }

         return true;
      } else {
         return super.charTyped(e);
      }
   }
}
