package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.lwjgl.glfw.GLFW;

public final class ClawdPet extends Module {
   public static ClawdPet INSTANCE;
   private static final String[] THOUGHTS = new String[]{"мяу!", "я тут", "хмм...", "z-z-z", "✨"};
   private static final float BASE_W = 100.0F;
   private static final float BASE_H = 94.0F;
   private static final float SPRITE_W = 90.0F;
   private static final float SPRITE_H = 68.0F;
   private static final int[] WALK_DURATIONS = new int[]{80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 80};
   private static final int[] WAVE_DURATIONS = new int[]{80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 80};
   private static final int[] JUMP_DURATIONS = new int[]{80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 80, 80, 90, 90};
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 32.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 72.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting size = this.setting(new SliderSetting("Size", "Main", 1.0, 0.65, 1.8, 0.05));
   public final BooleanSetting animations = this.setting(new BooleanSetting("Animations", "Main", true));
   public final BooleanSetting thoughtBubble = this.setting(new BooleanSetting("Thought bubble", "Main", true));
   public final BooleanSetting reactToCursor = this.setting(new BooleanSetting("React to cursor", "Main", true));
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private float currentWidth = 100.0F;
   private float currentHeight = 94.0F;
   private final long bornAt = System.currentTimeMillis();
   private long lastThoughtAt = this.bornAt;
   private int thoughtIndex;

   public ClawdPet() {
      super("ClawdPet", "Официальный анимированный Clawd на HUD.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
      this.setEnabled(true);
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public float y() {
      return this.yCoord.get().floatValue();
   }

   public void setX(float value) {
      this.xCoord.set(value);
   }

   public void setY(float value) {
      this.yCoord.set(value);
   }

   public float width() {
      return this.currentWidth;
   }

   public float height() {
      return this.currentHeight;
   }

   public boolean isDragging() {
      return this.dragging;
   }

   public void setDragging(boolean value) {
      this.dragging = value;
   }

   public float getDragOffsetX() {
      return this.dragOffsetX;
   }

   public void setDragOffsetX(float value) {
      this.dragOffsetX = value;
   }

   public float getDragOffsetY() {
      return this.dragOffsetY;
   }

   public void setDragOffsetY(float value) {
      this.dragOffsetY = value;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getWindow() != null) {
         float scale = this.size.get().floatValue();
         this.currentWidth = 100.0F * scale;
         this.currentHeight = 94.0F * scale;
         float screenW = mc.getWindow().getGuiScaledWidth();
         float screenH = mc.getWindow().getGuiScaledHeight();
         float px = clamp(this.x(), 0.0F, Math.max(0.0F, screenW - this.currentWidth));
         float py = clamp(this.y(), 0.0F, Math.max(0.0F, screenH - this.currentHeight));
         if (!this.dragging) {
            if (px != this.x()) {
               this.setX(px);
            }

            if (py != this.y()) {
               this.setY(py);
            }
         }

         if (!ClickGuiScreen.isOccludedByWindow(px, py, this.currentWidth, this.currentHeight)) {
            long now = System.currentTimeMillis();
            long age = now - this.bornAt;
            if (this.thoughtBubble.get() && now - this.lastThoughtAt > 7600L) {
               this.thoughtIndex = (this.thoughtIndex + 1) % THOUGHTS.length;
               this.lastThoughtAt = now;
            }

            ClawdPet.AnimationFrame frame = this.chooseFrame(mc, age, now);
            float bob = frame.name.equals("still") ? (float)Math.sin(age * 0.0042) * 1.4F * scale : 0.0F;
            float spriteX = px + 5.0F * scale;
            float spriteY = py + 24.0F * scale + bob;
            float spriteW = 90.0F * scale;
            float spriteH = 68.0F * scale;
            renderer.rounded(px + 22.0F * scale, py + 89.0F * scale, 56.0F * scale, 4.0F * scale, 2.0F * scale, ColorUtil.rgba(0, 0, 0, 46));
            if (frame.name.equals("still")) {
               renderer.imageNearest("textures/gui/clawd/still.png", spriteX, spriteY, spriteW, spriteH, -1);
            } else {
               float u0 = (float)frame.index / frame.count;
               float u1 = (float)(frame.index + 1) / frame.count;
               renderer.imageNearestRegion("textures/gui/clawd/" + frame.name + ".png", spriteX, spriteY, spriteW, spriteH, u0, 0.0F, u1, 1.0F, -1);
            }

            this.drawThought(renderer, px, py, scale, now, mc.gui != null && mc.gui.screen() instanceof ChatScreen);
         }
      }
   }

   private ClawdPet.AnimationFrame chooseFrame(Minecraft mc, long age, long now) {
      if (!this.animations.get()) {
         return new ClawdPet.AnimationFrame("still", 0, 1);
      } else if (this.reactToCursor.get() && this.isCursorOverPet(mc)) {
         int index = frameAt(now - this.bornAt, WAVE_DURATIONS);
         return new ClawdPet.AnimationFrame("wave", index, WAVE_DURATIONS.length);
      } else {
         long cycle = age % 18000L;
         if (cycle < 5200L) {
            return new ClawdPet.AnimationFrame("still", 0, 1);
         } else if (cycle < 10000L) {
            long local = cycle - 5200L;
            return new ClawdPet.AnimationFrame("walk", frameAt(local, WALK_DURATIONS), WALK_DURATIONS.length);
         } else if (cycle < 13000L) {
            long local = cycle - 10000L;
            return new ClawdPet.AnimationFrame("wave", frameAt(local, WAVE_DURATIONS), WAVE_DURATIONS.length);
         } else if (cycle < 15600L) {
            long local = cycle - 13000L;
            return new ClawdPet.AnimationFrame("jump", frameAt(local, JUMP_DURATIONS), JUMP_DURATIONS.length);
         } else {
            return new ClawdPet.AnimationFrame("still", 0, 1);
         }
      }
   }

   private boolean isCursorOverPet(Minecraft mc) {
      double[] cursorX = new double[1];
      double[] cursorY = new double[1];
      GLFW.glfwGetCursorPos(mc.getWindow().handle(), cursorX, cursorY);
      float mx = (float)(cursorX[0] * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
      float my = (float)(cursorY[0] * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
      float scale = this.size.get().floatValue();
      return mx >= this.x() + 5.0F * scale && mx <= this.x() + 95.0F * scale && my >= this.y() + 24.0F * scale && my <= this.y() + 92.0F * scale;
   }

   private static int frameAt(long elapsedMs, int[] durations) {
      int total = 0;

      for (int duration : durations) {
         total += duration;
      }

      int time = Math.floorMod(elapsedMs, total);

      for (int i = 0; i < durations.length; i++) {
         if (time < durations[i]) {
            return i;
         }

         time -= durations[i];
      }

      return durations.length - 1;
   }

   private void drawThought(Renderer2D renderer, float x, float y, float scale, long now, boolean chatOpen) {
      if (this.thoughtBubble.get()) {
         String text = chatOpen ? "?" : THOUGHTS[this.thoughtIndex];
         float fontSize = 7.0F * scale;
         float textW = Fonts.SF_SEMIBOLD.width(text, fontSize);
         float padX = 5.5F * scale;
         float padY = 3.2F * scale;
         float bubbleW = textW + padX * 2.0F;
         float bubbleH = fontSize + padY * 2.0F;
         float radius = 6.0F * scale;
         float spriteCX = x + 50.0F * scale;
         float bubbleX = clamp(spriteCX - bubbleW * 0.5F, x, x + 100.0F * scale - bubbleW);
         float bubbleY = y + 24.0F * scale - bubbleH - 4.0F * scale;
         float fade = clamp((float)(now - this.lastThoughtAt) / 160.0F, 0.0F, 1.0F);
         fade = fade * fade * (3.0F - 2.0F * fade);
         int bg = ColorUtil.multiplyAlpha(ColorUtil.rgba(22, 22, 26, 245), fade);
         int border = ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 34), fade);
         int fg = ColorUtil.multiplyAlpha(ColorUtil.rgba(240, 240, 244, 255), fade);
         renderer.shadow(bubbleX, bubbleY, bubbleW, bubbleH, radius, 3.0F * scale, ColorUtil.multiplyAlpha(805306368, fade));
         renderer.rounded(bubbleX, bubbleY, bubbleW, bubbleH, radius, bg);
         renderer.roundedOutline(bubbleX, bubbleY, bubbleW, bubbleH, radius, Math.max(0.75F, 0.75F * scale), border);
         FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, text, bubbleX + padX, bubbleY + bubbleH * 0.5F, fontSize, fg, 0.36F);
      }
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private record AnimationFrame(String name, int index, int count) {
      private AnimationFrame {
      }
   }
}
