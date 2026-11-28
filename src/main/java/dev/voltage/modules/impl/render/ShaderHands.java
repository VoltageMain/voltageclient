package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.hands.HandCompositor;
import dev.voltage.render.hands.HandGlassRenderer;
import dev.voltage.render.hands.HandShader2Renderer;

public final class ShaderHands extends Module {
   public static final String MODE_SHADER = "Shader";
   public static final String MODE_GLASS = "Стекло";
   public static ShaderHands INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Shader", "Shader", "Стекло"));
   private final BooleanSetting shaderTheme = this.setting(new BooleanSetting("Тема", "Shader", false).visibleWhen(this::isShaderMode));
   private final ColorSetting shaderColor1 = this.setting(
      new ColorSetting("Цвет 1", "Shader", ColorUtil.rgb(80, 140, 255)).visibleWhen(() -> this.isShaderMode() && !this.shaderTheme.get())
   );
   private final ColorSetting shaderColor2 = this.setting(new ColorSetting("Цвет 2", "Shader", ColorUtil.rgb(180, 220, 255)).visibleWhen(this::isShaderMode));
   private final BooleanSetting shaderFill = this.setting(new BooleanSetting("Заливка", "Shader", true).visibleWhen(this::isShaderMode));
   private final SliderSetting shaderDistortion = this.setting(new SliderSetting("Искажение", "Shader", 100.0, 0.0, 300.0, 1.0).visibleWhen(this::isShaderMode));
   private final ColorSetting mirrorTint = this.setting(new ColorSetting("Цвет стекла", "Стекло", ColorUtil.rgb(210, 225, 255)).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorDarkness = this.setting(new SliderSetting("Затемнение", "Стекло", 20.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorOpacity = this.setting(new SliderSetting("Плотность", "Стекло", 50.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorBlur = this.setting(new SliderSetting("Размытие", "Стекло", 45.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorRefraction = this.setting(new SliderSetting("Преломление", "Стекло", 0.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorSheen = this.setting(new SliderSetting("Блик", "Стекло", 35.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final SliderSetting mirrorChroma = this.setting(new SliderSetting("Хрома", "Стекло", 20.0, 0.0, 100.0, 1.0).visibleWhen(this::isGlassMode));
   private final BooleanSetting mirrorOutline = this.setting(new BooleanSetting("Обводка", "Стекло", true).visibleWhen(this::isGlassMode));
   private final BooleanSetting mirrorOutlineTheme = this.setting(
      new BooleanSetting("Тема", "Стекло", false).visibleWhen(() -> this.isGlassMode() && this.mirrorOutline.get())
   );
   private final ColorSetting mirrorOutlineColor = this.setting(
      new ColorSetting("Цвет обводки", "Стекло", ColorUtil.rgb(214, 64, 255))
         .visibleWhen(() -> this.isGlassMode() && this.mirrorOutline.get() && !this.mirrorOutlineTheme.get())
   );
   private final SliderSetting mirrorThickness = this.setting(
      new SliderSetting("Толщина обводки", "Стекло", 50.0, 0.0, 100.0, 1.0).visibleWhen(() -> this.isGlassMode() && this.mirrorOutline.get())
   );
   private final SliderSetting mirrorGlow = this.setting(
      new SliderSetting("Свечение", "Стекло", 90.0, 0.0, 100.0, 1.0).visibleWhen(() -> this.isGlassMode() && this.mirrorOutline.get())
   );
   private final HandShader2Renderer shaderRenderer = new HandShader2Renderer();
   private final HandCompositor shaderCompositor = new HandCompositor(this.shaderRenderer);
   private final HandGlassRenderer glassRenderer = new HandGlassRenderer();
   private final HandCompositor glassCompositor = new HandCompositor(this.glassRenderer);
   private static boolean internalRender;

   public ShaderHands() {
      super("ShaderHands", "Шейдерные эффекты на руки от первого лица", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public static boolean isInternalRender() {
      return internalRender;
   }

   public static void setInternalRender(boolean value) {
      internalRender = value;
   }

   public static ShaderHands get() {
      if (INSTANCE != null) {
         return INSTANCE;
      }

      for (Module module : ClientCore.INSTANCE.modules().modules()) {
         if (module instanceof ShaderHands hands) {
            return hands;
         }
      }

      return null;
   }

   public boolean isShaderMode() {
      return this.mode.is("Shader");
   }

   public boolean isGlassMode() {
      return this.mode.is("Стекло");
   }

   @Override
   protected void onDisable() {
      this.shaderCompositor.cleanup();
      this.glassCompositor.cleanup();
   }

   public boolean processHands(Runnable vanillaHands) {
      if (!this.isEnabled() || vanillaHands == null) {
         return false;
      } else {
         return this.isGlassMode() ? this.processGlassMode(vanillaHands) : this.processShaderMode(vanillaHands);
      }
   }

   private boolean processShaderMode(Runnable vanillaHands) {
      int primary = this.shaderTheme.get() ? Theme.ACCENT : this.shaderColor1.get();
      this.shaderRenderer.setColor1(ensureAlpha(primary));
      this.shaderRenderer.setColor2(ensureAlpha(this.shaderColor2.get()));
      this.shaderRenderer.setFill(this.shaderFill.get());
      this.shaderRenderer.setDistortion((float)(this.shaderDistortion.get() / 100.0));
      this.shaderRenderer.setSpeed(0.55F);
      this.shaderRenderer.setTime((float)(System.nanoTime() % 1000000000000L) / 1.0E9F);
      return this.shaderCompositor.process(vanillaHands, false);
   }

   private boolean processGlassMode(Runnable vanillaHands) {
      int outline = this.mirrorOutlineTheme.get() ? Theme.ACCENT : this.mirrorOutlineColor.get();
      this.glassRenderer.setTint(ensureAlpha(this.mirrorTint.get()));
      this.glassRenderer.setDarkness((float)(this.mirrorDarkness.get() / 100.0));
      this.glassRenderer.setOpacity((float)(this.mirrorOpacity.get() / 100.0));
      this.glassRenderer.setBlur(this.mirrorBlur.get().floatValue());
      this.glassRenderer.setRefraction((float)(this.mirrorRefraction.get() / 100.0));
      this.glassRenderer.setSheen((float)(this.mirrorSheen.get() / 100.0));
      this.glassRenderer.setChroma((float)(this.mirrorChroma.get() / 100.0));
      this.glassRenderer.setOutline(this.mirrorOutline.get());
      this.glassRenderer.setOutlineColor(ensureAlpha(outline));
      this.glassRenderer.setThickness((float)(this.mirrorThickness.get() / 100.0));
      this.glassRenderer.setGlow((float)(this.mirrorGlow.get() / 100.0));
      this.glassRenderer.setTime((float)(System.nanoTime() % 1000000000000L) / 1.0E9F);
      return this.glassCompositor.process(vanillaHands, false);
   }

   private static int ensureAlpha(int color) {
      return color >>> 24 == 0 ? color | 0xFF000000 : color;
   }
}
