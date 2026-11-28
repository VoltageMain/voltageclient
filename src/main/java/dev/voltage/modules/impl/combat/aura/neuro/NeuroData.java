package dev.voltage.modules.impl.combat.aura.neuro;

import dev.voltage.Voltage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class NeuroData {
   public static final int FEATURE_COUNT = 13;
   public static final String DEFAULT_NAME = "default";
   private static volatile String activeName;

   private NeuroData() {
   }

   public static String activeName() {
      String current = activeName;
      if (current != null) {
         return current;
      }

      synchronized (NeuroData.class) {
         if (activeName == null) {
            activeName = readActiveName();
         }

         return activeName;
      }
   }

   public static String setActiveName(String raw) {
      String selected = sanitize(raw);
      synchronized (NeuroData.class) {
         try {
            File file = activeNameFile();
            Files.createDirectories(file.toPath().getParent());
            Files.writeString(
               file.toPath(),
               selected,
               StandardCharsets.UTF_8,
               StandardOpenOption.CREATE,
               StandardOpenOption.TRUNCATE_EXISTING,
               StandardOpenOption.WRITE
            );
            activeName = sanitize(Files.readString(file.toPath(), StandardCharsets.UTF_8));
         } catch (IOException e) {
            Voltage.LOGGER.warn("Neuro: не удалось сохранить активный профиль", e);
            activeName = selected;
         }

         return activeName;
      }
   }

   private static String readActiveName() {
      File file = activeNameFile();
      if (!file.isFile()) {
         return DEFAULT_NAME;
      }

      try {
         return sanitize(Files.readString(file.toPath(), StandardCharsets.UTF_8));
      } catch (IOException e) {
         Voltage.LOGGER.warn("Neuro: не удалось прочитать активный профиль", e);
         return DEFAULT_NAME;
      }
   }

   private static File activeNameFile() {
      return new File(dir(), "active.txt");
   }

   public static String sanitize(String raw) {
      if (raw == null) {
         return DEFAULT_NAME;
      }

      String value = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
      return value.isEmpty() ? DEFAULT_NAME : value;
   }

   public static File dir() {
      File directory = new File(Minecraft.getInstance().gameDirectory, "voltage/neuro");
      if (!directory.exists()) {
         directory.mkdirs();
      }

      return directory;
   }

   public static File samplesFile() {
      return samplesFile(activeName());
   }

   public static File modelFile() {
      return modelFile(activeName());
   }

   public static File samplesFile(String name) {
      String safe = sanitize(name);
      return new File(dir(), DEFAULT_NAME.equals(safe) ? "samples.csv" : "samples_" + safe + ".csv");
   }

   public static File modelFile(String name) {
      String safe = sanitize(name);
      return new File(dir(), DEFAULT_NAME.equals(safe) ? "neuro_model.bin" : "neuro_" + safe + ".bin");
   }

   public static Vec3 aimPoint(LivingEntity target) {
      return new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
   }

   public static float yawDiff(LocalPlayer player, float camYaw, LivingEntity target) {
      Vec3 eye = player.getEyePosition();
      Vec3 aim = aimPoint(target);
      double dx = aim.x - eye.x;
      double dz = aim.z - eye.z;
      float yawToTarget = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      return Mth.wrapDegrees(yawToTarget - camYaw);
   }

   public static float pitchDiff(LocalPlayer player, float camPitch, LivingEntity target) {
      Vec3 eye = player.getEyePosition();
      Vec3 aim = aimPoint(target);
      double dx = aim.x - eye.x;
      double dy = aim.y - eye.y;
      double dz = aim.z - eye.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      float pitchToTarget = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      return pitchToTarget - camPitch;
   }
}
