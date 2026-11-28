package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.KeyNames;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import dev.voltage.render.font.RollingTextAnimation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

public final class KeyBinds extends Module {
   public static KeyBinds INSTANCE;
   private static final float HEADER_HEIGHT = 14.5F;
   private static final float ROW_HEIGHT = 11.0F;
   private static final float GAP_Y = 2.0F;
   private static final float ROW_GAP = 1.0F;
   private static final float PAD_X = 4.0F;
   private static final float PAD_BOTTOM = 2.0F;
   private static final float HEADER_ICON_SIZE = 9.0F;
   private static final float NAME_BIND_GAP = 5.0F;
   private static final float TITLE_SIZE = 7.5F;
   private static final float NAME_SIZE = 7.5F;
   private static final float BIND_SIZE = 7.5F;
   private static final long STAGGER_MS = 45L;
   private static final long FLASH_MS = 520L;
   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(238, 241, 246, 255);
   private static final Set<String> EXAMPLE_KEYS = Set.of("Attack Aura", "Speed");
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 80.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final ModeSetting titleText = this.setting(new ModeSetting("Title", "Main", "Бинды", "Бинды", "Hotkeys", "KeyBinds", "Binds"));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 5.0, 0.0, 30.0, 0.5));
   private final Map<String, KeyBinds.RowAnim> rowAnimations = new LinkedHashMap<>();
   private final KeyBinds.Spring panelSpring = new KeyBinds.Spring(0.0F, 190.0F, 17.5F);
   private final KeyBinds.Spring widthSpring = new KeyBinds.Spring(0.0F, 170.0F, 20.0F);
   private long lastFrameNano = System.nanoTime();
   private boolean dragging = false;
   private float dragOffsetX = 0.0F;
   private float dragOffsetY = 0.0F;
   private float currentWidth = 0.0F;
   private float currentHeight = 0.0F;
   private final List<KeyBinds.RowSpec> cachedSpecs = new ArrayList<>();
   private final Set<String> activeKeys = new HashSet<>();
   private final List<String> toRemoveKeys = new ArrayList<>();

   public KeyBinds() {
      super("KeyBinds", "Отрисовывает бинды клавиш на экране.", Category.VISUALS, "Интерфейс");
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

   private List<KeyBinds.RowSpec> buildSpecs(boolean showExample) {
      this.cachedSpecs.clear();
      if (showExample) {
         this.cachedSpecs.add(new KeyBinds.RowSpec("Attack Aura", "Z"));
         this.cachedSpecs.add(new KeyBinds.RowSpec("Speed", "Y"));
      } else {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled() && module.bind() != -1) {
               this.cachedSpecs.add(new KeyBinds.RowSpec(module.name(), this.formatBind(module.bind())));
            }
         }
      }

      return this.cachedSpecs;
   }

   private void updateRowAnimations(List<KeyBinds.RowSpec> specs, long now, float dt) {
      this.activeKeys.clear();
      int index = 0;

      for (int i = 0; i < specs.size(); i++) {
         KeyBinds.RowSpec spec = specs.get(i);
         this.activeKeys.add(spec.key);
         KeyBinds.RowAnim anim = this.rowAnimations.get(spec.key);
         if (anim == null) {
            anim = new KeyBinds.RowAnim(now + index * 45L);
            this.rowAnimations.put(spec.key, anim);
         }

         anim.name = spec.name;
         anim.bind = spec.bind;
         index++;
      }

      this.toRemoveKeys.clear();

      for (Entry<String, KeyBinds.RowAnim> entry : this.rowAnimations.entrySet()) {
         String key = entry.getKey();
         KeyBinds.RowAnim anim = entry.getValue();
         boolean present = this.activeKeys.contains(key);
         float target = present && now >= anim.appearAt ? 1.0F : 0.0F;
         anim.spring.setTarget(target);
         anim.spring.update(dt);
         if (!present && anim.spring.settled() && anim.spring.get() <= 0.001F) {
            this.toRemoveKeys.add(key);
         }
      }

      for (int i = 0; i < this.toRemoveKeys.size(); i++) {
         this.rowAnimations.remove(this.toRemoveKeys.get(i));
      }
   }

   private float rowWidth(KeyBinds.RowSpec spec) {
      return 4.0F + Fonts.SF_SEMIBOLD.width(spec.name, 7.5F) + 5.0F + Fonts.SF_SEMIBOLD.width(spec.bind, 7.5F) + 4.0F;
   }

   private String formatBind(int key) {
      if (key == -1) {
         return "NONE";
      } else {
         String name = KeyNames.of(key);
         if (name != null && !name.isBlank() && !name.equalsIgnoreCase("n/a")) {
            name = name.replace("MOUSE", "MB").replace("CONTROL", "C").replace("LEFT", "L").replace("RIGHT", "R").replace("_", "");
            return name.substring(0, Math.min(name.length(), 10));
         } else {
            return "NONE";
         }
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      long now = System.currentTimeMillis();
      long nano = System.nanoTime();
      float dt = Math.min(0.05F, Math.max(0.0F, (float)(nano - this.lastFrameNano) / 1.0E9F));
      this.lastFrameNano = nano;
      Minecraft mc = Minecraft.getInstance();
      List<KeyBinds.RowSpec> realSpecs = this.buildSpecs(false);
      boolean onlyExamples = true;

      for (String key : this.rowAnimations.keySet()) {
         if (!EXAMPLE_KEYS.contains(key)) {
            onlyExamples = false;
            break;
         }
      }

      boolean chatOpen = mc.gui != null && mc.gui.screen() instanceof ChatScreen;
      boolean showExample = realSpecs.isEmpty() && chatOpen && (this.rowAnimations.isEmpty() || onlyExamples);
      List<KeyBinds.RowSpec> specs = showExample ? this.buildSpecs(true) : realSpecs;
      this.updateRowAnimations(specs, now, dt);
      boolean hasContent = !specs.isEmpty() || !this.rowAnimations.isEmpty();
      this.panelSpring.setTarget(hasContent ? 1.0F : 0.0F);
      this.panelSpring.update(dt);
      float panelT = this.panelSpring.get();
      if (panelT <= 0.01F) {
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
      } else {
         String title = this.titleText.get();
         float headerW = 4.0F + Fonts.SF_SEMIBOLD.width(title, 7.5F) + 3.0F + Fonts.HUD_ICONS.width("C", 9.0F) + 4.0F;
         float maxRowWidth = 0.0F;

         for (KeyBinds.RowSpec spec : specs) {
            maxRowWidth = Math.max(maxRowWidth, this.rowWidth(spec));
         }

         float contentW = Math.max(headerW, maxRowWidth);
         this.widthSpring.setTarget(contentW);
         this.widthSpring.update(dt);
         float panelW = Math.max(1.0F, this.widthSpring.get());
         if (Math.abs(panelW - contentW) < 0.3F) {
            panelW = contentW;
         }

         float totalRowHeight = 0.0F;

         for (KeyBinds.RowAnim anim : this.rowAnimations.values()) {
            float t = anim.spring.get();
            if (t > 0.01F) {
               totalRowHeight += t * 12.0F;
            }
         }

         if (totalRowHeight > 0.0F) {
            totalRowHeight--;
         }

         this.currentWidth = panelW;
         this.currentHeight = 14.5F + (totalRowHeight > 0.0F ? 2.0F + totalRowHeight + 2.0F : 0.0F);
         float x = Math.round(this.x());
         float y = Math.round(this.y());
         if (!ClickGuiScreen.isOccludedByWindow(x, y, this.currentWidth, this.currentHeight)) {
            float alphaT = Easing.clamp01(panelT);
            float slide = (1.0F - alphaT) * -7.0F;
            float px = x + slide;
            float radius = this.rounding.get().floatValue();
            renderer.shadow(px, y, panelW, this.currentHeight, radius, 6.0F, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alphaT)));
            renderer.blurRect(this.liquid.get(), px, y, panelW, this.currentHeight, radius, ColorUtil.multiplyAlpha(PANEL_COLOR, alphaT));
            this.drawHeader(renderer, px, panelW, y, title, alphaT);
            if (totalRowHeight > 0.0F) {
               this.drawSeparator(renderer, px, panelW, y, alphaT);
            }

            float rowsClipH = this.currentHeight - 14.5F;
            if (rowsClipH > 0.0F) {
               renderer.pushScissor(px, y + 14.5F, panelW, rowsClipH);
               float rowY = y + 14.5F + 2.0F;

               for (Entry<String, KeyBinds.RowAnim> entry : this.rowAnimations.entrySet()) {
                  KeyBinds.RowAnim anim = entry.getValue();
                  float t = anim.spring.get();
                  this.drawKeyRow(renderer, px, panelW, rowY, anim, t, alphaT, now);
                  rowY += Math.max(0.0F, t) * 12.0F;
               }

               renderer.popScissor();
            }
         }
      }
   }

   private void drawHeader(Renderer2D renderer, float px, float panelW, float y, String title, float alphaT) {
      if (!(alphaT <= 0.01F)) {
         float midY = y + 7.25F;
         int titleColor = ColorUtil.multiplyAlpha(TEXT_COLOR, Math.round(255.0F * alphaT));
         FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, title, px + 4.0F, midY, 7.5F, titleColor, 0.36F);
         float iconX = px + panelW - 4.0F - 8.4096F;
         int iconColor = ColorUtil.multiplyAlpha(Theme.ACCENT, Math.round(255.0F * alphaT));
         FontAlign.drawAtMid(Fonts.HUD_ICONS, renderer, "C", iconX, midY, 9.0F, iconColor, 0.44F);
      }
   }

   private void drawSeparator(Renderer2D renderer, float px, float panelW, float y, float alphaT) {
      if (!(alphaT <= 0.01F)) {
         float sepY = y + 14.5F + 1.0F - 0.25F;
         float sepW = panelW - 8.0F;
         int fade = Math.round(6.0F * alphaT);
         int peak = Math.round(16.0F * alphaT);
         int edge = ColorUtil.rgba(255, 255, 255, fade);
         int mid = ColorUtil.rgba(255, 255, 255, peak);
         renderer.horizontalGradient(px + 4.0F, sepY, sepW * 0.5F, 0.5F, 0.0F, edge, mid);
         renderer.horizontalGradient(px + 4.0F + sepW * 0.5F, sepY, sepW * 0.5F, 0.5F, 0.0F, mid, edge);
      }
   }

   private void drawKeyRow(Renderer2D renderer, float px, float panelW, float rowY, KeyBinds.RowAnim state, float anim, float panelAlpha, long now) {
      if (!(anim <= 0.01F)) {
         rowY = Math.round(rowY);
         float revealH = Math.min(11.0F, Math.max(0.0F, anim) * 12.0F);
         if (!(revealH <= 0.1F)) {
            float rowCenterY = rowY + 5.5F;
            float alpha = panelAlpha;
            int textAlpha = Math.round(255.0F * alpha);
            renderer.pushScissor(px, rowY, panelW, revealH);
            float nameX = px + 4.0F;
            int nameColor = ColorUtil.multiplyAlpha(TEXT_COLOR, textAlpha);
            FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, state.name, nameX, rowCenterY, 7.5F, nameColor, 0.36F);
            int bindColor = ColorUtil.multiplyAlpha(Theme.ACCENT, textAlpha);
            float rollW = state.bindRoll.getWidth(Fonts.SF_SEMIBOLD, state.bind, 7.5F);
            float bindX = px + panelW - 4.0F - rollW;
            float bindTop = FontAlign.top(Fonts.SF_SEMIBOLD, 7.5F, rowCenterY, 0.36F);
            state.bindRoll.renderLeft(Fonts.SF_SEMIBOLD, renderer, state.bind, bindX, bindTop, 7.5F, bindColor);
            renderer.popScissor();
         }
      }
   }

   private static final class RowAnim {
      final KeyBinds.Spring spring = new KeyBinds.Spring(0.0F, 260.0F, 16.0F);
      final RollingTextAnimation bindRoll = new RollingTextAnimation(0.15F);
      final long appearAt;
      String name = "";
      String bind = "";

      RowAnim(long appearAt) {
         this.appearAt = appearAt;
      }
   }

   private static final class RowSpec {
      final String key;
      final String name;
      final String bind;

      RowSpec(String key, String bind) {
         this.key = key;
         this.name = key;
         this.bind = bind;
      }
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

      boolean settled() {
         return Math.abs(this.target - this.value) < 0.001F && Math.abs(this.velocity) < 0.01F;
      }
   }
}
