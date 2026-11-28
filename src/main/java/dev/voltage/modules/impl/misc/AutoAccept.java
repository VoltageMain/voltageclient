package dev.voltage.modules.impl.misc;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class AutoAccept extends Module {
   public static AutoAccept INSTANCE;
   private final BooleanSetting onlyFriend = this.setting(new BooleanSetting("Только друзья", "Основное", false));

   public AutoAccept() {
      super("AutoAccept", "Автоматически принимает телепорт", Category.MISCELLANEOUS, "Управление");
      INSTANCE = this;
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (packet instanceof ClientboundSystemChatPacket messagePacket) {
            String raw = messagePacket.content().getString().toLowerCase(Locale.ROOT);
            if (raw.contains("телепортироваться") || raw.contains("has requested teleport") || raw.contains("просит к вам телепортироваться")) {
               if (this.onlyFriend.get()) {
                  boolean isFriend = false;
                  if (ClientCore.INSTANCE.friendStorage() != null) {
                     for (String friend : ClientCore.INSTANCE.friendStorage().getFriends()) {
                        if (raw.contains(friend.toLowerCase(Locale.ROOT))) {
                           isFriend = true;
                           break;
                        }
                     }
                  }

                  if (!isFriend) {
                     return;
                  }
               }

               if (mc.getConnection() != null) {
                  mc.getConnection().sendCommand("tpaccept");
               }
            }
         }
      }
   }
}
