package dev.voltage.mixin;

import com.mojang.blaze3d.shaders.ShaderSource;
import dev.voltage.render.ShaderFallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlDevice")
public abstract class GlDeviceMixin {
   @ModifyVariable(method = "getOrCompileShader", at = @At("HEAD"), argsOnly = true)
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
