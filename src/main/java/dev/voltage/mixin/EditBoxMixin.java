package dev.voltage.mixin;

import dev.voltage.modules.impl.render.CustomChat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.AbstractWidget;

@Mixin(EditBox.class)
public abstract class EditBoxMixin extends AbstractWidget {
   protected EditBoxMixin() {
      super(0, 0, 0, 0, null);
   }
   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
   private void voltage$hideChatInput(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      if (CustomChat.shouldUseCustomInput()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.gui.screen() instanceof ChatScreen chatScreen) {
            EditBox input = ((ChatScreenAccessor)chatScreen).voltage$getInput();
            if (input == (Object)this) {
               ci.cancel();
            }
         }
      }
   }
}
