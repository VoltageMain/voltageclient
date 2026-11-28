package dev.voltage.gui;

import dev.voltage.modules.impl.render.Beautifully;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.joml.Matrix3x2fStack;

public final class InventoryAnimController {
   private static final Map<AbstractContainerScreen<?>, Animation> OPEN = Collections.synchronizedMap(new WeakHashMap<>());

   private InventoryAnimController() {
   }

   public static float updateAndGetProgress(AbstractContainerScreen<?> screen) {
      if (Beautifully.shouldAnimateInventory() && screen != null) {
         Animation anim = OPEN.computeIfAbsent(screen, s -> new Animation(0.0F));
         anim.spring(1.0F, 210.0F, 24.0F);
         float raw = Easing.clamp01(anim.value());
         return Math.min(1.05F, Easing.outBack(raw));
      } else {
         return 1.0F;
      }
   }

   public static boolean pushTransform(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, float progress) {
      return graphics != null && screen != null && !(progress >= 0.995F)
         ? pushTransform(graphics, screenLeft(screen), screenTop(screen), screenImageWidth(screen), screenImageHeight(screen), progress)
         : false;
   }

   public static boolean pushTransform(GuiGraphicsExtractor graphics, float left, float top, float width, float height, float progress) {
      if (graphics != null && !(progress >= 0.995F)) {
         float pivotX = left + width * 0.5F;
         float pivotY = top + height * 0.5F;
         float scale = 0.86F + Math.min(1.0F, progress) * 0.14F;
         float yOffset = 18.0F * (1.0F - Math.min(1.0F, progress));
         Matrix3x2fStack pose = graphics.pose();
         pose.pushMatrix();
         pose.translate(pivotX, pivotY + yOffset);
         pose.scale(scale, scale);
         pose.translate(-pivotX, -pivotY);
         return true;
      } else {
         return false;
      }
   }

   public static void popTransform(GuiGraphicsExtractor graphics) {
      if (graphics != null) {
         graphics.pose().popMatrix();
      }
   }

   private static float screenLeft(AbstractContainerScreen<?> screen) {
      return ((InventoryAnimController.ContainerGeometry)screen).voltage$leftPos();
   }

   private static float screenTop(AbstractContainerScreen<?> screen) {
      return ((InventoryAnimController.ContainerGeometry)screen).voltage$topPos();
   }

   private static float screenImageWidth(AbstractContainerScreen<?> screen) {
      return ((InventoryAnimController.ContainerGeometry)screen).voltage$imageWidth();
   }

   private static float screenImageHeight(AbstractContainerScreen<?> screen) {
      return ((InventoryAnimController.ContainerGeometry)screen).voltage$imageHeight();
   }

   public interface ContainerGeometry {
      int voltage$leftPos();

      int voltage$topPos();

      int voltage$imageWidth();

      int voltage$imageHeight();
   }
}
