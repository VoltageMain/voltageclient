package dev.voltage.modules.impl.pve;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.client.ServerUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class AutoZamok extends Module {
   public static AutoZamok INSTANCE;

   private static final BlockPos[] POINTS = new BlockPos[]{
      new BlockPos(-12, 64, 0),
      new BlockPos(-5, 64, -5),
      new BlockPos(0, 64, -12),
      new BlockPos(6, 64, -5),
      new BlockPos(6, 64, 6),
      new BlockPos(6, 83, 6),
      new BlockPos(15, 79, 15),
      new BlockPos(6, 83, -5),
      new BlockPos(15, 79, -14),
      new BlockPos(-5, 83, 6),
      new BlockPos(-14, 79, 15),
      new BlockPos(13, 64, 0),
      new BlockPos(-5, 64, 6),
      new BlockPos(-14, 79, -14),
      new BlockPos(-5, 83, -5),
      new BlockPos(-19, 54, 6),
      new BlockPos(-12, 55, 34),
      new BlockPos(13, 57, 26),
      new BlockPos(-2, 57, 8),
      new BlockPos(-15, 64, -15),
      new BlockPos(16, 64, -15)
   };

   private final SliderSetting boxesPerTrip = this.setting(new SliderSetting("Боксов за вылазку", "Замок", 12.0, 1.0, 32.0, 1.0));

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private int index;
   private int boxes;
   private boolean returning;
   private boolean depositing;
   private BlockPos chest;

   public AutoZamok() {
      super("AutoZamok", "Обход замка и сбор боксов по точкам", Category.PVE, "Авто");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.index = 0;
      this.boxes = 0;
      this.returning = false;
      this.depositing = false;
      this.chest = null;
      this.navigator.stop();
      NotificationManager.success("AutoZamok запущен");
   }

   @Override
   protected void onDisable() {
      this.navigator.stop();
      this.chest = null;
   }

   @Override
   public void onClientTick() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return;
      }

      if (!this.mc.player.isAlive()) {
         this.setEnabled(false);
         return;
      }

      if (ClientCore.INSTANCE.rct().isActive()) {
         return;
      }

      if (this.mc.gui.screen() != null) {
         this.handleChest();
         return;
      }

      if (this.boxes >= (int)this.boxesPerTrip.get().doubleValue() || this.freeSlots() <= 2) {
         this.returnHome();
         return;
      }

      if (this.returning) {
         if (ServerUtil.getAnarchy() > 0) {
            this.depositing = true;
            this.returning = false;
         } else {
            return;
         }
      }

      if (this.chest != null && !this.isChest(this.chest)) {
         this.chest = null;
      }

      if (this.chest == null) {
         this.chest = this.findChest(8);
      }

      if (this.chest != null) {
         double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(this.chest));
         if (distance > 9.0) {
            this.navigator.setGoal(this.chest);
            this.navigator.tick();
         } else {
            this.navigator.stop();
            PveHelper.useOn(this.chest, Direction.UP, this.navigator);
         }
         return;
      }

      BlockPos point = POINTS[this.index % POINTS.length];
      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(point));
      if (distance < 4.0) {
         this.index++;
      } else {
         this.navigator.setGoal(point);
         this.navigator.tick();
      }
   }

   private void handleChest() {
      if (!(this.mc.player.containerMenu instanceof ChestMenu)) {
         PveHelper.close();
         return;
      }

      int moved = this.depositing
         ? PveHelper.deposit(stack -> !stack.isEmpty(), 36)
         : PveHelper.loot(stack -> !PveHelper.isTrash(stack), 9);
      if (moved == 0) {
         if (this.depositing) {
            this.depositing = false;
            this.boxes = 0;
         } else {
            this.boxes++;
         }
         this.chest = null;
         PveHelper.close();
      }
   }

   private void returnHome() {
      if (!this.returning) {
         this.returning = true;
         this.navigator.stop();
         PveHelper.command("home");
      }
   }

   private BlockPos findChest(int radius) {
      BlockPos origin = this.mc.player.blockPosition();
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -radius; dx <= radius; dx++) {
         for (int dy = -3; dy <= 3; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               if (!this.isChest(pos)) {
                  continue;
               }
               double distance = pos.distSqr(origin);
               if (distance < bestDistance) {
                  bestDistance = distance;
                  best = pos;
               }
            }
         }
      }

      return best;
   }

   private boolean isChest(BlockPos pos) {
      return this.mc.level.getBlockState(pos).is(Blocks.CHEST)
         || this.mc.level.getBlockState(pos).is(Blocks.TRAPPED_CHEST)
         || this.mc.level.getBlockState(pos).is(Blocks.BARREL)
         || this.mc.level.getBlockState(pos).is(Blocks.SHULKER_BOX);
   }

   private int freeSlots() {
      int free = 0;
      for (int i = 0; i < 36; i++) {
         if (this.mc.player.getInventory().getItem(i).isEmpty()) {
            free++;
         }
      }
      return free;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
