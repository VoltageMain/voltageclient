package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.modules.impl.render.Removals;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.Level;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin extends Level {
   protected ClientLevelMixin() {
      super(null, null, null, null, false, false, 0L, 0);
   }
   @Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
   private void onTickWeatherEffects(CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Погода")) {
         ci.cancel();
      } else {
         Ambience amb = Ambience.get();
         if (amb != null && amb.isWinterActive()) {
            ci.cancel();
         }
      }
   }
}
