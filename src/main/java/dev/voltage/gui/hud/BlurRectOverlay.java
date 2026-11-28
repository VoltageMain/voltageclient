package dev.voltage.gui.hud;

import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.lwjgl.glfw.GLFW;

public final class BlurRectOverlay implements HudElement {
   public static float x = 20.0F;
   public static float y = 20.0F;
   public static final float W = 140.0F;
   public static final float H = 80.0F;
   public static boolean dragging = false;
   public static float dragOffsetX;
   public static float dragOffsetY;
   public static boolean enabled = true;
   public static boolean liquid = false;
   private final Animation appear = new Animation(0.0F);

   public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
      if (enabled) {
         if (Minecraft.getInstance().gui.screen() == null) {
            updateDrag();
            float reveal = Easing.outBack(this.appear.update(1.0F, 8.5F));
            Renderer2D renderer = new Renderer2D(graphics, 1.0F);
            float drawW = 140.0F * Math.min(1.0F, reveal);
            float drawH = 80.0F * Math.min(1.0F, reveal);
            renderBlurRect(renderer, x, y + (1.0F - Math.min(1.0F, reveal)) * 10.0F, drawW, drawH);
         }
      }
   }

   public static void renderBlurRect(Renderer2D renderer, float x, float y, float w, float h) {
      float radius = 12.0F;
      int tintColor = 1712657685;
      renderer.blurRect(liquid, x, y, w, h, radius, tintColor);
   }

   public static void beginDrag(float mouseX, float mouseY) {
      if (!(mouseX < x) && !(mouseX > x + 140.0F) && !(mouseY < y) && !(mouseY > y + 80.0F)) {
         dragging = true;
         dragOffsetX = mouseX - x;
         dragOffsetY = mouseY - y;
      }
   }

   private static void updateDrag() {
      if (dragging) {
         Minecraft mc = Minecraft.getInstance();
         long window = mc.getWindow().handle();
         if (GLFW.glfwGetMouseButton(window, 0) != 1) {
            dragging = false;
         } else {
            double[] mouseX = new double[1];
            double[] mouseY = new double[1];
            GLFW.glfwGetCursorPos(window, mouseX, mouseY);
            float guiX = (float)(mouseX[0] * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
            float guiY = (float)(mouseY[0] * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
            x = Math.max(0.0F, Math.min(mc.getWindow().getGuiScaledWidth() - 140.0F, guiX - dragOffsetX));
            y = Math.max(0.0F, Math.min(mc.getWindow().getGuiScaledHeight() - 80.0F, guiY - dragOffsetY));
         }
      }
   }
}
