package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;

public class HighJump extends Module {
   public static HighJump INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Shulker", "Shulker", "Slime", "Boat"));
   private final Setting<Double> slimeMultiplier = this.setting(
      new SliderSetting("Множитель", "Основное", 2.0, 1.1, 5.0, 0.1).visibleWhen(() -> this.mode.get().equals("Slime"))
   );
   private boolean wasInBoat;
   private double lastVelY;
   private int cooldown;

   public HighJump() {
      super("HighJump", "Высокий прыжок от различных источников", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.wasInBoat = false;
      this.lastVelY = 0.0;
      this.cooldown = 0;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.wasInBoat = false;
      this.lastVelY = 0.0;
      this.cooldown = 0;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (this.cooldown > 0) {
            this.cooldown--;
         }

         if (this.mode.get().equals("Shulker")) {
            this.handleShulker();
         }

         if (this.mode.get().equals("Slime")) {
            this.handleSlime();
         }

         if (this.mode.get().equals("Boat")) {
            this.handleBoat();
         }
      }
   }

   private void handleShulker() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (mc.gui.screen() instanceof ShulkerBoxScreen) {
            BlockPos playerPos = mc.player.blockPosition();
            BlockPos[] checkPositions = new BlockPos[]{playerPos.below(), playerPos, playerPos.north(), playerPos.south(), playerPos.east(), playerPos.west()};
            boolean onShulker = false;

            for (BlockPos pos : checkPositions) {
               BlockState state = mc.level.getBlockState(pos);
               if (state.getBlock() instanceof ShulkerBoxBlock) {
                  onShulker = true;
                  break;
               }
            }

            if (onShulker) {
               mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 2.0, mc.player.getDeltaMovement().z);
               mc.player.closeContainer();
            }
         }
      }
   }

   private void handleSlime() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         double velY = mc.player.getDeltaMovement().y;
         BlockPos below = mc.player.blockPosition().below();
         BlockPos belowTwo = mc.player.blockPosition().below(2);
         boolean onSlime = mc.level.getBlockState(below).is(Blocks.SLIME_BLOCK) || mc.level.getBlockState(belowTwo).is(Blocks.SLIME_BLOCK);
         if (this.lastVelY < -0.1 && velY > 0.1 && onSlime && this.cooldown == 0) {
            double boostedVel = velY * this.slimeMultiplier.get();
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, boostedVel, mc.player.getDeltaMovement().z);
            this.cooldown = 5;
         }

         this.lastVelY = velY;
      }
   }

   private void handleBoat() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         boolean inBoat = mc.player.getVehicle() instanceof Boat;
         if (this.wasInBoat && !inBoat && this.cooldown == 0) {
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 1.5, mc.player.getDeltaMovement().z);
            this.cooldown = 20;
         }

         this.wasInBoat = inBoat;
      }
   }
}
