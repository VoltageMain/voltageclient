package dev.voltage.mixin;

import dev.voltage.modules.impl.render.FullBright;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin extends Object {
   @Inject(method = "tryExtractRenderState", at = @At("RETURN"))
   private void voltage$boostBlockEntityLight(
      BlockEntity entity, float partialTick, CrumblingOverlay overlay, boolean flag, CallbackInfoReturnable<BlockEntityRenderState> cir
   ) {
      BlockEntityRenderState state = (BlockEntityRenderState)cir.getReturnValue();
      if (state != null) {
         FullBright fullBright = FullBright.get();
         if (fullBright != null && fullBright.isActiveOrTransitioning()) {
            int original = state.lightCoords;
            int block = LightCoordsUtil.block(original);
            int sky = LightCoordsUtil.sky(original);
            if (fullBright.isAdaptive()) {
               Minecraft mc = Minecraft.getInstance();
               Vec3 camPos = mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null
                  ? mc.gameRenderer.mainCamera().position()
                  : (mc.player != null ? mc.player.position() : null);
               BlockPos pos = state.blockPos != null ? state.blockPos : (entity != null ? entity.getBlockPos() : null);
               if (camPos != null && pos != null) {
                  double dx = pos.getX() + 0.5 - camPos.x;
                  double dy = pos.getY() + 0.5 - camPos.y;
                  double dz = pos.getZ() + 0.5 - camPos.z;
                  float dist = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
                  float radius = fullBright.getAnimatedRadius();
                  if (dist < radius) {
                     float factor = fullBright.getAnimatedFactor();
                     float inten = fullBright.getAnimatedIntensity();
                     float ratio = dist / radius;
                     float smooth = 0.5F * (1.0F + (float)Math.cos(Math.PI * ratio));
                     int extra = Math.round(15.0F * Math.min(1.0F, inten / 15.0F) * smooth * factor);
                     block = Math.min(15, block + extra);
                     sky = Math.min(15, sky + extra);
                     state.lightCoords = LightCoordsUtil.pack(block, sky);
                  }
               }
            } else {
               state.lightCoords = 15728880;
            }
         }
      }
   }
}
