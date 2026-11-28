package dev.voltage.modules.impl.pve;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.player.HotbarUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class AppleFarm extends Module {
   public static AppleFarm INSTANCE;

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private BlockPos target;
   private BlockPos planting;
   private int cooldown;
   private int boneTicks;
   private boolean warned;

   public AppleFarm() {
      super("AppleFarm", "Автоферма дубов: ростки, костная мука и сбор яблок", Category.PVE, "Фарм");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.target = null;
      this.planting = null;
      this.cooldown = 0;
      this.boneTicks = 0;
      this.warned = false;
      NotificationManager.success("AppleFarm запущен");
   }

   @Override
   protected void onDisable() {
      this.navigator.stop();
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

      if (this.eat()) {
         return;
      }

      if (this.mc.gui.screen() != null) {
         this.handleChest();
         return;
      }

      if (!this.toolReady()) {
         this.navigator.stop();
         return;
      }

      if (this.depositNeeded()) {
         this.gotoChest();
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
         return;
      }

      if (this.target != null && !this.validTarget(this.target)) {
         this.target = null;
      }

      if (this.target == null) {
         this.target = this.findHarvest();
      }

      if (this.target != null) {
         this.harvest(this.target);
         return;
      }

      if (this.planting != null && this.mc.level.getBlockState(this.planting).getBlock() instanceof SaplingBlock) {
         this.grow(this.planting);
         return;
      }

      this.plant();
   }

   private boolean eat() {
      if (this.mc.player.getFoodData().getFoodLevel() >= 19) {
         return false;
      }

      int slot = PveHelper.hotbarSlot(Items.GOLDEN_CARROT, Items.COOKED_BEEF, Items.BREAD, Items.COOKED_PORKCHOP, Items.APPLE);
      if (slot < 0) {
         return false;
      }

      HotbarUtil.switchTo(slot);
      if (!this.mc.player.isUsingItem()) {
         this.mc.gameMode.useItem(this.mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
      }
      return true;
   }

   private boolean toolReady() {
      ItemStack stack = this.mc.player.getMainHandItem();
      if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
         return true;
      }

      double left = 1.0 - (double)stack.getDamageValue() / stack.getMaxDamage();
      if (left > 0.1) {
         return true;
      }

      if (!this.warned) {
         this.warned = true;
         NotificationManager.fail("AppleFarm: прочность инструмента ниже 10%");
      }
      return false;
   }

   private boolean depositNeeded() {
      return PveHelper.count(Items.APPLE) > 128 || PveHelper.count(Items.OAK_LOG) > 192;
   }

   private void gotoChest() {
      BlockPos chest = PveHelper.findBlock(6, state -> state.is(Blocks.CHEST) || state.is(Blocks.BARREL) || state.is(Blocks.TRAPPED_CHEST));
      if (chest == null) {
         this.navigator.stop();
         return;
      }

      if (this.mc.player.position().distanceToSqr(Vec3.atCenterOf(chest)) > 9.0) {
         this.navigator.setGoal(chest);
         this.navigator.tick();
      } else {
         this.navigator.stop();
         PveHelper.useOn(chest, Direction.UP, this.navigator);
      }
   }

   private void handleChest() {
      if (!(this.mc.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)) {
         return;
      }

      int moved = PveHelper.deposit(stack -> stack.is(Items.APPLE) || stack.is(Items.OAK_LOG) || stack.is(Items.STICK), 8);
      PveHelper.loot(stack -> stack.is(Items.OAK_SAPLING) || stack.is(Items.BONE_MEAL) || stack.is(Items.BONE), 8);
      if (moved == 0 && PveHelper.count(Items.OAK_SAPLING) > 0 && PveHelper.count(Items.BONE_MEAL) > 0) {
         PveHelper.close();
      }
   }

   private BlockPos findHarvest() {
      BlockPos origin = this.mc.player.blockPosition();
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -5; dx <= 5; dx++) {
         for (int dy = -2; dy <= 3; dy++) {
            for (int dz = -5; dz <= 5; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               BlockState state = this.mc.level.getBlockState(pos);
               if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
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

   private boolean validTarget(BlockPos pos) {
      BlockState state = this.mc.level.getBlockState(pos);
      return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
   }

   private void harvest(BlockPos pos) {
      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(pos));
      if (distance > 20.25) {
         this.navigator.setGoal(pos);
         this.navigator.tick();
         return;
      }

      this.navigator.stop();
      BlockState state = this.mc.level.getBlockState(pos);
      if (state.is(BlockTags.LEAVES)) {
         PveHelper.select(Items.NETHERITE_HOE, Items.DIAMOND_HOE, Items.IRON_HOE, Items.STONE_HOE, Items.WOODEN_HOE);
      } else {
         PveHelper.select(Items.NETHERITE_AXE, Items.DIAMOND_AXE, Items.IRON_AXE, Items.STONE_AXE, Items.WOODEN_AXE);
      }

      if (PveHelper.breakBlock(pos, this.navigator)) {
         this.target = null;
         this.cooldown = 2;
      }
   }

   private void plant() {
      if (PveHelper.count(Items.OAK_SAPLING) <= 0 || PveHelper.count(Items.BONE_MEAL) <= 0) {
         this.gotoChest();
         return;
      }

      BlockPos origin = this.mc.player.blockPosition();
      BlockPos dirt = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -12; dx <= 12; dx++) {
         for (int dy = -3; dy <= 2; dy++) {
            for (int dz = -12; dz <= 12; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               BlockState ground = this.mc.level.getBlockState(pos);
               if (!(ground.is(Blocks.DIRT) || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.COARSE_DIRT))) {
                  continue;
               }
               if (!this.mc.level.getBlockState(pos.above()).isAir()) {
                  continue;
               }
               double distance = pos.distSqr(origin);
               if (distance < bestDistance) {
                  bestDistance = distance;
                  dirt = pos;
               }
            }
         }
      }

      if (dirt == null) {
         this.navigator.stop();
         return;
      }

      if (this.mc.player.position().distanceToSqr(Vec3.atCenterOf(dirt)) > 20.25) {
         this.navigator.setGoal(dirt);
         this.navigator.tick();
         return;
      }

      this.navigator.stop();
      PveHelper.place(dirt.above(), this.navigator, Items.OAK_SAPLING);
      this.planting = dirt.above();
      this.boneTicks = 0;
   }

   private void grow(BlockPos pos) {
      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(pos));
      if (distance > 20.25) {
         this.navigator.setGoal(pos);
         this.navigator.tick();
         return;
      }

      this.navigator.stop();
      if (this.boneTicks++ % 4 != 0) {
         return;
      }

      if (!PveHelper.select(Items.BONE_MEAL)) {
         this.planting = null;
         return;
      }

      PveHelper.useOn(pos, Direction.UP, this.navigator);
      if (!(this.mc.level.getBlockState(pos).getBlock() instanceof SaplingBlock)) {
         this.planting = null;
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
