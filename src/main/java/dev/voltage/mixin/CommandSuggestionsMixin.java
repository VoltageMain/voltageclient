package dev.voltage.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.impl.render.CustomChat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.CommandSuggestions.SuggestionsList;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.SharedSuggestionProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin extends Object {
   @Final
   @Shadow
   private EditBox input;
   @Shadow
   private boolean keepSuggestions;
   @Shadow
   private ParseResults<ClientSuggestionProvider> currentParse;
   @Shadow
   private CompletableFuture<Suggestions> pendingSuggestions;
   @Shadow
   private SuggestionsList suggestions;
   @Final
   @Shadow
   private List<?> commandUsage;

   @Shadow
   public abstract void showSuggestions(boolean var1);

   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelSuggestionsRender(GuiGraphicsExtractor extractor, int mouseX, int mouseY, CallbackInfo ci) {
      if (CustomChat.shouldUseCustomInput()) {
         ci.cancel();
      }
   }

   @Inject(method = "extractSuggestions", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelSuggestionsList(GuiGraphicsExtractor extractor, int mouseX, int mouseY, CallbackInfoReturnable<Boolean> cir) {
      if (CustomChat.shouldUseCustomInput()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "extractUsage", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelUsage(GuiGraphicsExtractor extractor, CallbackInfo ci) {
      if (CustomChat.shouldUseCustomInput()) {
         ci.cancel();
      }
   }

   @Inject(method = "updateCommandInfo", at = @At("HEAD"), cancellable = true)
   public void onUpdateCommandInfo(CallbackInfo ci) {
      String text = this.input.getValue();
      String prefix = ClientCore.INSTANCE.commandStorage().getPrefix();
      if (text.startsWith(prefix)) {
         if (this.currentParse != null && !this.currentParse.getReader().getString().equals(text)) {
            this.currentParse = null;
         }

         if (!this.keepSuggestions) {
            this.input.setSuggestion(null);
            this.suggestions = null;
         }

         this.commandUsage.clear();
         StringReader reader = new StringReader(text);
         reader.setCursor(reader.getCursor() + prefix.length());
         CommandDispatcher<SharedSuggestionProvider> dispatcher = ClientCore.INSTANCE.commandStorage().getDispatcher();
         if (this.currentParse == null) {
            this.currentParse = (ParseResults<ClientSuggestionProvider>)(ParseResults<?>)dispatcher.parse(reader, ClientCore.INSTANCE.commandStorage().getSource());
         }

         int cursor;
         if ((cursor = this.input.getCursorPosition()) >= 1 && (this.suggestions == null || !this.keepSuggestions)) {
            this.pendingSuggestions = dispatcher.getCompletionSuggestions((ParseResults<SharedSuggestionProvider>)(ParseResults<?>)this.currentParse, cursor);
            this.pendingSuggestions.thenRun(() -> {
               if (this.pendingSuggestions.isDone()) {
                  this.showSuggestions(false);
               }
            });
         }

         ci.cancel();
      }
   }
}
