package dev.voltage.mixin;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.FastBreak;
import dev.voltage.modules.impl.player.NoInteract;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin extends Object {
   @Shadow
   private int destroyDelay;

   @Inject(method = "continueDestroyBlock", at = @At("HEAD"))
   private void onContinueDestroyBlock(BlockPos pos, Direction side, CallbackInfoReturnable<Boolean> cir) {
      if (FastBreak.INSTANCE != null && FastBreak.INSTANCE.isEnabled() && FastBreak.INSTANCE.noDelay.get()) {
         this.destroyDelay = 0;
      }
   }

   @Inject(method = "startDestroyBlock", at = @At("HEAD"))
   private void onStartDestroyBlock(BlockPos pos, Direction side, CallbackInfoReturnable<Boolean> cir) {
      if (FastBreak.INSTANCE != null && FastBreak.INSTANCE.isEnabled() && FastBreak.INSTANCE.noDelay.get()) {
         this.destroyDelay = 0;
      }
   }

   @Inject(
      method = "useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
      at = @At("HEAD"),
      cancellable = true
   )
   private void onUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
      if (NoInteract.INSTANCE != null && NoInteract.INSTANCE.isEnabled()) {
         cir.setReturnValue(InteractionResult.FAIL);
      }
   }

   @Inject(method = "attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
   private void onAttack(Player player, Entity target, CallbackInfo ci) {
      if (ClientCore.INSTANCE != null && ClientCore.INSTANCE.fakePlayers().isFake(target)) {
         ci.cancel();
         ClientCore.INSTANCE.fakePlayers().handleHit(player, target);
         if (player == Minecraft.getInstance().player && ClientCore.INSTANCE.modules() != null) {
            for (Module module : ClientCore.INSTANCE.modules().modules()) {
               if (module.isEnabled()) {
                  module.onAttack(target);
               }
            }
         }
      } else {
         if (player == Minecraft.getInstance().player && ClientCore.INSTANCE != null && ClientCore.INSTANCE.modules() != null) {
            for (Module module : ClientCore.INSTANCE.modules().modules()) {
               if (module.isEnabled()) {
                  module.onAttack(target);
               }
            }
         }
      }
   }
}
