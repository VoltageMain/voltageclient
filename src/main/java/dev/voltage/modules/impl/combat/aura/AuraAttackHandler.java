package dev.voltage.modules.impl.combat.aura;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.Rich;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.utils.combat.ServerSprintTracker;
import dev.voltage.utils.combat.SprintManager;
import dev.voltage.utils.rotate.Rotation;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class AuraAttackHandler {
   private final Aura aura;

   public AuraAttackHandler(Aura aura) {
      this.aura = aura;
   }

   public synchronized void tryAttackCurrentTarget(Minecraft mc, LivingEntity target) {
      if (mc.player != null && mc.gameMode != null && target != null && target.isAlive()) {
         if (this.isTargetInAttackRange(mc, target)) {
            // Удар валиден только если серверная ротация уже смотрит на цель.
            // Раньше при выключенном рейтрейсе били "вслепую" по клиентскому взгляду,
            // и пока ротация догоняла цель, удары уходили мимо.
            if (this.isServerRotationHeadOnTarget(mc, target)) {
               if (!SprintManager.isResetPending(mc.player)) {
                  if (this.aura.canAttackNow() && this.aura.canAttackTargetNow()) {
                     boolean waitForSmartSprintReset = this.aura.usesSmartSprintReset()
                        && !this.aura.shouldBypassCritCheckForAttack()
                        && !mc.player.onGround()
                        && SprintManager.isMovingForReset(mc.player)
                        && mc.player.isSprinting()
                        && ServerSprintTracker.isServerSprinting();
                     if (waitForSmartSprintReset && !Sprint.isSaveSprint()) {
                        SprintManager.armPreHitReset();
                        return;
                     }

                     if (this.aura.usesPreAttackSprintReset() && !Sprint.isSaveSprint() && mc.player.isSprinting() && SprintManager.isMovingForReset(mc.player)
                        )
                      {
                        SprintManager.requestReset(mc.player, () -> {
                           if (this.aura.isEnabled() && Aura.target == target && target.isAlive()) {
                              this.tryAttackCurrentTarget(Minecraft.getInstance(), target);
                           }
                        }, this.aura.usesPacketSprintReset());
                        return;
                     }

                     this.attack(mc, target);
                  }
               }
            }
         }
      }
   }

   private boolean isTargetInAttackRange(Minecraft mc, LivingEntity target) {
      double effectiveRange = this.aura.getEffectiveAttackRange();
      double safeRange = effectiveRange - 0.05;
      if (mc.hitResult != null && mc.hitResult.getType() == Type.ENTITY) {
         EntityHitResult entityHit = (EntityHitResult)mc.hitResult;
         if (entityHit.getEntity() == target) {
            return true;
         }
      }

      // Как в эталоне: дистанция от глаз до ближайшей точки хитбокса.
      Vec3 eye = mc.player.getEyePosition();
      return eye.distanceTo(nearestPoint(eye, target)) <= effectiveRange;
   }

   private static Vec3 nearestPoint(Vec3 eye, LivingEntity target) {
      AABB box = target.getBoundingBox();
      return new Vec3(
         Mth.clamp(eye.x, box.minX, box.maxX),
         Mth.clamp(eye.y, box.minY, box.maxY),
         Mth.clamp(eye.z, box.minZ, box.maxZ)
      );
   }

   private static double getHorizontalDistanceSq(Vec3 v1, Vec3 v2) {
      double dx = v1.x - v2.x;
      double dz = v1.z - v2.z;
      return dx * dx + dz * dz;
   }

   private void attack(Minecraft mc, LivingEntity target) {
      if (this.aura.isLegacyClickMode() || this.aura.canDealCrit()) {
         this.performAttack(mc, target);
      }
   }

   private void performAttack(Minecraft mc, LivingEntity target) {
      if (!(target instanceof Player player && ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString()))) {
         if (!AuraChecks.isHoldingCombatWeapon(mc) || this.aura.isLegacyClickMode() || !(Aura.getAttackCooldown() < 0.85F)) {
            if (this.passesRaytrace(mc, target)) {
               int slotToRestore = AuraShieldBreaker.prepareSlot(mc, target, this.aura.attack.isSelected("Ломать щит"));

               Rich rich = Rich.INSTANCE;
               boolean spoofed = false;
               try {
                  AuraShieldBreaker.releaseShieldForAttack(mc);
                  if (rich != null && rich.isEnabled()) {
                     rich.preAttack(target);
                     spoofed = true;
                  }

                  mc.gameMode.attack(mc.player, target);
                  mc.player.swing(InteractionHand.MAIN_HAND);
               } finally {
                  if (spoofed) {
                     rich.postAttack();
                  }

                  AuraShieldBreaker.restoreSlot(mc, slotToRestore);
               }

               this.aura.onAttackPerformedByHandler(System.currentTimeMillis());
            }
         }
      }
   }

   public boolean isServerRotationHeadOnTarget(Minecraft mc, LivingEntity target) {
      if (mc.player != null && target != null && target.isAlive()) {
         float raytraceYaw = this.aura.getRaytraceYawForAttack();
         float raytracePitch = this.aura.getRaytracePitchForAttack();
         double raytraceRange = this.aura.getEffectiveAttackRange() + 0.45;
         EntityHitResult directHit = this.raytraceEntity(
            raytraceRange, raytraceYaw, raytracePitch, entity -> entity == target && !entity.isSpectator() && entity.isPickable()
         );
         float movementMargin = mc.player == null || mc.player.onGround() && !(mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0025) ? 1.05F : 1.18F;
         boolean mouseOverHitsTarget = this.getMouseOver(target, raytraceYaw, raytracePitch, raytraceRange + 0.25, movementMargin);
         return directHit != null && directHit.getEntity() == target
            || mouseOverHitsTarget
            || this.isInsideTargetHitbox(mc, target)
            || this.isPointBlank(mc, target)
            || this.isFacing(mc, target, 35.0F);
      } else {
         return false;
      }
   }

   /**
    * Угловая проверка по серверной ротации и ближайшей точке хитбокса —
    * ровно как в эталонной ауре (допуск 35 градусов). Луч тут не нужен:
    * на 5-6 блоках он почти никогда не попадает в хитбокс, хотя ротация
    * уже смотрит в цель, и удары не проходили.
    */
   private boolean isFacing(Minecraft mc, LivingEntity target, float tolerance) {
      if (mc.player == null || target == null) {
         return false;
      }

      Vec3 eye = mc.player.getEyePosition();
      Vec3 aim = nearestPoint(eye, target);
      Vec3 delta = aim.subtract(eye);
      double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
      if (horizontal < 1.0E-4) {
         return true;
      }

      float exactYaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
      float exactPitch = (float)(-Math.toDegrees(Math.atan2(delta.y, horizontal)));
      float yawDelta = Math.abs(Mth.wrapDegrees(exactYaw - this.aura.getRaytraceYawForAttack()));
      float pitchDelta = Math.abs(exactPitch - this.aura.getRaytracePitchForAttack());
      return yawDelta <= tolerance && pitchDelta <= tolerance;
   }

   private boolean passesRaytrace(Minecraft mc, LivingEntity target) {
      if (!this.aura.isRaytraceEnabled() && !this.aura.isTestRotationMode()) {
         return true;
      } else {
         return !this.isServerRotationHeadOnTarget(mc, target)
            ? false
            : this.aura.isAttackThroughBlocksEnabled() || AuraChecks.canSeeThroughWall(mc, target) && !AuraChecks.hasGrassOnRay(mc, target);
      }
   }

   /**
    * Вплотную (меньше 1.6 блока) хитбокс занимает почти весь обзор, и любой
    * доворот попадает в цель. Раньше здесь ждали, пока серверная ротация
    * доедет до центра модели, и удары в упор просто не проходили.
    */
   private boolean isPointBlank(Minecraft mc, LivingEntity target) {
      return mc.player != null && mc.player.getEyePosition().distanceTo(target.getBoundingBox().getCenter()) <= 1.6;
   }

   private boolean isInsideTargetHitbox(Minecraft mc, LivingEntity entity) {
      return mc.player != null && entity.getBoundingBox().inflate(1.0E-4).contains(mc.player.getEyePosition());
   }

   private EntityHitResult raytraceEntity(double range, float yaw, float pitch, Predicate<Entity> filter) {
      Minecraft mc = Minecraft.getInstance();
      Entity cameraEntity = mc.getCameraEntity();
      if (cameraEntity != null && mc.level != null) {
         Vec3 eyePos = cameraEntity.getEyePosition();
         Vec3 direction = new Rotation(yaw, pitch).toVector();
         Vec3 end = eyePos.add(direction.scale(range));
         AABB box = cameraEntity.getBoundingBox().expandTowards(direction.scale(range)).inflate(1.0, 1.0, 1.0);
         return ProjectileUtil.getEntityHitResult(cameraEntity, eyePos, end, box, filter, range * range);
      } else {
         return null;
      }
   }

   private boolean getMouseOver(Entity target, float yaw, float pitch, double distance, float hitboxScale) {
      Minecraft mc = Minecraft.getInstance();
      Entity entity = mc.getCameraEntity();
      if (entity != null && mc.level != null && target != null) {
         Vec3 startVec = entity.getEyePosition();
         Vec3 directionVec = new Rotation(yaw, pitch).toVector();
         Vec3 endVec = startVec.add(directionVec.scale(distance));
         AABB originalBox = target.getBoundingBox();
         double xShrink = originalBox.getXsize() * (1.0F - hitboxScale) / 2.0;
         double zShrink = originalBox.getZsize() * (1.0F - hitboxScale) / 2.0;
         AABB scaledBox = originalBox.inflate(-xShrink, 0.0, -zShrink);
         return scaledBox.clip(startVec, endVec).isPresent();
      } else {
         return false;
      }
   }
}
