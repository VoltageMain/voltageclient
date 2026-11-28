package dev.voltage.api.commands.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.modules.impl.player.autoah.AutoAhSellManager;
import dev.voltage.utils.chat.ChatUtils;
import net.minecraft.commands.SharedSuggestionProvider;

public final class AhCommand extends Command {
   public AhCommand() {
      super("ah");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.executes(context -> {
         this.showHelp();
         return 1;
      });
      builder.then(this.literal("auto").executes(context -> {
         AutoAhSellManager.INSTANCE.startAutoAh();
         return 1;
      }));
      builder.then(this.literal("sell").executes(context -> {
         AutoAhSellManager.INSTANCE.startAutoAh();
         return 1;
      }));
   }

   private void showHelp() {
      ChatUtils.sendMessage("§b.ah sell §7(или §b.ah auto§7) — оценить цену предмета в руке по рынку и выставить весь стак на продажу.");
   }
}
