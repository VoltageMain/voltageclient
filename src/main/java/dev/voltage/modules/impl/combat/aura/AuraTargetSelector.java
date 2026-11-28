package dev.voltage.modules.impl.combat.aura;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.impl.combat.AntiBot;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.movement.FreeCam;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class AuraTargetSelector {
   private AuraTargetSelector() {
   }

   public static AuraTargetSelector.TargetResult selectTargets(Minecraft mc, Aura aura) {
      if (mc.player != null && mc.level != null) {
         double range = aura.getEffectiveSearchRange();
         double searchRange = range + 0.7;
         double searchRangeSq = searchRange * searchRange;
         double attackRangeSq = range * range;
         AABB search = mc.player.getBoundingBox().inflate(searchRange, searchRange, searchRange);
         boolean throughBlocks = aura.isAttackThroughBlocksEnabled();
         Vec3 playerPos = mc.player.position();
         List<LivingEntity> entities = mc.level.getEntitiesOfClass(LivingEntity.class, search);
         String sorting = aura.targetSorting.get();
         LivingEntity candidate = null;
         double bestDist = Double.MAX_VALUE;
         float bestHealth = Float.MAX_VALUE;
         int bestArmor = Integer.MAX_VALUE;

         for (int i = 0; i < entities.size(); i++) {
            LivingEntity entity = entities.get(i);
            if (isValid(mc, aura, entity, searchRangeSq, playerPos) && (throughBlocks || canSeeThroughWall(mc, entity))) {
               double dist = mc.player.distanceTo(entity);
               float health = entity.getHealth();
               int armor = entity.getArmorValue();
               boolean better;
               if ("Здоровье".equals(sorting)) {
                  better = health < bestHealth - 1.0E-4F || Math.abs(health - bestHealth) <= 1.0E-4F && dist < bestDist;
               } else if ("Броня".equals(sorting)) {
                  better = armor < bestArmor || armor == bestArmor && dist < bestDist;
               } else {
                  better = dist < bestDist;
               }

               if (better) {
                  bestDist = dist;
                  bestHealth = health;
                  bestArmor = armor;
                  candidate = entity;
               }
            }
         }

         if (candidate != null) {
            Vec3 entityPos = candidate.position();
            double horizontalDistanceSq = getHorizontalDistanceSq(entityPos, playerPos);
            return horizontalDistanceSq <= attackRangeSq
               ? new AuraTargetSelector.TargetResult(candidate, candidate)
               : new AuraTargetSelector.TargetResult(null, candidate);
         } else {
            return new AuraTargetSelector.TargetResult(null, null);
         }
      } else {
         return new AuraTargetSelector.TargetResult(null, null);
      }
   }

   private static double getHorizontalDistanceSq(Vec3 v1, Vec3 v2) {
      double dx = v1.x - v2.x;
      double dz = v1.z - v2.z;
      return dx * dx + dz * dz;
   }

   public static boolean isValid(Minecraft mc, Aura aura, LivingEntity entity, double rangeSq, Vec3 playerPos) {
      if (entity == null || mc.player == null) {
         return false;
      }

      if (entity == mc.player || !entity.isAlive() || entity.tickCount < 2) {
         return false;
      }

      if (FreeCam.INSTANCE != null && FreeCam.INSTANCE.isEnabled() && FreeCam.INSTANCE.isCameraPlayer(entity)) {
         return false;
      }

      if (!(entity instanceof LocalPlayer) && !entity.isInvulnerable()) {
         Vec3 entityPos = entity.position();
         double horizontalDistanceSq = getHorizontalDistanceSq(entityPos, playerPos);
         if (horizontalDistanceSq > rangeSq) {
            return false;
         }

         if (entity instanceof Player player) {
            if (ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) {
               return false;
            } else if (mc.player.isAlliedTo(player) && !aura.targets.isSelected("Тиммейты")) {
               return false;
            } else if (AntiBot.checkBot(player)) {
               return aura.targets.isSelected("Боты");
            } else if (!aura.targets.isSelected("Игроки")) {
               return false;
            } else {
               return player.getArmorValue() == 0 && !aura.targets.isSelected("Игроки без брони")
                  ? false
                  : !player.isInvisible() || player.getArmorValue() != 0 || aura.targets.isSelected("Невидимые");
            }
         } else if (entity instanceof Enemy) {
            return aura.targets.isSelected("Моб");
         } else {
            return entity instanceof Animal ? aura.targets.isSelected("Животные") : false;
         }
      } else {
         return false;
      }
   }

   private static boolean canSeeThroughWall(Minecraft mc, Entity entity) {
      return entity != null && mc.player != null && mc.level != null
         ? mc.level.clip(new ClipContext(mc.player.getEyePosition(), entity.getEyePosition(), Block.COLLIDER, Fluid.NONE, mc.player)).getType() == Type.MISS
         : false;
   }

   public static class TargetResult {
      public final LivingEntity mainTarget;
      public final LivingEntity subconsciousTarget;

      public TargetResult(LivingEntity mainTarget, LivingEntity subconsciousTarget) {
         this.mainTarget = mainTarget;
         this.subconsciousTarget = subconsciousTarget;
      }
   }
}
