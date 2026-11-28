package dev.voltage.api.commands;

import com.mojang.brigadier.CommandDispatcher;
import dev.voltage.api.commands.impl.AhCommand;
import dev.voltage.api.commands.impl.BindCommand;
import dev.voltage.api.commands.impl.ConfigCommand;
import dev.voltage.api.commands.impl.FakePlayerCommand;
import dev.voltage.api.commands.impl.FriendCommand;
import dev.voltage.api.commands.impl.GPSCommand;
import dev.voltage.api.commands.impl.LyricsCommand;
import dev.voltage.api.commands.impl.NeuroCommand;
import dev.voltage.api.commands.impl.RCTCommand;
import dev.voltage.api.commands.impl.VClipCommand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;

public final class ClientCommandStorage {
   private final CommandDispatcher<SharedSuggestionProvider> dispatcher = new CommandDispatcher();
   private final List<Command> commands = new ArrayList<>();
   private String prefix = ".";

   public ClientCommandStorage() {
      this.registry();
   }

   private void registry() {
      this.addCommands(
         new FriendCommand(),
         new BindCommand(),
         new GPSCommand(),
         new VClipCommand(),
         new ConfigCommand(),
         new FakePlayerCommand(),
         new RCTCommand(),
         new AhCommand(),
         new LyricsCommand(),
         new NeuroCommand()
      );
   }

   public CommandDispatcher<SharedSuggestionProvider> getDispatcher() {
      return this.dispatcher;
   }

   public List<Command> getCommands() {
      return this.commands;
   }

   public String getPrefix() {
      return this.prefix;
   }

   public void setPrefix(String prefix) {
      this.prefix = prefix;
   }

   public SharedSuggestionProvider getSource() {
      Minecraft mc = Minecraft.getInstance();
      return mc.getConnection() != null ? mc.getConnection().getSuggestionsProvider() : null;
   }

   private void addCommands(Command... cmds) {
      for (Command cmd : cmds) {
         cmd.register(this.dispatcher);
         this.commands.add(cmd);
      }
   }
}
