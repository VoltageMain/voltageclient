package dev.voltage.modules.impl.player;

import dev.voltage.mixin.MinecraftAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class FastExp extends Module {
   public static FastExp INSTANCE;

   public FastExp() {
      super("FastExp", "Позволяет бросать пузырьки опыта без задержки", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         ItemStack stack = mc.player.getMainHandItem();
         if (stack.is(Items.EXPERIENCE_BOTTLE)) {
            ((MinecraftAccessor)mc).setRightClickDelay(0);
         }
      }
   }
}
