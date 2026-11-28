package dev.voltage.modules.impl.combat;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.combat.ServerSprintTracker;
import dev.voltage.utils.combat.SprintManager;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class TriggerBot extends Module {
   public static TriggerBot INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Смарт", "Смарт", "Только криты"));
   private final ModeSetting targets = this.setting(new ModeSetting("Цели", "Основное", "Игроки", "Все", "Игроки", "Мобы"));
   private final MultiSetting hit = this.setting(
      new MultiSetting("Бить", "Основное", List.of("Только c оружием", "Через траву", "Голых", "Невидимых", "Только в броне"), "Через траву", "Невидимых")
   );
   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Основное", 2.9, 1.0, 6.0, 0.1));
   private final BooleanSetting throughEntities = this.setting(new BooleanSetting("Через энтити", "Основное", false));
   private final BooleanSetting showTargetESP = this.setting(new BooleanSetting("Показывать TargetESP", "Визуал", false));
   private final BooleanSetting showTargetHUD = this.setting(new BooleanSetting("Показывать TargetHUD", "Визуал", false));
   private final BooleanSetting customCooldown = this.setting(new BooleanSetting("Свой кулдаун", "Основное", false));
   private final SliderSetting cooldown = this.setting(new SliderSetting("Кулдаун", "Основное", 80.0, 0.0, 100.0, 1.0).visibleWhen(this.customCooldown::get));
   private final BooleanSetting tpsSync = this.setting(new BooleanSetting("ТПС синк", "Основное", false));
   private final BooleanSetting noSweeps = this.setting(new BooleanSetting("Не бить свипами", "Основное", false));
   private final ModeSetting sprintReset = this.setting(new ModeSetting("Сброс спринта", "Основное", "Умный", "Выкл", "Умный", "Обычный", "Пакетный"));
   private LivingEntity target;
   private int groundTicks;
   private static LivingEntity lastTriggeredTarget;
   private static float lastRayYaw;
   private static float lastRayPitch;
   private static double lastRayRange = 3.0;
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

   public TriggerBot() {
      super("TriggerBot", "Автоматически атакует цель под прицелом", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.gameMode == null || mc.gui.screen() != null) {
         this.clearTransient();
      } else if (!mc.gameMode.isDestroying()) {
         this.groundTicks = mc.player.onGround() ? this.groundTicks + 1 : 0;
         this.target = this.findTargetUnderCrosshair();
         if (this.target != null) {
            if (!isHoldingCrossbow(mc.player) && (!this.hit.isSelected("Только c оружием") || hasWeapon(mc.player))) {
               if (this.readyToAttack()) {
                  if (!SprintManager.isResetPending(mc.player)) {
                     if (this.sprintReset.is("Умный") && !Sprint.isSaveSprint() && mc.player.isSprinting() && !mc.player.onGround()) {
                        SprintManager.armPreHitReset();
                     } else {
                        if ((this.sprintReset.is("Обычный") || this.sprintReset.is("Пакетный")) && !Sprint.isSaveSprint() && mc.player.isSprinting()) {
                           LivingEntity resetTarget = this.target;
                           if (SprintManager.requestReset(
                              mc.player,
                              () -> {
                                 Minecraft current = Minecraft.getInstance();
                                 if (this.isEnabled()
                                    && current.player != null
                                    && current.gui.screen() == null
                                    && this.target == resetTarget
                                    && resetTarget.isAlive()
                                    && this.validTarget(resetTarget)
                                    && this.readyToAttack()) {
                                    this.attack(resetTarget);
                                 }
                              },
                              this.sprintReset.is("Пакетный")
                           )) {
                              return;
                           }
                        }

                        if (!this.mode.is("Только криты") || !mc.player.isSprinting() && !ServerSprintTracker.isServerSprinting()) {
                           this.attack(this.target);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private LivingEntity findTargetUnderCrosshair() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         double reach = this.range.get();
         if (mc.hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living && this.validTarget(living)) {
            return living;
         } else {
            Vec3 start = mc.player.getEyePosition();
            Vec3 direction = mc.player.getViewVector(1.0F);
            Vec3 end = start.add(direction.scale(reach));
            double blockDistance = this.blockDistance(start, end, reach);
            AABB search = mc.player.getBoundingBox().expandTowards(direction.scale(reach)).inflate(1.0);
            if (!this.throughEntities.get()) {
               EntityHitResult result = ProjectileUtil.getEntityHitResult(
                  mc.player, start, end, search, entity -> entity != mc.player && !entity.isSpectator() && entity.isAlive(), reach * reach
               );
               if (!(result != null && result.getEntity() instanceof LivingEntity living)) {
                  return null;
               } else if (Math.sqrt(start.distanceToSqr(result.getLocation())) > blockDistance + 0.1) {
                  return null;
               } else {
                  return this.validTarget(living) ? living : null;
               }
            } else {
               LivingEntity best = null;
               double bestDistance = Double.MAX_VALUE;
               double limit = (blockDistance + 0.1) * (blockDistance + 0.1);

               for (LivingEntity living : mc.level.getEntitiesOfClass(LivingEntity.class, search, this::basicEntity)) {
                  if (this.validTarget(living)) {
                     AABB box = living.getBoundingBox().inflate(living.getPickRadius());
                     double distance;
                     if (box.contains(start)) {
                        distance = 0.0;
                     } else {
                        Optional<Vec3> clipped = box.clip(start, end);
                        if (clipped.isEmpty()) {
                           continue;
                        }

                        distance = start.distanceToSqr(clipped.get());
                     }

                     if (distance <= limit && distance < bestDistance) {
                        bestDistance = distance;
                        best = living;
                     }
                  }
               }

               return best;
            }
         }
      } else {
         return null;
      }
   }

   private double blockDistance(Vec3 start, Vec3 end, double fallback) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         BlockHitResult result = mc.level.clip(new ClipContext(start, end, Block.OUTLINE, Fluid.NONE, mc.player));
         if (result.getType() != Type.BLOCK) {
            return fallback;
         }

         boolean passGrass = this.hit.isSelected("Через траву")
            && mc.level.getBlockState(result.getBlockPos()).getCollisionShape(mc.level, result.getBlockPos()).isEmpty();
         return passGrass ? fallback : Math.sqrt(start.distanceToSqr(result.getLocation()));
      } else {
         return fallback;
      }
   }

   private boolean validTarget(LivingEntity living) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      if (this.basicEntity(living) && (ClientCore.INSTANCE == null || !ClientCore.INSTANCE.friendStorage().isFriend(living.getName().getString()))) {
         if (living instanceof Player player && AntiBot.checkBot(player)) {
            return false;
         } else if (this.targets.is("Игроки") && !(living instanceof Player)) {
            return false;
         } else if (this.targets.is("Мобы") && !(living instanceof Mob)) {
            return false;
         } else if (!this.hit.isSelected("Невидимых") && living.isInvisible()) {
            return false;
         } else {
            boolean armoured = hasArmor(living);
            if (this.hit.isSelected("Только в броне") && !armoured) {
               return false;
            } else {
               return !this.hit.isSelected("Голых") && !armoured
                  ? false
                  : mc.player.getEyePosition().distanceTo(living.position().add(0.0, living.getBbHeight() / 2.0, 0.0)) <= this.range.get() + 0.5;
            }
         }
      } else {
         return false;
      }
   }

   private boolean basicEntity(LivingEntity living) {
      Minecraft mc = Minecraft.getInstance();
      return living != null && living != mc.player && living.isAlive() && !living.isSpectator() && living.getHealth() > 0.0F;
   }

   private boolean readyToAttack() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      if (mc.player.isUsingItem()) {
         return false;
      }

      boolean environmentalBypass = this.critBypass();
      double vertical = mc.player.getDeltaMovement().y;
      if (!environmentalBypass && vertical > 0.0) {
         return false;
      }

      if (this.jumpingAtWaterSurface()) {
         return false;
      }

      boolean falling = this.isFallingForCrit();
      boolean critOnly = this.mode.is("Только криты");
      if (!critOnly || falling && !environmentalBypass && !mc.player.hasEffect(MobEffects.BLINDNESS)) {
         if (falling && this.noSweeps.get() && this.landingNextTick()) {
            return false;
         }

         if (mc.player.getMainHandItem().getItem() instanceof MaceItem) {
            float threshold = this.scaledCooldown(critOnly ? 0.92F : 0.4F);
            return !(mc.player.getAttackStrengthScale(0.5F) < threshold) && (falling || environmentalBypass);
         }

         float threshold;
         if (this.customCooldown.get()) {
            threshold = this.scaledCooldown(this.cooldown.get().floatValue() / 100.0F);
         } else {
            threshold = this.scaledCooldown(this.defaultCooldown());
         }

         if (critOnly) {
            threshold = Math.max(threshold, this.scaledCooldown(0.92F));
         }

         if (mc.player.getAttackStrengthScale(0.5F) < threshold) {
            return false;
         }

         if (this.mode.is("Смарт")) {
            if (mc.player.onGround()) {
               if (mc.options.keyJump.isDown()) {
                  return false;
               }

               if (this.groundTicks < 3) {
                  return false;
               }
            } else if (!falling && !environmentalBypass) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private void attack(LivingEntity living) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         lastRayYaw = mc.player.getYRot();
         lastRayPitch = mc.player.getXRot();
         lastRayRange = this.effectiveRayRange();
         lastTriggeredTarget = living;
         mc.gameMode.attack(mc.player, living);
         mc.player.swing(InteractionHand.MAIN_HAND);
         mc.player.resetAttackStrengthTicker();
      }
   }

   public static boolean isAimedAt(LivingEntity living) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && living != null) {
         Vec3 start = mc.player.getEyePosition();
         AABB box = living.getBoundingBox().inflate(living.getPickRadius());
         Vec3 current = mc.player.getViewVector(1.0F);
         return box.clip(start, start.add(current.scale(lastRayRange > 0.0 ? lastRayRange : 3.0))).isPresent();
      } else {
         return false;
      }
   }

   public static LivingEntity consumeTriggeredTarget() {
      LivingEntity result = lastTriggeredTarget;
      lastTriggeredTarget = null;
      return result;
   }

   private float scaledCooldown(float value) {
      if (this.tpsSync.get() && TpsSync.INSTANCE != null) {
         float tps = TpsSync.INSTANCE.getCurrentTPS();
         return !(tps <= 0.0F) && !(tps >= 20.0F) ? Math.min(value * (20.0F / tps), 1.0F) : value;
      } else {
         return value;
      }
   }

   private float defaultCooldown() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0.8F;
      } else {
         Item item = mc.player.getMainHandItem().getItem();
         boolean heavy = item instanceof AxeItem || item instanceof TridentItem || item instanceof MaceItem;
         if (!mc.player.onGround() && !this.critBypass()) {
            return heavy ? 0.85F : 0.75F;
         } else {
            return heavy ? 0.95F : 0.8F;
         }
      }
   }

   private boolean critBypass() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null
         ? false
         : mc.player.isInWater()
            || mc.player.isInLava()
            || mc.player.onClimbable()
            || mc.player.isFallFlying()
            || mc.player.isPassenger()
            || mc.player.getAbilities().flying;
   }

   private boolean isFallingForCrit() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && !mc.player.onGround() && !this.critBypass() && mc.player.getDeltaMovement().y < -0.08 && mc.player.fallDistance > 0.05F;
   }

   private boolean landingNextTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         double down = Math.max(0.01, -mc.player.getDeltaMovement().y);
         return !mc.level.noCollision(mc.player, mc.player.getBoundingBox().expandTowards(0.0, -down, 0.0));
      } else {
         return false;
      }
   }

   private boolean jumpingAtWaterSurface() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null
         ? false
         : mc.player.isInWater() && !mc.player.isUnderWater() && mc.options.keyJump.isDown() && (mc.player.onGround() || mc.player.getDeltaMovement().y > 0.0);
   }

   private double effectiveRayRange() {
      double value = this.range.get();
      return value >= 3.0 ? value : Math.min(value + 0.1, 3.0);
   }

   private static boolean hasWeapon(Player player) {
      return weapon(player.getMainHandItem()) || weapon(player.getOffhandItem());
   }

   private static boolean weapon(ItemStack stack) {
      Item item = stack.getItem();
      return stack.is(ItemTags.SWORDS) || item instanceof AxeItem || item instanceof TridentItem || item instanceof MaceItem;
   }

   private static boolean isHoldingCrossbow(Player player) {
      return player.getMainHandItem().getItem() instanceof CrossbowItem || player.getOffhandItem().getItem() instanceof CrossbowItem;
   }

   private static boolean hasArmor(LivingEntity living) {
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         if (!living.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private void clearTransient() {
      this.target = null;
      this.groundTicks = 0;
   }

   @Override
   protected void onEnable() {
      this.clearTransient();
   }

   @Override
   protected void onDisable() {
      this.clearTransient();
   }

   public LivingEntity getTarget() {
      return this.target;
   }

   public static boolean shouldShowTargetESP() {
      return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.showTargetESP.get();
   }

   public static boolean shouldShowTargetHUD() {
      return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.showTargetHUD.get();
   }
}
