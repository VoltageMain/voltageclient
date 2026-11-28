package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;

@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin extends FogEnvironment {
   @Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
   private void onIsApplicable(FogType fogType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Плохие эффекты")) {
         cir.setReturnValue(false);
      }
   }
}
