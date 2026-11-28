package dev.voltage.utils.rotate;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class MultipointUtils {
   private static Vec3 rotationPoint = Vec3.ZERO;
   private static Vec3 rotationMotion = Vec3.ZERO;

   public static Vec3 getClosestPoint(Entity entity) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 eyePos = mc.player.getEyePosition();
      AABB box = entity.getBoundingBox();
      double step = 0.1;
      Vec3 bestVec = null;
      double closestDistance = Double.MAX_VALUE;

      for (double x = box.minX; x <= box.maxX; x += step) {
         for (double y = box.minY; y <= box.maxY; y += step) {
            for (double z = box.minZ; z <= box.maxZ; z += step) {
               Vec3 sample = new Vec3(x, y, z);
               double dist = eyePos.distanceTo(sample);
               if (dist < closestDistance) {
                  closestDistance = dist;
                  bestVec = sample;
               }
            }
         }
      }

      return bestVec;
   }

   public static Vec3 getMultipoint(Entity target) {
      float minMotionXZ = 0.005F;
      float maxMotionXZ = 0.015F;
      float minMotionY = 0.0015F;
      float maxMotionY = 0.015F;
      double lengthX = target.getBoundingBox().getXsize();
      double lengthY = target.getBoundingBox().getYsize();
      double lengthZ = target.getBoundingBox().getZsize();
      if (rotationMotion.equals(Vec3.ZERO)) {
         rotationMotion = new Vec3(randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F), randomBest(-0.02F, 0.02F));
      }

      if (rotationPoint.equals(Vec3.ZERO)) {
         rotationPoint = new Vec3(0.0, lengthY * 0.5, 0.0);
      }

      rotationPoint = rotationPoint.add(rotationMotion);
      double safeX = (lengthX - 0.1) / 2.0;
      double safeZ = (lengthZ - 0.1) / 2.0;
      if (rotationPoint.x >= safeX) {
         rotationMotion = new Vec3(-randomBest(minMotionXZ, maxMotionXZ), rotationMotion.y, rotationMotion.z);
      } else if (rotationPoint.x <= -safeX) {
         rotationMotion = new Vec3(randomBest(minMotionXZ, maxMotionXZ), rotationMotion.y, rotationMotion.z);
      }

      if (rotationPoint.y >= lengthY * 0.75) {
         rotationMotion = new Vec3(rotationMotion.x, -randomBest(minMotionY, maxMotionY), rotationMotion.z);
      } else if (rotationPoint.y <= lengthY * 0.3) {
         rotationMotion = new Vec3(rotationMotion.x, randomBest(minMotionY, maxMotionY), rotationMotion.z);
      }

      if (rotationPoint.z >= safeZ) {
         rotationMotion = new Vec3(rotationMotion.x, rotationMotion.y, -randomBest(minMotionXZ, maxMotionXZ));
      } else if (rotationPoint.z <= -safeZ) {
         rotationMotion = new Vec3(rotationMotion.x, rotationMotion.y, randomBest(minMotionXZ, maxMotionXZ));
      }

      rotationPoint = rotationPoint.add(randomBest(-0.05F, 0.05F), 0.0, randomBest(-0.05F, 0.05F));
      return target.position().add(rotationPoint);
   }

   private static float randomBest(float min, float max) {
      return min >= max ? min : (float)(min + ThreadLocalRandom.current().nextDouble() * (max - min));
   }
}
