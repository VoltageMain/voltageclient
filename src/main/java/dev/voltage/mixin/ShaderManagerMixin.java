package dev.voltage.mixin;

import com.mojang.blaze3d.shaders.ShaderType;
import dev.voltage.render.ShaderFallback;
import dev.voltage.render.TerrainShaderPatch;
import dev.voltage.render.esp.ShaderEspGlow;
import java.util.Set;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.class)
public abstract class ShaderManagerMixin extends SimplePreparableReloadListener {
   @Inject(method = "getShader", at = @At("RETURN"), cancellable = true)
   private void fallbackShader(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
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

   @Inject(method = "getPostChain", at = @At("RETURN"), cancellable = true)
   private void voltage$espChain(Identifier id, Set<Identifier> targets, CallbackInfoReturnable<PostChain> cir) {
      if (!"entity_outline".equals(id.getPath())) {
         return;
      }

      PostChain chain = ShaderEspGlow.resolve((ShaderManager)(Object)this);
      if (chain != null) {
         ShaderEspGlow.pushUniforms(chain);
         cir.setReturnValue(chain);
      }
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void voltage$espReset(CallbackInfo ci) {
      ShaderEspGlow.reset();
   }
}
