package dev.voltage.modules.impl.movement;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ElytraFly — полёт на элитре без фейерверков.
 * <p>
 * Режимы:
 * <ul>
 *    <li><b>Обычный</b> — авто-взлёт, выравнивание и подъём на ванильной физике;</li>
 *    <li><b>Packet</b> — скорость задаётся пакетно: горизонталь считается из
 *    ввода и подменяется в {@code move()}, вертикаль держится планированием;</li>
 *    <li><b>Bounce</b> — отскоки от земли: держим прыжок/вперёд/спринт,
 *    раскрываем элитру пакетом и, при Packet, компенсируем пакеты позиции.</li>
 * </ul>
 * Packet и Bounce портированы из Mio (PacketElytraFlyHandler / BounceElytraFlyHandler).
 */
public class ElytraFly extends Module {
   public static ElytraFly INSTANCE;

   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Обычный", "Обычный", "Packet", "Bounce"));

   // ------------------------------------------------------------------ обычный
   private final BooleanSetting autoTakeoff = this.setting(
      new BooleanSetting("Авто-взлет", "Основное", true).visibleWhen(() -> this.mode.is("Обычный"))
   );
   private final BooleanSetting rotate = this.setting(
      new BooleanSetting("Выравнивание", "Основное", true).visibleWhen(() -> this.mode.is("Обычный"))
   );
   private final SliderSetting lift = this.setting(
      new SliderSetting("Подъем", "Основное", 0.0305, 0.0, 0.1, 1.0E-4).visibleWhen(() -> this.mode.is("Обычный"))
   );

   // ------------------------------------------------------------------- packet
   private final SliderSetting flightSpeed = this.setting(
      new SliderSetting("Скорость", "Packet", 1.6, 0.1, 10.0, 0.05).visibleWhen(() -> this.mode.is("Packet") || this.mode.is("Bounce"))
   );
   private final SliderSetting glide = this.setting(
      new SliderSetting("Планирование", "Packet", 0.0, 0.0, 5.0, 0.01).visibleWhen(() -> this.mode.is("Packet") || this.mode.is("Bounce"))
   );
   private final BooleanSetting accelerate = this.setting(
      new BooleanSetting("Ускорение", "Packet", false).visibleWhen(() -> this.mode.is("Packet") || this.mode.is("Bounce"))
   );
   private final SliderSetting accelMin = this.setting(
      new SliderSetting("Мин. скорость", "Packet", 1.0, 0.0, 5.0, 0.05)
         .visibleWhen(() -> (this.mode.is("Packet") || this.mode.is("Bounce")) && this.accelerate.get())
   );
   private final SliderSetting accelTime = this.setting(
      new SliderSetting("Время разгона", "Packet", 1.0, 0.1, 10.0, 0.1)
         .visibleWhen(() -> (this.mode.is("Packet") || this.mode.is("Bounce")) && this.accelerate.get())
   );
   private final BooleanSetting antiAfk = this.setting(
      new BooleanSetting("AntiAfk", "Packet", true).visibleWhen(() -> this.mode.is("Packet"))
   );

   // ------------------------------------------------------------------- bounce
   private final BooleanSetting bouncePacket = this.setting(
      new BooleanSetting("Packet", "Bounce", false).visibleWhen(() -> this.mode.is("Bounce"))
   );
   private final BooleanSetting diagonal = this.setting(
      new BooleanSetting("Diagonal", "Bounce", false).visibleWhen(() -> this.mode.is("Bounce") && this.bouncePacket.get())
   );
   private final SliderSetting maxBoost = this.setting(
      new SliderSetting("MaxBoost", "Bounce", 300.0, 40.0, 999.0, 1.0).visibleWhen(() -> this.mode.is("Bounce") && this.bouncePacket.get())
   );
   private final BooleanSetting compensate = this.setting(
      new BooleanSetting("Компенсация", "Bounce", true).visibleWhen(() -> this.mode.is("Bounce"))
   );
   private final BooleanSetting pitchLock = this.setting(
      new BooleanSetting("PitchLock", "Bounce", false).visibleWhen(() -> this.mode.is("Bounce"))
   );
   private final BooleanSetting silentPitch = this.setting(
      new BooleanSetting("Silent", "Bounce", true).visibleWhen(() -> this.mode.is("Bounce") && this.pitchLock.get())
   );
   private final BooleanSetting autoPitch = this.setting(
      new BooleanSetting("Auto", "Bounce", false).visibleWhen(() -> this.mode.is("Bounce") && this.pitchLock.get())
   );
   private final SliderSetting pitch = this.setting(
      new SliderSetting("Pitch", "Bounce", 90.0, -90.0, 90.0, 1.0)
         .visibleWhen(() -> this.mode.is("Bounce") && this.pitchLock.get() && !this.autoPitch.get())
   );
   private final BooleanSetting autoJump = this.setting(
      new BooleanSetting("Автопрыжок", "Bounce", true).visibleWhen(() -> this.mode.is("Bounce"))
   );
   private final BooleanSetting autoWalk = this.setting(
      new BooleanSetting("Автовыход", "Bounce", true).visibleWhen(() -> this.mode.is("Bounce"))
   );

   private boolean wasOnGround;
   private int groundedTicks;
   private int bounceInputTicks;
   private long accelerationStartMillis;
   private float currentSpeed;
   private final Queue<Packet<?>> queuedPackets = new ArrayDeque<>();
   private boolean flushing;
   private long lastIdleResetMillis;

   public ElytraFly() {
      super("ElytraFly", "Полёт на элитре без фейерверков", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      this.wasOnGround = false;
      this.groundedTicks = 0;
      this.bounceInputTicks = 0;
      this.currentSpeed = 0.0F;
      this.accelerationStartMillis = System.currentTimeMillis();
      this.lastIdleResetMillis = System.currentTimeMillis();
   }

   @Override
   protected void onDisable() {
      this.wasOnGround = false;
      this.groundedTicks = 0;
      this.bounceInputTicks = 0;
      this.currentSpeed = 0.0F;
      this.flushQueuedPackets();
      this.queuedPackets.clear();
      super.onDisable();
   }

   // ================================================================ ввод

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !mc.player.isAlive() || !this.hasElytra(mc)) {
         return;
      }

      if (this.mode.is("Обычный")) {
         this.classicInput(mc, input);
      } else if (this.mode.is("Bounce")) {
         this.bounceInput(mc, input);
      }
   }

   private void classicInput(Minecraft mc, ClientInput input) {
      if (!this.autoTakeoff.get() || input.keyPresses == null) {
         return;
      }

      if (mc.player.onGround()) {
         if (!input.keyPresses.jump()) {
            input.keyPresses = new Input(
               input.keyPresses.forward(),
               input.keyPresses.backward(),
               input.keyPresses.left(),
               input.keyPresses.right(),
               true,
               input.keyPresses.shift(),
               input.keyPresses.sprint()
            );
         }

         this.wasOnGround = true;
      } else if (!mc.player.isFallFlying() && this.wasOnGround) {
         ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
         if (chest.getDamageValue() < chest.getMaxDamage() - 1) {
            mc.player.startFallFlying();
            this.sendStartFallFlying(mc);
            this.wasOnGround = false;
         }
      }
   }

   private void bounceInput(Minecraft mc, ClientInput input) {
      if (input.keyPresses == null) {
         return;
      }

      boolean jump = this.autoJump.get() && this.bounceInputTicks != 2;
      boolean forward = this.autoWalk.get() || input.keyPresses.forward();
      input.keyPresses = new Input(
         forward,
         input.keyPresses.backward(),
         input.keyPresses.left(),
         input.keyPresses.right(),
         jump,
         input.keyPresses.shift(),
         true
      );
      if (this.autoWalk.get()) {
         MovingUtil.setMoveVector(input, new Vec2(input.getMoveVector().x, 1.0F));
      }

      mc.player.setSprinting(true);
      this.bounceInputTicks++;
   }

   // ================================================================ тик

   @Override
   public void onClientTickStart() {
      this.flushQueuedPackets();

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || !mc.player.isAlive() || !this.hasElytra(mc)) {
         this.groundedTicks = 0;
         this.bounceInputTicks = 0;
         return;
      }

      if (mc.player.onGround()) {
         this.groundedTicks++;
      } else {
         this.groundedTicks = 0;
      }

      if (this.mode.is("Bounce")) {
         this.tickBounce(mc);
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !mc.player.isAlive() || !this.hasElytra(mc)) {
         return;
      }

      if (this.mode.is("Packet")) {
         this.tickPacket(mc);
      } else if (this.mode.is("Обычный")) {
         this.tickClassic(mc);
      } else if (this.mode.is("Bounce")) {
         this.tickBouncePitch(mc);
      }
   }

   private void tickClassic(Minecraft mc) {
      if (!mc.player.isFallFlying()) {
         return;
      }

      if (this.rotate.get()) {
         RotationStorage.update(new Rotation(mc.player.getYRot(), 0.0F), 180.0F, 180.0F, 180.0F, 180.0F, 3, 1, false);
      }

      mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().y + this.lift.get(), mc.player.getDeltaMovement().z);
   }

   private void tickPacket(Minecraft mc) {
      if (mc.player.onGround()) {
         return;
      }

      this.sendStartFallFlying(mc);
      this.updateSpeed();
      double[] motion = this.horizontalMotion(mc, this.currentSpeed);
      double vertical = -this.glide.get();
      if (mc.player.input != null && mc.player.input.keyPresses.shift()) {
         vertical = -0.5;
      }

      mc.player.setDeltaMovement(motion[0], vertical, motion[1]);

      if (this.antiAfk.get() && Math.abs(motion[0]) < 1.0E-4 && Math.abs(motion[1]) < 1.0E-4) {
         long now = System.currentTimeMillis();
         if (now - this.lastIdleResetMillis > 2500L) {
            double radians = Math.toRadians(mc.player.tickCount % 360);
            mc.player.setDeltaMovement(Math.sin(radians) * 0.03, vertical, Math.cos(radians) * 0.03);
         }
      } else {
         this.lastIdleResetMillis = System.currentTimeMillis();
      }
   }

   private void tickBounce(Minecraft mc) {
      if (mc.player.isFallFlying() && this.groundedTicks > 5) {
         mc.player.stopFallFlying();
         return;
      }

      if (!mc.player.isFallFlying() && this.groundedTicks < 3) {
         mc.player.stopFallFlying();
         this.sendStartFallFlying(mc);
      }

      if (!mc.player.horizontalCollision && MovingUtil.hasPlayerMovement()) {
         mc.player.setSprinting(true);
         if (mc.player.isFallFlying()) {
            mc.player.setShiftKeyDown(false);
         }
      }

      if (this.bouncePacket.get() && this.diagonal.get()) {
         float yaw = mc.player.getYRot();
         float steps = Math.round((yaw + 1.0F) / 45.0F);
         float snapped = steps * 45.0F;
         if (snapped % 90.0F == 0.0F) {
            snapped += 45.0F;
         }

         mc.player.setYRot(snapped);
      }
   }

   private void tickBouncePitch(Minecraft mc) {
      if (!this.pitchLock.get() || !mc.player.isFallFlying()) {
         return;
      }

      float targetPitch = this.autoPitch.get() ? 90.0F : this.pitch.get().floatValue();
      if (this.silentPitch.get()) {
         RotationStorage.updateRaw(new Rotation(mc.player.getYRot(), targetPitch), 360.0F, 360.0F, 360.0F, 360.0F, 2, 6, false);
      } else {
         mc.player.setXRot(targetPitch);
      }
   }

   private void updateSpeed() {
      float target = this.flightSpeed.get().floatValue();
      if (!this.accelerate.get()) {
         this.currentSpeed = target;
         return;
      }

      if (!MovingUtil.hasPlayerMovement()) {
         this.accelerationStartMillis = System.currentTimeMillis();
      }

      double initial = Math.min(this.accelMin.get(), target);
      double duration = Math.max(0.05, this.accelTime.get());
      double progress = Math.min(1.0, (System.currentTimeMillis() - this.accelerationStartMillis) / (duration * 1000.0));
      this.currentSpeed = (float)Math.min(target, initial + (target - initial) * progress);
   }

   /**
    * Подмена движения для Packet-режимов. Вызывается из {@code LocalPlayer.move}.
    */
   public Vec3 modifyMovement(Vec3 original) {
      if (!this.isEnabled()) {
         return original;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.player.onGround() || !this.hasElytra(mc)) {
         return original;
      }

      if (this.mode.is("Packet")) {
         double[] motion = this.horizontalMotion(mc, this.currentSpeed);
         double vertical = -this.glide.get();
         if (mc.player.input != null && mc.player.input.keyPresses.shift()) {
            vertical = -0.5;
         }

         return new Vec3(motion[0], vertical, motion[1]);
      }

      if (this.mode.is("Bounce") && this.bouncePacket.get() && mc.player.isFallFlying()) {
         double[] motion = this.horizontalMotion(mc, this.flightSpeed.get().floatValue());
         double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20.0 * 3.6;
         double vertical = original.y;
         if (speed >= 97.0 && speed < this.maxBoost.get()) {
            vertical = 0.0;
         }

         return new Vec3(motion[0], vertical, motion[1]);
      }

      return original;
   }

   // ================================================================ пакеты

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (this.flushing || !this.isEnabled()) {
         return;
      }

      if (!this.mode.is("Bounce") || !this.bouncePacket.get() || !this.compensate.get()) {
         return;
      }

      if (!(packet instanceof ServerboundMovePlayerPacket) || !this.hasElytra(Minecraft.getInstance())) {
         return;
      }

      this.queuedPackets.add(packet);
      ci.cancel();
   }

   private void flushQueuedPackets() {
      if (this.queuedPackets.isEmpty()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() == null) {
         this.queuedPackets.clear();
         return;
      }

      this.flushing = true;

      try {
         Packet<?> packet;
         while ((packet = this.queuedPackets.poll()) != null) {
            mc.getConnection().send(packet);
         }
      } finally {
         this.flushing = false;
      }
   }

   // ================================================================ утилиты

   private double[] horizontalMotion(Minecraft mc, double speed) {
      if (mc.player == null || mc.player.input == null) {
         return new double[]{0.0, 0.0};
      }

      Vec2 move = mc.player.input.getMoveVector();
      float forward = move.y;
      float strafe = move.x;
      if (forward == 0.0F && strafe == 0.0F) {
         return new double[]{0.0, 0.0};
      }

      float yaw = mc.player.getYRot();
      if (forward != 0.0F) {
         if (strafe > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
         } else if (strafe < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
         }

         strafe = 0.0F;
         forward = forward > 0.0F ? 1.0F : -1.0F;
      }

      double radians = Math.toRadians(yaw);
      double x = forward * speed * -Math.sin(radians) + strafe * speed * Math.cos(radians);
      double z = forward * speed * Math.cos(radians) - strafe * speed * -Math.sin(radians);
      return new double[]{x, z};
   }

   private void sendStartFallFlying(Minecraft mc) {
      if (mc.getConnection() != null && mc.player != null) {
         mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
      }
   }

   private boolean hasElytra(Minecraft mc) {
      if (mc.player == null) {
         return false;
      }

      ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      return chest.is(Items.ELYTRA);
   }
}
