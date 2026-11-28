package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BiomeColors.class)
public abstract class BiomeColorsMixin extends Object {
   private static final int WINTER_WHITE = -1;

   @Inject(method = "getAverageGrassColor", at = @At("HEAD"), cancellable = true)
   private static void voltage$onGetAverageGrassColor(BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }

   @Inject(method = "getAverageFoliageColor", at = @At("HEAD"), cancellable = true)
   private static void voltage$onGetAverageFoliageColor(BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }

   @Inject(method = "getAverageDryFoliageColor", at = @At("HEAD"), cancellable = true)
   private static void voltage$onGetAverageDryFoliageColor(BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }
}
