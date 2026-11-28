package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import dev.voltage.utils.chat.ChatUtils;
import java.lang.reflect.Field;
import java.util.Optional;
import net.minecraft.commands.SharedSuggestionProvider;
import org.lwjgl.glfw.GLFW;

public final class BindCommand extends Command {
   public BindCommand() {
      super("bind");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(
         this.literal("add")
            .then(
               this.arg("module", StringArgumentType.word())
                  .suggests(
                     (context, suggestionsBuilder) -> {
                        String remaining = suggestionsBuilder.getRemaining().toLowerCase();
                        ClientCore.INSTANCE
                           .modules()
                           .modules()
                           .stream()
                           .map(Module::name)
                           .filter(name -> name.toLowerCase().startsWith(remaining))
                           .forEach(suggestionsBuilder::suggest);
                        return suggestionsBuilder.buildFuture();
                     }
                  )
                  .then(this.arg("key", StringArgumentType.word()).suggests((context, suggestionsBuilder) -> {
                     String remaining = suggestionsBuilder.getRemaining().toUpperCase();

                     for (Field field : GLFW.class.getDeclaredFields()) {
                        String fieldName = field.getName();
                        if (fieldName.startsWith("GLFW_KEY_")) {
                           String keyName = fieldName.replace("GLFW_KEY_", "");
                           if (keyName.startsWith(remaining)) {
                              suggestionsBuilder.suggest(keyName);
                           }
                        }
                     }

                     if ("NONE".startsWith(remaining)) {
                        suggestionsBuilder.suggest("NONE");
                     }

                     return suggestionsBuilder.buildFuture();
                  }).executes(ctx -> {
                     String moduleName = (String)ctx.getArgument("module", String.class);
                     Optional<Module> optionalModule = this.findModuleByName(moduleName);
                     if (optionalModule.isEmpty()) {
                        ChatUtils.sendMessage("Модуль " + moduleName + " не найден!");
                        return 1;
                     }

                     Module module = optionalModule.get();
                     String keyName = ((String)ctx.getArgument("key", String.class)).toUpperCase();
                     int keyCode = this.getKeyCode(keyName);
                     if (keyCode == -1) {
                        ChatUtils.sendMessage("Клавиша " + keyName + " не найдена!");
                     } else {
                        module.setBind(keyCode);
                        ChatUtils.sendMessage("Модуль " + module.name() + " привязан к клавише " + keyName);
                     }

                     return 1;
                  }))
            )
      );
      builder.then(
         this.literal("remove")
            .then(
               this.arg("module", StringArgumentType.word())
                  .suggests(
                     (context, suggestionsBuilder) -> {
                        String remaining = suggestionsBuilder.getRemaining().toLowerCase();
                        ClientCore.INSTANCE
                           .modules()
                           .modules()
                           .stream()
                           .map(Module::name)
                           .filter(name -> name.toLowerCase().startsWith(remaining))
                           .forEach(suggestionsBuilder::suggest);
                        return suggestionsBuilder.buildFuture();
                     }
                  )
                  .executes(ctx -> {
                     String moduleName = (String)ctx.getArgument("module", String.class);
                     Optional<Module> optionalModule = this.findModuleByName(moduleName);
                     if (optionalModule.isEmpty()) {
                        ChatUtils.sendMessage("Модуль " + moduleName + " не найден!");
                        return 1;
                     } else {
                        Module module = optionalModule.get();
                        module.setBind(-1);
                        ChatUtils.sendMessage("Привязка клавиши для модуля " + module.name() + " удалена!");
                        return 1;
                     }
                  })
            )
      );
      builder.then(this.literal("clear").executes(ctx -> {
         ClientCore.INSTANCE.modules().modules().forEach(module -> module.setBind(-1));
         ChatUtils.sendMessage("Все привязки клавиш удалены!");
         return 1;
      }));
      builder.then(this.literal("list").executes(ctx -> {
         StringBuilder bindingsList = new StringBuilder("Список привязанных модулей:\n");
         boolean hasBinds = false;

         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.bind() != -1) {
               bindingsList.append("§7• §f").append(module.name()).append(" §7» §a").append(module.bindLabel()).append("\n");
               hasBinds = true;
            }
         }

         if (!hasBinds) {
            ChatUtils.sendMessage("Нет привязанных модулей!");
         } else {
            ChatUtils.sendMessage(bindingsList.toString().trim());
         }

         return 1;
      }));
   }

   private Optional<Module> findModuleByName(String moduleName) {
      return ClientCore.INSTANCE.modules().modules().stream().filter(module -> module.name().equalsIgnoreCase(moduleName)).findFirst();
   }

   private int getKeyCode(String keyName) {
      if ("NONE".equalsIgnoreCase(keyName)) {
         return -1;
      }

      try {
         return GLFW.class.getField("GLFW_KEY_" + keyName).getInt(null);
      } catch (NoSuchFieldException | IllegalAccessException ignored) {
         return -1;
      }
   }
}
