package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin extends Object {
   private static final int WINTER_WHITE = -1;

   @Inject(method = "getTintColor", at = @At("HEAD"), cancellable = true)
   private void voltage$forceWinterTintColor(BlockAndTintGetter level, BlockState state, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }

   @Inject(method = "computeTintColor", at = @At("HEAD"), cancellable = true)
   private void voltage$forceWinterComputeTintColor(
      BlockAndTintGetter level, BlockState state, BlockPos pos, int tintIndex, CallbackInfoReturnable<Integer> cir
   ) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         cir.setReturnValue(-1);
      }
   }
}
