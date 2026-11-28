package dev.voltage.mixin;

import dev.voltage.modules.impl.render.AspectRatio;
import dev.voltage.modules.impl.render.FullBright;
import dev.voltage.modules.impl.render.NightMode;
import dev.voltage.modules.impl.misc.Telegram;
import dev.voltage.modules.impl.render.Removals;
import dev.voltage.modules.impl.render.ShaderHands;
import dev.voltage.render.blur.DualKawaseBlur;
import dev.voltage.render.motionblur.MotionBlurRenderer;
import dev.voltage.render.sky.CustomSkyRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin extends Object {
   @Shadow
   @Final
   private Lightmap lightmap;

   @Invoker("renderItemInHand")
   protected abstract void voltage$renderItemInHand(CameraRenderState var1, float var2, Matrix4fc var3);

   @ModifyArg(
      method = "renderLevel",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
      )
   )
   private Matrix4f voltage$captureLevelProjection(Matrix4f projectionMatrix) {
      CustomSkyRenderer.captureLevelProjection(projectionMatrix);
      return projectionMatrix;
   }

   @ModifyArg(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/world/phys/Vec3;Z)V"
      ),
      index = 5
   )
   private int voltage$passAdaptiveLightParams(int originalMenuBlur) {
      FullBright fullBright = FullBright.get();
      if (fullBright != null && fullBright.isActiveOrTransitioning() && fullBright.isAdaptive()) {
         int factorByte = Math.min(255, Math.max(0, (int)(fullBright.getAnimatedFactor() * 255.0F)));
         int intenByte = Math.min(255, Math.max(0, (int)(fullBright.getAnimatedIntensity() * 10.0F)));
         int radiusByte = Math.min(255, Math.max(0, Math.round(fullBright.getAnimatedRadius())));
         return factorByte | intenByte << 8 | radiusByte << 16 | 16777216;
      } else {
         return originalMenuBlur;
      }
   }

   @Inject(method = "render(Lnet/minecraft/client/DeltaTracker;Z)V", at = @At("RETURN"))
   private void voltage$frameEnd(DeltaTracker deltaTracker, boolean tick, CallbackInfo ci) {
      Telegram.onFrame();
   }

   @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true)
   private void voltage$processBlurEffect(CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      ci.cancel();
      if (mc.level != null) {
         int blur = mc.options != null ? mc.options.getMenuBackgroundBlurriness() : 0;
         float strength = blur > 0 ? blur * 2.5F : 0.0F;
         if (strength > 0.0F) {
            GameRenderer self = (GameRenderer)(Object)this;
            DualKawaseBlur.processFullscreen(self.mainRenderTarget(), strength);
         }
      }
   }

   @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
   private void onDisplayItemActivation(ItemStack stack, CallbackInfo ci) {
      if (stack != null && stack.is(Items.TOTEM_OF_UNDYING) && Removals.INSTANCE != null && Removals.INSTANCE.isTotemAnimationDisabled()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
   private void voltage$shaderHands(CameraRenderState camera, float partialTick, Matrix4fc projection, CallbackInfo ci) {
      if (!ShaderHands.isInternalRender()) {
         ShaderHands module = ShaderHands.get();
         if (module != null && module.isEnabled()) {
            ci.cancel();
            ShaderHands.setInternalRender(true);
            GameRenderer self = (GameRenderer)(Object)this;
            NightMode.beginHandsLightmap(self, this.lightmap);

            try {
               boolean handled = module.processHands(() -> this.voltage$renderItemInHand(camera, partialTick, projection));
               if (!handled) {
                  this.voltage$renderItemInHand(camera, partialTick, projection);
               }
            } finally {
               NightMode.endHandsLightmap(self, this.lightmap);
               ShaderHands.setInternalRender(false);
            }
         }
      }
   }

   @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/Projection;setupPerspective(FFFFF)V"), index = 3)
   private float voltage$modifyHudPerspectiveWidth(float originalWidth) {
      AspectRatio aspectRatio = AspectRatio.INSTANCE;
      if (aspectRatio != null && aspectRatio.isActive() && aspectRatio.affectHands.get()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() != null) {
            return mc.getWindow().getHeight() * aspectRatio.getRatio();
         }
      }

      return originalWidth;
   }

   @Inject(method = "renderLevel", at = @At("TAIL"))
   private void voltage$onRenderLevelTail(DeltaTracker deltaTracker, CallbackInfo ci) {
      GameRenderer self = (GameRenderer)(Object)this;
      MotionBlurRenderer.applyLevelTail(self.mainRenderTarget());
   }
}
