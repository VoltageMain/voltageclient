package dev.voltage.modules.impl.combat.crystal;

import dev.voltage.modules.impl.combat.AutoCrystal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio AutoCrystalTargeting: снимок целей, ближайшая цель, проверка
 * дропнутого обсидиана рядом с целью.
 */
public final class AutoCrystalTargeting {
   private final List<LivingEntity> targets = new ArrayList<>();
   private final AutoCrystal module;

   public AutoCrystalTargeting(AutoCrystal module) {
      this.module = module;
   }

   public synchronized void refresh() {
      this.targets.clear();
      var level = Minecraft.getInstance().level;
      if (level == null) {
         return;
      }

      for (Entity entity : level.entitiesForRendering()) {
         if (!(entity instanceof LivingEntity candidate) || this.module.isInvalidTarget(candidate)) {
            continue;
         }

         if (entity instanceof net.minecraft.world.entity.player.Player) {
            this.targets.add(candidate);
         }

         if (this.module.bossesSetting.get()
            && (candidate instanceof EnderDragon || candidate instanceof WitherBoss || candidate instanceof Warden)) {
            this.targets.add(candidate);
         }
      }
   }

   public synchronized List<LivingEntity> snapshot() {
      return new ArrayList<>(this.targets);
   }

   public LivingEntity findProximityTarget() {
      LivingEntity proximityTarget = this.module.target == null && !this.module.isInvalidTarget(this.module.previousTarget)
         ? this.module.previousTarget
         : this.module.target;
      var player = Minecraft.getInstance().player;
      if (player == null) {
         return null;
      }

      if (proximityTarget == null) {
         double nearestDistance = Double.MAX_VALUE;

         for (LivingEntity candidate : this.snapshot()) {
            double distance = player.distanceTo(candidate);
            if (this.module.isInvalidTarget(candidate) || distance > nearestDistance) {
               continue;
            }

            nearestDistance = distance;
            proximityTarget = candidate;
         }

         if (proximityTarget == null) {
            return null;
         }

         this.module.target = proximityTarget;
      }

      return proximityTarget;
   }

   public boolean hasObsidianDropNear(LivingEntity proximityTarget) {
      var level = Minecraft.getInstance().level;
      if (level == null || proximityTarget == null) {
         return false;
      }

      AABB targetBounds = proximityTarget.getBoundingBox();
      Vec3 targetCenter = targetBounds.getCenter();
      AABB upperHalf = targetBounds.setMinY(targetCenter.y);
      AABB proximityBox = upperHalf.inflate(0.5, 0.0, 0.5);

      for (Entity entity : level.entitiesForRendering()) {
         if (!(entity instanceof ItemEntity item) || !entity.isAlive()) {
            continue;
         }

         ItemStack stack = item.getItem();
         if (!stack.is(Items.OBSIDIAN) || stack.getCount() < 8) {
            continue;
         }

         if (entity.getBoundingBox().intersects(proximityBox)) {
            return true;
         }
      }

      return false;
   }
}
