package dev.voltage.modules.impl.player;

import dev.voltage.mixin.LivingEntityAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;

public class NoJumpDelay extends Module {
   public static NoJumpDelay INSTANCE;

   public NoJumpDelay() {
      super("NoJumpDelay", "Убирает задержку на прыжок", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         ((LivingEntityAccessor)mc.player).setNoJumpDelay(0);
      }
   }
}
