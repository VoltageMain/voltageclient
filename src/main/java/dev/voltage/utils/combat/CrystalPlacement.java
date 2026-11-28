package dev.voltage.utils.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio BlockInteractionUtils + WorldUtils (нужные срезы): проверки
 * установки блоков/кристаллов, строгие направления, видимость и отправка
 * пакета использования предмета на блоке.
 */
public final class CrystalPlacement {
   public static final Direction[] PLACEMENT_DIRECTIONS = new Direction[]{
      Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP
   };

   private CrystalPlacement() {
   }

   public static Level level() {
      return Minecraft.getInstance().level;
   }

   public static float getTopY() {
      Level level = level();
      return level == null ? 320.0F : level.getMinY() + level.getHeight();
   }

   public static boolean isBedrockOrObsidian(BlockPos position) {
      Level level = level();
      if (level == null || position == null) {
         return false;
      }

      BlockState state = level.getBlockState(position);
      return state.is(Blocks.BEDROCK) || state.is(Blocks.OBSIDIAN);
   }

   public static boolean isPlacementOccupied(BlockPos position) {
      Level level = level();
      if (level == null || position == null) {
         return false;
      }

      BlockState state = level.getBlockState(position);
      return !state.isAir() && !state.canBeReplaced();
   }

   public static boolean isOutsidePlacementBounds(BlockPos position) {
      Level level = level();
      if (level == null || position == null) {
         return true;
      }

      if (!level.isLoaded(position)) {
         return true;
      }

      if (position.getY() >= getTopY()) {
         return true;
      }

      return position.getY() < level.getMinY();
   }

   public static boolean canSeeAny(Iterable<Vec3> points) {
      Vec3 eye = eyePosition();
      return canSeeAny(eye, points);
   }

   public static boolean canSeeAny(Vec3 origin, Iterable<Vec3> points) {
      if (origin == null) {
         return false;
      }

      for (Vec3 point : points) {
         if (canSee(origin, point)) {
            return true;
         }
      }

      return false;
   }

   public static boolean canSeeFromEyes(Vec3 target) {
      return canSee(eyePosition(), target);
   }

   public static boolean canSee(Vec3 origin, Vec3 target) {
      if (origin == null || target == null) {
         return false;
      }

      return canSee(origin, target, BlockPos.containing(target), null);
   }

   public static boolean canSee(Vec3 origin, Vec3 target, BlockPos targetBlock, Direction targetFace) {
      Level level = level();
      if (level == null || origin == null || target == null) {
         return false;
      }

      if (target.distanceTo(origin) > 128.0) {
         return false;
      }

      BlockHitResult hit = level.clip(new ClipContext(origin, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
      if (hit.getType() == HitResult.Type.MISS) {
         return true;
      }

      if (hit.getLocation().equals(target)) {
         return true;
      }

      if (!hit.getBlockPos().equals(targetBlock)) {
         return false;
      }

      return targetFace == null || hit.getDirection() == targetFace;
   }

   public static Vec3 eyePosition() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null ? null : mc.player.getEyePosition();
   }

   public static boolean canMineBlock(BlockPos position) {
      Level level = level();
      if (level == null || position == null) {
         return false;
      }

      BlockState state = level.getBlockState(position);
      if (state.isAir()) {
         return false;
      }

      if (state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
         return false;
      }

      return !state.getCollisionShape(level, position).isEmpty();
   }

   public static List<Direction> getStrictDirections(BlockPos position) {
      List<Direction> directions = new ArrayList<>(List.of(PLACEMENT_DIRECTIONS));
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return directions;
      }

      if ((float)(position.getY() + 1) > getTopY()) {
         directions.remove(Direction.UP);
      }

      Vec3 eye = mc.player.getEyePosition();
      Vec3 center = Vec3.atCenterOf(position);
      double deltaX = eye.x - center.x;
      double deltaZ = eye.z - center.z;
      if (deltaX > 0.5) {
         directions.remove(Direction.WEST);
      } else if (deltaX < -0.5) {
         directions.remove(Direction.EAST);
      } else {
         directions.remove(Direction.WEST);
         directions.remove(Direction.EAST);
      }

      if (deltaZ > 0.5) {
         directions.remove(Direction.NORTH);
      } else if (deltaZ < -0.5) {
         directions.remove(Direction.SOUTH);
      } else {
         directions.remove(Direction.NORTH);
         directions.remove(Direction.SOUTH);
      }

      if (eye.y < position.getY()) {
         directions.remove(Direction.UP);
      }

      if (eye.y > position.getY()) {
         directions.remove(Direction.DOWN);
      }

      return directions;
   }

   public static Direction findSupportDirection(BlockPos position) {
      return findSupportDirection(position, false, false);
   }

   public static Direction findSupportDirection(BlockPos position, boolean strictDirection) {
      return findSupportDirection(position, strictDirection, false);
   }

   public static Direction findSupportDirection(BlockPos position, boolean strictDirection, boolean checkRaytrace) {
      Level level = level();
      if (level == null || position == null) {
         return null;
      }

      for (Direction direction : PLACEMENT_DIRECTIONS) {
         BlockPos neighbor = position.relative(direction);
         if ((float)neighbor.getY() >= getTopY()) {
            continue;
         }

         if (!isPlacementOccupied(neighbor)) {
            continue;
         }

         if (checkRaytrace && !canSeeAny(BlockSampleMode.X8.sampleFace(neighbor, direction.getOpposite()))) {
            continue;
         }

         if (strictDirection && !getStrictDirections(neighbor).contains(direction.getOpposite())) {
            continue;
         }

         return direction;
      }

      return null;
   }

   public static boolean canPlaceCrystal(
      BlockPos basePosition,
      boolean requireTwoAirBlocks,
      boolean checkEntities,
      boolean checkCrystals,
      boolean allowFire,
      boolean shortHeight,
      boolean expandPlayers
   ) {
      Level level = level();
      if (level == null || !isBedrockOrObsidian(basePosition)) {
         return false;
      }

      BlockPos crystalPosition = basePosition.above();
      BlockState crystalState = level.getBlockState(crystalPosition);
      boolean replaceable = crystalState.isAir() || allowFire && crystalState.is(Blocks.FIRE);
      if (!replaceable) {
         return false;
      }

      if (requireTwoAirBlocks && !level.getBlockState(basePosition.above(2)).isAir()) {
         return false;
      }

      AABB bounds = new AABB(
         crystalPosition.getX(),
         crystalPosition.getY(),
         crystalPosition.getZ(),
         crystalPosition.getX() + 1.0,
         crystalPosition.getY() + (shortHeight ? 0.9 : 2.0),
         crystalPosition.getZ() + 1.0
      );
      boolean blocked = false;

      for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds.inflate(0.05))) {
         if (entity.isSpectator() || !entity.isAlive() || entity == Minecraft.getInstance().player) {
            continue;
         }

         AABB entityBounds = entity.getBoundingBox();
         if (entity instanceof Player && expandPlayers) {
            entityBounds = entityBounds.inflate(0.01);
         } else if (entity instanceof EndCrystal && !checkCrystals) {
            continue;
         }

         if (!entityBounds.intersects(bounds)) {
            continue;
         }

         blocked = true;
         break;
      }

      return !checkEntities || !blocked;
   }

   public static boolean hasBlockingEntity(AABB bounds, boolean playersOnly, boolean ignoreCrystals) {
      Level level = level();
      if (level == null) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();

      for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds.inflate(0.001))) {
         if (entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof FallingBlockEntity || entity instanceof Projectile) {
            continue;
         }

         if (entity instanceof EndCrystal && ignoreCrystals) {
            continue;
         }

         AABB entityBounds = entity.getBoundingBox();
         boolean overlaps = BoxUtils.hasVolumeOverlap(bounds, entityBounds);
         if (!overlaps && entity != mc.player) {
            continue;
         }

         if (entity instanceof Player) {
            if (!entityBounds.intersects(bounds)) {
               continue;
            }
         } else if (!playersOnly) {
            continue;
         }

         return true;
      }

      return false;
   }

   public static boolean canPlaceAt(BlockPos position, boolean playersOnly) {
      return canPlaceAt(position, playersOnly, false);
   }

   public static boolean canPlaceAt(BlockPos position, boolean playersOnly, boolean ignoreCrystals) {
      if (isOutsidePlacementBounds(position)) {
         return false;
      }

      if (isPlacementOccupied(position)) {
         return false;
      }

      return !hasBlockingEntity(new AABB(position), playersOnly, ignoreCrystals);
   }

   public static boolean canPlaceBlock(BlockPos position, boolean playersOnly, boolean ignoreCrystals) {
      return canPlaceAt(position, playersOnly, ignoreCrystals);
   }

   public static boolean sendPlacement(BlockPos position, Vec3 hitPosition, Direction direction, boolean airPlace, InteractionHand hand) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || position == null) {
         return false;
      }

      boolean placingInAir = airPlace && direction == null;
      if (direction == null) {
         List<Direction> directions = getStrictDirections(position);
         if (!airPlace) {
            return false;
         }

         direction = directions.isEmpty() ? Direction.DOWN : directions.getFirst();
      }

      BlockPos neighbor = placingInAir ? position : position.relative(direction);
      if (hitPosition == null) {
         hitPosition = Vec3.atCenterOf(position).add(Vec3.atLowerCornerOf(direction.getUnitVec3i()).scale(0.5));
      }

      BlockHitResult hitResult = new BlockHitResult(hitPosition, placingInAir ? direction : direction.getOpposite(), neighbor, false);
      Packets.useItemOn(hand, hitResult);
      return true;
   }

   public static boolean placeBlockIgnoringCrystals(BlockPos position, Vec3 hitPosition, Direction direction, boolean airPlace, InteractionHand hand) {
      if (!canPlaceBlock(position, false, true)) {
         return false;
      }

      return sendPlacement(position, hitPosition, direction, airPlace, hand);
   }
}
