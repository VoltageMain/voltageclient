package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.core.ClientCore;
import dev.voltage.utils.chat.ChatUtils;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.commands.SharedSuggestionProvider;

public final class FakePlayerCommand extends Command {
   public FakePlayerCommand() {
      super("fakeplayer");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      ((LiteralArgumentBuilder)builder.then(((LiteralArgumentBuilder)this.literal("add").executes(context -> {
         this.spawn(null);
         return 1;
      })).then(this.arg("name", StringArgumentType.word()).executes(context -> {
         String name = (String)context.getArgument("name", String.class);
         this.spawn(name);
         return 1;
      })))).then(this.literal("clear").executes(context -> {
         int removed = ClientCore.INSTANCE.fakePlayers().clear();
         if (removed > 0) {
            ChatUtils.sendMessage("Удалено фейк-игроков: " + removed);
         } else {
            ChatUtils.sendMessage("Нет активных фейк-игроков!");
         }

         return 1;
      }));
   }

   private void spawn(String name) {
      if (this.mc.player != null && this.mc.level != null) {
         RemotePlayer fake = ClientCore.INSTANCE.fakePlayers().add(name);
         if (fake == null) {
            ChatUtils.sendMessage("Не удалось создать фейк-игрока!");
         } else {
            ChatUtils.sendMessage("Фейк-игрок \"" + fake.getGameProfile().name() + "\" добавлен.");
         }
      } else {
         ChatUtils.sendMessage("Зайди в мир, чтобы заспавнить фейк-игрока!");
      }
   }
}
