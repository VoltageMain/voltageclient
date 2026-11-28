package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class Flight extends Module {
   public static Flight INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Default", "Default", "HolyWorld"));
   private final SliderSetting speedSetting = this.setting(new SliderSetting("Скорость", "Основное", 2.0, 0.1, 10.0, 0.1));

   public Flight() {
      super("Flight", "Полёт", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         double spd = this.speedSetting.get();
         float yaw = (float)Math.toRadians(mc.player.getYRot());
         double motionX = 0.0;
         double motionY = 0.0;
         double motionZ = 0.0;
         if (this.mode.get().equals("HolyWorld")) {
            if (mc.player.isFallFlying()) {
               double forward = 0.0;
               double strafe = 0.0;
               if (mc.options.keyUp.isDown()) {
                  forward++;
               }

               if (mc.options.keyDown.isDown()) {
                  forward--;
               }

               if (mc.options.keyLeft.isDown()) {
                  strafe++;
               }

               if (mc.options.keyRight.isDown()) {
                  strafe--;
               }

               if (forward != 0.0 || strafe != 0.0) {
                  double angle = Math.atan2(forward, strafe) - (Math.PI / 2);
                  motionX = -Math.sin(yaw + angle) * spd;
                  motionZ = Math.cos(yaw + angle) * spd;
               }

               if (mc.options.keyJump.isDown()) {
                  motionY = spd;
               } else if (mc.options.keyShift.isDown()) {
                  motionY = -spd;
               } else {
                  motionY = 0.0;
               }

               mc.player.setDeltaMovement(new Vec3(motionX, motionY, motionZ));
            } else {
               ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
               if (chest.is(Items.ELYTRA) && chest.getDamageValue() < chest.getMaxDamage() - 1) {
                  mc.player.startFallFlying();
                  mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
               }
            }
         } else {
            double forward = 0.0;
            double strafe = 0.0;
            if (mc.options.keyUp.isDown()) {
               forward++;
            }

            if (mc.options.keyDown.isDown()) {
               forward--;
            }

            if (mc.options.keyLeft.isDown()) {
               strafe++;
            }

            if (mc.options.keyRight.isDown()) {
               strafe--;
            }

            if (forward != 0.0 || strafe != 0.0) {
               double angle = Math.atan2(forward, strafe) - (Math.PI / 2);
               motionX = -Math.sin(yaw + angle) * spd;
               motionZ = Math.cos(yaw + angle) * spd;
            }

            if (mc.options.keyJump.isDown()) {
               motionY = spd;
            } else if (mc.options.keyShift.isDown()) {
               motionY = -spd;
            }

            mc.player.setDeltaMovement(new Vec3(motionX, motionY, motionZ));
         }
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.setDeltaMovement(Vec3.ZERO);
      }
   }
}
