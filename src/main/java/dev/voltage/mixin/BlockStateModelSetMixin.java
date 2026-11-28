package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirtPathBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockStateModelSet.class)
public abstract class BlockStateModelSetMixin extends Object {
   @Shadow
   @Final
   private Map<BlockState, BlockStateModel> modelByState;

   @Inject(method = "get", at = @At("HEAD"), cancellable = true)
   private void voltage$onGetBlockModel(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         Block block = state.getBlock();
         if (block instanceof GrassBlock
            || block instanceof DirtPathBlock
            || state.is(Blocks.FARMLAND)
            || state.is(Blocks.PODZOL)
            || state.is(Blocks.MYCELIUM)
            || state.is(Blocks.COARSE_DIRT)
            || state.is(Blocks.ROOTED_DIRT)) {
            BlockStateModel snowModel = this.modelByState.get(Blocks.SNOW_BLOCK.defaultBlockState());
            if (snowModel != null) {
               cir.setReturnValue(snowModel);
            }
         }
      }
   }
}
