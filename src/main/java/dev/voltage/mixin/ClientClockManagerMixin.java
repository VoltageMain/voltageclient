package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.modules.impl.render.ColorPlus;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
public abstract class ClientClockManagerMixin extends Object {
   @Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true)
   private void voltage$overrideTime(Holder<WorldClock> clock, CallbackInfoReturnable<Long> cir) {
      ColorPlus color = ColorPlus.INSTANCE;
      Ambience amb = Ambience.get();
      if (amb != null && amb.isEnabled() && amb.lockTime.get()) {
         cir.setReturnValue(amb.overriddenTimeTicks());
      } else if (color != null && color.isEnabled() && color.goldenHour.get()) {
         cir.setReturnValue(color.time.get().longValue());
      }
   }
}
