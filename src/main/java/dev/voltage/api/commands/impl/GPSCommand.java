package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.api.storages.Waypoint;
import dev.voltage.core.ClientCore;
import dev.voltage.utils.chat.ChatUtils;
import java.util.List;
import net.minecraft.commands.SharedSuggestionProvider;

public final class GPSCommand extends Command {
   public GPSCommand() {
      super("gps");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)builder.then(
                  this.arg("X", IntegerArgumentType.integer())
                     .then(this.arg("Z", IntegerArgumentType.integer()).then(this.arg("name", StringArgumentType.greedyString()).executes(context -> {
                        int x = (Integer)context.getArgument("X", Integer.class);
                        int z = (Integer)context.getArgument("Z", Integer.class);
                        String name = (String)context.getArgument("name", String.class);
                        Waypoint waypoint = new Waypoint(name, x, z);
                        ClientCore.INSTANCE.waypoints().add(waypoint);
                        ChatUtils.sendMessage("Метка \"" + name + "\" поставлена: " + x + " " + z);
                        return 1;
                     })))
               ))
               .then(
                  this.literal("remove")
                     .then(
                        this.arg("name", StringArgumentType.greedyString())
                           .suggests(
                              (context, builder1) -> {
                                 ClientCore.INSTANCE
                                    .waypoints()
                                    .getWaypoints()
                                    .stream()
                                    .map(Waypoint::getName)
                                    .sorted(String::compareTo)
                                    .filter(name -> name.toLowerCase().startsWith(builder1.getRemaining().toLowerCase()))
                                    .forEach(builder1::suggest);
                                 return builder1.buildFuture();
                              }
                           )
                           .executes(context -> {
                              String name = (String)context.getArgument("name", String.class);
                              if (ClientCore.INSTANCE.waypoints().removeByName(name)) {
                                 ChatUtils.sendMessage("Метка \"" + name + "\" удалена!");
                              } else {
                                 ChatUtils.sendMessage("Метка \"" + name + "\" не найдена!");
                              }

                              return 1;
                           })
                     )
               ))
            .then(this.literal("list").executes(context -> {
               if (ClientCore.INSTANCE.waypoints().isEmpty()) {
                  ChatUtils.sendMessage("Нет активных меток!");
               } else {
                  StringBuilder sb = new StringBuilder("Метки: ");
                  List<Waypoint> waypoints = ClientCore.INSTANCE.waypoints().getWaypoints();

                  for (int i = 0; i < waypoints.size(); i++) {
                     Waypoint wp = waypoints.get(i);
                     sb.append(wp.getName()).append(" (").append((int)wp.getX()).append(", ").append((int)wp.getZ()).append(")");
                     if (i < waypoints.size() - 1) {
                        sb.append(", ");
                     }
                  }

                  ChatUtils.sendMessage(sb.toString());
               }

               return 1;
            })))
         .then(this.literal("clear").executes(context -> {
            if (!ClientCore.INSTANCE.waypoints().isEmpty()) {
               ClientCore.INSTANCE.waypoints().clear();
               ChatUtils.sendMessage("Все метки удалены!");
            } else {
               ChatUtils.sendMessage("Меток не было!");
            }

            return 1;
         }));
   }
}
