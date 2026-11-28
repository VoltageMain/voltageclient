package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin extends Object {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void cancelWeatherRender(Vec3 vec3, WeatherRenderState state, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Погода")) {
         ci.cancel();
      } else {
         Ambience amb = Ambience.get();
         if (amb != null && amb.isWinterActive()) {
            ci.cancel();
         }
      }
   }
}
