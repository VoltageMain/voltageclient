package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.integrations.session.SessionInfo;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.render.font.RollingTextAnimation;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Watermark extends Module {
   public static Watermark INSTANCE;
   private static final float PILL_HEIGHT = 18.0F;
   private static final float PAD_X = 6.0F;
   private static final float LOGO_SIZE = 9.5F;
   private static final float TEXT_SIZE = 8.0F;
   private static final float ICON_SIZE = 7.2F;
   private static final float ICON_SLOT = 10.0F;
   private static final float ICON_TEXT_GAP = 3.0F;
   private static final float SECTION_GAP = 8.0F;
   private static final float PILL_GAP = 3.0F;
   private static final float LOGO_CENTER = 0.2891F;
   private static final float PERSON_CENTER = 0.4369F;
   private static final float WIFI_CENTER = 0.4369F;
   private static final float MONITOR_CENTER = 0.437F;
   private static final int PILL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(240, 243, 248, 255);
   public final BooleanSetting showFps = this.setting(new BooleanSetting("FPS", "Main", true));
   public final BooleanSetting showPing = this.setting(new BooleanSetting("Ping", "Main", true));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 9.0, 0.0, 30.0, 0.5));
   private final TextSetting elementOrder = this.setting(new TextSetting("Watermark order", "Position", "NAME,FPS,PING").visibleWhen(() -> false));
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   private final List<Watermark.Element> order = new ArrayList<>(List.of(Watermark.Element.NAME, Watermark.Element.FPS, Watermark.Element.PING));
   private final EnumMap<Watermark.Element, Float> visualXs = new EnumMap<>(Watermark.Element.class);
   private final EnumMap<Watermark.Element, Float> hitWidths = new EnumMap<>(Watermark.Element.class);
   private final EnumMap<Watermark.Element, Float> elementWidths = new EnumMap<>(Watermark.Element.class);
   private Watermark.Element draggedElement;
   private float elementDragOffsetX;
   private float elementDragMouseX;
   private long lastAnimationNanos;
   private final Watermark.Spring panelSpring = new Watermark.Spring(0.0F, 190.0F, 18.0F);
   private final Watermark.Spring widthSpring = new Watermark.Spring(0.0F, 170.0F, 20.0F);
   private long lastFrameNano = System.nanoTime();
   private float smoothFps;
   private float smoothPing;
   private float currentWidth = 100.0F;
   private float currentHeight = 18.0F;
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private final RollingTextAnimation fpsRollAnimation = new RollingTextAnimation(0.12F);
   private static final float SHEEN_PERIOD_SECONDS = 7.0F;

   public Watermark() {
      super("Watermark", "Shows the watermark on screen.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
      this.setEnabled(true);
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public void setX(float x) {
      this.xCoord.set(x);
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

   public boolean beginElementDrag(float mouseX, float mouseY) {
      if (!(mouseY < this.y()) && !(mouseY > this.y() + this.currentHeight)) {
         for (Watermark.Element element : this.visibleElements()) {
            Float left = this.visualXs.get(element);
            Float width = this.hitWidths.get(element);
            if (left != null && width != null && mouseX >= left && mouseX <= left + width) {
               this.draggedElement = element;
               this.elementDragOffsetX = mouseX - left;
               this.elementDragMouseX = mouseX;
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean isElementDragging() {
      return this.draggedElement != null;
   }

   public void updateElementDrag(float mouseX) {
      if (this.draggedElement != null) {
         this.elementDragMouseX = mouseX;
         List<Watermark.Element> visible = this.visibleElements();
         int oldVisible = visible.indexOf(this.draggedElement);
         int targetVisible = oldVisible;

         for (int i = 0; i < visible.size(); i++) {
            Watermark.Element other = visible.get(i);
            if (other != this.draggedElement) {
               Float left = this.visualXs.get(other);
               Float width = this.hitWidths.get(other);
               if (left != null && width != null && mouseX > left + width * 0.5F) {
                  targetVisible = Math.max(targetVisible, i);
               }

               if (left != null && width != null && mouseX < left + width * 0.5F) {
                  targetVisible = Math.min(targetVisible, i);
               }
            }
         }

         int old = this.order.indexOf(this.draggedElement);
         int target = this.order.indexOf(visible.get(targetVisible));
         if (old != target) {
            this.order.remove(old);
            this.order.add(target, this.draggedElement);
            this.saveElementOrder();
         }
      }
   }

   public void endElementDrag() {
      this.draggedElement = null;
      this.saveElementOrder();
   }

   private static int getPing(Minecraft mc) {
      try {
         if (mc.getConnection() != null && mc.player != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) {
               return Math.max(0, info.getLatency());
            }
         }
      } catch (Exception var2) {
      }

      return 0;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      long nano = System.nanoTime();
      float dt = Math.min(0.05F, Math.max(0.0F, (float)(nano - this.lastFrameNano) / 1.0E9F));
      this.lastFrameNano = nano;
      this.syncElementOrder();
      Minecraft mc = Minecraft.getInstance();
      float x = Math.round(this.x());
      float y = Math.round(this.y());
      FontRenderer text = Fonts.SF_SEMIBOLD;
      String name = SessionInfo.displayUsername();
      int currentFps = mc.getFps();
      this.smoothFps = this.smoothFps == 0.0F ? currentFps : this.smoothFps + (currentFps - this.smoothFps) * 0.08F;
      String fpsNum = String.valueOf(Math.round(this.smoothFps));
      int currentPing = getPing(mc);
      this.smoothPing = this.smoothPing == 0.0F ? currentPing : this.smoothPing + (currentPing - this.smoothPing) * 0.15F;
      String ping = Math.round(this.smoothPing) + "ms";
      float logoW = Fonts.LOGO.width("A", 9.5F);
      float logoPillW = logoW + 12.0F;
      float personIconW = Fonts.ICON1.width("a", 7.2F);
      float monitorIconW = Fonts.ICON1.width("d", 7.2F);
      float wifiIconW = Fonts.ICON1.width("c", 7.2F);
      float fpsNumW = this.fpsRollAnimation.getWidth(text, fpsNum, 8.0F);
      this.elementWidths.clear();
      this.elementWidths.put(Watermark.Element.NAME, 13.0F + text.width(name, 8.0F));
      this.elementWidths.put(Watermark.Element.FPS, 13.0F + fpsNumW + text.width("fps", 8.0F));
      this.elementWidths.put(Watermark.Element.PING, 13.0F + text.width(ping, 8.0F));
      List<Watermark.Element> visible = this.visibleElements();
      float sectionsW = 12.0F;

      for (int i = 0; i < visible.size(); i++) {
         sectionsW += this.elementWidths.get(visible.get(i));
         if (i + 1 < visible.size()) {
            sectionsW += 8.0F;
         }
      }

      float contentW = logoPillW + (visible.isEmpty() ? 0.0F : 3.0F + sectionsW);
      this.panelSpring.setTarget(1.0F);
      this.panelSpring.update(dt);
      this.widthSpring.setTarget(contentW);
      this.widthSpring.update(dt);
      float panelW = Math.max(1.0F, this.widthSpring.get());
      if (Math.abs(panelW - contentW) < 0.3F) {
         panelW = contentW;
      }

      this.currentWidth = panelW;
      this.currentHeight = 18.0F;
      if (!ClickGuiScreen.isOccludedByWindow(x, y, this.currentWidth, this.currentHeight)) {
         float alphaT = Easing.clamp01(this.panelSpring.get());
         float slide = (1.0F - alphaT) * -8.0F;
         float px = x + slide;
         float radius = Math.min(this.rounding.get().floatValue(), 9.0F);
         float midY = y + 9.0F;
         int logoColor = Theme.ACCENT;
         int iconColor = Theme.ACCENT;
         this.drawPill(renderer, px, y, logoPillW, radius, alphaT);
         float breathe = 1.0F + 0.045F * (float)Math.sin(nano * 2.0E-9);
         FontAlign.drawAtMid(Fonts.LOGO, renderer, "A", px + (logoPillW - logoW) * 0.5F, midY, 9.5F * breathe, logoColor, 0.2891F);
         if (!visible.isEmpty()) {
            float mainX = px + logoPillW + 3.0F;
            float mainW = panelW - logoPillW - 3.0F;
            this.drawPill(renderer, mainX, y, mainW, radius, alphaT);
            float targetX = mainX + 6.0F;
            float step = this.animationStep();

            for (int i = 0; i < visible.size(); i++) {
               Watermark.Element item = visible.get(i);
               float w = this.elementWidths.get(item);
               float oldX = this.visualXs.getOrDefault(item, targetX);
               float drawX = item == this.draggedElement ? this.elementDragMouseX - this.elementDragOffsetX : oldX + (targetX - oldX) * step;
               float minX = mainX + 6.0F;
               float maxX = mainX + mainW - 6.0F - w;
               drawX = Math.max(minX, Math.min(maxX, drawX));
               this.visualXs.put(item, drawX);
               this.hitWidths.put(item, w);
               this.drawElement(renderer, item, drawX, midY, iconColor, text, name, personIconW, fpsNum, fpsNumW, monitorIconW, ping, wifiIconW);
               targetX += w + 8.0F;
            }
         }
      }
   }

   private void drawPill(Renderer2D renderer, float px, float y, float w, float radius, float alphaT) {
      renderer.shadow(px, y, w, 18.0F, radius, 6.0F, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alphaT)));
      renderer.blurRect(this.liquid.get(), px, y, w, 18.0F, radius, ColorUtil.multiplyAlpha(PILL_COLOR, alphaT));
   }

   private void drawElement(
      Renderer2D renderer,
      Watermark.Element item,
      float x,
      float midY,
      int iconColor,
      FontRenderer text,
      String name,
      float personIconW,
      String fpsNum,
      float fpsNumW,
      float monitorIconW,
      String ping,
      float wifiIconW
   ) {
      switch (item) {
         case NAME:
            FontAlign.drawAtMid(Fonts.ICON1, renderer, "a", x + (10.0F - personIconW) * 0.5F, midY, 7.2F, iconColor, 0.4369F);
            FontAlign.drawAtMid(text, renderer, name, x + 10.0F + 3.0F, midY, 8.0F, TEXT_COLOR, 0.36F);
            break;
         case FPS:
            FontAlign.drawAtMid(Fonts.ICON1, renderer, "d", x + (10.0F - monitorIconW) * 0.5F, midY, 7.2F, iconColor, 0.437F);
            float numX = x + 10.0F + 3.0F;
            float top = FontAlign.top(text, 8.0F, midY, 0.36F);
            this.fpsRollAnimation.renderLeft(text, renderer, fpsNum, numX, top, 8.0F, TEXT_COLOR);
            FontAlign.drawAtMid(text, renderer, "fps", numX + fpsNumW, midY, 8.0F, TEXT_COLOR, 0.36F);
            break;
         case PING:
            FontAlign.drawAtMid(Fonts.ICON1, renderer, "c", x + (10.0F - wifiIconW) * 0.5F, midY, 7.2F, iconColor, 0.4369F);
            FontAlign.drawAtMid(text, renderer, ping, x + 10.0F + 3.0F, midY, 8.0F, TEXT_COLOR, 0.36F);
      }
   }

   private List<Watermark.Element> visibleElements() {
      List<Watermark.Element> result = new ArrayList<>(this.order);
      if (!this.showFps.get()) {
         result.remove(Watermark.Element.FPS);
      }

      if (!this.showPing.get()) {
         result.remove(Watermark.Element.PING);
      }

      return result;
   }

   private float animationStep() {
      long now = System.nanoTime();
      float dt = this.lastAnimationNanos == 0L ? 1.0F : Math.min(0.05F, (float)(now - this.lastAnimationNanos) / 1.0E9F);
      this.lastAnimationNanos = now;
      return 1.0F - (float)Math.exp(-dt * 18.0F);
   }

   private void syncElementOrder() {
      List<Watermark.Element> restored = new ArrayList<>();

      for (String value : this.elementOrder.get().split(",")) {
         try {
            Watermark.Element item = Watermark.Element.valueOf(value);
            if (!restored.contains(item)) {
               restored.add(item);
            }
         } catch (IllegalArgumentException var7) {
         }
      }

      for (Watermark.Element item : Watermark.Element.values()) {
         if (!restored.contains(item)) {
            restored.add(item);
         }
      }

      if (!restored.equals(this.order)) {
         this.order.clear();
         this.order.addAll(restored);
      }
   }

   private void saveElementOrder() {
      StringBuilder out = new StringBuilder();

      for (Watermark.Element item : this.order) {
         if (!out.isEmpty()) {
            out.append(',');
         }

         out.append(item.name());
      }

      this.elementOrder.set(out.toString());
   }

   private enum Element {
      NAME,
      FPS,
      PING;
   }

   private static final class Spring {
      private final float stiffness;
      private final float damping;
      private float value;
      private float velocity;
      private float target;

      Spring(float initial, float stiffness, float damping) {
         this.value = initial;
         this.target = initial;
         this.stiffness = stiffness;
         this.damping = damping;
      }

      void setTarget(float newTarget) {
         this.target = newTarget;
      }

      void update(float dt) {
         if (!(dt <= 0.0F)) {
            int steps = 3;
            float h = dt / steps;

            for (int i = 0; i < steps; i++) {
               float accel = (this.target - this.value) * this.stiffness - this.velocity * this.damping;
               this.velocity += accel * h;
               this.value = this.value + this.velocity * h;
            }

            if (this.target <= 0.0F && this.value < 0.0F) {
               this.value = 0.0F;
               this.velocity = 0.0F;
            }

            if (Math.abs(this.target - this.value) < 4.0E-4F && Math.abs(this.velocity) < 0.003F) {
               this.value = this.target;
               this.velocity = 0.0F;
            }
         }
      }

      float get() {
         return this.value;
      }
   }
}
