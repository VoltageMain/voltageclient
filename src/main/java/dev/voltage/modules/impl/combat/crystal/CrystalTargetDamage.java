package dev.voltage.modules.impl.combat.crystal;

import dev.voltage.modules.impl.combat.AutoCrystal;
import dev.voltage.utils.combat.BoxUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio CrystalTargetDamage: лучший урон по цели для конкретной опоры.
 */
public record CrystalTargetDamage(LivingEntity target, double damage, CrystalPlacementKind kind, CrystalLethality lethality) {
   public static CrystalTargetDamage calculateForBase(AutoCrystal module, BlockPos base, boolean hasCrystalBase, List<LivingEntity> targets) {
      CrystalTargetDamage bestTargetDamage = null;

      for (LivingEntity candidate : targets) {
         if (candidate == null || module.isInvalidTarget(candidate)) {
            continue;
         }

         double baseY = base.getY();
         double targetY = candidate.getY();
         if (baseY > targetY + 1.5 && !hasCrystalBase) {
            continue;
         }

         AABB targetBounds = module.getTargetBounds(candidate);
         double minimumDamage = CrystalDamagePolicy.PLACE.getMinimumDamage(candidate);
         double damage = module.calculateExplosionDamage(base, candidate, targetBounds, true);
         CrystalLethality lethality = CrystalLethality.classifyLethality(candidate, damage);
         boolean holdingCrystal = candidate.getMainHandItem().is(Items.END_CRYSTAL);

         if (module.ignoreNakedsSetting.get() && !hasArmor(candidate) && !holdingCrystal) {
            continue;
         }

         double distance = BoxUtils.getBottomCenter(targetBounds).distanceTo(Vec3.atCenterOf(base));
         if (distance > module.crystalRangeSetting.get() && !lethality.lethalDamage && !module.obsidianDropNearTarget && !module.quiverThreatActive) {
            continue;
         }

         if (module.isFriend(candidate) && candidate != Minecraft.getInstance().player) {
            if (!module.antiFriendKillSetting.get() || !(damage > (double)(candidate.getHealth() + candidate.getAbsorptionAmount()))) {
               continue;
            }

            return null;
         }

         if ((minimumDamage > damage || damage < 0.5) && !lethality.lethalDamage) {
            continue;
         }

         if (bestTargetDamage != null && !(damage > bestTargetDamage.damage())) {
            continue;
         }

         bestTargetDamage = new CrystalTargetDamage(candidate, damage, CrystalPlacementKind.NONE, lethality);
      }

      return bestTargetDamage;
   }

   private static boolean hasArmor(LivingEntity entity) {
      for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         ItemStack stack = entity.getItemBySlot(slot);
         if (!stack.isEmpty()) {
            return true;
         }
      }

      return false;
   }
}
