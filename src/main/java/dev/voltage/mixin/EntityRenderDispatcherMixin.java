package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.impl.render.HitPop;
import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin extends Object {
   @Inject(method = "submit", at = @At("HEAD"))
   private void onSubmit(
      EntityRenderState state,
      CameraRenderState cameraRenderState,
      double x,
      double y,
      double z,
      PoseStack poseStack,
      SubmitNodeCollector collector,
      CallbackInfo ci
   ) {
      HitPop.lastCameraRenderState = cameraRenderState;
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Тени")) {
         state.shadowPieces.clear();
         state.shadowRadius = 0.0F;
      }
   }
}
