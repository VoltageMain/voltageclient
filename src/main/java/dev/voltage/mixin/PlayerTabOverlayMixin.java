package dev.voltage.mixin;

import dev.voltage.modules.impl.misc.NameProtect;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin extends Object {
   @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
   private void voltage$patchTabDisplayName(PlayerInfo playerInfo, CallbackInfoReturnable<Component> cir) {
      NameProtect nameProtect = NameProtect.INSTANCE;
      if (nameProtect != null && nameProtect.isEnabled() && playerInfo != null) {
         Component original = (Component)cir.getReturnValue();
         Component patched = nameProtect.patchTabDisplayName(playerInfo, original);
         if (patched != null && patched != original) {
            cir.setReturnValue(patched);
         }
      }
   }
}
