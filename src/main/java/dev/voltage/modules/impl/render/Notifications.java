package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.client.NotificationManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

public final class Notifications extends Module {
   public static Notifications INSTANCE;
   private static final float CARD_HEIGHT = 14.5F;
   private static final float FONT_SIZE = 7.5F;
   private static final float PAD_X = 6.0F;
   private static final float SPACING = 3.5F;
   private static final float MIN_WIDTH = 50.0F;
   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(238, 241, 246, 255);
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 0.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 220.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 5.0, 0.0, 30.0, 0.5));
   private boolean dragging = false;
   private float dragOffsetX = 0.0F;
   private float dragOffsetY = 0.0F;
   private float currentWidth = 0.0F;
   private float currentHeight = 0.0F;
   private boolean centeredDefault = true;
   private long lastFrameNs = System.nanoTime();

   public Notifications() {
      super(
         "Notifications", "Уведомления: вкл/выкл модулей, ServerHelper (предмет не найден/кд/успех), ClickPearl, ElytraHelper.", Category.VISUALS, "Интерфейс"
      );
      INSTANCE = this;
      this.setEnabled(true);
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public void setX(float x) {
      this.xCoord.set(x);
      this.centeredDefault = false;
   }

   public float y() {
      return this.yCoord.get().floatValue();
   }

   public void setY(float y) {
      this.yCoord.set(y);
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

   public void setDragging(boolean dragging) {
      this.dragging = dragging;
   }

   public float getDragOffsetX() {
      return this.dragOffsetX;
   }

   public void setDragOffsetX(float dragOffsetX) {
      this.dragOffsetX = dragOffsetX;
   }

   public float getDragOffsetY() {
      return this.dragOffsetY;
   }

   public void setDragOffsetY(float dragOffsetY) {
      this.dragOffsetY = dragOffsetY;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.getWindow() != null) {
         long nowNs = System.nanoTime();
         float dt = (float)(nowNs - this.lastFrameNs) / 1.0E9F;
         this.lastFrameNs = nowNs;
         long now = System.currentTimeMillis();
         boolean showExample = mc.gui != null && mc.gui.screen() instanceof ChatScreen && NotificationManager.getActive().isEmpty();
         List<NotificationManager.Entry> entries;
         if (showExample) {
            entries = List.of(new NotificationManager.Entry("AttackAura", null, true, null, NotificationManager.Kind.ON, null, now, true));
         } else {
            entries = new ArrayList<>(NotificationManager.getActive());
         }

         if (entries.isEmpty()) {
            this.currentWidth = 0.0F;
            this.currentHeight = 0.0F;
         } else {
            FontRenderer textFont = Fonts.SF_SEMIBOLD;
            float maxBoxW = 50.0F;
            float[] boxWidths = new float[entries.size()];

            for (int i = 0; i < entries.size(); i++) {
               NotificationManager.Entry e = entries.get(i);
               String text = e.displayText();
               float textW = textFont.width(text, 7.5F);
               float boxW = 12.0F + textW;
               boxWidths[i] = boxW;
               maxBoxW = Math.max(maxBoxW, boxW);
            }

            float totalH = entries.size() * 14.5F + (entries.size() - 1) * 3.5F;
            float screenW = mc.getWindow().getGuiScaledWidth();
            float baseY = Math.round(this.y());
            float stackX;
            if (this.centeredDefault && !this.dragging) {
               stackX = Math.round((screenW - maxBoxW) * 0.5F);
               this.xCoord.set(stackX);
            } else {
               stackX = Math.round(this.x());
            }

            this.currentWidth = maxBoxW;
            this.currentHeight = totalH;
            if (!ClickGuiScreen.isOccludedByWindow(stackX, baseY, maxBoxW, totalH)) {
               float yOffset = 0.0F;

               for (int i = 0; i < entries.size(); i++) {
                  NotificationManager.Entry n = entries.get(i);
                  float boxW = boxWidths[i];
                  float boxH = 14.5F;
                  float x = stackX + (maxBoxW - boxW) * 0.5F;
                  float targetY = baseY + yOffset;
                  if (!Float.isFinite(n.animY)) {
                     n.animY = targetY;
                  } else {
                     n.animY = lerp(n.animY, targetY, Math.min(1.0F, dt * 10.0F));
                  }

                  float y = n.animY;
                  float alpha = this.computeAlpha(n, now);
                  n.lastAlpha = alpha;
                  if (alpha <= 0.01F) {
                     yOffset += boxH + 3.5F;
                  } else {
                     this.drawCard(renderer, textFont, n, x, y, boxW, boxH, alpha);
                     yOffset += boxH + 3.5F;
                  }
               }
            }
         }
      } else {
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
      }
   }

   private void drawCard(Renderer2D renderer, FontRenderer textFont, NotificationManager.Entry n, float x, float y, float boxW, float boxH, float alpha) {
      if (!(alpha <= 0.001F)) {
         if (!Float.isFinite(n.appearT)) {
            n.appearT = 0.0F;
         }

         n.appearT = Math.min(1.0F, n.appearT + 0.09F);
         float appear = Easing.outCubic(Easing.clamp01(n.appearT));
         float popT = Easing.clamp01(n.appearT);
         float popScale = (float)(1.0 + 0.34 * Math.pow(popT - 1.0, 3.0) + 0.3 * Math.pow(popT - 1.0, 2.0));
         float exitSink = n.dismissing ? (1.0F - alpha) * 2.5F : 0.0F;
         Matrix3x2fStack pose = renderer.poseStack();
         pose.pushMatrix();
         float scale = (0.88F + 0.12F * Mth.clamp(alpha, 0.0F, 1.0F)) * popScale;
         float centerX = x + boxW * 0.5F;
         float centerY = y + boxH * 0.5F;
         pose.translate(centerX, centerY);
         pose.scale(scale, scale);
         pose.translate(-centerX, -centerY);

         try {
            float radius = Math.min(this.rounding.get().floatValue(), boxH * 0.5F);
            float drawY = y - (1.0F - appear) * 3.0F + exitSink;
            renderer.shadow(x, drawY, boxW, boxH, radius, 6.0F, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alpha)));
            renderer.blurRect(this.liquid.get(), x, drawY, boxW, boxH, radius, ColorUtil.multiplyAlpha(PANEL_COLOR, alpha));
            int kindColor;
            if (n.kind == NotificationManager.Kind.ON) {
               kindColor = ColorUtil.rgba(80, 225, 140, 255);
            } else if (n.kind == NotificationManager.Kind.OFF) {
               kindColor = ColorUtil.rgba(255, 105, 105, 255);
            } else if (n.kind == NotificationManager.Kind.COOLDOWN) {
               kindColor = ColorUtil.rgba(255, 185, 75, 255);
            } else {
               kindColor = Theme.ACCENT;
            }

            float textX = x + 6.0F;
            float midY = drawY + boxH * 0.5F;
            String full = n.displayText();
            String accentPart = n.accentPart();
            if (accentPart != null && !accentPart.isEmpty() && full.contains(accentPart)) {
               int idx = full.indexOf(accentPart);
               String before = full.substring(0, idx);
               String match = full.substring(idx, idx + accentPart.length());
               String after = full.substring(idx + accentPart.length());
               float beforeW = before.isEmpty() ? 0.0F : textFont.width(before, 7.5F);
               float matchW = textFont.width(match, 7.5F);
               int normColor = ColorUtil.multiplyAlpha(TEXT_COLOR, Math.round(255.0F * alpha));
               int accentColor = ColorUtil.multiplyAlpha(kindColor, Math.round(255.0F * alpha));
               if (!before.isEmpty()) {
                  FontAlign.drawAtMid(textFont, renderer, before, textX, midY, 7.5F, normColor, 0.36F);
               }

               FontAlign.drawAtMid(textFont, renderer, match, textX + beforeW, midY, 7.5F, accentColor, 0.36F);
               if (!after.isEmpty()) {
                  FontAlign.drawAtMid(textFont, renderer, after, textX + beforeW + matchW, midY, 7.5F, normColor, 0.36F);
               }
            } else {
               int textColor = ColorUtil.multiplyAlpha(TEXT_COLOR, Math.round(255.0F * alpha));
               FontAlign.drawAtMid(textFont, renderer, full, textX, midY, 7.5F, textColor, 0.36F);
            }
         } finally {
            pose.popMatrix();
         }
      }
   }

   private float computeAlpha(NotificationManager.Entry n, long now) {
      if (n.sticky) {
         return 1.0F;
      } else if (n.dismissing) {
         float outAge = (float)(now - n.dismissTime);
         float fadeOut = 220.0F;
         return Math.max(0.0F, (1.0F - outAge / fadeOut) * n.lastAlpha);
      } else {
         long age = now - n.startTime;
         float fadeIn = 160.0F;
         float fadeOut = 220.0F;
         float duration = 2500.0F;
         if (age < 0L) {
            return 0.0F;
         } else if ((float)age < fadeIn) {
            return (float)age / fadeIn;
         } else if ((float)age > fadeIn + duration) {
            float outAge = (float)age - (fadeIn + duration);
            return Math.max(0.0F, 1.0F - outAge / fadeOut);
         } else {
            return 1.0F;
         }
      }
   }

   private static float lerp(float current, float target, float t) {
      return current + (target - current) * t;
   }
}
