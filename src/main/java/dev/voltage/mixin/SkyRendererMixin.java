package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.modules.impl.render.Removals;
import dev.voltage.modules.impl.render.weather.Lightning;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType.Skybox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin extends Object {
   @Inject(method = "extractRenderState", at = @At("TAIL"))
   private void voltage$tintVanillaSky(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo ci) {
      Ambience ambience = Ambience.get();
      if (ambience != null && ambience.isCustomSkyVanillaActive() && state.skybox == Skybox.OVERWORLD) {
         state.skyColor = ambience.vanillaSkyTintColor();
      }
      // Локальная погода: цветная вспышка Lightning поверх.
      if (state.skyColor != 0 && state.skybox == Skybox.OVERWORLD) {
         state.skyColor = Lightning.skyColor(state.skyColor);
      }
   }

   @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelSun(float rainBrightness, PoseStack poseStack, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Солнце")) {
         ci.cancel();
      }
   }
}
