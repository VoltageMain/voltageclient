package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.TimerManager;
import dev.voltage.utils.player.MoveUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class Speed extends Module {
   public static Speed INSTANCE;

   private final ModeSetting mode = this.setting(
      new ModeSetting("Режим", "Основное", "ReallyWorld", "ReallyWorld", "Entity", "Polar v2 LowHop")
   );

   private final SliderSetting rwMultiplier = this.setting(
      new SliderSetting("Множитель", "ReallyWorld", 1.0, 0.1, 2.0, 0.01).visibleWhen(() -> this.mode.is("ReallyWorld"))
   );

   private final SliderSetting entitySpeed = this.setting(
      new SliderSetting("Скорость", "Entity", 8.0, 1.0, 20.0, 0.1).visibleWhen(() -> this.mode.is("Entity"))
   );
   private final SliderSetting entityRange = this.setting(
      new SliderSetting("Дальность", "Entity", 3.0, 0.5, 10.0, 0.1).visibleWhen(() -> this.mode.is("Entity"))
   );
   private final SliderSetting entityExpand = this.setting(
      new SliderSetting("Расширение", "Entity", 0.5, 0.1, 2.0, 0.05).visibleWhen(() -> this.mode.is("Entity"))
   );
   private final BooleanSetting entityOnlyPlayers = this.setting(
      new BooleanSetting("Только игроки", "Entity", true).visibleWhen(() -> this.mode.is("Entity"))
   );

   private final SliderSetting polarSpeed = this.setting(
      new SliderSetting("Скорость", "Polar v2 LowHop", 1.0, 0.1, 3.0, 0.01)
         .visibleWhen(() -> this.mode.is("Polar v2 LowHop"))
   );

   private int ticks;
   private int groundTicks;
   private int polarTicks;

   public Speed() {
      super("Speed", "Ускорение движения", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.resetState();
   }

   @Override
   public void onDisable() {
      TimerManager.resetTimer();
      this.resetState();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return;
      }

      if (!this.mode.is("ReallyWorld")) {
         TimerManager.resetTimer();
      }

      if (this.mode.is("Entity")) {
         this.handleEntity(mc);
      } else if (this.mode.is("Polar v2 LowHop")) {
         this.handlePolarLowHop(mc);
      } else {
         this.handleReallyWorld(mc);
      }
   }

   private void resetState() {
      this.ticks = 0;
      this.groundTicks = 0;
      this.polarTicks = 0;
   }

   private void handleEntity(Minecraft mc) {
      if (!MoveUtils.isMoving()) {
         return;
      }

      double expand = this.entityExpand.get();
      boolean onlyPlayers = this.entityOnlyPlayers.get();
      AABB expandedBox = mc.player.getBoundingBox().inflate(expand);

      int collisions = 0;
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity == mc.player || !this.isEntityTarget(entity, onlyPlayers)) {
            continue;
         }

         if (expandedBox.intersects(entity.getBoundingBox())) {
            collisions++;
         }
      }

      double speed = this.entitySpeed.get() * 0.01 * collisions;
      if (speed <= 0.0) {
         return;
      }

      Entity nearest = null;
      double bestSq = Double.MAX_VALUE;
      double range = this.entityRange.get();
      double maxRangeSq = range * range;

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity == mc.player || !this.isEntityTarget(entity, onlyPlayers)) {
            continue;
         }

         double dx = entity.getX() - mc.player.getX();
         double dz = entity.getZ() - mc.player.getZ();
         double distanceSq = dx * dx + dz * dz;
         if (distanceSq <= maxRangeSq && distanceSq < bestSq) {
            bestSq = distanceSq;
            nearest = entity;
         }
      }

      if (nearest == null) {
         return;
      }

      double dx = nearest.getX() - mc.player.getX();
      double dz = nearest.getZ() - mc.player.getZ();
      double length = Math.sqrt(dx * dx + dz * dz);
      if (length <= 1.0E-4) {
         return;
      }

      Vec3 motion = mc.player.getDeltaMovement();
      mc.player.setDeltaMovement(motion.x + dx / length * speed, motion.y, motion.z + dz / length * speed);
   }

   private boolean isEntityTarget(Entity entity, boolean onlyPlayers) {
      if (onlyPlayers) {
         return entity instanceof net.minecraft.world.entity.player.Player;
      }

      return entity instanceof LivingEntity || entity instanceof AbstractBoat;
   }

   private void handlePolarLowHop(Minecraft mc) {
      if (!MoveUtils.isMoving()) {
         this.polarTicks = 0;
         return;
      }

      double speed = 0.59 * this.polarSpeed.get();
      if (mc.player.onGround()) {
         this.polarTicks = 0;
         mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.1, mc.player.getDeltaMovement().z);
         MoveUtils.setVelocity(speed);
         return;
      }

      if (++this.polarTicks == 5) {
         Vec3 motion = mc.player.getDeltaMovement();
         mc.player.setDeltaMovement(motion.x, -0.21, motion.z);
      }
   }

   private void handleReallyWorld(Minecraft mc) {
      if (MoveUtils.isInSlowEnvironment()) {
         TimerManager.resetTimer();
         this.ticks = 0;
         this.groundTicks = 0;
         return;
      }

      TimerManager.setTimer(1.7F);
      double eventSpeed = MoveUtils.getSpeed();
      double multiplier = this.rwMultiplier.get();

      if (this.ticks > 3) {
         double boost = 0.05 * eventSpeed * multiplier;
         if (this.ticks % 2 == 0) {
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, 0.03F, 0.0));
            boost = (mc.player.onGround() ? 0.12 : 0.05) * eventSpeed * multiplier;
         }

         double yaw = Math.toRadians(mc.player.getYRot());
         double x = -Math.sin(yaw);
         double z = Math.cos(yaw);
         if (!MoveUtils.isMoving()) {
            x = 0.0;
            z = 0.0;
         }

         mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(x * boost, 0.0, z * boost));
      }

      this.ticks++;
      if (mc.player.onGround()) {
         this.groundTicks++;
      } else {
         this.groundTicks = 0;
      }

      if (this.groundTicks >= 1) {
         Input keys = mc.player.input.keyPresses;
         mc.player.input.keyPresses = new Input(
            keys.forward(), keys.backward(), keys.left(), keys.right(), true, keys.shift(), keys.sprint()
         );
      }

      if (this.ticks % 2 == 0) {
         TimerManager.setTimer(0.3F);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
         }
      }
   }
}
