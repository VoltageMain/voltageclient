package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;

@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin extends SimplePreparableReloadListener {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void cancelCloudRender(int i, CloudStatus status, float f, int j, Vec3 vec3, long l, float g, CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Облака")) {
         ci.cancel();
      }
   }
}
