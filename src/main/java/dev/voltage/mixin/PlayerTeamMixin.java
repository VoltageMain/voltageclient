package dev.voltage.mixin;

import dev.voltage.modules.impl.misc.NameProtect;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTeam.class)
public abstract class PlayerTeamMixin extends Team {
   @Inject(method = "formatNameForTeam", at = @At("HEAD"), cancellable = true)
   private static void voltage$patchTeamDisplayName(Team team, Component player, CallbackInfoReturnable<MutableComponent> cir) {
      NameProtect np = NameProtect.INSTANCE;
      if (np != null && np.isEnabled()) {
         if (team == null) {
            if (player != null) {
               Component patched = np.patchScoreboardComponent(player);
               if (patched != null && patched != player) {
                  cir.setReturnValue(patched.copy());
               }
            }
         } else {
            MutableComponent patched = np.patchTeamFormat(team, player);
            if (patched != null) {
               cir.setReturnValue(patched);
            }
         }
      }
   }

   @Inject(method = "getFormattedName", at = @At("HEAD"), cancellable = true)
   private void voltage$patchFormattedName(Component player, CallbackInfoReturnable<MutableComponent> cir) {
      NameProtect np = NameProtect.INSTANCE;
      if (np != null && np.isEnabled()) {
         MutableComponent patched = np.patchTeamFormat((PlayerTeam)(Object)this, player);
         if (patched != null) {
            cir.setReturnValue(patched);
         }
      }
   }
}
