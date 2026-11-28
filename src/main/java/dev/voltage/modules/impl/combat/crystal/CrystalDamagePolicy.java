package dev.voltage.modules.impl.combat.crystal;

import dev.voltage.modules.impl.combat.AutoCrystal;
import dev.voltage.utils.player.InventoryUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Порт mio CrystalDamagePolicy: пороги минимального урона, максимум урона
 * себе и правила отказа от установки/подрыва.
 */
public enum CrystalDamagePolicy {
   PLACE("Place"),
   HIT("Hit");

   private final String displayName;

   CrystalDamagePolicy(String displayName) {
      this.displayName = displayName;
   }

   public String getName() {
      return this.displayName;
   }

   private static AutoCrystal module() {
      return AutoCrystal.INSTANCE;
   }

   public double getMinimumDamage(LivingEntity target) {
      AutoCrystal autoCrystal = module();
      if (autoCrystal == null || target == null) {
         return 0.0;
      }

      if (autoCrystal.obsidianDropNearTarget || autoCrystal.quiverThreatActive) {
         return 0.1;
      }

      float health = target.getHealth() + target.getAbsorptionAmount();

      if (autoCrystal.isFacePlaceEnabled()) {
         if (health <= autoCrystal.facePlaceHealthSetting.get()) {
            return 0.6;
         }

         if (target instanceof Player player
            && InventoryUtils.getLowestArmorDurabilityPercent(player) <= autoCrystal.facePlaceArmorThresholdSetting.get().intValue()) {
            return 0.6;
         }

         ItemStack activeStack = target.getUseItem();
         if (target.isUsingItem()
            && activeStack.is(Items.SHIELD)
            && autoCrystal.facePlaceShieldBreakerSetting.get()) {
            return 0.6;
         }
      }

      var level = Minecraft.getInstance().level;
      if (level != null && level.getBlockState(target.blockPosition()).is(Blocks.NETHER_PORTAL)) {
         return 0.6;
      }

      double placeMinimum = autoCrystal.minPlaceDamageSetting.get();
      double hitMinimum = autoCrystal.minBreakDamageSetting.get();
      if (autoCrystal.minPlaceDamageSetting.get() >= 20.0) {
         placeMinimum = health;
      }

      if (autoCrystal.shouldIgnoreMiningBlock()) {
         double miningMinimum = autoCrystal.alwaysIgnoreMiningSetting.get() ? 0.6 : 5.0;
         placeMinimum = Math.min(placeMinimum, miningMinimum);
         hitMinimum = 3.0;
      }

      double selectedMinimum = this == HIT ? hitMinimum : placeMinimum;
      return Math.min(selectedMinimum, health);
   }

   public double getMaximumSelfDamage() {
      AutoCrystal autoCrystal = module();
      if (autoCrystal == null) {
         return 0.0;
      }

      if (autoCrystal.isSelfInvulnerable()) {
         return 999.0;
      }

      double selectedMaximum = this == HIT ? autoCrystal.maxBreakSelfDamageSetting.get() : autoCrystal.maxPlaceSelfDamageSetting.get();
      return selectedMaximum;
   }

   public boolean shouldRejectDamage(LivingEntity target, double selfDamage, double targetDamage, CrystalLethality lethality) {
      AutoCrystal autoCrystal = module();
      if (autoCrystal == null || target == null) {
         return true;
      }

      Player player = Minecraft.getInstance().player;
      boolean holdingTotem = player != null && player.getMainHandItem().is(Items.TOTEM_OF_UNDYING);
      if (autoCrystal.isSelfInvulnerable()) {
         selfDamage = 0.0;
      }

      if (autoCrystal.forceSuicideSetting.get()) {
         return false;
      }

      float selfHealth = player == null ? 20.0F : player.getHealth() + player.getAbsorptionAmount();
      if (selfDamage >= (double)selfHealth && autoCrystal.antiSuicideSetting.get() && (!lethality.isKill() || !holdingTotem)) {
         return true;
      }

      if (this == HIT && lethality.isIntersection()) {
         return false;
      }

      if (lethality.isKill()) {
         return false;
      }

      if (this == PLACE && selfDamage > 0.0) {
         double damageRatio = targetDamage / selfDamage;
         if (damageRatio < autoCrystal.placeDamageRatioSetting.get()) {
            return true;
         }
      }

      if (targetDamage >= (double)(target.getHealth() + target.getAbsorptionAmount())) {
         return false;
      }

      if (targetDamage < this.getMinimumDamage(target)) {
         return true;
      }

      return selfDamage > this.getMaximumSelfDamage();
   }
}
