package dev.voltage.utils.rotate;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;

public class Rotation {
   private float yaw;
   private float pitch;

   public Rotation() {
      this.yaw = 0.0F;
      this.pitch = 0.0F;
   }

   public Rotation(float yaw, float pitch) {
      this.yaw = yaw;
      this.pitch = Mth.clamp(pitch, -90.0F, 90.0F);
   }

   public Rotation(Entity entity) {
      this.yaw = entity.getYRot();
      this.pitch = entity.getXRot();
   }

   public float getYaw() {
      return this.yaw;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setPitch(float pitch) {
      this.pitch = Mth.clamp(pitch, -90.0F, 90.0F);
   }

   public float getDelta(Rotation target) {
      float yawDelta = Mth.wrapDegrees(target.getYaw() - this.yaw);
      float pitchDelta = target.getPitch() - this.pitch;
      return (float)Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta));
   }

   public double getDeltaDouble(Rotation target) {
      double yawDelta = Mth.wrapDegrees(target.getYaw() - this.yaw);
      double pitchDelta = Mth.wrapDegrees(target.getPitch() - this.pitch);
      return Math.hypot(yawDelta, pitchDelta);
   }

   public static Vector2f camera() {
      return new Vector2f(cameraYaw(), cameraPitch());
   }

   public static float cameraYaw() {
      Minecraft mc = Minecraft.getInstance();
      boolean thirdPerson = mc.options != null && !mc.options.getCameraType().isFirstPerson();
      return Mth.wrapDegrees(mc.gameRenderer.mainCamera().yRot() + (thirdPerson ? 180 : 0));
   }

   public static float cameraPitch() {
      Minecraft mc = Minecraft.getInstance();
      boolean thirdPerson = mc.options != null && !mc.options.getCameraType().isFirstPerson();
      return (thirdPerson ? -1 : 1) * mc.gameRenderer.mainCamera().xRot();
   }

   public static Rotation from(Player player, Entity target) {
      Vec3 playerPos = player.getEyePosition(0.0F);
      Vec3 targetPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
      double dx = targetPos.x - playerPos.x;
      double dy = targetPos.y - playerPos.y;
      double dz = targetPos.z - playerPos.z;
      double distanceXZ = Math.sqrt(dx * dx + dz * dz);
      float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(dy, distanceXZ)));
      return new Rotation(yaw, pitch);
   }

   public final Vec3 toVector() {
      float f = this.pitch * (float) (Math.PI / 180.0);
      float g = -this.yaw * (float) (Math.PI / 180.0);
      float h = Mth.cos(g);
      float i = Mth.sin(g);
      float j = Mth.cos(f);
      float k = Mth.sin(f);
      return new Vec3(i * j, -k, h * j);
   }
}
