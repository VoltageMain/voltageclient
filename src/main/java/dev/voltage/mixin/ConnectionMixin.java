package dev.voltage.mixin;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.utils.combat.ServerSprintTracker;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import io.netty.channel.SimpleChannelInboundHandler;

@Mixin(Connection.class)
public abstract class ConnectionMixin extends SimpleChannelInboundHandler {
   @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (ClientCore.INSTANCE != null && ClientCore.INSTANCE.modules() != null) {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onSendPacket(packet, ci);
               if (ci.isCancellable() && ci.isCancelled()) {
                  return;
               }
            }
         }
      }
   }

   @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("TAIL"))
   private void voltage$trackSentSprintPacket(Packet<?> packet, CallbackInfo ci) {
      ServerSprintTracker.INSTANCE.onSendPacket(packet);
   }

   @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void onChannelRead(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
      if (ClientCore.INSTANCE != null && ClientCore.INSTANCE.modules() != null) {
         ClientCore.INSTANCE.rct().onReceivePacket(packet);

         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onReceivePacket(packet, ci);
               if (ci.isCancellable() && ci.isCancelled()) {
                  return;
               }
            }
         }
      }
   }
}
