package dev.voltage.modules.impl.combat.aura.neuro;

import dev.voltage.Voltage;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

public final class NeuroRecorder {
   public static final NeuroRecorder INSTANCE = new NeuroRecorder();
   private static final double TARGET_RANGE = 7.0;
   private static final float MAX_ANGULAR = 60.0F;
   private static final int FLUSH_EVERY = 40;

   private boolean recording;
   private BufferedWriter writer;
   private long sessionSamples;
   private long totalSamplesEstimate;
   private boolean hasPrev;
   private int prevTargetId = -1;
   private float prevYaw;
   private float prevPitch;
   private float[] prevFeatures;
   private final NeuroFeatures featureCtx = new NeuroFeatures();
   private int sinceFlush;

   private NeuroRecorder() {
   }

   public boolean isRecording() {
      return this.recording;
   }

   public long sessionSamples() {
      return this.sessionSamples;
   }

   public long totalSamples() {
      return this.totalSamplesEstimate;
   }

   public synchronized boolean start() {
      if (this.recording) {
         return false;
      }

      File file = NeuroData.samplesFile();
      boolean fresh = !file.exists() || file.length() == 0L;
      try {
         this.writer = new BufferedWriter(new FileWriter(file, true));
         if (fresh) {
            this.writer.write("yawDiff,pitchDiff,dist,horizDist,heightDelta,fwdVel,strafeVel,yawErrRate,pitchErrRate,camYawSpeed,camPitchSpeed,velY,onGround,dYaw,dPitch");
            this.writer.newLine();
         }
      } catch (IOException e) {
         Voltage.LOGGER.error("Neuro: не удалось открыть файл сэмплов", e);
         this.writer = null;
         return false;
      }

      this.recording = true;
      this.hasPrev = false;
      this.prevTargetId = -1;
      this.featureCtx.reset();
      this.sessionSamples = 0L;
      this.sinceFlush = 0;
      this.totalSamplesEstimate = countExistingSamples(file);
      return true;
   }

   public synchronized long stop() {
      this.recording = false;
      this.hasPrev = false;
      long done = this.sessionSamples;
      if (this.writer != null) {
         try {
            this.writer.flush();
            this.writer.close();
         } catch (IOException e) {
            Voltage.LOGGER.error("Neuro: ошибка закрытия файла сэмплов", e);
         }

         this.writer = null;
      }

      return done;
   }

   public synchronized void tick() {
      if (!this.recording) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null) {
         this.hasPrev = false;
         this.featureCtx.reset();
         return;
      }

      LivingEntity target = this.pickTarget(mc, player);
      if (target == null) {
         this.hasPrev = false;
         this.featureCtx.reset();
         return;
      }

      float currentYaw = player.getYRot();
      float currentPitch = player.getXRot();
      if (!this.hasPrev || this.prevTargetId != target.getId()) {
         this.featureCtx.reset();
         this.prevFeatures = this.featureCtx.compute(player, currentYaw, currentPitch, target);
         this.prevYaw = currentYaw;
         this.prevPitch = currentPitch;
         this.prevTargetId = target.getId();
         this.hasPrev = true;
         return;
      }

      float dYaw = Mth.wrapDegrees(currentYaw - this.prevYaw);
      float dPitch = currentPitch - this.prevPitch;
      if (this.prevFeatures != null) {
         this.writeSample(this.prevFeatures, dYaw, dPitch);
      }

      this.prevFeatures = this.featureCtx.compute(player, currentYaw, currentPitch, target);
      this.prevYaw = currentYaw;
      this.prevPitch = currentPitch;
   }

   private void writeSample(float[] features, float dYaw, float dPitch) {
      if (this.writer == null) {
         return;
      }

      try {
         StringBuilder builder = new StringBuilder(96);
         for (float value : features) {
            builder.append(format(value)).append(',');
         }

         builder.append(format(dYaw)).append(',').append(format(dPitch));
         this.writer.write(builder.toString());
         this.writer.newLine();
         this.sessionSamples++;
         this.totalSamplesEstimate++;
         if (++this.sinceFlush >= FLUSH_EVERY) {
            this.writer.flush();
            this.sinceFlush = 0;
         }
      } catch (IOException e) {
         Voltage.LOGGER.error("Neuro: ошибка записи сэмпла", e);
      }
   }

   private static String format(float value) {
      return String.format(Locale.ROOT, "%.5f", value);
   }

   private LivingEntity pickTarget(Minecraft mc, LocalPlayer player) {
      AABB search = player.getBoundingBox().inflate(TARGET_RANGE);
      LivingEntity best = null;
      float bestAngular = MAX_ANGULAR;
      float camYaw = player.getYRot();
      float camPitch = player.getXRot();
      for (LivingEntity entity : mc.level.getEntitiesOfClass(LivingEntity.class, search, e -> e != player && e.isAlive() && !e.isSpectator())) {
         float yaw = NeuroData.yawDiff(player, camYaw, entity);
         float pitch = NeuroData.pitchDiff(player, camPitch, entity);
         float angular = (float)Math.sqrt(yaw * yaw + pitch * pitch);
         if (angular < bestAngular) {
            bestAngular = angular;
            best = entity;
         }
      }

      return best;
   }

   private static long countExistingSamples(File file) {
      if (!file.exists()) {
         return 0L;
      }

      long lines = 0L;
      try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
         while (reader.readLine() != null) {
            lines++;
         }
      } catch (IOException ignored) {
         return 0L;
      }

      return Math.max(0L, lines - 1L);
   }
}
