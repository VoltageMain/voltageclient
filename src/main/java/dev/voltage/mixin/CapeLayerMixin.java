package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.modules.impl.render.cosmetics.CosmeticCatalog;
import dev.voltage.modules.impl.render.cosmetics.CosmeticCategory;
import dev.voltage.modules.impl.render.cosmetics.CosmeticEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
   @Shadow
   @Final
   private HumanoidModel<AvatarRenderState> model;

   @Shadow
   private boolean hasLayer(ItemStack stack, LayerType type) {
      throw new AssertionError();
   }

   @Inject(
      method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void cosmetics$renderCape(
      PoseStack poses, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot, CallbackInfo ci
   ) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null || state.id != minecraft.player.getId()) {
         return;
      }

      CosmeticEntry cape = CosmeticCatalog.INSTANCE.equipped(CosmeticCategory.CAPES);
      Identifier texture = cape == null ? null : cape.textureId();
      if (texture == null) {
         return;
      }

      state.showCape = true;
      ci.cancel();
      if (!state.isInvisible && !state.isSpectator && !this.hasLayer(state.chestEquipment, LayerType.WINGS)) {
         poses.pushPose();
         if (this.hasLayer(state.chestEquipment, LayerType.HUMANOID)) {
            poses.translate(0.0F, -0.053125F, 0.06875F);
         }

         collector.submitModel(this.model, state, poses, RenderTypes.entitySolid(texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
         poses.popPose();
      }
   }
}
