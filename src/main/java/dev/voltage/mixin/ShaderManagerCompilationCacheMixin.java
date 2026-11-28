package dev.voltage.mixin;

import com.mojang.blaze3d.shaders.ShaderType;
import dev.voltage.render.ShaderFallback;
import dev.voltage.render.TerrainShaderPatch;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$CompilationCache")
public abstract class ShaderManagerCompilationCacheMixin {
   @Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true)
   private void fallbackShaderSource(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
      String source = (String)cir.getReturnValue();
      if (source == null) {
         String fallback = ShaderFallback.load(id, type);
         if (fallback != null) {
            cir.setReturnValue(fallback);
            source = fallback;
         }
      }

      if (source != null) {
         String patched = TerrainShaderPatch.patch(id, type, source);
         if (patched != null) {
            cir.setReturnValue(patched);
         }
      }
   }
}
