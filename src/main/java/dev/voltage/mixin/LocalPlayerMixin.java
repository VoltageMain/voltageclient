package dev.voltage.mixin;

import dev.voltage.api.storages.FreeLookStorage;
import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.impl.movement.AirStuck;
import dev.voltage.modules.impl.movement.ElytraFly;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.impl.movement.NoSlow;
import dev.voltage.utils.combat.SprintManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.player.AbstractClientPlayer;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin extends AbstractClientPlayer {
   protected LocalPlayerMixin() {
      super(null, null);
   }
   private float cacheYaw;
   private float cachePitch;
   private float cacheYBob;
   private float cacheXBob;
   private boolean yawSwappedForTick = false;
   private boolean voltage$reentrantMove = false;

   @Inject(method = "canStartSprinting()Z", at = @At("HEAD"), cancellable = true)
   private void voltage$blockSprintStartDuringReset(CallbackInfoReturnable<Boolean> cir) {
      LocalPlayer player = (LocalPlayer)(Object)this;
      if (SprintManager.isResetPending(player)) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "itemUseSpeedMultiplier()F", at = @At("HEAD"), cancellable = true)
   private void voltage$noSlowItemUseMultiplier(CallbackInfoReturnable<Float> cir) {
      NoSlow noSlow = NoSlow.INSTANCE;
      if (noSlow != null && noSlow.shouldRemoveItemUseSlow()) {
         cir.setReturnValue(1.0F);
      }
   }

   @Inject(method = "isSlowDueToUsingItem()Z", at = @At("HEAD"), cancellable = true)
   private void voltage$noSlowAllowSprintWhileUsing(CallbackInfoReturnable<Boolean> cir) {
      NoSlow noSlow = NoSlow.INSTANCE;
      if (noSlow != null && noSlow.shouldAllowSprintWhileUsing()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "sendIsSprintingIfNeeded()V", at = @At("HEAD"))
   private void voltage$prepareSprintResetPacket(CallbackInfo ci) {
      SprintManager.prepareSprintPacket((LocalPlayer)(Object)this);
   }

   @Inject(method = "sendIsSprintingIfNeeded()V", at = @At("TAIL"))
   private void voltage$finishSprintResetPacket(CallbackInfo ci) {
      SprintManager.onSprintPacketSent((LocalPlayer)(Object)this);
   }

   @Inject(method = "tick()V", at = @At("HEAD"))
   private void onPlayerTick(CallbackInfo ci) {
      LocalPlayer player = (LocalPlayer)(Object)this;
      if (RotationStorage.instance != null && RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation()) {
         FreeLookStorage.setFreeYaw(player.getYRot());
         FreeLookStorage.setFreePitch(player.getXRot());
      }

      boolean shouldSwap = RotationStorage.instance != null && RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation();
      if (shouldSwap) {
         this.cacheYaw = player.getYRot();
         this.cachePitch = player.getXRot();
         this.cacheYBob = player.yBob;
         this.cacheXBob = player.xBob;
         player.setYRot(RotationStorage.instance.serverYaw());
         player.setXRot(RotationStorage.instance.serverPitch());
         this.yawSwappedForTick = true;
      } else {
         this.yawSwappedForTick = false;
      }
   }

   @Inject(method = "tick()V", at = @At("RETURN"))
   private void onPlayerTickReturn(CallbackInfo ci) {
      if (this.yawSwappedForTick) {
         LocalPlayer player = (LocalPlayer)(Object)this;
         player.setYRot(this.cacheYaw);
         player.setXRot(this.cachePitch);
         player.yRotO = this.cacheYaw;
         player.xRotO = this.cachePitch;
         player.yBodyRot = this.cacheYaw;
         player.yHeadRot = this.cacheYaw;
         player.yBodyRotO = this.cacheYaw;
         player.yHeadRotO = this.cacheYaw;
         player.yBobO = this.cacheYBob;
         player.xBobO = this.cacheXBob;
         player.yBob = this.cacheYBob + (this.cacheYaw - this.cacheYBob) * 0.5F;
         player.xBob = this.cacheXBob + (this.cachePitch - this.cacheXBob) * 0.5F;
         this.yawSwappedForTick = false;
      }
   }

   @Inject(method = "sendPosition", at = @At("HEAD"))
   private void onSendPositionHead(CallbackInfo ci) {
      if (!this.yawSwappedForTick) {
         LocalPlayer player = (LocalPlayer)(Object)this;
         if (RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation()) {
            this.cacheYaw = player.getYRot();
            this.cachePitch = player.getXRot();
            player.setYRot(RotationStorage.instance.serverYaw());
            player.setXRot(RotationStorage.instance.serverPitch());
         }
      }
   }

   @Inject(method = "sendPosition", at = @At("RETURN"))
   private void onSendPositionReturn(CallbackInfo ci) {
      if (!this.yawSwappedForTick) {
         LocalPlayer player = (LocalPlayer)(Object)this;
         if (RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation()) {
            player.setYRot(this.cacheYaw);
            player.setXRot(this.cachePitch);
         }
      }
   }

   @Inject(method = "applyInput()V", at = @At("TAIL"))
   private void onUpdateHandBob(CallbackInfo ci) {
      if (FreeCam.INSTANCE != null && FreeCam.INSTANCE.controlsLocalPlayer()) {
         LocalPlayer player = (LocalPlayer)(Object)this;
         player.yBobO = player.yBob;
         player.xBobO = player.xBob;
         player.xBob = player.xBob + (player.getXRot() - player.xBob) * 0.5F;
         player.yBob = player.yBob + (player.getYRot() - player.yBob) * 0.5F;
      }
   }

   @Inject(method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
   private void onMove(MoverType type, Vec3 movement, CallbackInfo ci) {
      if (ElytraFly.INSTANCE != null && !this.voltage$reentrantMove) {
         Vec3 modified = ElytraFly.INSTANCE.modifyMovement(movement);
         if (modified != movement) {
            this.voltage$reentrantMove = true;

            try {
               ((LocalPlayer)(Object)this).move(type, modified);
            } finally {
               this.voltage$reentrantMove = false;
            }

            ci.cancel();
            return;
         }
      }

      if (AirStuck.INSTANCE != null && AirStuck.INSTANCE.isFrozen()) {
         ci.cancel();
      } else {
         if (FreeCam.INSTANCE != null && FreeCam.INSTANCE.controlsLocalPlayer()) {
            ci.cancel();
         }
      }
   }
}
