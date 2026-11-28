package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.fog.VolumetricFogRenderer;
import dev.voltage.render.sky.CustomSkyRenderer;
import dev.voltage.render.winter.WinterAtmosphereRenderer;
import dev.voltage.render.winter.WinterGroundRenderer;
import dev.voltage.render.winter.WinterSnowRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;

public final class Ambience extends Module {
   public static final String SKY_DEEP_SPACE = "Deep Space";
   public static final String SKY_NEBULA = "Nebula";
   public static final String SKY_PLASMA = "Plasma";
   public static final String SKY_AURORA = "Aurora";
   public static final String SKY_STARRY_NIGHT = "Starry Night";
   public static final String SKY_DREAM = "Dream";
   public static final String SKY_RENDER_SHADER = "Шейдер";
   public static final String SKY_RENDER_VANILLA = "Ванильный";
   public static final String FOG_RENDER_VOLUMETRIC = "Объемный";
   public static final String FOG_RENDER_VANILLA = "Ванильный";
   public static Ambience INSTANCE;
   public final BooleanSetting lockTime = this.setting(new BooleanSetting("Зафиксировать время", "Мир", false));
   public final SliderSetting time = this.setting(new SliderSetting("Время", "Мир", 6000.0, 0.0, 24000.0, 50.0).visibleWhen(this.lockTime::get));
   public final BooleanSetting customSky = this.setting(new BooleanSetting("Custom Sky", "Мир", false));
   public final ModeSetting skyRenderMode = this.setting(new ModeSetting("Режим неба", "Мир", "Шейдер", "Шейдер", "Ванильный").visibleWhen(this.customSky::get));
   public final ModeSetting skyEffect = this.setting(
      new ModeSetting("Тип", "Мир", "Deep Space", "Deep Space", "Nebula", "Plasma", "Aurora", "Starry Night", "Dream")
         .visibleWhen(this::isCustomSkyShaderSelected)
   );
   public final ModeSetting skyColorMode = this.setting(new ModeSetting("Цвет", "Мир", "Тема", "Тема", "Свой").visibleWhen(this.customSky::get));
   public final ColorSetting skyColor1 = this.setting(
      new ColorSetting("Цвет 1", "Мир", -8812853).visibleWhen(() -> this.isCustomSkyShaderSelected() && "Свой".equalsIgnoreCase(this.skyColorMode.get()))
   );
   public final ColorSetting skyColor2 = this.setting(
      new ColorSetting("Цвет 2", "Мир", -8812853).visibleWhen(() -> this.isCustomSkyShaderSelected() && "Свой".equalsIgnoreCase(this.skyColorMode.get()))
   );
   public final ColorSetting vanillaSkyColor = this.setting(
      new ColorSetting("Цвет неба", "Мир", -8812853).visibleWhen(() -> this.isCustomSkyVanillaSelected() && "Свой".equalsIgnoreCase(this.skyColorMode.get()))
   );
   public final SliderSetting skySpeed = this.setting(new SliderSetting("Скорость", "Мир", 4.0, 0.1, 8.0, 0.1).visibleWhen(this::isCustomSkyShaderSelected));
   public final SliderSetting skyIntensity = this.setting(
      new SliderSetting("Интенсивность", "Мир", 3.0, 0.1, 5.0, 0.1).visibleWhen(this::isCustomSkyShaderSelected)
   );
   public final BooleanSetting volumetricFog = this.setting(new BooleanSetting("Кастомный туман", "Туман", false));
   public final ModeSetting fogRenderMode = this.setting(
      new ModeSetting("Режим тумана", "Туман", "Объемный", "Объемный", "Ванильный").visibleWhen(this.volumetricFog::get)
   );
   public final ModeSetting fogColorMode = this.setting(
      new ModeSetting("Цвет", "Туман", "По биому", "По биому", "Тема", "Свой").visibleWhen(this.volumetricFog::get)
   );
   public final ColorSetting fogColor = this.setting(
      new ColorSetting("Цвет тумана", "Туман", -3288356).visibleWhen(() -> this.volumetricFog.get() && "Свой".equalsIgnoreCase(this.fogColorMode.get()))
   );
   public final SliderSetting fogDensity = this.setting(
      new SliderSetting("Плотность", "Туман", 90.0, 10.0, 250.0, 5.0).visibleWhen(this::isVolumetricFogSelected)
   );
   public final SliderSetting fogCoverage = this.setting(
      new SliderSetting("Заполнение", "Туман", 55.0, 0.0, 100.0, 1.0).visibleWhen(this::isVolumetricFogSelected)
   );
   public final SliderSetting fogHeight = this.setting(
      new SliderSetting("Высота слоя", "Туман", 66.0, -64.0, 320.0, 1.0).visibleWhen(this::isVolumetricFogSelected)
   );
   public final SliderSetting fogThickness = this.setting(new SliderSetting("Толщина", "Туман", 6.0, 2.0, 48.0, 1.0).visibleWhen(this::isVolumetricFogSelected));
   public final ModeSetting fogQuality = this.setting(
      new ModeSetting("Качество", "Туман", "Высокое", "Высокое", "Низкое").visibleWhen(this::isVolumetricFogSelected)
   );
   public static final String SEASON_WINTER = "Зима";
   public final BooleanSetting seasons = this.setting(new BooleanSetting("Время года", "Время года", false));
   public final ModeSetting season = this.setting(new ModeSetting("Сезон", "Время года", "Зима", "Зима").visibleWhen(this.seasons::get));
   public final BooleanSetting winterSnowCover = this.setting(
      new BooleanSetting("Снежный покров (все блоки)", "Время года", true).visibleWhen(this::isWinterActive)
   );
   public final BooleanSetting winterCoverSides = this.setting(
      new BooleanSetting("Снег на стенах и уступах", "Время года", false).visibleWhen(() -> this.isWinterActive() && this.winterSnowCover.get())
   );
   public final SliderSetting winterSnowOpacity = this.setting(
      new SliderSetting("Непрозрачность снега", "Время года", 0.96, 0.5, 1.0, 0.02).visibleWhen(() -> this.isWinterActive() && this.winterSnowCover.get())
   );
   public final BooleanSetting winterSnowfall = this.setting(new BooleanSetting("Снегопад", "Время года", true).visibleWhen(this::isWinterActive));
   public final SliderSetting winterSnowDensity = this.setting(
      new SliderSetting("Густота снежинок", "Время года", 5000.0, 500.0, 50000.0, 250.0).visibleWhen(() -> this.isWinterActive() && this.winterSnowfall.get())
   );
   public final SliderSetting winterWindStrength = this.setting(
      new SliderSetting("Ветер / дрейф", "Время года", 1.0, 0.0, 5.0, 0.1).visibleWhen(() -> this.isWinterActive() && this.winterSnowfall.get())
   );
   public final SliderSetting winterFlakeScale = this.setting(
      new SliderSetting("Размер снежинок", "Время года", 0.32, 0.1, 0.8, 0.02).visibleWhen(() -> this.isWinterActive() && this.winterSnowfall.get())
   );
   public final BooleanSetting winterAtmosphere = this.setting(new BooleanSetting("Зимняя атмосфера", "Время года", true).visibleWhen(this::isWinterActive));
   public final BooleanSetting winterFootprints = this.setting(new BooleanSetting("3D Следы на снегу", "Время года", true).visibleWhen(this::isWinterActive));
   private final WinterGroundRenderer groundRenderer = new WinterGroundRenderer();
   private final WinterSnowRenderer snowRenderer = new WinterSnowRenderer();
   private final WinterAtmosphereRenderer atmosphereRenderer = new WinterAtmosphereRenderer();
   private boolean wasWinterChunksActive = false;

   public Ambience() {
      super("Ambience", "Атмосфера: сезоны, время суток, режимы кастомного неба и тумана.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static Ambience get() {
      return INSTANCE;
   }

   public boolean isCustomSkyActive() {
      return this.isEnabled() && this.customSky.get();
   }

   public boolean isCustomSkyShaderActive() {
      return this.isCustomSkyActive() && this.isCustomSkyShaderSelected();
   }

   public boolean isCustomSkyVanillaActive() {
      return this.isCustomSkyActive() && this.isCustomSkyVanillaSelected();
   }

   public boolean isVolumetricFogActive() {
      return this.isEnabled() && this.isVolumetricFogSelected();
   }

   public boolean isVanillaFogActive() {
      return this.isEnabled() && this.volumetricFog.get() && this.fogRenderMode.is("Ванильный");
   }

   public boolean shouldTintVanillaFog() {
      // Тинт горизонтального тумана работает в обоих режимах рендера тумана
      // (объемный слой красится отдельно, а цвет горизонта должен следовать теме всегда).
      return this.isEnabled()
         && this.volumetricFog.get()
         && ("Тема".equalsIgnoreCase(this.fogColorMode.get()) || "Свой".equalsIgnoreCase(this.fogColorMode.get()));
   }

   public int vanillaFogTintColor() {
      if ("Свой".equalsIgnoreCase(this.fogColorMode.get())) {
         return this.fogColor.get();
      }

      // Тема: среднее градиента — как у ванильного неба, чтобы туман совпадал с ним
      int first = Theme.GRADIENT_START;
      int second = Theme.GRADIENT_END;
      return 0xFF000000
         | ((first >> 16 & 0xFF) + (second >> 16 & 0xFF)) / 2 << 16
         | ((first >> 8 & 0xFF) + (second >> 8 & 0xFF)) / 2 << 8
         | ((first & 0xFF) + (second & 0xFF)) / 2;
   }

   public int vanillaSkyTintColor() {
      if ("Свой".equalsIgnoreCase(this.skyColorMode.get())) {
         return this.vanillaSkyColor.get();
      }

      int first = Theme.GRADIENT_START;
      int second = Theme.GRADIENT_END;
      return 0xFF000000
         | ((first >> 16 & 0xFF) + (second >> 16 & 0xFF)) / 2 << 16
         | ((first >> 8 & 0xFF) + (second >> 8 & 0xFF)) / 2 << 8
         | ((first & 0xFF) + (second & 0xFF)) / 2;
   }

   public boolean isWinterActive() {
      return this.isEnabled() && this.seasons.get() && "Зима".equalsIgnoreCase(this.season.get());
   }

   public float getFogBaseY() {
      return this.fogHeight.get().floatValue();
   }

   private boolean isVolumetricFogSelected() {
      return this.volumetricFog.get() && this.fogRenderMode.is("Объемный");
   }

   private boolean isCustomSkyShaderSelected() {
      return this.customSky.get() && this.skyRenderMode.is("Шейдер");
   }

   private boolean isCustomSkyVanillaSelected() {
      return this.customSky.get() && this.skyRenderMode.is("Ванильный");
   }

   public long overriddenTimeTicks() {
      long t = Math.round(this.time.get());
      if (t < 0L) {
         t = 0L;
      }

      return t % 24000L;
   }

   public void reloadChunks() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.levelExtractor != null) {
         mc.levelExtractor.allChanged();
      }
   }

   @Override
   protected void onEnable() {
      CustomSkyRenderer.resetError();
      VolumetricFogRenderer.resetError();
      this.groundRenderer.clear();
      this.snowRenderer.clear();
      this.atmosphereRenderer.clear();
      if (this.isWinterActive()) {
         this.wasWinterChunksActive = true;
         this.reloadChunks();
      }
   }

   @Override
   protected void onDisable() {
      VolumetricFogRenderer.cleanup();
      CustomSkyRenderer.cleanup();
      this.groundRenderer.clear();
      this.snowRenderer.clear();
      this.atmosphereRenderer.clear();
      if (this.wasWinterChunksActive) {
         this.wasWinterChunksActive = false;
         this.reloadChunks();
      }
   }

   @Override
   public void onClientTick() {
      boolean currentWinterChunks = this.isWinterActive();
      if (currentWinterChunks != this.wasWinterChunksActive) {
         this.wasWinterChunksActive = currentWinterChunks;
         this.reloadChunks();
      }

      if (this.isWinterActive()) {
         if (!this.winterSnowCover.get() && !this.winterFootprints.get()) {
            this.groundRenderer.clear();
         } else {
            this.groundRenderer.tick(this);
         }

         if (this.winterSnowfall.get()) {
            this.snowRenderer.tick(this);
         } else {
            this.snowRenderer.clear();
         }

         if (this.winterAtmosphere.get()) {
            this.atmosphereRenderer.tick(this);
         } else {
            this.atmosphereRenderer.clear();
         }
      } else {
         this.groundRenderer.clear();
         this.snowRenderer.clear();
         this.atmosphereRenderer.clear();
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (this.isWinterActive()) {
         if (this.winterSnowCover.get() || this.winterFootprints.get()) {
            this.groundRenderer.render(poseStack, collector, this);
         }

         if (this.winterSnowfall.get()) {
            this.snowRenderer.render(poseStack, collector, this);
         }

         if (this.winterAtmosphere.get()) {
            this.atmosphereRenderer.renderWorld(poseStack, collector, this);
         }
      }
   }

   @Override
   public void onRender2DBackground(Renderer2D renderer, DeltaTracker deltaTracker) {
      if (this.isWinterActive() && this.winterAtmosphere.get()) {
         this.atmosphereRenderer.render2D(renderer, deltaTracker, this);
      }
   }
}
