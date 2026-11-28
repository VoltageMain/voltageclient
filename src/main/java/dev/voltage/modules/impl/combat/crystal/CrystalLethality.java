package dev.voltage.modules.impl.combat.crystal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/**
 * Порт mio CrystalLethality: смертельный урон, поп-тотем или обычный.
 */
public enum CrystalLethality {
   NONE(false),
   INTERSECTION(false),
   POP(true),
   KILL(true);

   public final boolean lethalDamage;

   CrystalLethality(boolean lethalDamage) {
      this.lethalDamage = lethalDamage;
   }

   public static CrystalLethality classifyLethality(LivingEntity target, double damage) {
      if (target == null) {
         return NONE;
      }

      boolean lethal = damage >= (double)(target.getHealth() + target.getAbsorptionAmount());
      boolean holdingTotem = target.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || target.getMainHandItem().is(Items.TOTEM_OF_UNDYING);
      return lethal ? (holdingTotem ? POP : KILL) : NONE;
   }

   public boolean isKill() {
      return this == KILL;
   }

   public boolean isIntersection() {
      return this == INTERSECTION;
   }
}
