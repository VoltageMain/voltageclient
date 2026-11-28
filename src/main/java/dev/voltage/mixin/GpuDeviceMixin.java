package dev.voltage.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.systems.GpuDevice;
import dev.voltage.render.ShaderFallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GpuDevice.class)
public abstract class GpuDeviceMixin extends Object {
   @ModifyVariable(
      method = "precompilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/shaders/ShaderSource;)Lcom/mojang/blaze3d/pipeline/CompiledRenderPipeline;",
      at = @At("HEAD"),
      argsOnly = true
   )
   private ShaderSource wrapPrecompileShaderSource(ShaderSource source, RenderPipeline pipeline) {
      return (shaderId, shaderType) -> {
         String result = null;
         if (source != null) {
            try {
               result = source.get(shaderId, shaderType);
            } catch (Throwable var5) {
            }
         }

         if (result == null) {
            result = ShaderFallback.load(shaderId, shaderType);
         }

         return result;
      };
   }
}
