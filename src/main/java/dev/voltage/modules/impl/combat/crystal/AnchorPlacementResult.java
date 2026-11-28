package dev.voltage.modules.impl.combat.crystal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Порт mio AnchorPlacementResult: позиция, направление опоры и урон.
 */
public record AnchorPlacementResult(BlockPos base, Direction direction, AnchorTargetDamage targetDamage) {
   public AnchorPlacementResult selectHigherDamage(AnchorPlacementResult other) {
      if (other == null) {
         return this;
      }

      return other.targetDamage.damage() > this.targetDamage.damage() ? other : this;
   }
}
