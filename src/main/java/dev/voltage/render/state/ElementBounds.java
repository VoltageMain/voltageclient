package dev.voltage.render.state;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fc;

public final class ElementBounds {
   private ElementBounds() {
   }

   public static ScreenRectangle of(Matrix3x2fc pose, float x0, float y0, float x1, float y1, @Nullable ScreenRectangle scissor) {
      float m00 = pose.m00();
      float m01 = pose.m01();
      float m10 = pose.m10();
      float m11 = pose.m11();
      float m20 = pose.m20();
      float m21 = pose.m21();
      float ax = m00 * x0 + m10 * y0 + m20;
      float ay = m01 * x0 + m11 * y0 + m21;
      float bx = m00 * x1 + m10 * y0 + m20;
      float by = m01 * x1 + m11 * y0 + m21;
      float cx = m00 * x1 + m10 * y1 + m20;
      float cy = m01 * x1 + m11 * y1 + m21;
      float dx = m00 * x0 + m10 * y1 + m20;
      float dy = m01 * x0 + m11 * y1 + m21;
      float minX = Math.min(Math.min(ax, bx), Math.min(cx, dx));
      float minY = Math.min(Math.min(ay, by), Math.min(cy, dy));
      float maxX = Math.max(Math.max(ax, bx), Math.max(cx, dx));
      float maxY = Math.max(Math.max(ay, by), Math.max(cy, dy));
      int ix = (int)Math.floor(minX);
      int iy = (int)Math.floor(minY);
      int iw = (int)Math.ceil(maxX) - ix;
      int ih = (int)Math.ceil(maxY) - iy;
      ScreenRectangle bounds = new ScreenRectangle(ix, iy, Math.max(iw, 0), Math.max(ih, 0));
      if (scissor == null) {
         return bounds;
      }

      ScreenRectangle clipped = bounds.intersection(scissor);
      return clipped == null ? ScreenRectangle.empty() : clipped;
   }
}
