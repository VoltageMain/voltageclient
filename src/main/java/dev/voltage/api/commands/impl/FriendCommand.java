package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.core.ClientCore;
import dev.voltage.utils.chat.ChatUtils;
import java.util.List;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;

public final class FriendCommand extends Command {
   public FriendCommand() {
      super("friend");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)builder.then(
                  this.literal("add").then(this.arg("player", StringArgumentType.word()).suggests((context, builder1) -> {
                     if (this.mc.getConnection() != null) {
                        for (PlayerInfo info : this.mc.getConnection().getOnlinePlayers()) {
                           String name = info.getProfile().name();
                           if (name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase())) {
                              builder1.suggest(name);
                           }
                        }
                     }

                     return builder1.buildFuture();
                  }).executes(context -> {
                     String player = (String)context.getArgument("player", String.class);
                     if (!ClientCore.INSTANCE.friendStorage().isFriend(player)) {
                        ClientCore.INSTANCE.friendStorage().add(player);
                        ChatUtils.sendMessage("Игрок " + player + " добавлен в друзья!");
                     } else {
                        ChatUtils.sendMessage("Игрок " + player + " уже в списке друзей!");
                     }

                     return 1;
                  }))
               ))
               .then(
                  this.literal("remove")
                     .then(
                        this.arg("player", StringArgumentType.word())
                           .suggests(
                              (context, builder1) -> {
                                 ClientCore.INSTANCE
                                    .friendStorage()
                                    .getFriends()
                                    .stream()
                                    .sorted(String::compareTo)
                                    .filter(name -> name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase()))
                                    .forEach(builder1::suggest);
                                 return builder1.buildFuture();
                              }
                           )
                           .executes(context -> {
                              String player = (String)context.getArgument("player", String.class);
                              if (ClientCore.INSTANCE.friendStorage().isFriend(player)) {
                                 ClientCore.INSTANCE.friendStorage().remove(player);
                                 ChatUtils.sendMessage("Игрок " + player + " удалён из друзей!");
                              } else {
                                 ChatUtils.sendMessage("Игрок " + player + " не найден в списке друзей!");
                              }

                              return 1;
                           })
                     )
               ))
            .then(this.literal("list").executes(context -> {
               if (ClientCore.INSTANCE.friendStorage().isEmpty()) {
                  ChatUtils.sendMessage("Список друзей пуст!");
               } else {
                  StringBuilder sb = new StringBuilder();
                  List<String> friends = ClientCore.INSTANCE.friendStorage().getFriends();

                  for (int i = 0; i < friends.size(); i++) {
                     sb.append(friends.get(i));
                     if (i < friends.size() - 1) {
                        sb.append(", ");
                     }
                  }

                  ChatUtils.sendMessage("Друзья: " + sb);
               }

               return 1;
            })))
         .then(this.literal("clear").executes(context -> {
            if (!ClientCore.INSTANCE.friendStorage().isEmpty()) {
               ClientCore.INSTANCE.friendStorage().clear();
               ChatUtils.sendMessage("Список друзей очищен!");
            } else {
               ChatUtils.sendMessage("Список друзей пуст!");
            }

            return 1;
         }));
   }
}
