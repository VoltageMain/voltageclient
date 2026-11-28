package dev.voltage.utils.combat;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio BoundingBoxUtils (нужные срезы): интерполяция хитбокса,
 * центры граней и углы блока для мультипоинта.
 */
public final class BoxUtils {
   private BoxUtils() {
   }

   public static AABB getInterpolationBounds(Entity entity) {
      return entity.getBoundingBox();
   }

   public static AABB getPredictedBoundingBox(Player player, int ticks) {
      AABB bounds = player.getBoundingBox();
      double ticksClamped = Math.max(0, ticks);
      Vec3 motion = player.getDeltaMovement().scale(ticksClamped);
      return bounds.move(motion.x, motion.y, motion.z);
   }

   public static boolean hasVolumeOverlap(AABB first, AABB second) {
      if (!first.intersects(second)) {
         return false;
      }

      AABB intersection = first.intersect(second);
      double minimum = Math.min(intersection.getXsize(), Math.min(intersection.getYsize(), intersection.getZsize()));
      return minimum > 1.0E-7;
   }

   public static Vec3 getBottomCenter(AABB bounds) {
      return new Vec3(Mth.lerp(0.5, bounds.minX, bounds.maxX), bounds.minY, Mth.lerp(0.5, bounds.minZ, bounds.maxZ));
   }

   public static Vec3 getTopCenter(AABB bounds) {
      return new Vec3(Mth.lerp(0.5, bounds.minX, bounds.maxX), bounds.maxY, Mth.lerp(0.5, bounds.minZ, bounds.maxZ));
   }

   public static Vec3 getLowerQuarterCenter(AABB bounds) {
      return getBottomCenter(bounds).add(0.0, bounds.getYsize() * 0.25, 0.0);
   }

   public static boolean intersectsBlock(AABB bounds, BlockPos position) {
      return bounds.intersects(
         position.getX(), position.getY(), position.getZ(), position.getX() + 1.0, position.getY() + 1.0, position.getZ() + 1.0
      );
   }

   public static List<Vec3> faceCorners(BlockPos blockPosition, Direction direction) {
      Direction.Axis faceAxis = direction.getAxis();
      double x = blockPosition.getX();
      double y = blockPosition.getY();
      double z = blockPosition.getZ();
      double faceOffset = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0 : 0.0;
      if (faceAxis == Direction.Axis.X) {
         x += faceOffset;
      }

      if (faceAxis == Direction.Axis.Y) {
         y += faceOffset;
      }

      if (faceAxis == Direction.Axis.Z) {
         z += faceOffset;
      }

      Direction.Axis firstAxis = faceAxis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
      Direction.Axis secondAxis = faceAxis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
      return List.of(
         faceCorner(x, y, z, firstAxis, secondAxis, 0, 0),
         faceCorner(x, y, z, firstAxis, secondAxis, 1, 0),
         faceCorner(x, y, z, firstAxis, secondAxis, 1, 1),
         faceCorner(x, y, z, firstAxis, secondAxis, 0, 1)
      );
   }

   private static Vec3 faceCorner(double x, double y, double z, Direction.Axis firstAxis, Direction.Axis secondAxis, int first, int second) {
      x += shift(firstAxis, Direction.Axis.X, first) + shift(secondAxis, Direction.Axis.X, second);
      y += shift(firstAxis, Direction.Axis.Y, first) + shift(secondAxis, Direction.Axis.Y, second);
      z += shift(firstAxis, Direction.Axis.Z, first) + shift(secondAxis, Direction.Axis.Z, second);
      return new Vec3(x, y, z);
   }

   private static double shift(Direction.Axis axis, Direction.Axis target, int amount) {
      return axis == target ? amount : 0.0;
   }
}
