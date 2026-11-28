package dev.voltage.mixin;

import dev.voltage.modules.impl.render.anchors.AnchorFX;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Клиентские наблюдения за блоками и взрывами для Anchor FX; геймплей не меняется. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
   @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
   private void voltage$onBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
      if (packet == null) {
         return;
      }
      ClientPacketListener self = (ClientPacketListener)(Object)this;
      net.minecraft.client.multiplayer.ClientLevel level = self.getLevel();
      if (level != null) {
         BlockPos pos = packet.getPos();
         AnchorFX.hookBlock(pos, level.getBlockState(pos), packet.getBlockState());
      }
   }

   @Inject(method = "handleChunkBlocksUpdate", at = @At("HEAD"))
   private void voltage$onSectionBlocksUpdate(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
      if (packet == null) {
         return;
      }
      ClientPacketListener self = (ClientPacketListener)(Object)this;
      net.minecraft.client.multiplayer.ClientLevel level = self.getLevel();
      if (level == null) {
         return;
      }
      packet.runUpdates((pos, nextState) -> AnchorFX.hookBlock(pos, level.getBlockState(pos), nextState));
   }

   @Inject(method = "handleExplosion", at = @At("TAIL"))
   private void voltage$onExplosion(ClientboundExplodePacket packet, CallbackInfo ci) {
      if (packet != null && packet.center() != null) {
         AnchorFX.hookExplosion(packet.center());
      }
   }
}
