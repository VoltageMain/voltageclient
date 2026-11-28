package dev.voltage.mixin;

import com.mojang.blaze3d.shaders.ShaderSource;
import dev.voltage.render.ShaderFallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanDevice")
public abstract class VulkanDeviceMixin {
   @ModifyVariable(method = "getOrCompileShader", at = @At("HEAD"), argsOnly = true, remap = false)
   private ShaderSource wrapShaderSource(ShaderSource source) {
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
