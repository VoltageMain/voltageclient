package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.api.storages.ConfigStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.utils.chat.ChatUtils;
import java.io.File;
import java.util.List;
import net.minecraft.commands.SharedSuggestionProvider;

public final class ConfigCommand extends Command {
   public ConfigCommand() {
      super("cfg");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)builder.then(
                     this.literal("save")
                        .then(
                           this.arg("name", StringArgumentType.word())
                              .suggests(
                                 (context, builder1) -> {
                                    ClientCore.INSTANCE
                                       .configStorage()
                                       .listConfigs()
                                       .stream()
                                       .map(ConfigStorage.Config::name)
                                       .sorted(String::compareTo)
                                       .filter(name -> name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase()))
                                       .forEach(builder1::suggest);
                                    return builder1.buildFuture();
                                 }
                              )
                              .executes(context -> {
                                 String name = (String)context.getArgument("name", String.class);

                                 try {
                                    ClientCore.INSTANCE.configStorage().saveConfig(name);
                                    ChatUtils.sendMessage("Конфиг \"" + name + "\" успешно сохранён!");
                                 } catch (Exception e) {
                                    ChatUtils.sendMessage("Ошибка при сохранении конфига \"" + name + "\"!");
                                    e.printStackTrace();
                                 }

                                 return 1;
                              })
                        )
                  ))
                  .then(
                     this.literal("load")
                        .then(
                           this.arg("name", StringArgumentType.word())
                              .suggests(
                                 (context, builder1) -> {
                                    ClientCore.INSTANCE
                                       .configStorage()
                                       .listConfigs()
                                       .stream()
                                       .map(ConfigStorage.Config::name)
                                       .sorted(String::compareTo)
                                       .filter(name -> name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase()))
                                       .forEach(builder1::suggest);
                                    return builder1.buildFuture();
                                 }
                              )
                              .executes(context -> {
                                 String name = (String)context.getArgument("name", String.class);

                                 try {
                                    ClientCore.INSTANCE.configStorage().loadConfig(name);
                                    ChatUtils.sendMessage("Конфиг \"" + name + "\" успешно загружен!");
                                 } catch (Exception e) {
                                    ChatUtils.sendMessage("Ошибка при загрузке конфига \"" + name + "\"!");
                                    e.printStackTrace();
                                 }

                                 return 1;
                              })
                        )
                  ))
               .then(
                  this.literal("delete")
                     .then(
                        this.arg("name", StringArgumentType.word())
                           .suggests(
                              (context, builder1) -> {
                                 ClientCore.INSTANCE
                                    .configStorage()
                                    .listConfigs()
                                    .stream()
                                    .map(ConfigStorage.Config::name)
                                    .sorted(String::compareTo)
                                    .filter(name -> name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase()))
                                    .forEach(builder1::suggest);
                                 return builder1.buildFuture();
                              }
                           )
                           .executes(context -> {
                              String name = (String)context.getArgument("name", String.class);
                              if (ClientCore.INSTANCE.configStorage().deleteConfig(name)) {
                                 ChatUtils.sendMessage("Конфиг \"" + name + "\" успешно удалён!");
                              } else {
                                 ChatUtils.sendMessage("Конфиг \"" + name + "\" не найден!");
                              }

                              return 1;
                           })
                     )
               ))
            .then(this.literal("list").executes(context -> {
               List<ConfigStorage.Config> list = ClientCore.INSTANCE.configStorage().listConfigs();
               if (list.isEmpty()) {
                  ChatUtils.sendMessage("Список конфигов пуст!");
               } else {
                  StringBuilder sb = new StringBuilder("Конфиги: ");

                  for (int i = 0; i < list.size(); i++) {
                     sb.append(list.get(i).name());
                     if (i < list.size() - 1) {
                        sb.append(", ");
                     }
                  }

                  ChatUtils.sendMessage(sb.toString());
               }

               return 1;
            })))
         .then(this.literal("dir").executes(context -> {
            try {
               File dir = ClientCore.INSTANCE.configStorage().getDir();
               new ProcessBuilder("explorer.exe", dir.getAbsolutePath()).start();
               ChatUtils.sendMessage("Папка с конфигурациями открыта!");
            } catch (Exception e) {
               ChatUtils.sendMessage("Ошибка при открытии папки!");
               e.printStackTrace();
            }

            return 1;
         }));
   }
}
