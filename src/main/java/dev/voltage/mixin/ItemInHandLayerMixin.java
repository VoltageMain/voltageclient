package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.impl.render.emotes.CigarEmote;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Во время эмуации предметы в руках локального игрока заменяются
 * на сигарету и зажигалку (порт HeldFeatureMixin из community).
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
   @Inject(
      method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;FF)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void onSubmitHeld(PoseStack poseStack, SubmitNodeCollector collector, int light, net.minecraft.client.renderer.entity.state.ArmedEntityRenderState state, float entityYaw, float entityPitch, CallbackInfo ci) {
      if (!CigarEmote.isActive() || !(state instanceof AvatarRenderState avatar) || !CigarEmote.isLocalAvatar(avatar)) {
         return;
      }

      ci.cancel();
      CigarEmote.renderThirdPersonProps(avatar, poseStack, collector, light);
   }

   private ItemInHandLayerMixin() {
   }
}
