package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public abstract class BiomeMixin extends Object {
   private static final int WINTER_WHITE = -1;

   @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true)
   private void voltage$onGetGrassColor(double x, double z, CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }

   @Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true)
   private void voltage$onGetFoliageColor(CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }

   @Inject(method = "getDryFoliageColor", at = @At("HEAD"), cancellable = true)
   private void voltage$onGetDryFoliageColor(CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }
}
