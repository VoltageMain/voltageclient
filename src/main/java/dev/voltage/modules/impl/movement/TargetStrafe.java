package dev.voltage.modules.impl.movement;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.input.MovingUtil;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class TargetStrafe extends Module {
   public static TargetStrafe INSTANCE;

   private final ModeSetting mode = this.setting(
      new ModeSetting("Режим", "Основное", "Matrix", "Matrix", "Grim", "Custom", "Vanilla", "Adaptive")
   );

   private final ModeSetting grimType = this.setting(
      new ModeSetting("Тип Grim", "Grim", "Cube", "Cube", "Center", "Circle")
         .visibleWhen(() -> this.mode.is("Grim"))
   );

   private final ModeSetting matrixType = this.setting(
      new ModeSetting("Тип Matrix", "Matrix", "Circle", "Cube", "Circle")
         .visibleWhen(() -> this.mode.is("Matrix") || this.mode.is("Adaptive"))
   );

   private final SliderSetting grimRadius = this.setting(
      new SliderSetting("Радиус Grim", "Grim", 0.87, 0.1, 1.5, 0.01)
         .visibleWhen(() -> this.mode.is("Grim"))
   );

   private final MultiSetting options = this.setting(
      new MultiSetting(
         "Опции", "Опции", List.of("Auto Jump", "Only Keys", "In Front", "Direction Mode", "Correction", "Syns"),
         "Auto Jump"
      )
   );

   private final ModeSetting correctionMode = this.setting(
      new ModeSetting("Режим коррекции", "Опции", "Standard", "Standard", "Inverted")
         .visibleWhen(() -> this.options.isSelected("Correction"))
   );

   private final ModeSetting direction = this.setting(
      new ModeSetting("Направление", "Опции", "Clockwise", "Clockwise", "Counter Clockwise", "Random")
         .visibleWhen(() -> this.options.isSelected("Direction Mode"))
   );

   private final SliderSetting radius = this.setting(
      new SliderSetting("Радиус", "Основное", 2.5, 0.1, 7.0, 0.1)
   );

   private final SliderSetting speed = this.setting(
      new SliderSetting("Скорость", "Основное", 0.3, 0.1, 1.0, 0.01)
   );

   private final BooleanSetting hitRun = this.setting(new BooleanSetting("Hit & Run", "Основное", false));

   private final SliderSetting hitRunDist = this.setting(
      new SliderSetting("Дистанция Hit & Run", "Основное", 4.0, 1.0, 10.0, 0.1)
         .visibleWhen(this.hitRun::get)
   );

   private boolean switchDir = true;
   private int grimPointIndex;
   private int targetId = -1;

   public TargetStrafe() {
      super("TargetStrafe", "Движение вокруг цели", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      this.switchDir = true;
      this.grimPointIndex = 0;
      this.targetId = -1;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || this.hasElytra(mc)) {
         return;
      }

      LivingEntity target = this.resolveTarget(mc);
      if (!this.active(mc, target)) {
         return;
      }

      if (!this.mode.is("Grim") && !this.mode.is("Vanilla") && !this.mode.is("Adaptive")) {
         return;
      }

      if (this.options.isSelected("Only Keys") && !this.keysPressed(mc)) {
         return;
      }

      Vec3 nextPoint = this.calculateNextPoint(mc, target);
      if (nextPoint == null) {
         return;
      }

      this.applyMovement(mc, input, nextPoint);

      if (this.options.isSelected("Auto Jump") && mc.player.onGround()) {
         this.setJump(input, true);
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || this.hasElytra(mc)) {
         return;
      }

      LivingEntity target = this.resolveTarget(mc);
      if (!this.active(mc, target)) {
         return;
      }

      if (!this.mode.is("Matrix") && !this.mode.is("Custom")) {
         return;
      }

      if (this.options.isSelected("Only Keys") && !this.keysPressed(mc)) {
         return;
      }

      if (target.getId() != this.targetId) {
         this.targetId = target.getId();
         this.switchDir = true;
         this.grimPointIndex = 0;
      }

      if (this.options.isSelected("Auto Jump") && mc.player.onGround()) {
         mc.player.jumpFromGround();
      }

      if (this.mode.is("Matrix")) {
         this.matrixTick(mc, target);
      } else {
         this.customTick(mc, target);
      }
   }

   private void matrixTick(Minecraft mc, LivingEntity target) {
      Vec3 playerPos = mc.player.position();
      Vec3 targetPos = target.position();
      double distance = playerPos.distanceTo(targetPos);

      if (mc.player.horizontalCollision) {
         this.switchDir = !this.switchDir;
      }

      double baseRadius = this.radius.get();
      double effectiveRadius = baseRadius + Math.sin(mc.player.tickCount * 0.12) * 0.15;
      double angle = Math.atan2(playerPos.z - targetPos.z, playerPos.x - targetPos.x);
      int directionMultiplier = this.directionMultiplier();

      double distanceFactor = Mth.clamp(distance / effectiveRadius, 0.5, 2.5);
      double angularStep = this.speed.get() * 0.35 / Math.max(distanceFactor, 0.7);
      double nextAngle = angle + (this.switchDir ? angularStep : -angularStep) * directionMultiplier;

      double orbitX = targetPos.x + Math.cos(nextAngle) * effectiveRadius;
      double orbitZ = targetPos.z + Math.sin(nextAngle) * effectiveRadius;

      double dx = orbitX - playerPos.x;
      double dz = orbitZ - playerPos.z;
      double length = Math.sqrt(dx * dx + dz * dz);
      if (length < 0.01) {
         return;
      }

      double moveSpeed = this.speed.get();
      if (this.isSynsBoosted(mc, target)) {
         if (distance > effectiveRadius * 1.5) {
            moveSpeed *= 1.15;
         } else if (distance < effectiveRadius * 0.6) {
            moveSpeed *= 0.75;
         }

         if (!mc.player.onGround()) {
            moveSpeed *= 0.92;
         }

         moveSpeed *= 0.98 + Math.random() * 0.04;
      } else if (!mc.player.onGround()) {
         moveSpeed *= 0.92;
      }

      double targetVelX = dx / length * moveSpeed;
      double targetVelZ = dz / length * moveSpeed;
      Vec3 currentVelocity = mc.player.getDeltaMovement();
      double blend = 0.55;
      double blendedX = currentVelocity.x * (1.0 - blend) + targetVelX * blend;
      double blendedZ = currentVelocity.z * (1.0 - blend) + targetVelZ * blend;
      mc.player.setDeltaMovement(blendedX, currentVelocity.y, blendedZ);
   }

   private void customTick(Minecraft mc, LivingEntity target) {
      double moveSpeed = this.speed.get();
      if (!this.isSynsBoosted(mc, target)) {
         moveSpeed *= 0.5;
      }

      Vec3 nextPoint = this.calculateNextPoint(mc, target);
      if (nextPoint == null) {
         return;
      }

      Vec3 playerPos = mc.player.position();
      float yaw = (float)Math.toDegrees(Math.atan2(nextPoint.z - playerPos.z, nextPoint.x - playerPos.x)) - 90.0F;
      mc.player.setDeltaMovement(
         -Math.sin(Math.toRadians(yaw)) * moveSpeed,
         mc.player.getDeltaMovement().y,
         Math.cos(Math.toRadians(yaw)) * moveSpeed
      );
   }

   private Vec3 calculateNextPoint(Minecraft mc, LivingEntity target) {
      Vec3 playerPos = mc.player.position();
      Vec3 targetPos = target.position();
      int directionMultiplier = this.directionMultiplier();

      if (this.mode.is("Grim")) {
         double r = this.applyHitRunRadius(mc, this.grimRadius.get());
         if (this.options.isSelected("In Front")) {
            float targetYaw = target.yBodyRot;
            if (this.grimType.is("Center")) {
               return targetPos.add(
                  -Math.sin(Math.toRadians(targetYaw)) * r * directionMultiplier,
                  0.0,
                  Math.cos(Math.toRadians(targetYaw)) * r * directionMultiplier
               );
            }

            double offset = Math.cos(System.currentTimeMillis() / 500.0) * r * directionMultiplier;
            return targetPos.add(
               -Math.sin(Math.toRadians(targetYaw)) * r + Math.cos(Math.toRadians(targetYaw)) * offset,
               0.0,
               Math.cos(Math.toRadians(targetYaw)) * r + Math.sin(Math.toRadians(targetYaw)) * offset
            );
         }

         if (this.grimType.is("Cube")) {
            Vec3[] points = new Vec3[]{
               new Vec3(targetPos.x - r, playerPos.y, targetPos.z - r),
               new Vec3(targetPos.x - r, playerPos.y, targetPos.z + r),
               new Vec3(targetPos.x + r, playerPos.y, targetPos.z + r),
               new Vec3(targetPos.x + r, playerPos.y, targetPos.z - r)
            };
            if (playerPos.distanceTo(points[this.grimPointIndex]) < 0.5) {
               this.grimPointIndex = (this.grimPointIndex + directionMultiplier + points.length) % points.length;
            }

            return points[this.grimPointIndex];
         }

         if (this.grimType.is("Circle")) {
            double baseAngle = System.currentTimeMillis() % 3600L / 3600.0 * 4.0 * Math.PI;
            double angle = directionMultiplier > 0 ? baseAngle : 6.283185307179586 - baseAngle;
            return new Vec3(targetPos.x + Math.cos(angle) * r, playerPos.y, targetPos.z + Math.sin(angle) * r);
         }
      } else if (this.mode.is("Adaptive")) {
         double r = this.applyHitRunRadius(mc, this.radius.get());
         double playerX = mc.player.getX();
         double playerZ = mc.player.getZ();
         double targetX = target.getX();
         double targetZ = target.getZ();
         double distance = Math.sqrt((playerX - targetX) * (playerX - targetX) + (playerZ - targetZ) * (playerZ - targetZ));
         double angle = Math.atan2(playerZ - targetZ, playerX - targetX);
         float step = (float)Mth.clamp(this.speed.get() / Mth.clamp(distance, 0.01, r), 0.01, 1.0);
         double x = targetX + r * Math.cos(angle + (this.switchDir ? step : -step));
         double z = targetZ + r * Math.sin(angle + (this.switchDir ? step : -step));

         if (this.switchCheck(mc, x, z)) {
            this.switchDir = !this.switchDir;
            x = targetX + r * Math.cos(angle + (this.switchDir ? 2.0 * step : -2.0 * step));
            z = targetZ + r * Math.sin(angle + (this.switchDir ? 2.0 * step : -2.0 * step));
         }

         return new Vec3(x, mc.player.getY(), z);
      } else {
         double r = this.applyHitRunRadius(mc, this.radius.get());
         if (this.options.isSelected("Correction")) {
            double sign = this.correctionMode.is("Standard") ? 1.0 : -1.0;
            double yaw = Math.toRadians(target.yBodyRot);
            return new Vec3(
               targetPos.x - Math.sin(yaw) * r * sign, playerPos.y, targetPos.z + Math.cos(yaw) * r * sign
            );
         }

         double angle = Math.atan2(playerPos.z - targetPos.z, playerPos.x - targetPos.x);
         double step = 0.8;
         angle += directionMultiplier * step / Math.max(playerPos.distanceTo(targetPos), r);
         return new Vec3(targetPos.x + r * Math.cos(angle), playerPos.y, targetPos.z + r * Math.sin(angle));
      }

      return null;
   }

   private void applyMovement(Minecraft mc, ClientInput input, Vec3 nextPoint) {
      Vec3 direction = nextPoint.subtract(mc.player.position());
      if (direction.lengthSqr() < 1.0E-6) {
         return;
      }

      direction = direction.normalize();
      float yaw = RotationStorage.instance.isRotating() ? RotationStorage.instance.serverYaw() : mc.player.getYRot();
      float movementAngle = (float)Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F;
      float angleDiff = Mth.wrapDegrees(movementAngle - yaw);
      float forward = 0.0F;
      float strafe = 0.0F;

      if (angleDiff >= -22.5 && angleDiff < 22.5) {
         forward = 1.0F;
      } else if (angleDiff >= 22.5 && angleDiff < 67.5) {
         forward = 1.0F;
         strafe = -1.0F;
      } else if (angleDiff >= 67.5 && angleDiff < 112.5) {
         strafe = -1.0F;
      } else if (angleDiff >= 112.5 && angleDiff < 157.5) {
         forward = -1.0F;
         strafe = -1.0F;
      } else if (angleDiff >= -67.5 && angleDiff < -22.5) {
         forward = 1.0F;
         strafe = 1.0F;
      } else if (angleDiff >= -112.5 && angleDiff < -67.5) {
         strafe = 1.0F;
      } else if (angleDiff >= -157.5 && angleDiff < -112.5) {
         forward = -1.0F;
         strafe = 1.0F;
      } else {
         forward = -1.0F;
      }

      MovingUtil.setMoveVector(input, new Vec2(strafe, forward));
   }

   private void setJump(ClientInput input, boolean jump) {
      Input keys = input.keyPresses;
      if (keys == null || keys.jump() == jump) {
         return;
      }

      input.keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), jump, keys.shift(), keys.sprint());
   }

   private LivingEntity resolveTarget(Minecraft mc) {
      LivingEntity auraTarget = Aura.target;
      if (auraTarget != null && auraTarget != mc.player && auraTarget.isAlive()) {
         return auraTarget;
      }

      Player best = null;
      double bestSq = Double.MAX_VALUE;
      double range = this.radius.get() + 4.0;
      double rangeSq = range * range;

      for (Player player : mc.level.players()) {
         if (player == mc.player || !player.isAlive() || player.isSpectator() || this.isFriend(player)) {
            continue;
         }

         double distanceSq = mc.player.distanceToSqr(player);
         if (distanceSq <= rangeSq && distanceSq < bestSq) {
            bestSq = distanceSq;
            best = player;
         }
      }

      return best;
   }

   private boolean active(Minecraft mc, LivingEntity target) {
      if (target == null || !target.isAlive()) {
         return false;
      }

      if (mc.player.isPassenger() || mc.player.isFallFlying() || mc.player.isSleeping()) {
         return false;
      }

      return !mc.player.isInWater() && !mc.player.isInLava();
   }

   private boolean keysPressed(Minecraft mc) {
      return mc.options.keyUp.isDown()
         || mc.options.keyDown.isDown()
         || mc.options.keyLeft.isDown()
         || mc.options.keyRight.isDown();
   }

   private boolean hasElytra(Minecraft mc) {
      return mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
   }

   private boolean isSynsBoosted(Minecraft mc, LivingEntity target) {
      if (!this.options.isSelected("Syns")) {
         return true;
      }

      if (Aura.INSTANCE == null || !Aura.INSTANCE.isEnabled() || Aura.target == null) {
         return false;
      }

      double reach = mc.player.entityInteractionRange() + 1.0;
      return mc.player.distanceTo(target) <= reach;
   }

   private double applyHitRunRadius(Minecraft mc, double baseRadius) {
      if (!this.hitRun.get()) {
         return baseRadius;
      }

      if (mc.player.getAttackStrengthScale(0.0F) >= 1.0F) {
         return baseRadius;
      }

      return Math.max(baseRadius, this.hitRunDist.get());
   }

   private int directionMultiplier() {
      if (this.direction.is("Counter Clockwise")) {
         return -1;
      }

      if (this.direction.is("Random")) {
         return System.currentTimeMillis() / 3000L % 2L == 0L ? 1 : -1;
      }

      return 1;
   }

   private boolean switchCheck(Minecraft mc, double x, double z) {
      if (!mc.player.horizontalCollision && !mc.options.keyLeft.isDown() && !mc.options.keyRight.isDown()) {
         BlockPos pos = new BlockPos((int)x, (int)mc.player.getY(), (int)z);
         return !mc.level.getBlockState(pos).isAir();
      }

      return true;
   }

   private boolean isFriend(Player player) {
      try {
         return ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString());
      } catch (Throwable ignored) {
         return false;
      }
   }
}
