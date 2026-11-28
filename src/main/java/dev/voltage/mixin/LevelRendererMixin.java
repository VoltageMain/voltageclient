package dev.voltage.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.Voltage;
import dev.voltage.modules.impl.render.Removals;
import dev.voltage.render.colorplus.ColorPlusRenderer;
import dev.voltage.render.sky.CustomSkyRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin extends Object {
   @Inject(method = "lambda$addSkyPass$0", at = @At("TAIL"))
   private void voltage$onRenderSky(GpuBufferSlice slice, SkyRenderState state, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() != null) {
         try {
            CustomSkyRenderer.apply(mc.gameRenderer.mainRenderTarget());
            ColorPlusRenderer.applySky(mc.gameRenderer.mainRenderTarget());
         } catch (Throwable t) {
            Voltage.LOGGER.error("Custom sky pass error: {}", t.getMessage());
         }
      }
   }

   @Inject(method = "submitBlockEntities", at = @At("HEAD"), cancellable = true)
   private void onSubmitBlockEntities(PoseStack stack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Блок-сущности")) {
         ci.cancel();
      }
   }

   @Inject(method = "translucentTarget", at = @At("RETURN"), cancellable = true)
   private void voltage$fallbackTranslucentTarget(CallbackInfoReturnable<RenderTarget> cir) {
      if (cir.getReturnValue() == null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() != null) {
            cir.setReturnValue(mc.gameRenderer.mainRenderTarget());
         }
      }
   }
}
