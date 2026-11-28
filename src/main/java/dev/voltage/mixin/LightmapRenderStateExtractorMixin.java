package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.modules.impl.render.FullBright;
import dev.voltage.modules.impl.render.NightMode;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin extends Object {
   @Inject(method = "extract", at = @At("TAIL"))
   private void voltage$onExtract(LightmapRenderState state, float partialTick, CallbackInfo ci) {
      FullBright fullBright = FullBright.get();
      if (fullBright != null) {
         fullBright.updateFrame(partialTick);
         if (fullBright.isActiveOrTransitioning()) {
            if (fullBright.isAdaptive()) {
               state.brightness = fullBright.getVanillaGamma();
            } else {
               state.brightness = fullBright.gamma(partialTick);
            }

            state.needsUpdate = true;
         }
      }

      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive() && amb.winterAtmosphere.get()) {
         float darkWinterR = 0.22F;
         float darkWinterG = 0.3F;
         float darkWinterB = 0.46F;
         float factor = 0.55F;
         if (state.ambientColor != null) {
            state.ambientColor = new Vector3f(
               state.ambientColor.x() * (1.0F - factor) + darkWinterR * factor,
               state.ambientColor.y() * (1.0F - factor) + darkWinterG * factor,
               state.ambientColor.z() * (1.0F - factor) + darkWinterB * factor
            );
         } else {
            state.ambientColor = new Vector3f(darkWinterR, darkWinterG, darkWinterB);
         }

         if (state.skyLightColor != null) {
            state.skyLightColor = new Vector3f(
               state.skyLightColor.x() * (1.0F - factor) + 0.35F * factor,
               state.skyLightColor.y() * (1.0F - factor) + 0.42F * factor,
               state.skyLightColor.z() * (1.0F - factor) + 0.58F * factor
            );
         }

         state.needsUpdate = true;
      }

      NightMode nightMode = NightMode.get();
      if (nightMode != null && nightMode.isEnabled()) {
         Vector3fc originalBlock = state.blockLightTint;
         Vector3fc originalSky = state.skyLightColor;
         Vector3fc originalAmbient = state.ambientColor;
         int rgb = nightMode.getColor();
         float r = (rgb >> 16 & 0xFF) / 255.0F;
         float g = (rgb >> 8 & 0xFF) / 255.0F;
         float b = (rgb & 0xFF) / 255.0F;
         float factor = (float)(nightMode.intensity.get() / 100.0);
         if (state.blockLightTint != null) {
            state.blockLightTint = new Vector3f(
               state.blockLightTint.x() + (r - state.blockLightTint.x()) * factor,
               state.blockLightTint.y() + (g - state.blockLightTint.y()) * factor,
               state.blockLightTint.z() + (b - state.blockLightTint.z()) * factor
            );
         } else {
            state.blockLightTint = new Vector3f(r, g, b);
         }

         if (state.skyLightColor != null) {
            state.skyLightColor = new Vector3f(
               state.skyLightColor.x() + (r - state.skyLightColor.x()) * factor,
               state.skyLightColor.y() + (g - state.skyLightColor.y()) * factor,
               state.skyLightColor.z() + (b - state.skyLightColor.z()) * factor
            );
         } else {
            state.skyLightColor = new Vector3f(r, g, b);
         }

         if (state.ambientColor != null) {
            state.ambientColor = new Vector3f(
               state.ambientColor.x() + (r - state.ambientColor.x()) * factor,
               state.ambientColor.y() + (g - state.ambientColor.y()) * factor,
               state.ambientColor.z() + (b - state.ambientColor.z()) * factor
            );
         } else {
            state.ambientColor = new Vector3f(r, g, b);
         }

         NightMode.captureLightmap(state, originalBlock, originalSky, originalAmbient);
      } else {
         NightMode.clearLightmapCapture();
      }
   }
}
