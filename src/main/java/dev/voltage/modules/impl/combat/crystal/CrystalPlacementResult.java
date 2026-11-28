package dev.voltage.modules.impl.combat.crystal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;

/**
 * Порт mio CrystalPlacementResult: лучшая опора под кристалл.
 */
public record CrystalPlacementResult(BlockPos base, LivingEntity target, double damage, CrystalPlacementKind kind) {
   public CrystalPlacementResult selectBetterPlacement(CrystalPlacementResult other) {
      if (other == null) {
         return this;
      }

      if (this.kind.ordinal() < other.kind.ordinal()) {
         return this;
      }

      if (this.kind.ordinal() > other.kind.ordinal()) {
         return other;
      }

      return other.damage > this.damage ? other : this;
   }
}
