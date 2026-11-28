package dev.voltage.api.storages;

import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public class RotationStorage {
   public static RotationStorage instance = new RotationStorage();
   private RotationStorage.RotationTask currentTask = RotationStorage.RotationTask.IDLE;
   private float currentYawSpeed;
   private float currentPitchSpeed;
   private float currentYawReturnSpeed;
   private float currentPitchReturnSpeed;
   private int currentPriority;
   private int currentTimeout;
   private int idleTicks;
   private Rotation targetRotation;
   private float serverYaw;
   private float serverPitch;
   private boolean clientRotation = false;

   public RotationStorage() {
      instance = this;
   }

   public RotationStorage.RotationTask currentTask() {
      return this.currentTask;
   }

   public void currentTask(RotationStorage.RotationTask currentTask) {
      this.currentTask = currentTask;
   }

   public int currentTimeout() {
      return this.currentTimeout;
   }

   public int currentPriority() {
      return this.currentPriority;
   }

   public int idleTicks() {
      return this.idleTicks;
   }

   public Rotation targetRotation() {
      return this.targetRotation;
   }

   public void targetRotation(Rotation targetRotation) {
      this.targetRotation = targetRotation;
   }

   public float currentYawReturnSpeed() {
      return this.currentYawReturnSpeed;
   }

   public float currentPitchReturnSpeed() {
      return this.currentPitchReturnSpeed;
   }

   public float serverYaw() {
      return this.serverYaw;
   }

   public float serverPitch() {
      return this.serverPitch;
   }

   public boolean clientRotation() {
      return this.clientRotation;
   }

   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.currentTask == RotationStorage.RotationTask.IDLE) {
         this.serverYaw = mc.player.getYRot();
         this.serverPitch = mc.player.getXRot();
      }

      if (this.currentTask == RotationStorage.RotationTask.AIM && this.idleTicks > this.currentTimeout) {
         this.currentTask = RotationStorage.RotationTask.RESET;
      }

      if (this.currentTask == RotationStorage.RotationTask.RESET) {
         this.resetRotation();
      }

      this.idleTicks++;
   }

   private void resetRotation() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         this.stopRotation();
      } else {
         Rotation targetRot = new Rotation(mc.player.getYRot(), mc.player.getXRot());
         float yawSpeed = this.currentYawReturnSpeed > 0.0F ? this.currentYawReturnSpeed : 28.0F;
         float pitchSpeed = this.currentPitchReturnSpeed > 0.0F ? this.currentPitchReturnSpeed : 22.0F;
         if (this.updateRotation(targetRot, yawSpeed, pitchSpeed)) {
            this.stopRotation();
         }
      }
   }

   public void startSmoothReset(float yawReturnSpeed, float pitchReturnSpeed) {
      if (this.currentTask != RotationStorage.RotationTask.IDLE) {
         this.currentYawReturnSpeed = yawReturnSpeed;
         this.currentPitchReturnSpeed = pitchReturnSpeed;
         this.currentTask = RotationStorage.RotationTask.RESET;
         this.currentPriority = 0;
         this.idleTicks = 0;
      }
   }

   public static void update(
      Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed, float pitchReturnSpeed, int timeout, int priority, boolean clientRotation
   ) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         RotationStorage storage = instance;
         if (storage.currentPriority <= priority) {
            if (storage.currentTask == RotationStorage.RotationTask.IDLE && !clientRotation) {
               FreeLookStorage.setActive(true);
            }

            storage.clientRotation = clientRotation;
            storage.currentYawSpeed = yawSpeed;
            storage.currentPitchSpeed = pitchSpeed;
            storage.currentYawReturnSpeed = yawReturnSpeed;
            storage.currentPitchReturnSpeed = pitchReturnSpeed;
            storage.currentTimeout = timeout;
            storage.currentPriority = priority;
            storage.currentTask = RotationStorage.RotationTask.AIM;
            storage.targetRotation = target;
            storage.updateRotation(target, yawSpeed, pitchSpeed);
         }
      }
   }

   public static void updateRaw(
      Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed, float pitchReturnSpeed, int timeout, int priority, boolean clientRotation
   ) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         RotationStorage storage = instance;
         if (storage.currentPriority <= priority) {
            if (!clientRotation) {
               FreeLookStorage.setActive(true);
            }

            storage.clientRotation = clientRotation;
            storage.currentYawSpeed = yawSpeed;
            storage.currentPitchSpeed = pitchSpeed;
            storage.currentYawReturnSpeed = yawReturnSpeed;
            storage.currentPitchReturnSpeed = pitchReturnSpeed;
            storage.currentTimeout = timeout;
            storage.currentPriority = priority;
            storage.currentTask = RotationStorage.RotationTask.AIM;
            storage.targetRotation = target;
            storage.updateRotationRaw(target, yawSpeed, pitchSpeed);
         }
      }
   }

   private boolean updateRotationRaw(Rotation targetRotation, float yawSpeed, float pitchSpeed) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      float currentYaw = this.clientRotation ? mc.player.getYRot() : this.serverYaw;
      float currentPitch = this.clientRotation ? mc.player.getXRot() : this.serverPitch;
      float targetYaw = normalizeYawTo(currentYaw, targetRotation.getYaw());
      float yawStep = Mth.clamp(targetYaw - currentYaw, -yawSpeed, yawSpeed);
      float pitchStep = Mth.clamp(targetRotation.getPitch() - currentPitch, -pitchSpeed, pitchSpeed);
      yawStep = GCDUtil.quantize(yawStep);
      pitchStep = GCDUtil.quantize(pitchStep);
      float nextYaw = currentYaw + yawStep;
      float nextPitch = Mth.clamp(currentPitch + pitchStep, -90.0F, 90.0F);
      if (this.clientRotation) {
         mc.player.setYRot(nextYaw);
         mc.player.setXRot(nextPitch);
      }

      this.serverYaw = nextYaw;
      this.serverPitch = nextPitch;
      this.idleTicks = 0;
      float diff = Math.abs(Mth.wrapDegrees(targetRotation.getYaw() - this.serverYaw)) + Math.abs(targetRotation.getPitch() - this.serverPitch);
      return diff < 1.0F;
   }

   public static void update(Rotation targetRotation, float turnSpeed, float returnSpeed, int timeout, int priority) {
      update(targetRotation, turnSpeed, turnSpeed, returnSpeed, returnSpeed, timeout, priority, false);
   }

   public static void update(Rotation targetRotation, float yawSpeed, float pitchSpeed, float returnSpeed, int timeout, int priority) {
      update(targetRotation, yawSpeed, pitchSpeed, returnSpeed, returnSpeed, timeout, priority, false);
   }

   private boolean updateRotation(Rotation targetRotation, float yawSpeed, float pitchSpeed) {
      return this.updateRotation(targetRotation, yawSpeed, pitchSpeed, true);
   }

   private boolean updateRotation(Rotation targetRotation, float yawSpeed, float pitchSpeed, boolean quantize) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      float currentYaw = this.clientRotation ? mc.player.getYRot() : this.serverYaw;
      float currentPitch = this.clientRotation ? mc.player.getXRot() : this.serverPitch;
      float targetYaw = normalizeYawTo(currentYaw, targetRotation.getYaw());
      float yawDelta = targetYaw - currentYaw;
      float pitchDelta = targetRotation.getPitch() - currentPitch;
      // Минимальный шаг не должен превышать остаток дистанции, иначе вечный овершут
      // вокруг цели (микродёрганье взгляда). Внутри 1.5° доходим точно до цели.
      float clampedYaw = Math.min(Math.abs(yawDelta), Math.max(1.5F, Math.abs(yawDelta) * 0.38F));
      float clampedPitch = Math.min(Math.abs(pitchDelta), Math.max(1.5F, Math.abs(pitchDelta) * 0.38F));
      clampedYaw = Math.min(clampedYaw, yawSpeed);
      clampedPitch = Math.min(clampedPitch, pitchSpeed);
      float yawStep = Mth.clamp(yawDelta, -clampedYaw, clampedYaw);
      float pitchStep = Mth.clamp(pitchDelta, -clampedPitch, clampedPitch);
      if (quantize) {
         yawStep = GCDUtil.getFixedRotation(yawStep);
         pitchStep = GCDUtil.getFixedRotation(pitchStep);
      }

      float nextYaw = currentYaw + yawStep;
      float nextPitch = Mth.clamp(currentPitch + pitchStep, -90.0F, 90.0F);
      if (this.clientRotation) {
         mc.player.setYRot(nextYaw);
         mc.player.setXRot(nextPitch);
         this.serverYaw = nextYaw;
         this.serverPitch = nextPitch;
      } else {
         this.serverYaw = nextYaw;
         this.serverPitch = nextPitch;
      }

      this.idleTicks = 0;
      float diff = Math.abs(Mth.wrapDegrees(targetRotation.getYaw() - this.serverYaw)) + Math.abs(targetRotation.getPitch() - this.serverPitch);
      return diff < 1.0F;
   }

   public void stopRotation() {
      this.currentTask = RotationStorage.RotationTask.IDLE;
      this.currentPriority = 0;
      FreeLookStorage.setActive(false);
   }

   public boolean isRotating() {
      return this.currentTask != RotationStorage.RotationTask.IDLE;
   }

   public boolean isTargetRotationReached() {
      if (this.currentTask == RotationStorage.RotationTask.AIM && this.targetRotation != null) {
         float tolerance = Math.max(GCDUtil.getGCDValue() * 1.5F, 0.1F);
         return Math.abs(Mth.wrapDegrees(this.targetRotation.getYaw() - this.serverYaw)) <= tolerance
            && Math.abs(this.targetRotation.getPitch() - this.serverPitch) <= tolerance;
      } else {
         return false;
      }
   }

   public static float normalizeYawTo(float baseYaw, float yaw) {
      float cleanBase = Float.isFinite(baseYaw) ? baseYaw : 0.0F;
      float cleanYaw = Float.isFinite(yaw) ? yaw : cleanBase;
      float result = cleanBase + Mth.wrapDegrees(cleanYaw - cleanBase);
      return result == -0.0F ? 0.0F : result;
   }

   public enum RotationTask {
      AIM,
      RESET,
      IDLE;
   }
}
