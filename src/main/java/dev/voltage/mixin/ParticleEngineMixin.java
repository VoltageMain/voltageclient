package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
   @Inject(method = "add", at = @At("HEAD"), cancellable = true)
   private void voltage$removeExplosionParticles(Particle particle, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.shouldRemoveParticle(particle)) {
         ci.cancel();
      }
   }
}
