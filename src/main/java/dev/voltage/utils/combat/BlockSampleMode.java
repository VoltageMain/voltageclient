package dev.voltage.utils.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio BlockSampleMode: набор точек блока/грани для проверки видимости.
 */
public enum BlockSampleMode {
   FAST(new Vec3(0.5, 0.5, 0.5)),
   X2(new Vec3(0.5, 0.05, 0.5), new Vec3(0.5, 1.0, 0.5)),
   X4(
      new Vec3(0.05, 0.05, 0.05),
      new Vec3(0.05, 0.05, 0.95),
      new Vec3(0.95, 0.05, 0.05),
      new Vec3(0.95, 0.05, 0.95)
   ),
   X8(
      new Vec3(0.05, 0.05, 0.05),
      new Vec3(0.05, 0.05, 0.95),
      new Vec3(0.05, 0.95, 0.05),
      new Vec3(0.05, 0.95, 0.95),
      new Vec3(0.95, 0.05, 0.05),
      new Vec3(0.95, 0.05, 0.95),
      new Vec3(0.95, 0.95, 0.05),
      new Vec3(0.95, 0.95, 0.95)
   );

   private final List<Vec3> offsets;

   BlockSampleMode(Vec3... offsets) {
      this.offsets = List.of(offsets);
   }

   public List<Vec3> getOffsets() {
      return this.offsets;
   }

   public List<Vec3> sampleBlock(BlockPos position) {
      List<Vec3> samples = new ArrayList<>(this.offsets.size());
      Vec3 origin = Vec3.atLowerCornerOf(position);

      for (Vec3 offset : this.offsets) {
         Vec3 point = offset.add(origin);
         if (this == X4 && Minecraft.getInstance().player != null && Minecraft.getInstance().player.getY() > position.getY() + 1) {
            point = point.add(0.0, 0.9, 0.0);
         }

         samples.add(point);
      }

      return samples;
   }

   private boolean isOppositeFaceCoordinate(int step, int roundedCoordinate) {
      return step == 1 && roundedCoordinate == 0 || step == -1 && roundedCoordinate == 1;
   }

   public List<Vec3> sampleFace(BlockPos position, Direction face) {
      List<Vec3> samples = new ArrayList<>();
      Vec3 origin = Vec3.atLowerCornerOf(position);

      for (Vec3 offset : this.offsets) {
         if (this.isOppositeFaceCoordinate(face.getStepX(), (int)Math.round(offset.x))
            || this.isOppositeFaceCoordinate(face.getStepY(), (int)Math.round(offset.y))
            || this.isOppositeFaceCoordinate(face.getStepZ(), (int)Math.round(offset.z))) {
            continue;
         }

         samples.add(offset.add(origin));
      }

      return samples;
   }
}
