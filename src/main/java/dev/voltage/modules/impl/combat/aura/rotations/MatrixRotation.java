package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Matrix — порт MatrixRotation из эталонного клиента: ограничивает шаг
 * поворота по йау/питчу, чтобы античит Matrix принимал ротацию при ударе
 * на 5-6 блоках.
 */
public final class MatrixRotation extends RotateModel {
   @Override
   public Rotation update(Rotation current, LivingEntity target) {
      if (this.mc.player == null || target == null) {
         return current;
      }

      Vec3 eye = this.mc.player.getEyePosition();
      AABB box = target.getBoundingBox();
      Vec3 point = new Vec3(
         Mth.clamp(eye.x, box.minX, box.maxX),
         Mth.clamp(eye.y, box.minY, box.maxY),
         Mth.clamp(eye.z, box.minZ, box.maxZ)
      );
      Rotation aim = this.calcAim(point);

      float yawDelta = Mth.wrapDegrees(aim.getYaw() - current.getYaw());
      float pitchDelta = aim.getPitch() - current.getPitch();
      float length = (float) Math.hypot(yawDelta, pitchDelta);

      float yawLimit = (float) Math.min(Math.abs(yawDelta), 74.0 + this.random.nextDouble());
      float pitchLimit = Math.min(Math.abs(pitchDelta), 32.334F);
      float yawStep = Math.min(length, Math.abs(pitchDelta) >= pitchLimit ? 44.5F : 25.5F);
      float pitchStep = Math.min(length, Math.abs(yawDelta) >= yawLimit ? 44.5F : 25.5F);

      float yaw = current.getYaw() + Mth.clamp(yawDelta, -yawStep, yawStep);
      float pitch = current.getPitch() + Mth.clamp(pitchDelta, -pitchStep, pitchStep);
      return new Rotation(yaw, pitch);
   }
}
