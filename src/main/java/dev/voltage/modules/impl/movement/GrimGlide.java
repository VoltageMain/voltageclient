package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public class GrimGlide extends Module {
   public static GrimGlide INSTANCE;
   private long lastTickTime = 0L;
   private int ticksTwo = 0;

   public GrimGlide() {
      super("GrimGlide", "Ускорение на элитре без фееров", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.player.isFallFlying()) {
         this.ticksTwo++;
         Vec3 pos = mc.player.position();
         float yaw = mc.player.getYRot();
         double forward = mc.player.tickCount % 2 == 0 ? 0.087 : 0.09;
         double dx = -Math.sin(Math.toRadians(yaw)) * forward;
         double dz = Math.cos(Math.toRadians(yaw)) * forward;
         if (System.currentTimeMillis() - this.lastTickTime >= 40L) {
            mc.player.setPos(pos.x + dx, pos.y, pos.z + dz);
            this.lastTickTime = System.currentTimeMillis();
         }

         if (this.ticksTwo % 40 == 0) {
            mc.player
               .setDeltaMovement(
                  dx * ThreadLocalRandom.current().nextFloat(1.001F, 1.0021F),
                  mc.player.getDeltaMovement().y + 0.00600000075995922,
                  dz * ThreadLocalRandom.current().nextFloat(1.001F, 1.0021F)
               );
         }
      }
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.ticksTwo = 0;
      this.lastTickTime = System.currentTimeMillis();
   }

   @Override
   public void onDisable() {
      this.ticksTwo = 0;
      super.onDisable();
   }
}
