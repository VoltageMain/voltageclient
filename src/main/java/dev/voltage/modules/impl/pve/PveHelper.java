package dev.voltage.modules.impl.pve;

import java.util.function.Predicate;
import dev.voltage.utils.player.HotbarUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class PveHelper {
   private static final Minecraft mc = Minecraft.getInstance();
   private static BlockPos breaking;

   private PveHelper() {
   }

   public static void command(String command) {
      if (command != null && !command.isBlank() && mc.getConnection() != null) {
         mc.getConnection().sendCommand(command.startsWith("/") ? command.substring(1) : command);
      }
   }

   public static boolean busy() {
      return mc.gui.screen() != null || mc.player == null || mc.player.containerMenu != mc.player.inventoryMenu || !mc.player.containerMenu.getCarried().isEmpty();
   }

   public static int count(Item item) {
      int total = 0;
      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(item)) {
            total += stack.getCount();
         }
      }
      return total;
   }

   public static int hotbarSlot(Item... items) {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         for (Item item : items) {
            if (stack.is(item)) {
               return i;
            }
         }
      }
      return -1;
   }

   public static int inventorySlot(Item... items) {
      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         for (Item item : items) {
            if (stack.is(item)) {
               return i;
            }
         }
      }
      return -1;
   }

   public static boolean select(Item... items) {
      int slot = hotbarSlot(items);
      if (slot >= 0) {
         HotbarUtil.switchTo(slot);
         return true;
      }

      int inventory = inventorySlot(items);
      if (inventory < 9 || mc.gameMode == null || mc.player == null) {
         return false;
      }

      mc.gameMode.handleContainerInput(0, inventory, mc.player.getInventory().getSelectedSlot(), ContainerInput.SWAP, mc.player);
      return true;
   }

   public static boolean breakBlock(BlockPos pos, PveNavigator navigator) {
      if (mc.gameMode == null || mc.level == null) {
         return false;
      }

      Vec3 center = Vec3.atCenterOf(pos);
      navigator.lookAt(center);
      if (!navigator.facing(center)) {
         return false;
      }

      if (mc.level.getBlockState(pos).isAir()) {
         breaking = null;
         return true;
      }

      if (!pos.equals(breaking)) {
         mc.gameMode.stopDestroyBlock();
         breaking = pos.immutable();
         mc.gameMode.startDestroyBlock(pos, Direction.UP);
         return false;
      }

      mc.gameMode.continueDestroyBlock(pos, Direction.UP);
      if (mc.level.getBlockState(pos).isAir()) {
         breaking = null;
         return true;
      }
      return false;
   }

   public static void useOn(BlockPos pos, Direction face, PveNavigator navigator) {
      if (mc.gameMode == null || mc.player == null) {
         return;
      }

      Vec3 hit = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
      navigator.lookAt(hit);
      if (!navigator.facing(hit)) {
         return;
      }

      BlockHitResult result = new BlockHitResult(hit, face, pos, false);
      mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, result);
      mc.player.swing(InteractionHand.MAIN_HAND);
   }

   public static void place(BlockPos pos, PveNavigator navigator, Item... items) {
      if (!select(items)) {
         return;
      }

      BlockPos below = pos.below();
      useOn(below, Direction.UP, navigator);
   }

   public static BlockPos findBlock(int radius, Predicate<BlockState> predicate) {
      if (mc.player == null || mc.level == null) {
         return null;
      }

      BlockPos origin = mc.player.blockPosition();
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -radius; dx <= radius; dx++) {
         for (int dy = -4; dy <= 4; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               if (!predicate.test(mc.level.getBlockState(pos))) {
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

   public static boolean canSee(Vec3 point) {
      if (mc.player == null || mc.level == null) {
         return false;
      }

      HitResult hit = mc.level.clip(
         new net.minecraft.world.level.ClipContext(
            mc.player.getEyePosition(), point, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player
         )
      );
      return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(mc.player.getEyePosition()) > point.distanceToSqr(mc.player.getEyePosition()) - 1.0E-4;
   }

   public static int loot(Predicate<ItemStack> filter, int limit) {
      if (!(mc.player.containerMenu instanceof ChestMenu chest) || mc.gameMode == null) {
         return 0;
      }

      AbstractContainerMenu menu = mc.player.containerMenu;
      int size = chest.getContainer().getContainerSize();
      int moved = 0;

      for (int i = 0; i < size && moved < limit; i++) {
         ItemStack stack = chest.getContainer().getItem(i);
         if (!stack.isEmpty() && filter.test(stack)) {
            mc.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
            moved++;
         }
      }

      return moved;
   }

   public static int deposit(Predicate<ItemStack> filter, int limit) {
      if (!(mc.player.containerMenu instanceof ChestMenu chest) || mc.gameMode == null) {
         return 0;
      }

      AbstractContainerMenu menu = mc.player.containerMenu;
      int size = chest.getContainer().getContainerSize();
      int moved = 0;

      for (int i = size; i < menu.slots.size() && moved < limit; i++) {
         ItemStack stack = menu.slots.get(i).getItem();
         if (!stack.isEmpty() && filter.test(stack)) {
            mc.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
            moved++;
         }
      }

      return moved;
   }

   public static void close() {
      if (mc.player != null) {
         mc.player.closeContainer();
      }
   }

   public static boolean emptySlots() {
      if (mc.player == null) {
         return false;
      }

      for (int i = 0; i < 36; i++) {
         if (mc.player.getInventory().getItem(i).isEmpty()) {
            return true;
         }
      }
      return false;
   }

   public static boolean isCrop(BlockState state) {
      Block block = state.getBlock();
      return block == net.minecraft.world.level.block.Blocks.WHEAT
         || block == net.minecraft.world.level.block.Blocks.CARROTS
         || block == net.minecraft.world.level.block.Blocks.POTATOES
         || block == net.minecraft.world.level.block.Blocks.BEETROOTS
         || block == net.minecraft.world.level.block.Blocks.PUMPKIN
         || block == net.minecraft.world.level.block.Blocks.MELON
         || block == net.minecraft.world.level.block.Blocks.SUGAR_CANE
         || block == net.minecraft.world.level.block.Blocks.NETHER_WART;
   }

   public static boolean isOre(BlockState state) {
      Block block = state.getBlock();
      return block == net.minecraft.world.level.block.Blocks.COAL_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_COAL_ORE
         || block == net.minecraft.world.level.block.Blocks.IRON_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE
         || block == net.minecraft.world.level.block.Blocks.COPPER_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_COPPER_ORE
         || block == net.minecraft.world.level.block.Blocks.GOLD_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_GOLD_ORE
         || block == net.minecraft.world.level.block.Blocks.REDSTONE_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_REDSTONE_ORE
         || block == net.minecraft.world.level.block.Blocks.LAPIS_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_LAPIS_ORE
         || block == net.minecraft.world.level.block.Blocks.DIAMOND_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_DIAMOND_ORE
         || block == net.minecraft.world.level.block.Blocks.EMERALD_ORE
         || block == net.minecraft.world.level.block.Blocks.DEEPSLATE_EMERALD_ORE
         || block == net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE
         || block == net.minecraft.world.level.block.Blocks.ANCIENT_DEBRIS;
   }

   public static boolean isTrash(ItemStack stack) {
      return stack.is(Items.COBBLESTONE)
         || stack.is(Items.ANDESITE)
         || stack.is(Items.DIORITE)
         || stack.is(Items.GRANITE)
         || stack.is(Items.TUFF)
         || stack.is(Items.DEEPSLATE)
         || stack.is(Items.DIRT)
         || stack.is(Items.GRAVEL)
         || stack.is(Items.NETHERRACK)
         || stack.is(Items.BASALT)
         || stack.is(Items.BLACKSTONE);
   }
}
