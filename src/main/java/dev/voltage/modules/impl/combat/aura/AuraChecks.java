package dev.voltage.modules.impl.combat.aura;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public final class AuraChecks {
   private AuraChecks() {
   }

   public static boolean isHoldingCombatWeapon(Minecraft mc) {
      if (mc.player == null) {
         return false;
      }

      ItemStack mainHandStack = mc.player.getMainHandItem();
      return mainHandStack.isEmpty()
         ? false
         : mainHandStack.is(Items.WOODEN_SWORD)
            || mainHandStack.is(Items.STONE_SWORD)
            || mainHandStack.is(Items.IRON_SWORD)
            || mainHandStack.is(Items.GOLDEN_SWORD)
            || mainHandStack.is(Items.DIAMOND_SWORD)
            || mainHandStack.is(Items.NETHERITE_SWORD)
            || mainHandStack.is(Items.WOODEN_AXE)
            || mainHandStack.is(Items.STONE_AXE)
            || mainHandStack.is(Items.IRON_AXE)
            || mainHandStack.is(Items.GOLDEN_AXE)
            || mainHandStack.is(Items.DIAMOND_AXE)
            || mainHandStack.is(Items.NETHERITE_AXE)
            || mainHandStack.is(Items.TRIDENT)
            || mainHandStack.is(Items.MACE);
   }

   public static boolean hasAnySideCollision(Minecraft mc) {
      if (mc.player != null && mc.level != null) {
         AABB box = mc.player.getBoundingBox();
         AABB sideBox = new AABB(box.minX - 0.06, box.minY + 0.05, box.minZ - 0.06, box.maxX + 0.06, box.maxY - 0.05, box.maxZ + 0.06);
         return BlockPos.betweenClosedStream(sideBox)
            .anyMatch(
               pos -> {
                  BlockState state = mc.level.getBlockState(pos);
                  return !state.getCollisionShape(mc.level, pos).isEmpty()
                     && state.getCollisionShape(mc.level, pos)
                        .toAabbs()
                        .stream()
                        .map(shapeBox -> shapeBox.move(pos.getX(), pos.getY(), pos.getZ()))
                        .anyMatch(sideBox::intersects);
               }
            );
      } else {
         return false;
      }
   }

   public static boolean canSeeThroughWall(Minecraft mc, Entity entity) {
      return entity != null && mc.player != null && mc.level != null
         ? mc.level.clip(new ClipContext(mc.player.getEyePosition(), entity.getEyePosition(), Block.COLLIDER, Fluid.NONE, mc.player)).getType() == Type.MISS
         : false;
   }

   public static boolean hasGrassOnRay(Minecraft mc, Entity entity) {
      if (entity != null && mc.player != null && mc.level != null) {
         HitResult outlineHit = mc.level.clip(new ClipContext(mc.player.getEyePosition(), entity.getEyePosition(), Block.OUTLINE, Fluid.NONE, mc.player));
         if (outlineHit.getType() != Type.BLOCK) {
            return false;
         }

         BlockHitResult blockHit = (BlockHitResult)outlineHit;
         BlockState hitState = mc.level.getBlockState(blockHit.getBlockPos());
         return hitState.is(Blocks.SHORT_GRASS)
            || hitState.is(Blocks.TALL_GRASS)
            || hitState.is(Blocks.FERN)
            || hitState.is(Blocks.LARGE_FERN)
            || hitState.is(Blocks.DEAD_BUSH)
            || hitState.is(Blocks.SEAGRASS)
            || hitState.is(Blocks.TALL_SEAGRASS)
            || hitState.is(Blocks.KELP)
            || hitState.is(Blocks.KELP_PLANT)
            || hitState.is(Blocks.OAK_FENCE)
            || hitState.is(Blocks.SPRUCE_FENCE)
            || hitState.is(Blocks.BIRCH_FENCE)
            || hitState.is(Blocks.JUNGLE_FENCE)
            || hitState.is(Blocks.ACACIA_FENCE)
            || hitState.is(Blocks.CHERRY_FENCE)
            || hitState.is(Blocks.DARK_OAK_FENCE)
            || hitState.is(Blocks.PALE_OAK_FENCE)
            || hitState.is(Blocks.MANGROVE_FENCE)
            || hitState.is(Blocks.BAMBOO_FENCE)
            || hitState.is(Blocks.CRIMSON_FENCE)
            || hitState.is(Blocks.WARPED_FENCE)
            || hitState.is(Blocks.NETHER_BRICK_FENCE);
      } else {
         return false;
      }
   }

   public static boolean isInCobweb(Minecraft mc) {
      if (mc.player != null && mc.level != null) {
         AABB box = mc.player.getBoundingBox().inflate(0.001);
         int minX = Mth.floor(box.minX);
         int minY = Mth.floor(box.minY);
         int minZ = Mth.floor(box.minZ);
         int maxX = Mth.floor(box.maxX);
         int maxY = Mth.floor(box.maxY);
         int maxZ = Mth.floor(box.maxZ);

         for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean isPlayerInBlocks(Minecraft mc) {
      if (mc.player != null && mc.level != null) {
         AABB box = mc.player.getBoundingBox().deflate(0.05);
         int minX = Mth.floor(box.minX);
         int minY = Mth.floor(box.minY);
         int minZ = Mth.floor(box.minZ);
         int maxX = Mth.floor(box.maxX);
         int maxY = Mth.floor(box.maxY);
         int maxZ = Mth.floor(box.maxZ);

         for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (!mc.level.getBlockState(pos).isAir()) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean isHeadBlocked(Minecraft mc) {
      if (mc.player != null && mc.level != null) {
         AABB box = mc.player.getBoundingBox().deflate(0.03);
         AABB headBox = new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + 0.35, box.maxZ);

         for (BlockPos pos : BlockPos.betweenClosed(
            Mth.floor(headBox.minX),
            Mth.floor(headBox.minY),
            Mth.floor(headBox.minZ),
            Mth.floor(headBox.maxX),
            Mth.floor(headBox.maxY),
            Mth.floor(headBox.maxZ)
         )) {
            BlockState state = mc.level.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(mc.level, pos).isEmpty()) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }
}
