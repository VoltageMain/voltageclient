package dev.voltage.utils.combat;

import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class RayTraceUtil {
   public static HitResult rayTrace(double rayTraceDistance, float yaw, float pitch, Entity entity) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 startVec = mc.player.getEyePosition();
      Vec3 directionVec = getVectorForRotation(pitch, yaw);
      Vec3 endVec = startVec.add(directionVec.x * rayTraceDistance, directionVec.y * rayTraceDistance, directionVec.z * rayTraceDistance);
      return mc.level.clip(new ClipContext(startVec, endVec, Block.OUTLINE, Fluid.NONE, entity));
   }

   public static BlockHitResult raycast(Vec3 start, Vec3 end, Block shapeType) {
      return raycast(start, end, shapeType, Minecraft.getInstance().player);
   }

   public static BlockHitResult raycast(Vec3 start, Vec3 end, Block shapeType, Entity entity) {
      Minecraft mc = Minecraft.getInstance();
      return mc.level.clip(new ClipContext(start, end, shapeType, Fluid.NONE, entity));
   }

   public static boolean rayTrace(Vec3 clientVec, double range, AABB box) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 cameraVec = Objects.requireNonNull(mc.player).getEyePosition();
      return box.contains(cameraVec) || box.clip(cameraVec, cameraVec.add(clientVec.scale(range))).isPresent();
   }

   public static boolean isViewEntity(LivingEntity target, float yaw, float pitch, float distance, boolean ignoreWalls) {
      Minecraft mc = Minecraft.getInstance();
      Entity entity = mc.getCameraEntity();
      if (entity != null && mc.level != null) {
         double reachDistanceSquared = distance * distance;
         Vec3 startVec = entity.getEyePosition();
         Vector3f directionVec = calculateViewVector(yaw, pitch);
         directionVec.mul(distance, distance, distance);
         Vec3 endVec = startVec.add(directionVec.x, directionVec.y, directionVec.z);
         AABB aabb = target.getBoundingBox();
         EntityHitResult result = ProjectileUtil.getEntityHitResult(
            entity, startVec, endVec, aabb, entityIn -> !entityIn.isSpectator() && entityIn.isAlive() && entityIn == target, reachDistanceSquared
         );
         return result != null;
      } else {
         return false;
      }
   }

   public static Vector3f calculateViewVector(float yaw, float pitch) {
      float pitchRad = pitch * (float) (Math.PI / 180.0);
      float yawRad = -yaw * (float) (Math.PI / 180.0);
      float cosYaw = Mth.cos(yawRad);
      float sinYaw = Mth.sin(yawRad);
      float cosPitch = Mth.cos(pitchRad);
      float sinPitch = Mth.sin(pitchRad);
      return new Vector3f(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
   }

   public static Vec3 getVectorForRotation(float pitch, float yaw) {
      float yawRadians = -yaw * (float) (Math.PI / 180.0) - (float) Math.PI;
      float pitchRadians = -pitch * (float) (Math.PI / 180.0);
      float cosYaw = Mth.cos(yawRadians);
      float sinYaw = Mth.sin(yawRadians);
      float cosPitch = -Mth.cos(pitchRadians);
      float sinPitch = Mth.sin(pitchRadians);
      return new Vec3(sinYaw * cosPitch, sinPitch, cosYaw * cosPitch);
   }

   public static boolean rayTraceSingleEntity(float yaw, float pitch, double distance, Entity entity) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 eyeVec = mc.player.getEyePosition();
      Vec3 lookVec = getVectorForRotation(pitch, yaw);
      Vec3 extendedVec = eyeVec.add(lookVec.scale(distance));
      AABB AABB = entity.getBoundingBox();
      return AABB.contains(eyeVec) || AABB.clip(eyeVec, extendedVec).isPresent();
   }
}
