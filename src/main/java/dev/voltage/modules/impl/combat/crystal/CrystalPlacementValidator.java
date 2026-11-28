package dev.voltage.modules.impl.combat.crystal;

import dev.voltage.utils.combat.BoxUtils;
import dev.voltage.utils.combat.CrystalPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

/**
 * Порт mio CrystalPlacementValidator: можно ли поставить кристалл на опору —
 * свободное место (с огнём), верхний воздух, столкновения сущностей с
 * экстраполяцией игроков, игнор близких кристаллов и "молодых" дропов.
 */
public final class CrystalPlacementValidator {
   private boolean requireUpperAir;
   private boolean checkEntityCollisions = true;
   private boolean blockNearbyCrystals;
   private boolean allowFire = true;
   private boolean lowerHitbox;
   private boolean expandMovingPlayers;
   private boolean ignoreBaseBlock;
   private boolean ignoreYoungItems;
   private int predictionTicks;
   private float ignoredCrystalRangeSquared = 16.0F;

   public boolean canPlace(BlockPos base) {
      Level level = Minecraft.getInstance().level;
      Player player = Minecraft.getInstance().player;
      if (level == null || player == null || base == null) {
         return false;
      }

      if (!this.ignoreBaseBlock && !CrystalPlacement.isBedrockOrObsidian(base)) {
         return false;
      }

      BlockPos crystalSpace = base.above();
      BlockState spaceState = level.getBlockState(crystalSpace);
      boolean clearSpace = spaceState.isAir();
      FluidState fluid = spaceState.getFluidState();
      if (!fluid.isEmpty()) {
         clearSpace = false;
      }

      if (this.allowFire ? !clearSpace && !spaceState.is(Blocks.FIRE) : !clearSpace) {
         return false;
      }

      if (this.requireUpperAir && !level.getBlockState(base.above(2)).isAir()) {
         return false;
      }

      int hitboxHeight = this.lowerHitbox ? 1 : 2;
      AABB collisionBox = new AABB(
         crystalSpace.getX(),
         crystalSpace.getY(),
         crystalSpace.getZ(),
         crystalSpace.getX() + 1.0,
         crystalSpace.getY() + hitboxHeight,
         crystalSpace.getZ() + 1.0
      );
      int collisionCount = 0;

      for (Entity entity : level.getEntitiesOfClass(Entity.class, collisionBox.inflate(2.0))) {
         if (entity == null || entity.isSpectator() || !entity.isAlive()) {
            continue;
         }

         AABB entityBounds = entity.getBoundingBox();
         if (entity instanceof Player && entity != player) {
            if (this.expandMovingPlayers) {
               entityBounds = entityBounds.inflate(1.0E-4, 0.0, 1.0E-4);
            }

            for (int predictionTick = 1; predictionTick <= this.predictionTicks; predictionTick++) {
               AABB predicted = BoxUtils.getPredictedBoundingBox((Player)entity, predictionTick);
               AABB predictedBounds = new AABB(
                  predicted.minX, entityBounds.minY, predicted.minZ, predicted.maxX, entityBounds.maxY, predicted.maxZ
               );
               if (!predictedBounds.intersects(collisionBox)) {
                  continue;
               }

               collisionCount++;
            }
         } else if (entity instanceof EndCrystal
            && !this.blockNearbyCrystals
            && player.getEyePosition().distanceToSqr(entity.position()) <= (double)this.ignoredCrystalRangeSquared) {
            continue;
         } else if (entity instanceof ItemEntity && this.ignoreYoungItems && entity.tickCount < 3) {
            continue;
         }

         if (!entityBounds.intersects(collisionBox)) {
            continue;
         }

         collisionCount++;
         break;
      }

      return !this.checkEntityCollisions || collisionCount == 0;
   }

   public CrystalPlacementValidator requireUpperAir(boolean enabled) {
      this.requireUpperAir = enabled;
      return this;
   }

   public CrystalPlacementValidator checkEntityCollisions(boolean enabled) {
      this.checkEntityCollisions = enabled;
      return this;
   }

   public CrystalPlacementValidator blockNearbyCrystals(boolean enabled) {
      this.blockNearbyCrystals = enabled;
      return this;
   }

   public CrystalPlacementValidator allowFire(boolean enabled) {
      this.allowFire = enabled;
      return this;
   }

   public CrystalPlacementValidator lowerHitbox(boolean enabled) {
      this.lowerHitbox = enabled;
      return this;
   }

   public CrystalPlacementValidator expandMovingPlayers(boolean enabled) {
      this.expandMovingPlayers = enabled;
      return this;
   }

   public CrystalPlacementValidator ignoreBaseBlock(boolean enabled) {
      this.ignoreBaseBlock = enabled;
      return this;
   }

   public CrystalPlacementValidator ignoreYoungItems(boolean enabled) {
      this.ignoreYoungItems = enabled;
      return this;
   }

   public CrystalPlacementValidator predictionTicks(int ticks) {
      this.predictionTicks = ticks;
      return this;
   }

   public CrystalPlacementValidator ignoredCrystalRange(float range) {
      this.ignoredCrystalRangeSquared = range * range;
      return this;
   }
}
