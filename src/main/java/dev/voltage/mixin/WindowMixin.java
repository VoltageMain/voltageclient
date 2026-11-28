package dev.voltage.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import dev.voltage.utils.client.WindowIconUtil;
import net.minecraft.server.packs.PackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowMixin extends Object {
   @Shadow
   public abstract long handle();

   @Inject(method = "setIcon", at = @At("HEAD"), cancellable = true)
   private void onSetIcon(PackResources packResources, IconSet iconSet, CallbackInfo ci) {
      WindowIconUtil.applyCustomIcon(this.handle());
      ci.cancel();
   }
}
