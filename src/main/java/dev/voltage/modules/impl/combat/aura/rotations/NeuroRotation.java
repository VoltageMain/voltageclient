package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.aura.neuro.NeuroAlgorithm;
import dev.voltage.modules.impl.combat.aura.neuro.NeuroFeatures;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class NeuroRotation extends RotateModel {
   private final NeuroFeatures features = new NeuroFeatures();
   private int lastTargetId = -1;
   private float lastYawStep;
   private float lastPitchStep;

   @Override
   public void onEnable() {
      super.onEnable();
      this.resetState();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.resetState();
   }

   @Override
   public Rotation update(Rotation current, LivingEntity target) {
      if (this.mc.player == null || target == null) {
         this.resetState();
         return current != null ? current : new Rotation();
      }

      if (target.getId() != this.lastTargetId) {
         this.features.reset();
         this.lastTargetId = target.getId();
         this.lastYawStep = 0.0F;
         this.lastPitchStep = 0.0F;
      }

      float baseYaw = current != null ? current.getYaw() : this.mc.player.getYRot();
      float basePitch = current != null ? current.getPitch() : this.mc.player.getXRot();
      float[] values = this.features.compute(this.mc.player, baseYaw, basePitch, target);
      float errorYaw = values[0];
      float errorPitch = values[1];
      NeuroAlgorithm.Prediction prediction = NeuroAlgorithm.INSTANCE.predict(values);
      double yawStep;
      double pitchStep;
      if (prediction != null && prediction.confidence() > 0.03F) {
         double blend = Mth.clamp(prediction.confidence() * 1.4F, 0.25F, 0.9F);
         yawStep = prediction.dYaw() * blend + errorYaw * 0.42 * (1.0 - blend);
         pitchStep = prediction.dPitch() * blend + errorPitch * 0.42 * (1.0 - blend);
      } else {
         yawStep = errorYaw * 0.42;
         pitchStep = errorPitch * 0.42;
      }

      yawStep = this.clampToError(yawStep, errorYaw);
      pitchStep = this.clampToError(pitchStep, errorPitch);
      yawStep = Mth.clamp(yawStep, this.lastYawStep - 20.0, this.lastYawStep + 20.0);
      pitchStep = Mth.clamp(pitchStep, this.lastPitchStep - 16.0, this.lastPitchStep + 16.0);
      yawStep = Mth.clamp(yawStep, -28.0, 28.0);
      pitchStep = Mth.clamp(pitchStep, -22.0, 22.0);
      yawStep = this.quantize(yawStep, errorYaw);
      pitchStep = this.quantize(pitchStep, errorPitch);
      this.lastYawStep = (float)yawStep;
      this.lastPitchStep = (float)pitchStep;
      return new Rotation(
         baseYaw + (float)yawStep,
         Mth.clamp(basePitch + (float)pitchStep, -89.0F, 89.0F)
      );
   }

   private double clampToError(double step, double error) {
      if (error >= 0.0) {
         return Mth.clamp(step, 0.0, error);
      }

      return Mth.clamp(step, error, 0.0);
   }

   private double quantize(double step, double error) {
      if (Math.abs(step) < 1.0E-5) {
         return 0.0;
      }

      float quantized = GCDUtil.quantize((float)step);
      if (Math.abs(quantized) < 1.0E-5) {
         float gcd = GCDUtil.getGCDValue();
         if (gcd > 0.0F) {
            return Math.copySign(Math.min(gcd, Math.abs(error)), step);
         }
      }

      return Math.copySign(Math.min(Math.abs(quantized), Math.abs(error)), quantized);
   }

   private void resetState() {
      this.features.reset();
      this.lastTargetId = -1;
      this.lastYawStep = 0.0F;
      this.lastPitchStep = 0.0F;
   }
}
