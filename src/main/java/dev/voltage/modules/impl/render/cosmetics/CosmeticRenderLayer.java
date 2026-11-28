package dev.voltage.modules.impl.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class CosmeticRenderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
   public CosmeticRenderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
      super(parent);
   }

   @Override
   public void submit(PoseStack poses, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null || state.id != minecraft.player.getId() || state.isInvisible || state.isSpectator) {
         return;
      }

      CosmeticRenderer.submit(poses, collector, light, this.getParentModel());
   }
}
