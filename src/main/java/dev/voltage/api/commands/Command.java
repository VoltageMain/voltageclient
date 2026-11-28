package dev.voltage.api.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;

public abstract class Command {
   protected final Minecraft mc = Minecraft.getInstance();
   private final String command;

   public Command(String command) {
      this.command = command;
   }

   public String getCommand() {
      return this.command;
   }

   public abstract void execute(LiteralArgumentBuilder<SharedSuggestionProvider> var1);

   public void register(CommandDispatcher<SharedSuggestionProvider> dispatcher) {
      LiteralArgumentBuilder<SharedSuggestionProvider> builder = LiteralArgumentBuilder.literal(this.command);
      this.execute(builder);
      dispatcher.register(builder);
   }

   protected <T> RequiredArgumentBuilder<SharedSuggestionProvider, T> arg(String name, ArgumentType<T> type) {
      return RequiredArgumentBuilder.argument(name, type);
   }

   protected LiteralArgumentBuilder<SharedSuggestionProvider> literal(String name) {
      return LiteralArgumentBuilder.literal(name);
   }
}
