package dev.voltage.mixin;

import dev.voltage.modules.impl.misc.NameProtect;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(StringDecomposer.class)
public abstract class StringDecomposerMixin extends Object {
   @ModifyArg(
      method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/StringDecomposer;iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
         ordinal = 0
      ),
      index = 0
   )
   private static String wonderful$patchVisitedText(String text) {
      NameProtect nameProtect = NameProtect.INSTANCE;
      return nameProtect != null && nameProtect.isEnabled() && !Boolean.TRUE.equals(NameProtect.PATCHING.get()) ? nameProtect.patchIncomingText(text) : text;
   }
}
