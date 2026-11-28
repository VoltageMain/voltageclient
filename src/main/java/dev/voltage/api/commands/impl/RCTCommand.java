package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.core.ClientCore;
import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.ServerUtil;
import net.minecraft.commands.SharedSuggestionProvider;

public final class RCTCommand extends Command {
   public RCTCommand() {
      super("rct");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.executes(context -> {
         this.run(null);
         return 1;
      });
      builder.then(this.arg("anarchy", IntegerArgumentType.integer(1)).executes(context -> {
         int anarchy = (Integer)context.getArgument("anarchy", Integer.class);
         this.run(anarchy);
         return 1;
      }));
   }

   private void run(Integer anarchyArg) {
      if (this.mc.player != null && this.mc.getConnection() != null) {
         ServerUtil.tick();
         if (!ServerUtil.isSupported()) {
            ChatUtils.sendMessage("[RCT] Не работает на этом сервере");
         } else if (ServerUtil.isPvp()) {
            ChatUtils.sendMessage("[RCT] Вы находитесь в режиме ПВП");
         } else {
            int anarchy = anarchyArg != null ? anarchyArg : ServerUtil.getAnarchy();
            if (anarchy <= 0) {
               ChatUtils.sendMessage("[RCT] Не удалось определить номер анархии. Используй .rct <номер>");
            } else if (anarchyArg == null || !ServerUtil.isFunTime() && !ServerUtil.isSpookyTime() && !ServerUtil.isCopyTime()) {
               ClientCore.INSTANCE.rct().reconnect(anarchy);
            } else {
               this.mc.getConnection().sendCommand("an" + anarchy);
               ChatUtils.sendMessage("[RCT] Переход на анархию #" + anarchy);
            }
         }
      } else {
         ChatUtils.sendMessage("[RCT] Вы не на сервере");
      }
   }
}
