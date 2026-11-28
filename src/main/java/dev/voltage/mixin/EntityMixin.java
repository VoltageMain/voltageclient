package dev.voltage.mixin;

import dev.voltage.modules.impl.player.NoPush;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin extends Object {
   @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
   private void preventPlayerPush(Entity entity, CallbackInfo ci) {
      Entity self = (Entity)(Object)this;
      Player player = Minecraft.getInstance().player;
      if (NoPush.INSTANCE != null
         && NoPush.INSTANCE.isEnabled()
         && NoPush.INSTANCE.players().get()
         && player != null
         && self instanceof Player
         && entity instanceof Player
         && (self == player || entity == player)) {
         ci.cancel();
      }
   }

   @Inject(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
   private void preventBlockPush(MoverType moverType, Vec3 movement, CallbackInfo ci) {
      if (moverType == MoverType.PISTON
         && ((Entity)(Object)this) == Minecraft.getInstance().player
         && NoPush.INSTANCE != null
         && NoPush.INSTANCE.isEnabled()
         && NoPush.INSTANCE.blocks().get()) {
         ci.cancel();
      }
   }
}
