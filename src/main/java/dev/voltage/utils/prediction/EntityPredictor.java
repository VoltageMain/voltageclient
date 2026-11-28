package dev.voltage.utils.prediction;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class EntityPredictor {
   public static float predictDamage(Entity crystal, Player target) {
      Vec3 crystalPos = new Vec3(crystal.getX(), crystal.getY(), crystal.getZ());
      Vec3 targetPos = target.getBoundingBox().getCenter();
      double dist = targetPos.distanceTo(crystalPos);
      if (dist < 0.5) {
         dist = 0.0;
      }

      double scaledImpact = 1.0 - Mth.clamp(dist / 6.0, 0.0, 1.0);
      boolean blocked = target.level().clip(new ClipContext(crystalPos, targetPos, Block.COLLIDER, Fluid.NONE, target)).getType() != Type.MISS;
      float exposure = blocked ? 0.7F : 1.0F;
      return (float)(exposure * (scaledImpact * 24.0 + 1.0));
   }

   private EntityPredictor() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
