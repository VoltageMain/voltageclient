package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class Potions extends Module {
   public static Potions INSTANCE;
   private static final float HEADER_HEIGHT = 14.5F;
   private static final float ROW_HEIGHT = 11.0F;
   private static final float GAP_Y = 2.0F;
   private static final float ROW_GAP = 1.0F;
   private static final float PAD_X = 4.0F;
   private static final float PAD_BOTTOM = 2.0F;
   private static final float ICON_SIZE = 6.2F;
   private static final float HEADER_FLASK_SIZE = 9.0F;
   private static final float EFFECT_ICON_SIZE = 7.8F;
   private static final float EFFECT_ICON_GAP = 2.5F;
   private static final float NAME_TIMER_GAP = 5.0F;
   private static final float TITLE_SIZE = 7.5F;
   private static final float NAME_SIZE = 7.5F;
   private static final float DURATION_SIZE = 7.5F;
   private static final long STAGGER_MS = 45L;
   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(238, 241, 246, 255);
   private static final float POTION_ICON_CENTER = 0.4414F;
   private static final Set<MobEffect> EXAMPLE_EFFECTS = Set.of(
      (MobEffect)MobEffects.SPEED.value(),
      (MobEffect)MobEffects.STRENGTH.value(),
      (MobEffect)MobEffects.ABSORPTION.value(),
      (MobEffect)MobEffects.RESISTANCE.value(),
      (MobEffect)MobEffects.FIRE_RESISTANCE.value()
   );
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 150.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final ModeSetting titleText = this.setting(new ModeSetting("Title", "Main", "Зелья", "Зелья", "Potions", "Effect's", "Effects"));
   public final ModeSetting levelFormat = this.setting(new ModeSetting("Level Format", "Main", "Arabic", "Arabic", "Roman"));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 5.0, 0.0, 30.0, 0.5));
   private final Map<MobEffect, Potions.RowAnim> rowAnimations = new LinkedHashMap<>();
   private final Potions.Spring panelSpring = new Potions.Spring(0.0F, 190.0F, 17.5F);
   private final Potions.Spring widthSpring = new Potions.Spring(0.0F, 170.0F, 20.0F);
   private long lastFrameNano = System.nanoTime();
   private boolean dragging = false;
   private float dragOffsetX = 0.0F;
   private float dragOffsetY = 0.0F;
   private float currentWidth = 0.0F;
   private float currentHeight = 0.0F;
   private final List<MobEffectInstance> cachedEffects = new ArrayList<>();
   private final List<Potions.RowSpec> cachedSpecs = new ArrayList<>();
   private final Set<MobEffect> activeEffects = new HashSet<>();
   private final List<MobEffect> toRemoveEffects = new ArrayList<>();
   private static final Comparator<MobEffectInstance> EFFECT_COMPARATOR = (e1, e2) -> {
      if (e1.isInfiniteDuration() && !e2.isInfiniteDuration()) {
         return -1;
      } else if (!e1.isInfiniteDuration() && e2.isInfiniteDuration()) {
         return 1;
      } else {
         return e1.isInfiniteDuration() && e2.isInfiniteDuration() ? 0 : Integer.compare(e2.getDuration(), e1.getDuration());
      }
   };

   public Potions() {
      super("Potions", "Отрисовывает активные эффекты зелий.", Category.VISUALS, "Интерфейс");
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

   private List<MobEffectInstance> getSortedEffects() {
      Minecraft mc = Minecraft.getInstance();
      this.cachedEffects.clear();
      if (mc.player == null) {
         return this.cachedEffects;
      }

      try {
         this.cachedEffects.addAll(mc.player.getActiveEffects());
      } catch (Exception e) {
         for (MobEffectInstance inst : mc.player.getActiveEffects().toArray(new MobEffectInstance[0])) {
            if (inst != null) {
               this.cachedEffects.add(inst);
            }
         }
      }

      this.cachedEffects.sort(EFFECT_COMPARATOR);
      return this.cachedEffects;
   }

   private List<Potions.RowSpec> buildSpecs(List<MobEffectInstance> activeEffects, boolean showExample) {
      this.cachedSpecs.clear();
      if (showExample) {
         this.cachedSpecs.add(new Potions.RowSpec((MobEffect)MobEffects.SPEED.value(), MobEffects.SPEED, "Скорость 3", "09:07", false, Integer.MAX_VALUE));
         this.cachedSpecs.add(new Potions.RowSpec((MobEffect)MobEffects.STRENGTH.value(), MobEffects.STRENGTH, "Сила 3", "09:07", false, Integer.MAX_VALUE));
         this.cachedSpecs
            .add(new Potions.RowSpec((MobEffect)MobEffects.ABSORPTION.value(), MobEffects.ABSORPTION, "Поглощение 4", "01:47", false, Integer.MAX_VALUE));
         this.cachedSpecs
            .add(new Potions.RowSpec((MobEffect)MobEffects.RESISTANCE.value(), MobEffects.RESISTANCE, "Сопротивление", "04:47", false, Integer.MAX_VALUE));
         this.cachedSpecs
            .add(
               new Potions.RowSpec(
                  (MobEffect)MobEffects.FIRE_RESISTANCE.value(), MobEffects.FIRE_RESISTANCE, "Огнестойкость", "06:07", false, Integer.MAX_VALUE
               )
            );
      } else {
         for (int i = 0; i < activeEffects.size(); i++) {
            MobEffectInstance instance = activeEffects.get(i);
            MobEffect effect = (MobEffect)instance.getEffect().value();
            String name = Component.translatable(effect.getDescriptionId()).getString();
            String levelText = this.formatLevel(instance.getAmplifier());
            String namePlusLevel = name + (levelText.isEmpty() ? "" : " " + levelText);
            String duration = this.formatDuration(instance);
            boolean harmful = effect.getCategory() == MobEffectCategory.HARMFUL;
            int remainSeconds = instance.isInfiniteDuration() ? Integer.MAX_VALUE : Math.max(0, (instance.getDuration() - 1) / 20);
            this.cachedSpecs.add(new Potions.RowSpec(effect, instance.getEffect(), namePlusLevel, duration, harmful, remainSeconds));
         }
      }

      return this.cachedSpecs;
   }

   private void updateRowAnimations(List<Potions.RowSpec> specs, long now, float dt) {
      this.activeEffects.clear();
      int index = 0;

      for (int i = 0; i < specs.size(); i++) {
         Potions.RowSpec spec = specs.get(i);
         this.activeEffects.add(spec.effect);
         Potions.RowAnim anim = this.rowAnimations.get(spec.effect);
         if (anim == null) {
            anim = new Potions.RowAnim(now + index * 45L);
            this.rowAnimations.put(spec.effect, anim);
         }

         anim.holder = spec.holder;
         anim.name = spec.name;
         anim.duration = spec.duration;
         anim.harmful = spec.harmful;
         anim.remainSeconds = spec.remainSeconds;
         index++;
      }

      this.toRemoveEffects.clear();

      for (Entry<MobEffect, Potions.RowAnim> entry : this.rowAnimations.entrySet()) {
         MobEffect effect = entry.getKey();
         Potions.RowAnim anim = entry.getValue();
         boolean present = this.activeEffects.contains(effect);
         float target = present && now >= anim.appearAt ? 1.0F : 0.0F;
         anim.spring.setTarget(target);
         anim.spring.update(dt);
         if (!present && anim.spring.settled() && anim.spring.get() <= 0.001F) {
            this.toRemoveEffects.add(effect);
         }
      }

      for (int i = 0; i < this.toRemoveEffects.size(); i++) {
         this.rowAnimations.remove(this.toRemoveEffects.get(i));
      }
   }

   private float rowWidth(Potions.RowSpec spec) {
      return 14.3F + Fonts.SF_SEMIBOLD.width(spec.name, 7.5F) + 5.0F + Fonts.SF_SEMIBOLD.width(spec.duration, 7.5F) + 4.0F;
   }

   private String toRoman(int num) {
      if (num < 1) {
         return "";
      }

      int[] values = new int[]{1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
      String[] romanLetters = new String[]{"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
      StringBuilder roman = new StringBuilder();

      for (int i = 0; i < values.length; i++) {
         while (num >= values[i]) {
            num -= values[i];
            roman.append(romanLetters[i]);
         }
      }

      return roman.toString();
   }

   private String formatLevel(int amplifier) {
      if (amplifier <= 0) {
         return "";
      } else {
         return this.levelFormat.is("Arabic") ? String.valueOf(amplifier + 1) : this.toRoman(amplifier + 1);
      }
   }

   private String formatDuration(MobEffectInstance instance) {
      if (instance.isInfiniteDuration()) {
         return "INF";
      }

      int totalSeconds = instance.getDuration() / 20;
      int minutes = totalSeconds / 60;
      int seconds = totalSeconds % 60;
      return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      long now = System.currentTimeMillis();
      long nano = System.nanoTime();
      float dt = Math.min(0.05F, Math.max(0.0F, (float)(nano - this.lastFrameNano) / 1.0E9F));
      this.lastFrameNano = nano;
      Minecraft mc = Minecraft.getInstance();
      List<MobEffectInstance> activeEffects = this.getSortedEffects();
      boolean onlyExamples = true;

      for (MobEffect effect : this.rowAnimations.keySet()) {
         if (!EXAMPLE_EFFECTS.contains(effect)) {
            onlyExamples = false;
            break;
         }
      }

      boolean chatOpen = mc.gui != null && mc.gui.screen() instanceof ChatScreen;
      boolean showExample = activeEffects.isEmpty() && chatOpen && (this.rowAnimations.isEmpty() || onlyExamples);
      List<Potions.RowSpec> specs = this.buildSpecs(activeEffects, showExample);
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
         float headerW = 4.0F + Fonts.SF_SEMIBOLD.width(title, 7.5F) + 3.0F + 6.2F + 4.0F;
         float maxRowWidth = 0.0F;

         for (Potions.RowSpec spec : specs) {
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

         for (Potions.RowAnim anim : this.rowAnimations.values()) {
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

               for (Entry<MobEffect, Potions.RowAnim> entry : this.rowAnimations.entrySet()) {
                  Potions.RowAnim anim = entry.getValue();
                  float t = anim.spring.get();
                  this.drawEffectRow(renderer, px, panelW, rowY, anim, t, alphaT, now, nano);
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
         float iconX = px + panelW - 4.0F - 5.634F;
         int iconColor = ColorUtil.multiplyAlpha(Theme.ACCENT, Math.round(255.0F * alphaT));
         FontAlign.drawAtMid(Fonts.POTION_ICON, renderer, "A", iconX, midY, 9.0F, iconColor, 0.4414F);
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

   private void drawEffectRow(Renderer2D renderer, float px, float panelW, float rowY, Potions.RowAnim state, float anim, float panelAlpha, long now, long nano) {
      if (!(anim <= 0.01F)) {
         rowY = Math.round(rowY);
         float revealH = Math.min(11.0F, Math.max(0.0F, anim) * 12.0F);
         if (!(revealH <= 0.1F)) {
            float rowCenterY = rowY + 5.5F;
            int textAlpha = Math.round(255.0F * panelAlpha);
            renderer.pushScissor(px, rowY, panelW, revealH);
            float iconX = px + 4.0F;
            float iconY = rowCenterY - 3.9F;
            Identifier sprite = state.holder != null ? Hud.getMobEffectSprite(state.holder) : null;
            if (sprite != null) {
               renderer.extractor()
                  .blitSprite(
                     RenderPipelines.GUI_TEXTURED,
                     sprite,
                     Math.round(iconX),
                     Math.round(iconY),
                     Math.round(7.8F),
                     Math.round(7.8F),
                     ColorUtil.rgba(255, 255, 255, textAlpha)
                  );
            } else {
               FontAlign.drawAtMid(Fonts.POTION_ICON, renderer, "A", iconX, rowCenterY, 7.8F, ColorUtil.rgba(255, 255, 255, textAlpha), 0.4414F);
            }

            float nameX = iconX + 7.8F + 2.5F;
            int nameColor = state.harmful ? ColorUtil.rgba(255, 118, 118, textAlpha) : ColorUtil.multiplyAlpha(TEXT_COLOR, textAlpha);
            FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, state.name, nameX, rowCenterY, 7.5F, nameColor, 0.36F);
            int sec = state.remainSeconds == Integer.MAX_VALUE ? -1 : state.remainSeconds;
            boolean urgent = sec >= 0 && sec <= 10;
            float pulse = urgent ? 0.5F + 0.5F * (float)Math.sin(nano * 7.5E-9) : 0.0F;
            int durColor = urgent ? ColorUtil.lerp(Theme.ACCENT, ColorUtil.rgba(255, 255, 255, 255), 0.25F + 0.45F * pulse) : Theme.ACCENT;
            durColor = ColorUtil.multiplyAlpha(durColor, panelAlpha);
            float rollW = state.durationRoll.getWidth(Fonts.SF_SEMIBOLD, state.duration, 7.5F);
            float durX = px + panelW - 4.0F - rollW;
            float durTop = FontAlign.top(Fonts.SF_SEMIBOLD, 7.5F, rowCenterY, 0.36F);
            state.durationRoll.renderLeft(Fonts.SF_SEMIBOLD, renderer, state.duration, durX, durTop, 7.5F, durColor);
            renderer.popScissor();
         }
      }
   }

   private static final class RowAnim {
      final Potions.Spring spring = new Potions.Spring(0.0F, 260.0F, 16.0F);
      final RollingTextAnimation durationRoll = new RollingTextAnimation(0.15F);
      final long appearAt;
      Holder<MobEffect> holder;
      String name = "";
      String duration = "00:00";
      boolean harmful;
      int remainSeconds = Integer.MAX_VALUE;

      RowAnim(long appearAt) {
         this.appearAt = appearAt;
      }
   }

   private static final class RowSpec {
      final MobEffect effect;
      final Holder<MobEffect> holder;
      final String name;
      final String duration;
      final boolean harmful;
      final int remainSeconds;

      RowSpec(MobEffect effect, Holder<MobEffect> holder, String name, String duration, boolean harmful, int remainSeconds) {
         this.effect = effect;
         this.holder = holder;
         this.name = name;
         this.duration = duration;
         this.harmful = harmful;
         this.remainSeconds = remainSeconds;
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
