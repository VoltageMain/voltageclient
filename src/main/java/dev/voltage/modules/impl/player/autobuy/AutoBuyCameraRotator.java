package dev.voltage.modules.impl.player.autobuy;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class AutoBuyCameraRotator {
   private static final Random RANDOM = new Random();
   private AutoBuyCameraRotator.Phase phase = AutoBuyCameraRotator.Phase.ROTATING;
   private long phaseTimer = 0L;
   private long rotationDuration = 2000L;
   private long pauseDuration = 2000L;
   private float startYaw = 0.0F;
   private float startPitch = 0.0F;
   private float targetYaw = 0.0F;
   private float targetPitch = 0.0F;

   public void reset() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         this.startYaw = mc.player.getYRot();
         this.startPitch = mc.player.getXRot();
         this.targetYaw = this.startYaw;
         this.targetPitch = this.startPitch;
      }

      this.phase = AutoBuyCameraRotator.Phase.PAUSED;
      this.phaseTimer = System.currentTimeMillis() + 1000L;
   }

   public void tick(boolean enabled, double pauseSeconds) {
      if (enabled) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            long now = System.currentTimeMillis();
            this.pauseDuration = Math.max(500L, Math.round(pauseSeconds * 1000.0));
            switch (this.phase) {
               case ROTATING:
                  long elapsed = now - (this.phaseTimer - this.rotationDuration);
                  if (elapsed >= this.rotationDuration) {
                     mc.player.setYRot(this.targetYaw);
                     mc.player.setXRot(this.targetPitch);
                     mc.player.yRotO = this.targetYaw;
                     mc.player.xRotO = this.targetPitch;
                     this.phase = AutoBuyCameraRotator.Phase.PAUSED;
                     this.phaseTimer = now + this.pauseDuration;
                  } else {
                     float progress = (float)elapsed / (float)this.rotationDuration;
                     float smooth = this.smoothStep(progress);
                     float currentYaw = this.startYaw + (this.targetYaw - this.startYaw) * smooth;
                     float currentPitch = this.startPitch + (this.targetPitch - this.startPitch) * smooth;
                     mc.player.setYRot(currentYaw);
                     mc.player.setXRot(currentPitch);
                     mc.player.yRotO = currentYaw;
                     mc.player.xRotO = currentPitch;
                  }
                  break;
               case PAUSED:
                  if (now >= this.phaseTimer) {
                     this.startNewRotation(mc);
                  }
            }
         }
      }
   }

   private void startNewRotation(Minecraft mc) {
      this.startYaw = mc.player.getYRot();
      this.startPitch = mc.player.getXRot();
      float deltaYaw = RANDOM.nextFloat() * 70.0F - 35.0F;
      float deltaPitch = RANDOM.nextFloat() * 20.0F - 10.0F;
      this.targetYaw = this.startYaw + deltaYaw;
      this.targetPitch = Mth.clamp(this.startPitch + deltaPitch, -35.0F, 45.0F);
      this.rotationDuration = 1400L + RANDOM.nextInt(900);
      this.phase = AutoBuyCameraRotator.Phase.ROTATING;
      this.phaseTimer = System.currentTimeMillis() + this.rotationDuration;
   }

   private float smoothStep(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return t * t * (3.0F - 2.0F * t);
   }

   public AutoBuyCameraRotator.Phase getPhase() {
      return this.phase;
   }

   public enum Phase {
      ROTATING,
      PAUSED;
   }
}
