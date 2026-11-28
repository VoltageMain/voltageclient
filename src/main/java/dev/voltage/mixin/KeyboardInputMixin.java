package dev.voltage.mixin;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.utils.combat.SprintManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
   @Inject(method = "tick()V", at = @At("TAIL"))
   private void onPlayerInputTick(CallbackInfo ci) {
      if (ClientCore.INSTANCE != null && ClientCore.INSTANCE.modules() != null) {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onMoveInput(this);
            }
         }
      }

      Minecraft mc = Minecraft.getInstance();
      if (SprintManager.isResetPending(mc.player)) {
         this.setSprintKey(false);
      } else if (SprintManager.shouldDropForwardImpulse() && !Sprint.isSaveSprint()) {
         this.moveVector = new Vec2(this.moveVector.x, 0.0F);
         this.keyPresses = new Input(
            false, this.keyPresses.backward(), this.keyPresses.left(), this.keyPresses.right(), this.keyPresses.jump(), this.keyPresses.shift(), false
         );
      } else {
         if (Sprint.shouldForceSprintKey(this)) {
            this.setSprintKey(true);
         } else if (Sprint.isPaused() && this.keyPresses.sprint()) {
            this.setSprintKey(false);
         }

         if (Sprint.shouldSynthesizeOmniImpulse(this)) {
            this.moveVector = new Vec2(this.moveVector.x, 0.002F);
         }
      }
   }

   private void setSprintKey(boolean sprint) {
      this.keyPresses = new Input(
         this.keyPresses.forward(),
         this.keyPresses.backward(),
         this.keyPresses.left(),
         this.keyPresses.right(),
         this.keyPresses.jump(),
         this.keyPresses.shift(),
         sprint
      );
   }
}
