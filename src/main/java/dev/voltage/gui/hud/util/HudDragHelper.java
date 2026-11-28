package dev.voltage.gui.hud.util;

import dev.voltage.modules.impl.render.Armor;
import dev.voltage.modules.impl.render.ClawdPet;
import dev.voltage.modules.impl.render.Cooldowns;
import dev.voltage.modules.impl.render.KeyBinds;
import dev.voltage.modules.impl.render.MusicHud;
import dev.voltage.modules.impl.render.Notifications;
import dev.voltage.modules.impl.render.Potions;
import dev.voltage.modules.impl.render.ServerBinds;
import dev.voltage.modules.impl.render.TargetHud;
import dev.voltage.modules.impl.render.Watermark;
import dev.voltage.render.Renderer2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

public final class HudDragHelper {
   public static final float SNAP_THRESHOLD = 6.0F;
   private static final List<Float> verticalGuides = new ArrayList<>(4);
   private static final List<Float> horizontalGuides = new ArrayList<>(4);
   private static boolean hasSnap = false;
   private static HudDragHelper.Bounds activeDraggedBounds = null;

   private HudDragHelper() {
   }

   public static void beginFrame() {
      verticalGuides.clear();
      horizontalGuides.clear();
      hasSnap = false;
      activeDraggedBounds = null;
   }

   public static void clear() {
      beginFrame();
   }

   public static HudDragHelper.Pos constrain(float x, float y, float w, float h, Object exclude) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getWindow() == null) {
         return new HudDragHelper.Pos(x, y);
      }

      float sw = mc.getWindow().getGuiScaledWidth();
      float sh = mc.getWindow().getGuiScaledHeight();
      float maxX = Math.max(0.0F, sw - Math.max(0.0F, w));
      float maxY = Math.max(0.0F, sh - Math.max(0.0F, h));
      x = clamp(x, 0.0F, maxX);
      y = clamp(y, 0.0F, maxY);
      List<HudDragHelper.Bounds> others = collectOthers(exclude);
      List<float[]> xSnaps = new ArrayList<>(16);
      xSnaps.add(new float[]{0.0F, 0.0F});
      xSnaps.add(new float[]{maxX, sw});
      xSnaps.add(new float[]{(sw - w) * 0.5F, sw * 0.5F});

      for (HudDragHelper.Bounds o : others) {
         xSnaps.add(new float[]{o.left(), o.left()});
         xSnaps.add(new float[]{o.right() - w, o.right()});
         xSnaps.add(new float[]{o.centerX() - w * 0.5F, o.centerX()});
         xSnaps.add(new float[]{o.right(), o.right()});
         xSnaps.add(new float[]{o.left() - w, o.left()});
      }

      float bestDx = 7.0F;
      float bestX = x;
      float bestGuideX = Float.NaN;

      for (float[] s : xSnaps) {
         float candidate = clamp(s[0], 0.0F, maxX);
         float d = Math.abs(candidate - x);
         if (d < bestDx) {
            bestDx = d;
            bestX = candidate;
            bestGuideX = s[1];
         }
      }

      if (bestDx <= 6.0F) {
         x = bestX;
         addGuide(verticalGuides, bestGuideX);
         hasSnap = true;
      }

      List<float[]> ySnaps = new ArrayList<>(16);
      ySnaps.add(new float[]{0.0F, 0.0F});
      ySnaps.add(new float[]{maxY, sh});
      ySnaps.add(new float[]{(sh - h) * 0.5F, sh * 0.5F});

      for (HudDragHelper.Bounds o : others) {
         ySnaps.add(new float[]{o.top(), o.top()});
         ySnaps.add(new float[]{o.bottom() - h, o.bottom()});
         ySnaps.add(new float[]{o.centerY() - h * 0.5F, o.centerY()});
         ySnaps.add(new float[]{o.bottom(), o.bottom()});
         ySnaps.add(new float[]{o.top() - h, o.top()});
      }

      float bestDy = 7.0F;
      float bestY = y;
      float bestGuideY = Float.NaN;

      for (float[] s : ySnaps) {
         float candidate = clamp(s[0], 0.0F, maxY);
         float d = Math.abs(candidate - y);
         if (d < bestDy) {
            bestDy = d;
            bestY = candidate;
            bestGuideY = s[1];
         }
      }

      if (bestDy <= 6.0F) {
         y = bestY;
         addGuide(horizontalGuides, bestGuideY);
         hasSnap = true;
      }

      x = clamp(x, 0.0F, maxX);
      y = clamp(y, 0.0F, maxY);
      activeDraggedBounds = new HudDragHelper.Bounds(x, y, w, h);
      return new HudDragHelper.Pos(x, y);
   }

   public static void renderGuides(Renderer2D renderer) {
      if (hasSnap && (!verticalGuides.isEmpty() || !horizontalGuides.isEmpty())) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() != null) {
            float sw = mc.getWindow().getGuiScaledWidth();
            float sh = mc.getWindow().getGuiScaledHeight();
            int line = -637534209;

            for (float gx : verticalGuides) {
               renderer.rect(gx, 0.0F, 1.0F, sh, line);
            }

            for (float gy : horizontalGuides) {
               renderer.rect(0.0F, gy, sw, 1.0F, line);
            }
         }
      }
   }

   public static boolean hasActiveGuides() {
      return hasSnap;
   }

   public static List<HudDragHelper.Bounds> collectOthers(Object exclude) {
      List<HudDragHelper.Bounds> list = new ArrayList<>(8);
      addIfUsable(list, Watermark.INSTANCE, exclude);
      addIfUsable(list, Armor.INSTANCE, exclude);
      addIfUsable(list, KeyBinds.INSTANCE, exclude);
      addIfUsable(list, ClawdPet.INSTANCE, exclude);
      addIfUsable(list, Notifications.INSTANCE, exclude);
      addIfUsable(list, ServerBinds.INSTANCE, exclude);
      addIfUsable(list, TargetHud.INSTANCE, exclude);
      addIfUsable(list, Potions.INSTANCE, exclude);
      addIfUsable(list, Cooldowns.INSTANCE, exclude);
      addIfUsable(list, MusicHud.INSTANCE, exclude);
      return list;
   }

   private static void addIfUsable(List<HudDragHelper.Bounds> list, Object module, Object exclude) {
      if (module != null && module != exclude) {
         if (module instanceof Watermark m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof Armor m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof KeyBinds m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof ClawdPet m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof Notifications m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof ServerBinds m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof TargetHud m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof Potions m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof Cooldowns m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         } else if (module instanceof MusicHud m && m.isEnabled() && m.width() > 1.0F && m.height() > 1.0F) {
            list.add(new HudDragHelper.Bounds(m.x(), m.y(), m.width(), m.height()));
         }
      }
   }

   private static void addGuide(List<Float> guides, float value) {
      if (!Float.isNaN(value)) {
         for (float g : guides) {
            if (Math.abs(g - value) < 0.5F) {
               return;
            }
         }

         guides.add(value);
      }
   }

   private static float clamp(float v, float min, float max) {
      return Math.max(min, Math.min(max, v));
   }

   public record Bounds(float x, float y, float w, float h) {
      public Bounds {
      }

      public float left() {
         return this.x;
      }

      public float right() {
         return this.x + this.w;
      }

      public float top() {
         return this.y;
      }

      public float bottom() {
         return this.y + this.h;
      }

      public float centerX() {
         return this.x + this.w * 0.5F;
      }

      public float centerY() {
         return this.y + this.h * 0.5F;
      }
   }

   public record Pos(float x, float y) {
      public Pos {
      }
   }
}
