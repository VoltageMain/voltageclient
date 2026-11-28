package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin extends Object {
   @Inject(method = "computeFogColor", at = @At("TAIL"))
   private void voltage$tintVanillaFog(
      Camera camera, float partialTicks, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector4f color, CallbackInfo ci
   ) {
      Ambience ambience = Ambience.get();
      if (ambience != null && ambience.shouldTintVanillaFog() && camera.getFluidInCamera() == FogType.NONE) {
         int tint = ambience.vanillaFogTintColor();
         color.set((tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, color.w());
      }
   }
}
