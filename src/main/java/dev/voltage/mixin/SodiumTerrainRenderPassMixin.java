package dev.voltage.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass", remap = false)
public abstract class SodiumTerrainRenderPassMixin {
   @Inject(method = "getTarget", at = @At("RETURN"), cancellable = true, remap = false)
   private void fallbackSodiumTarget(CallbackInfoReturnable<RenderTarget> cir) {
      if (cir.getReturnValue() == null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() != null) {
            cir.setReturnValue(mc.gameRenderer.mainRenderTarget());
         }
      }
   }
}
