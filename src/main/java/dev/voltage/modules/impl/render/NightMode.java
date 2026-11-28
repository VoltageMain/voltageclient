package dev.voltage.modules.impl.render;

import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class NightMode extends Module {
   public static NightMode INSTANCE;
   public final BooleanSetting theme = this.setting(new BooleanSetting("Тема", "Освещение", false));
   public final ColorSetting color = this.setting(new ColorSetting("Цвет", "Освещение", -7405313).visibleWhen(() -> !this.theme.get()));
   public final SliderSetting intensity = this.setting(new SliderSetting("Интенсивность", "Освещение", 100.0, 0.0, 100.0, 5.0));
   private static Vector3f originalBlockLightTint;
   private static Vector3f originalSkyLightColor;
   private static Vector3f originalAmbientColor;
   private static Vector3f nightBlockLightTint;
   private static Vector3f nightSkyLightColor;
   private static Vector3f nightAmbientColor;
   private static boolean lightmapCaptured;

   public NightMode() {
      super("NightMode", "Меняет цвет мира, блоков и освещения.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public static NightMode get() {
      return INSTANCE;
   }

   public int getColor() {
      return this.theme.get() ? Theme.ACCENT : this.color.get();
   }

   public static void captureLightmap(LightmapRenderState state, Vector3fc originalBlock, Vector3fc originalSky, Vector3fc originalAmbient) {
      originalBlockLightTint = copyOrNull(originalBlock);
      originalSkyLightColor = copyOrNull(originalSky);
      originalAmbientColor = copyOrNull(originalAmbient);
      nightBlockLightTint = copyOrNull(state.blockLightTint);
      nightSkyLightColor = copyOrNull(state.skyLightColor);
      nightAmbientColor = copyOrNull(state.ambientColor);
      lightmapCaptured = true;
   }

   public static void clearLightmapCapture() {
      lightmapCaptured = false;
      originalBlockLightTint = null;
      originalSkyLightColor = null;
      originalAmbientColor = null;
      nightBlockLightTint = null;
      nightSkyLightColor = null;
      nightAmbientColor = null;
   }

   public static void beginHandsLightmap(GameRenderer renderer, Lightmap lightmap) {
      if (lightmapCaptured && lightmap != null && renderer != null) {
         NightMode nightMode = get();
         if (nightMode != null && nightMode.isEnabled()) {
            LightmapRenderState state = renderer.gameRenderState().lightmapRenderState;
            if (state != null) {
               writeTints(state, originalBlockLightTint, originalSkyLightColor, originalAmbientColor);
               state.needsUpdate = true;
               lightmap.render(state);
            }
         }
      }
   }

   public static void endHandsLightmap(GameRenderer renderer, Lightmap lightmap) {
      if (lightmapCaptured && lightmap != null && renderer != null) {
         NightMode nightMode = get();
         if (nightMode != null && nightMode.isEnabled()) {
            LightmapRenderState state = renderer.gameRenderState().lightmapRenderState;
            if (state != null) {
               writeTints(state, nightBlockLightTint, nightSkyLightColor, nightAmbientColor);
               state.needsUpdate = true;
               lightmap.render(state);
            }
         }
      }
   }

   private static void writeTints(LightmapRenderState state, Vector3f block, Vector3f sky, Vector3f ambient) {
      if (block != null) {
         state.blockLightTint = new Vector3f(block);
      }

      if (sky != null) {
         state.skyLightColor = new Vector3f(sky);
      }

      if (ambient != null) {
         state.ambientColor = new Vector3f(ambient);
      }
   }

   private static Vector3f copyOrNull(Vector3fc v) {
      return v == null ? null : new Vector3f(v);
   }
}
