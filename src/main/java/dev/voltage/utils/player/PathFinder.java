package dev.voltage.utils.player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A* по блокам для ходьбы.
 * <p>
 * Узел — позиция ног. Ходить можно только туда, где есть опора под ногами и
 * свободны две клетки по высоте; шаг вверх на один блок, падение до трёх,
 * диагонали без срезания углов. Если полный путь не нашёлся — возвращается
 * лучший достигнутый узел ({@code complete = false}), чтобы бот всё равно шёл
 * в сторону цели, а не стоял.
 */
public final class PathFinder {
   private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private static final int MAX_FALL = 3;
   private static final double SQRT2 = Math.sqrt(2.0);

   private PathFinder() {
   }

   public record Result(List<BlockPos> path, boolean complete) {
   }

   public static Result find(BlockGetter level, BlockPos start, BlockPos goal, int maxNodes, double maxDist) {
      BlockPos from = snap(level, start);
      BlockPos to = snap(level, goal);
      if (from == null || to == null) {
         return null;
      }

      if (arrived(from, to)) {
         return new Result(List.of(), true);
      }

      double maxDistSqr = maxDist * maxDist;
      Map<Long, Node> open = new HashMap<>();
      Set<Long> closed = new HashSet<>();
      PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingDouble(node -> node.f));

      Node startNode = new Node(from, 0.0, heuristic(from, to), null);
      open.put(from.asLong(), startNode);
      queue.add(startNode);

      Node best = startNode;
      int visited = 0;

      while (!queue.isEmpty() && visited < maxNodes) {
         Node current = queue.poll();
         long key = current.pos.asLong();
         if (!closed.add(key)) {
            continue;
         }

         visited++;
         if (arrived(current.pos, to)) {
            return new Result(reconstruct(current), true);
         }

         if (current.h < best.h) {
            best = current;
         }

         for (int[] dir : DIRS) {
            Node next = step(level, current, dir, to, from, maxDistSqr);
            if (next == null || closed.contains(next.pos.asLong())) {
               continue;
            }

            Node existing = open.get(next.pos.asLong());
            if (existing != null && existing.g <= next.g) {
               continue;
            }

            open.put(next.pos.asLong(), next);
            queue.add(next);
         }
      }

      if (best != startNode && !best.pos.equals(from)) {
         return new Result(reconstruct(best), false);
      }

      return null;
   }

   private static Node step(BlockGetter level, Node from, int[] dir, BlockPos goal, BlockPos origin, double maxDistSqr) {
      int dx = dir[0];
      int dz = dir[1];
      boolean diagonal = dx != 0 && dz != 0;
      double cost = diagonal ? SQRT2 : 1.0;
      BlockPos base = from.pos.offset(dx, 0, dz);

      // По диагонали не срезаем углы: обе ортогональные клетки должны быть проходимы.
      if (diagonal && (!space(level, from.pos.offset(dx, 0, 0)) || !space(level, from.pos.offset(0, 0, dz)))) {
         return null;
      }

      BlockPos target;
      if (standable(level, base)) {
         target = base;
      } else if (space(level, base)) {
         // Опора пропала — падаем вниз, но не больше MAX_FALL блоков.
         BlockPos drop = base;
         boolean ok = true;
         int drops = 0;
         while (drops < MAX_FALL && !support(level, drop.below())) {
            BlockPos below = drop.below();
            if (!space(level, below)) {
               ok = false;
               break;
            }

            drop = below;
            drops++;
            cost += 0.35;
         }

         if (!ok || !standable(level, drop)) {
            return null;
         }

         target = drop;
      } else if (standable(level, base.above())) {
         // Ступенька в один блок вверх.
         target = base.above();
         cost += 1.2;
      } else {
         return null;
      }

      if (target.distSqr(origin) > maxDistSqr) {
         return null;
      }

      double g = from.g + cost;
      return new Node(target, g, g + heuristic(target, goal), from);
   }

   /** Ближайшая позиция, где реально можно стоять. */
   public static BlockPos snap(BlockGetter level, BlockPos pos) {
      if (standable(level, pos)) {
         return pos.immutable();
      }

      BlockPos best = null;
      double bestDist = Double.MAX_VALUE;

      for (int dy = -2; dy <= 2; dy++) {
         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               BlockPos candidate = pos.offset(dx, dy, dz);
               if (!standable(level, candidate)) {
                  continue;
               }

               double dist = candidate.distSqr(pos);
               if (dist < bestDist) {
                  bestDist = dist;
                  best = candidate;
               }
            }
         }
      }

      return best == null ? null : best.immutable();
   }

   public static boolean standable(BlockGetter level, BlockPos pos) {
      return space(level, pos) && support(level, pos.below());
   }

   /** Две клетки по высоте свободны и под ногами нет опасного блока. */
   private static boolean space(BlockGetter level, BlockPos pos) {
      return passable(level, pos)
         && passable(level, pos.above())
         && !dangerous(level, pos)
         && !dangerous(level, pos.above())
         && !dangerous(level, pos.below());
   }

   private static boolean passable(BlockGetter level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.isAir()) {
         return true;
      }

      if (!state.getFluidState().isEmpty() || state.isSolidRender()) {
         return false;
      }

      // Забор, стена, листва и прочее с коллизией — непроходимо; культуры и трава — да.
      return state.getCollisionShape(level, pos).isEmpty();
   }

   private static boolean support(BlockGetter level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      return state.isFaceSturdy(level, pos, Direction.UP);
   }

   private static boolean dangerous(BlockGetter level, BlockPos pos) {
      Block block = level.getBlockState(pos).getBlock();
      return block == Blocks.LAVA
         || block == Blocks.FIRE
         || block == Blocks.SOUL_FIRE
         || block == Blocks.MAGMA_BLOCK
         || block == Blocks.CACTUS
         || block == Blocks.SWEET_BERRY_BUSH
         || block == Blocks.POWDER_SNOW
         || block == Blocks.CAMPFIRE
         || block == Blocks.SOUL_CAMPFIRE;
   }

   private static boolean arrived(BlockPos pos, BlockPos goal) {
      return Math.abs(pos.getX() - goal.getX()) <= 1
         && Math.abs(pos.getZ() - goal.getZ()) <= 1
         && Math.abs(pos.getY() - goal.getY()) <= 1;
   }

   private static double heuristic(BlockPos pos, BlockPos goal) {
      double dx = Math.abs(pos.getX() - goal.getX());
      double dz = Math.abs(pos.getZ() - goal.getZ());
      double dy = Math.abs(pos.getY() - goal.getY());
      return dx + dz + (SQRT2 - 2.0) * Math.min(dx, dz) + dy * 0.7;
   }

   private static List<BlockPos> reconstruct(Node node) {
      List<BlockPos> path = new ArrayList<>();
      for (Node current = node; current != null; current = current.parent) {
         path.add(current.pos);
      }

      Collections.reverse(path);
      if (!path.isEmpty()) {
         path.remove(0);
      }

      return path;
   }

   private static final class Node {
      private final BlockPos pos;
      private final double g;
      private final double h;
      private final double f;
      private final Node parent;

      private Node(BlockPos pos, double g, double h, Node parent) {
         this.pos = pos;
         this.g = g;
         this.h = h;
         this.f = g + h;
         this.parent = parent;
      }
   }
}
