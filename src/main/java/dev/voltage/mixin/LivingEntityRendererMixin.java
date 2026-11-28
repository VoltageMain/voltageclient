package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.impl.render.CustomModels;
import dev.voltage.modules.impl.render.FakeRotation;
import dev.voltage.modules.impl.render.HitColor;
import dev.voltage.modules.impl.render.Nametags;
import dev.voltage.modules.impl.render.SeeInvisibles;
import dev.voltage.render.hands.HandRenderState;
import dev.voltage.render.model.BaconModelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.entity.EntityRenderer;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin extends EntityRenderer {
   protected LivingEntityRendererMixin() {
      super(null);
   }
   @Redirect(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"
      )
   )
   private void customModels$replacePlayerModel(
      SubmitNodeCollector collector,
      Model model,
      Object state,
      PoseStack poses,
      RenderType renderType,
      int light,
      int overlay,
      int color,
      TextureAtlasSprite sprite,
      int outlineColor,
      CrumblingOverlay crumbling
   ) {
      int finalColor = color;
      int hitColor = state instanceof LivingEntityRenderState livingState && HitColor.INSTANCE != null ? HitColor.INSTANCE.colorFor(livingState) : 0;
      if (state instanceof LivingEntityRenderState livingState
         && livingState.isInvisible
         && SeeInvisibles.INSTANCE != null
         && SeeInvisibles.INSTANCE.isEnabled()) {
         float opacity = SeeInvisibles.INSTANCE.opacity.get().floatValue();
         int alpha = Mth.clamp((int)(opacity * 255.0F), 0, 255);
         finalColor = ARGB.color(alpha, ARGB.red(color), ARGB.green(color), ARGB.blue(color));
      }

      if (hitColor != 0) {
         finalColor = hitColor;
         renderType = HitColor.flatModelType();
         sprite = null;
      }

      if (state instanceof AvatarRenderState avatarState && CustomModels.INSTANCE != null && CustomModels.INSTANCE.shouldReplace(avatarState)) {
         BaconModelRenderer.submitThirdPerson(avatarState, poses, collector, light, overlay, finalColor);
      } else {
         collector.submitModel(model, state, poses, renderType, light, overlay, finalColor, sprite, outlineColor, crumbling);
      }
   }

   @Redirect(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"
      )
   )
   private void customModels$keepHeldItemsOnly(
      RenderLayer layer, PoseStack poses, SubmitNodeCollector collector, int light, EntityRenderState state, float bodyYaw, float pitch
   ) {
      boolean custom = state instanceof AvatarRenderState avatarState && CustomModels.INSTANCE != null && CustomModels.INSTANCE.shouldReplace(avatarState);
      if (!custom || layer instanceof PlayerItemInHandLayer) {
         layer.submit(poses, collector, light, state, bodyYaw, pitch);
      }
   }

   @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
   private void onShouldShowName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
      if (Nametags.INSTANCE != null && Nametags.INSTANCE.isEnabled()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(
      method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
      at = @At("TAIL")
   )
   private void onExtractRenderState(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      boolean firstPerson = mc.options.getCameraType().isFirstPerson();
      // FakeRotation имеет приоритет над серверной ротацией ауры: серверу аура свои углы
      // шлёт как раньше, а на экране вместо них рисуется фейковая ротация.
      if (entity == mc.player
         && FakeRotation.INSTANCE != null
         && FakeRotation.INSTANCE.isEnabled()
         && !firstPerson
         && !HandRenderState.isRenderingHand()) {
         float[] fake = FakeRotation.INSTANCE.compute(entity.getYRot(), entity.getXRot());
         state.yRot = 0.0F;
         state.bodyRot = fake[0];
         state.xRot = fake[1];
      } else if (entity == mc.player && RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation()) {
         if (!firstPerson && !HandRenderState.isRenderingHand()) {
            float serverYaw = RotationStorage.instance.serverYaw();
            double speedSqr = entity.getDeltaMovement().horizontalDistanceSqr();
            float clampedBodyYaw;
            if (speedSqr > 0.0025 && entity.onGround()) {
               float diff = Mth.wrapDegrees(serverYaw - entity.yBodyRot);
               clampedBodyYaw = serverYaw - Mth.clamp(diff, -50.0F, 50.0F);
            } else {
               clampedBodyYaw = serverYaw;
            }

            state.yRot = Mth.wrapDegrees(serverYaw - clampedBodyYaw);
            state.bodyRot = clampedBodyYaw;
            state.xRot = RotationStorage.instance.serverPitch();
         } else {
            float freeYaw = entity.getYRot();
            float freePitch = entity.getXRot();
            state.yRot = 0.0F;
            state.bodyRot = freeYaw;
            state.xRot = freePitch;
         }
      }

      if (entity instanceof Player && entity.isInvisible() && SeeInvisibles.INSTANCE != null && SeeInvisibles.INSTANCE.isEnabled()) {
         state.isInvisibleToPlayer = false;
      }

      if (HitColor.INSTANCE != null) {
         HitColor.INSTANCE.capture(entity, state);
      }
   }
}
