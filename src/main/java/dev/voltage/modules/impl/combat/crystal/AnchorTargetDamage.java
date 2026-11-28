package dev.voltage.modules.impl.combat.crystal;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.impl.combat.AnchorAura;
import dev.voltage.utils.combat.ExplosionDamage;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio AnchorTargetDamage: лучший урон якорем по игрокам.
 */
public record AnchorTargetDamage(Player target, double damage) {
   public static AnchorTargetDamage calculateForBase(AnchorAura module, BlockPos position) {
      boolean ignoreMiningBlock = module.shouldIgnoreMiningBlock();
      AnchorTargetDamage bestDamage = null;
      var level = Minecraft.getInstance().level;
      if (level == null) {
         return null;
      }

      double range = module.targetRangeSetting.get();

      for (Player candidate : level.players()) {
         if (isInvalidTarget(candidate, range)) {
            continue;
         }

         Vec3 explosionPosition = Vec3.atCenterOf(position);
         AABB bounds = candidate.getBoundingBox();
         boolean ignorePosition = !module.isAnchorBlock(position) && !ignoreMiningBlock;
         double damage = ExplosionDamage.explosion(
            explosionPosition, candidate, bounds, 5.0, true, ignorePosition ? Set.of() : Set.of(position), null
         );
         if (module.minDamageSetting.get() > damage || damage < 0.5) {
            continue;
         }

         if (bestDamage != null && !(damage > bestDamage.damage())) {
            continue;
         }

         bestDamage = new AnchorTargetDamage(candidate, damage);
      }

      return bestDamage;
   }

   public static boolean isInvalidTarget(Player target, double range) {
      Minecraft mc = Minecraft.getInstance();
      if (target == null || target == mc.player || !target.isAlive()) {
         return true;
      }

      boolean friend;
      try {
         friend = ClientCore.INSTANCE.friendStorage().isFriend(target.getName().getString());
      } catch (Throwable ignored) {
         friend = false;
      }

      if (friend) {
         return true;
      }

      if (target.isSpectator() || target.isCreative() || target.getAbilities().flying) {
         return true;
      }

      return mc.player == null || (double)mc.player.distanceTo(target) > range;
   }
}
