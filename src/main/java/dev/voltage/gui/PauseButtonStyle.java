package dev.voltage.gui;

import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.lwjgl.glfw.GLFW;

public final class PauseButtonStyle {
   private static final Map<AbstractWidget, PauseButtonStyle.State> STATES = new WeakHashMap<>();

   private PauseButtonStyle() {
   }

   public static boolean shouldUseVanillaWidgets() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.gui != null && minecraft.gui.screen() != null) {
         for (Class<?> type = minecraft.gui.screen().getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().startsWith("net.minecraft.client.gui.screens.") && !type.getName().equals("net.minecraft.client.gui.screens.Screen")) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static PauseButtonStyle.Visual draw(GuiGraphicsExtractor graphics, AbstractWidget button) {
      Minecraft minecraft = Minecraft.getInstance();
      PauseButtonStyle.State state = STATES.computeIfAbsent(button, ignored -> new PauseButtonStyle.State());
      double[] cursorX = new double[1];
      double[] cursorY = new double[1];
      GLFW.glfwGetCursorPos(minecraft.getWindow().handle(), cursorX, cursorY);
      float mouseX = (float)(cursorX[0] * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth());
      float mouseY = (float)(cursorY[0] * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight());
      boolean over = mouseX >= button.getX()
         && mouseX < button.getX() + button.getWidth()
         && mouseY >= button.getY()
         && mouseY < button.getY() + button.getHeight();
      boolean highlighted = over && button.active;
      boolean mouseDown = highlighted && GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), 0) == 1;
      float hover = state.hover.update(highlighted ? 1.0F : 0.0F, 12.0F);
      float press = state.press.update(mouseDown ? 1.0F : 0.0F, 18.0F);
      float inset = press * 0.72F;
      float lift = hover * 1.35F - press * 0.35F;
      float x = button.getX() + inset - hover * 0.45F;
      float y = button.getY() - lift + inset;
      float width = button.getWidth() - inset * 2.0F + hover * 0.9F;
      float height = button.getHeight() - inset * 2.0F;
      float radius = Math.min(6.0F, height * 0.3F);
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      int glass = button.active ? ColorUtil.rgba(22, 24, 34, 150) : ColorUtil.rgba(18, 19, 26, 112);
      int hoverGlass = ColorUtil.lerp(ColorUtil.rgba(42, 44, 58, 172), ColorUtil.withAlpha(Theme.ACCENT, 132), 0.26F);
      int buttonGlass = ColorUtil.lerp(glass, hoverGlass, hover);
      renderer.menuBlurRect(x, y, width, height, radius, 12.0F, buttonGlass);
      int textColor = !button.active
         ? ColorUtil.rgba(137, 140, 151, 210)
         : ColorUtil.lerp(ColorUtil.rgba(218, 220, 230, 255), ColorUtil.rgba(255, 255, 255, 255), hover);
      return new PauseButtonStyle.Visual(renderer, x, y, width, height, hover, textColor);
   }

   public static float fitTextSize(String text, float preferred, float maxWidth) {
      float width = Fonts.MEDIUM.width(text, preferred);
      return width <= maxWidth ? preferred : Math.max(7.0F, preferred * maxWidth / width);
   }

   private static final class State {
      private final Animation hover = new Animation(0.0F);
      private final Animation press = new Animation(0.0F);
   }

   public record Visual(
      Renderer2D renderer,
      float x,
      float y,
      float width,
      float height,
      float hover,
      int textColor
   ) {
      public Visual {
      }
   }
}
