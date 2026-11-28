package dev.voltage.mixin;

import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.impl.render.AfkCamera;
import dev.voltage.modules.impl.render.AspectRatio;
import dev.voltage.modules.impl.render.FreeLook;
import dev.voltage.modules.impl.render.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin extends Object {
   @Shadow
   private boolean detached;
   @Shadow
   private Entity entity;

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Shadow
   protected abstract void move(float var1, float var2, float var3);

   @Shadow
   protected abstract float getMaxZoom(float var1);

   @Shadow
   protected abstract void setPosition(Vec3 var1);

   @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
   private void onAlignWithEntity(float partialTick, CallbackInfo ci) {
      if (this.entity != null) {
         FreeLook freeLook = FreeLook.INSTANCE;
         if (freeLook != null && freeLook.isActive()) {
            freeLook.updateRenderZoom();
            float zoom = freeLook.getZoomProgress();
            this.setPosition(this.entity.getEyePosition(partialTick));
            this.setRotation(freeLook.getCameraYaw(), freeLook.getCameraPitch());
            if (this.detached && zoom > 0.001F) {
               float distance = this.getMaxZoom(4.0F * zoom);
               this.move(-distance, 0.0F, 0.0F);
            }
         } else {
            FreeCam freeCam = FreeCam.INSTANCE;
            if (freeCam != null && freeCam.controlsLocalPlayer() && !this.detached) {
               Minecraft minecraft = Minecraft.getInstance();
               if (minecraft.player != null) {
                  float viewYaw = minecraft.player.getYRot();
                  float viewPitch = minecraft.player.getXRot();
                  this.setRotation(viewYaw, viewPitch);
                  minecraft.player.yBobO = viewYaw;
                  minecraft.player.yBob = viewYaw;
                  minecraft.player.xBobO = viewPitch;
                  minecraft.player.xBob = viewPitch;
                  return;
               }
            }

            AfkCamera afkCamera = AfkCamera.INSTANCE;
            if (afkCamera != null && afkCamera.isActive()) {
               this.setPosition(this.entity.getEyePosition(partialTick));
               this.setRotation(afkCamera.getYaw(), afkCamera.getPitch());
               if (this.detached) {
                  this.move(-this.getMaxZoom(afkCamera.getDistance()), 0.0F, 0.0F);
               }
            }
         }
      }
   }

   @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
   private void onGetMaxZoom(float startingDistance, CallbackInfoReturnable<Float> cir) {
      cir.setReturnValue(startingDistance);
   }

   @Inject(method = "extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;F)V", at = @At("TAIL"))
   private void voltage$applySmoothZoom(CameraRenderState state, float partialTick, CallbackInfo ci) {
      Zoom zoom = Zoom.INSTANCE;
      if (zoom != null) {
         zoom.applyToRenderState((Camera)(Object)this, state);
      }
   }

   @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setupPerspective(FFFFF)V"), index = 3)
   private float voltage$modifyPerspectiveWidth(float originalWidth) {
      AspectRatio aspectRatio = AspectRatio.INSTANCE;
      if (aspectRatio != null && aspectRatio.isActive()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() != null) {
            return mc.getWindow().getHeight() * aspectRatio.getRatio();
         }
      }

      return originalWidth;
   }

   @ModifyArg(
      method = "createProjectionMatrixForCulling",
      at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;perspective(FFFFZ)Lorg/joml/Matrix4f;", remap = false),
      index = 1
   )
   private float voltage$modifyCullingAspect(float originalAspect) {
      AspectRatio aspectRatio = AspectRatio.INSTANCE;
      return aspectRatio != null && aspectRatio.isActive() ? aspectRatio.getRatio() : originalAspect;
   }
}
