package dev.voltage.modules.impl.player;

import dev.voltage.mixin.MinecraftAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;

public final class NoDelayRightClick extends Module {
   public static NoDelayRightClick INSTANCE;

   public NoDelayRightClick() {
      super("NoDelay Right Click", "Убирает задержку правого клика", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      clearDelay();
   }

   public static void clearDelay() {
      if (Minecraft.getInstance() instanceof MinecraftAccessor accessor) {
         accessor.setRightClickDelay(0);
      }
   }
}
