package dev.voltage.mixin;

import dev.voltage.modules.impl.misc.NameProtect;
import dev.voltage.modules.impl.render.CustomChat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.ChatComponent.DisplayMode;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin extends Object {
   @Inject(
      method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void voltage$cancelVanillaChat(
      GuiGraphicsExtractor extractor, Font font, int tickCount, int mouseX, int mouseY, DisplayMode displayMode, boolean selectText, CallbackInfo ci
   ) {
      if (CustomChat.shouldUse()) {
         ci.cancel();
      }
   }

   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
      at = @At("HEAD"),
      argsOnly = true
   )
   private Component voltage$modifyChatMessage(Component message) {
      NameProtect nameProtect = NameProtect.INSTANCE;
      return nameProtect != null && nameProtect.isEnabled() ? nameProtect.patchChatText(message) : message;
   }
}
