package dev.voltage.utils.rotate;

import dev.voltage.utils.math.GCDUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class RotationUtils {
   public static HitResult rayTrace(double dst, float yaw, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 vec3d = mc.player.getEyePosition(1.0F);
      Vec3 vec3d2 = getRotationVector(pitch, yaw);
      Vec3 vec3d3 = vec3d.add(vec3d2.x * dst, vec3d2.y * dst, vec3d2.z * dst);
      return mc.level.clip(new ClipContext(vec3d, vec3d3, Block.OUTLINE, Fluid.NONE, mc.player));
   }

   public static Vec3 getBestVector(Entity entity) {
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

   public static Rotation fromVec3d(Vec3 vector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return new Rotation(
            (float)Mth.wrapDegrees(Math.toDegrees(Math.atan2(vector.z, vector.x)) - 90.0),
            (float)Mth.wrapDegrees(Math.toDegrees(-Math.atan2(vector.y, Math.hypot(vector.x, vector.z))))
         );
      }

      double deltaX = vector.x - mc.player.getX();
      double deltaY = vector.y - mc.player.getEyeY();
      double deltaZ = vector.z - mc.player.getZ();
      double distance = Math.hypot(deltaX, deltaZ);
      float yaw = distance < 0.15 ? mc.player.getYRot() : (float)Mth.wrapDegrees(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)Mth.wrapDegrees(Math.toDegrees(-Math.atan2(deltaY, distance)));
      return new Rotation(yaw, pitch);
   }

   @NotNull
   public static Vec3 getRotationVector(float yaw, float pitch) {
      float f = pitch * (float) (Math.PI / 180.0);
      float g = -yaw * (float) (Math.PI / 180.0);
      float cosYaw = Mth.cos(g);
      float sinYaw = Mth.sin(g);
      float cosPitch = Mth.cos(f);
      float sinPitch = Mth.sin(f);
      return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
   }

   public static Vec2 getRotations(Entity entity) {
      return getRotations(entity.getX(), entity.getY(), entity.getZ());
   }

   public static Vec2 getRotations(Vec3 vec3d) {
      return getRotations(vec3d.x, vec3d.y, vec3d.z);
   }

   public static Vec2 getRotations(double x, double y, double z) {
      Minecraft mc = Minecraft.getInstance();
      double deltaX = x - mc.player.getX();
      double deltaY = y - mc.player.getEyeY();
      double deltaZ = z - mc.player.getZ();
      double distance = Mth.sqrt((float)(deltaX * deltaX + deltaZ * deltaZ));
      float yaw = (float)(Mth.atan2(deltaZ, deltaX) * (180.0 / Math.PI) - 90.0);
      float pitch = (float)(-Mth.atan2(deltaY, distance) * (180.0 / Math.PI));
      return new Vec2(yaw, pitch);
   }

   public static float[] getRotations(Direction direction) {
      Minecraft mc = Minecraft.getInstance();

      return switch (direction) {
         case DOWN -> new float[]{mc.player.getYRot(), 90.0F};
         case UP -> new float[]{mc.player.getYRot(), -90.0F};
         case NORTH -> new float[]{180.0F, mc.player.getXRot()};
         case SOUTH -> new float[]{0.0F, mc.player.getXRot()};
         case WEST -> new float[]{90.0F, mc.player.getXRot()};
         case EAST -> new float[]{-90.0F, mc.player.getXRot()};
         default -> throw new MatchException(null, null);
      };
   }

   public static float[] correctRotation(float[] rotations) {
      float gcd = GCDUtil.getGCDValue();
      if (Float.isFinite(gcd) && !(gcd <= 0.0F)) {
         rotations[0] -= rotations[0] % gcd;
         rotations[1] -= rotations[1] % gcd;
         return new float[]{rotations[0], rotations[1]};
      } else {
         return rotations;
      }
   }

   public static float getFixRotate(float rot) {
      return getDeltaMouse(rot) * GCDUtil.getGCDValue();
   }

   public static float getDeltaMouse(float delta) {
      return GCDUtil.getDeltaMouse(delta);
   }
}
