package dev.voltage.mixin;

import dev.voltage.modules.impl.render.CustomModels;
import dev.voltage.modules.impl.render.NarutoRun;
import dev.voltage.modules.impl.render.cosmetics.CosmeticRenderLayer;
import dev.voltage.modules.impl.render.emotes.CigarEmote;
import net.minecraft.client.Minecraft;
import dev.voltage.render.model.BaconModelRenderer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin extends LivingEntityRenderer {
   protected AvatarRendererMixin() {
      super(null, null, 0.0F);
   }
   @Inject(method = "<init>", at = @At("TAIL"))
   private void cosmetics$addLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
      this.addLayer(new CosmeticRenderLayer((RenderLayerParent<AvatarRenderState, PlayerModel>)(Object)this));
   }
   @Inject(
      method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
      at = @At("TAIL")
   )
   private void customModels$captureMotion(Avatar entity, AvatarRenderState state, float tickDelta, CallbackInfo ci) {
      if (CustomModels.INSTANCE != null && CustomModels.INSTANCE.isEnabled()) {
         BaconModelRenderer.updateMotion(entity, state);
      }

      if (NarutoRun.INSTANCE != null && NarutoRun.INSTANCE.isEnabled()) {
         NarutoRun.capturePlayerState(entity, state);
      }

      if (Minecraft.getInstance().player != null && entity == Minecraft.getInstance().player) {
         CigarEmote.captureLocalAvatar(state);
      }
   }
}
