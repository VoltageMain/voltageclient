package dev.voltage.gui.hud;

import dev.voltage.api.storages.Waypoint;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import dev.voltage.render.state.TransformedImageElement;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

public final class GpsOverlay implements HudElement {
   private final Map<Waypoint, GpsOverlay.MarkerState> markers = new IdentityHashMap<>();
   private long lastFrameNanos = System.nanoTime();
   private static final float APPEAR_RATE = 4.0F;

   public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         long now = System.nanoTime();
         float dt = Mth.clamp((float)(now - this.lastFrameNanos) / 1.0E9F, 1.0E-4F, 0.1F);
         this.lastFrameNanos = now;
         List<Waypoint> waypoints = ClientCore.INSTANCE.waypoints().getWaypoints();

         for (GpsOverlay.MarkerState s : this.markers.values()) {
            s.present = false;
         }

         int screenW = mc.getWindow().getGuiScaledWidth();
         float centerX = screenW * 0.5F;
         float startY = mc.getWindow().getGuiScaledHeight() * 0.25F;
         int N = waypoints.size();
         float availableWidth = Math.max(0.0F, screenW - 24.0F);
         float spacing = N > 1 ? Math.min(80.0F, availableWidth / (N - 1)) : 0.0F;
         float startX = centerX - (N - 1) * spacing * 0.5F;

         for (int i = 0; i < N; i++) {
            Waypoint wp = waypoints.get(i);
            GpsOverlay.MarkerState s = this.markers.computeIfAbsent(wp, ignored -> new GpsOverlay.MarkerState());
            s.present = true;
            s.x = startX + i * spacing;
         }

         int themeColor = Theme.ACCENT;
         float cameraYaw = mc.gameRenderer.mainCamera().yRot();
         Renderer2D renderer = new Renderer2D(graphics, 1.0F);
         Iterator<Entry<Waypoint, GpsOverlay.MarkerState>> it = this.markers.entrySet().iterator();

         while (it.hasNext()) {
            Entry<Waypoint, GpsOverlay.MarkerState> entry = it.next();
            Waypoint wp = entry.getKey();
            GpsOverlay.MarkerState s = entry.getValue();
            boolean exiting = !s.present;
            float dir = exiting ? -1.0F : 1.0F;
            s.appear = Mth.clamp(s.appear + dir * 4.0F * dt, 0.0F, 1.0F);
            if (exiting && s.appear <= 0.002F) {
               it.remove();
            } else {
               float p = s.appear;
               float alpha = Easing.outCubic(p);
               int color = ColorUtil.withAlpha(themeColor, Math.round(alpha * 255.0F));
               double deltaX = wp.getX() - mc.player.getX();
               double deltaZ = wp.getZ() - mc.player.getZ();
               int distance = Math.round(Mth.sqrt((float)(deltaX * deltaX + deltaZ * deltaZ)));
               float waypointYaw = (float)(-Math.toDegrees(Math.atan2(deltaX, deltaZ)));
               float relativeYaw = Mth.wrapDegrees(waypointYaw - cameraYaw);
               if (!s.yawInit) {
                  s.animYaw = relativeYaw;
                  s.yawInit = true;
               }

               s.animYaw = s.animYaw + Mth.wrapDegrees(relativeYaw - s.animYaw) * 0.18F;
               float markerYOffset = exiting ? (1.0F - p) * 10.0F : (1.0F - Easing.outCubic(p)) * -10.0F;
               float markerY = startY + markerYOffset;
               float x = s.x;
               String nameText = wp.getName();
               float nameSize = 9.5F;
               float nameWidth = Fonts.REGULAR.width(nameText, nameSize);
               Fonts.REGULAR.draw(renderer, nameText, x - nameWidth * 0.5F, markerY - 14.0F, nameSize, color);
               String distanceText = distance + "m";
               float distSize = 8.5F;
               float distWidth = Fonts.REGULAR.width(distanceText, distSize);
               Fonts.REGULAR.draw(renderer, distanceText, x - distWidth * 0.5F, markerY - 4.0F, distSize, ColorUtil.withAlpha(-1, Math.round(alpha * 255.0F)));
               float arrowBaseY = markerY + 12.0F;
               float arrowX = x;
               float arrowY = arrowBaseY;
               float scalePop = Math.max(0.0F, exiting ? p : Easing.outBack(p));
               float arrowSize = 39.0F * scalePop;
               this.drawRotatedImage(renderer, "textures/arrows/arrow.png", arrowX, arrowY, arrowSize, arrowSize, s.animYaw, themeColor, alpha);
            }
         }
      }
   }

   private void drawRotatedImage(Renderer2D renderer, String assetPath, float cx, float cy, float w, float h, float angleDegrees, int baseColor, float alpha) {
      int rawR = baseColor >> 16 & 0xFF;
      int rawG = baseColor >> 8 & 0xFF;
      int rawB = baseColor & 0xFF;
      int baseA = baseColor >>> 24 & 0xFF;
      int max = Math.max(rawR, Math.max(rawG, rawB));
      int r;
      int g;
      int b;
      if (max <= 0) {
         b = 255;
         g = 255;
         r = 255;
      } else {
         float scale = 240.0F / max;
         int brR = Math.min(255, Math.round(rawR * scale));
         int brG = Math.min(255, Math.round(rawG * scale));
         int brB = Math.min(255, Math.round(rawB * scale));
         r = Math.round(brR * 0.8F + 51.0F);
         g = Math.round(brG * 0.8F + 51.0F);
         b = Math.round(brB * 0.8F + 51.0F);
      }

      int a = Math.round(baseA / 255.0F * alpha * 255.0F);
      if (a > 0) {
         int tint = ColorUtil.rgba(r, g, b, a);
         TextureCache.TextureHandle handle = TextureCache.get(assetPath);
         if (handle != null && handle.view() != null) {
            float hw = w * 0.5F;
            float hh = h * 0.5F;
            float rad = (float)Math.toRadians(angleDegrees);
            float cos = (float)Math.cos(rad);
            float sin = (float)Math.sin(rad);
            float x0 = cx - hw * cos + hh * sin;
            float y0 = cy - hw * sin - hh * cos;
            float x1 = cx - hw * cos - hh * sin;
            float y1 = cy - hw * sin + hh * cos;
            float x2 = cx + hw * cos - hh * sin;
            float y2 = cy + hw * sin + hh * cos;
            float x3 = cx + hw * cos + hh * sin;
            float y3 = cy + hw * sin - hh * cos;
            renderer.submit(
               new TransformedImageElement(
                  renderer.pose(), handle.view(), handle.sampler(), x0, y0, x1, y1, x2, y2, x3, y3, 0.0F, 0.0F, 1.0F, 1.0F, tint, renderer.scissor()
               )
            );
         }
      }
   }

   private static final class MarkerState {
      private float appear;
      private float animYaw;
      private float x;
      private boolean yawInit;
      private boolean present;
   }
}
