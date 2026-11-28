package dev.voltage.mixin;

import dev.voltage.modules.impl.misc.NameProtect;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerScoreEntry.class)
public abstract class PlayerScoreEntryMixin extends Object {
   @Inject(method = "ownerName", at = @At("RETURN"), cancellable = true)
   private void voltage$patchOwnerName(CallbackInfoReturnable<Component> cir) {
      NameProtect np = NameProtect.INSTANCE;
      if (np != null && np.isEnabled()) {
         Component orig = (Component)cir.getReturnValue();
         if (orig != null) {
            Component patched = np.patchScoreboardComponent(orig);
            if (patched != null && patched != orig) {
               cir.setReturnValue(patched);
            }
         }
      }
   }

   @Inject(method = "display", at = @At("RETURN"), cancellable = true)
   private void voltage$patchDisplay(CallbackInfoReturnable<Component> cir) {
      NameProtect np = NameProtect.INSTANCE;
      if (np != null && np.isEnabled()) {
         Component orig = (Component)cir.getReturnValue();
         if (orig != null) {
            Component patched = np.patchScoreboardComponent(orig);
            if (patched != null && patched != orig) {
               cir.setReturnValue(patched);
            }
         }
      }
   }
}
