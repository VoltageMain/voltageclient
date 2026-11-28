package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import java.util.List;
import java.util.Map;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockColors.class)
public abstract class BlockColorsMixin extends Object {
   @Shadow
   @Final
   private Map<Block, List<BlockTintSource>> sources;
   private static final BlockTintSource WINTER_WHITE_SOURCE = new BlockTintSource() {
      public int color(BlockState state) {
         return -1;
      }

      public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
         return -1;
      }
   };
   private static final List<BlockTintSource> WINTER_SOURCES = List.of(WINTER_WHITE_SOURCE);

   @Inject(method = "getTintSources", at = @At("HEAD"), cancellable = true)
   private void voltage$onGetTintSources(BlockState state, CallbackInfoReturnable<List<BlockTintSource>> cir) {
      Ambience amb = Ambience.get();
      if (amb != null && amb.isWinterActive()) {
         List<BlockTintSource> list = this.sources.get(state.getBlock());
         if (list != null && !list.isEmpty()) {
            cir.setReturnValue(WINTER_SOURCES);
         }
      }
   }
}
