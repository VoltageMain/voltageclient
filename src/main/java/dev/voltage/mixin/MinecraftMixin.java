package dev.voltage.mixin;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.player.NoDelayRightClick;
import dev.voltage.modules.impl.render.FrameSync;
import dev.voltage.render.esp.ShaderEspGlow;
import dev.voltage.utils.client.TimerManager;
import dev.voltage.utils.combat.ServerSprintTracker;
import dev.voltage.utils.combat.SprintManager;
import dev.voltage.utils.prediction.ElytraPredictionSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin extends ReentrantBlockableEventLoop {
   protected MinecraftMixin() {
      super(null, false);
   }
   @Inject(method = "tick()V", at = @At("HEAD"))
   private void onTick(CallbackInfo ci) {
      if (NoDelayRightClick.INSTANCE != null && NoDelayRightClick.INSTANCE.isEnabled()) {
         NoDelayRightClick.clearDelay();
      }

      SprintManager.tick();
      if (Aura.INSTANCE != null && Aura.INSTANCE.isEnabled()) {
         Aura.INSTANCE.onAuraTick();
      }
   }

   @Inject(method = "getTickTargetMillis", at = @At("RETURN"), cancellable = true)
   private void onGetTickTargetMillis(CallbackInfoReturnable<Float> cir) {
      cir.setReturnValue(TimerManager.apply((Float)cir.getReturnValue()));
   }

   @Inject(method = "getFps", at = @At("RETURN"), cancellable = true)
   private void voltage$displayedFps(CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(FrameSync.displayedFps((Integer)cir.getReturnValue()));
   }

    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void onCreateTitle(CallbackInfoReturnable<String> cir) {
       cir.setReturnValue("Voltage Client");
    }

   @Inject(method = "setLevel", at = @At("HEAD"))
   private void onSetLevel(ClientLevel level, CallbackInfo ci) {
      ElytraPredictionSystem.clearAll();
      SprintManager.reset();
      ServerSprintTracker.INSTANCE.reset();
   }

   @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
   private void voltage$espGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
      if (ShaderEspGlow.shouldGlow(entity)) {
         cir.setReturnValue(true);
      }
   }
}
