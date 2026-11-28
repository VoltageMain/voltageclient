package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticlesRenderState.class)
public abstract class ParticlesRenderStateMixin extends Object {
   @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
   private void onSubmit(SubmitNodeCollector collector, CameraRenderState cameraRenderState, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Частицы")) {
         ci.cancel();
      }
   }
}
