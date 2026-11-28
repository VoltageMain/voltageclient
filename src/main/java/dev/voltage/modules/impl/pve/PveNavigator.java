package dev.voltage.modules.impl.pve;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.player.PathFinder;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class PveNavigator {
   private final Minecraft mc = Minecraft.getInstance();
   private List<BlockPos> path;
   private int index;
   private BlockPos goal;
   private int repath;
   private int stuck;
    private Vec3 lastPos;
    private boolean jump;
    private float yawSpeed = 180.0F;
    private float pitchSpeed = 180.0F;


    public void setGoal(BlockPos goal) {
       if (goal == null) {
          this.stop();
       } else if (!goal.equals(this.goal)) {
          this.goal = goal.immutable();
          this.path = null;
          this.index = 0;
          this.repath = 0;
       }
    }

    public void setRotationSpeed(float yawSpeed, float pitchSpeed) {
       this.yawSpeed = Math.max(1.0F, yawSpeed);
       this.pitchSpeed = Math.max(1.0F, pitchSpeed);
    }


   public BlockPos goal() {
      return this.goal;
   }

   public boolean navigating() {
      return this.goal != null;
   }

   public void stop() {
      this.goal = null;
      this.path = null;
      this.index = 0;
      this.repath = 0;
       this.stuck = 0;
       this.jump = false;
       this.lastPos = null;
    }


   public void tick() {
      if (this.goal == null || this.mc.player == null || this.mc.level == null) {
         return;
      }

      Vec3 pos = this.mc.player.position();
      if (this.lastPos != null && pos.distanceToSqr(this.lastPos) < 0.0016) {
         this.stuck++;
      } else {
         this.stuck = 0;
      }
      this.lastPos = pos;

      if (this.stuck > 40) {
         this.path = null;
         this.stuck = 0;
      }

      if (--this.repath <= 0) {
         this.repath = 20;
         this.recompute();
      }

      if (this.path == null) {
         return;
      }

      if (this.index >= this.path.size()) {
         this.stop();
         return;
      }

      BlockPos node = this.path.get(this.index);
      Vec3 target = Vec3.atCenterOf(node);
      this.lookAt(target);

      double dx = target.x - pos.x;
      double dz = target.z - pos.z;
      if (dx * dx + dz * dz < 0.85) {
         this.index++;
         return;
      }

      this.jump = node.getY() > this.mc.player.getY() + 0.55;
   }

    public void applyInput(ClientInput input) {
       if (this.goal == null || this.path == null || this.index >= this.path.size() || this.mc.player == null) {
          return;
       }

       Vec3 target = Vec3.atCenterOf(this.path.get(this.index));
       Rotation rotation = RotationUtils.fromVec3d(target);
       float yawError = Mth.wrapDegrees(rotation.getYaw() - RotationStorage.instance.serverYaw());
       if (Math.abs(yawError) > 30.0F) {
          return;
       }
       MovingUtil.setMoveVector(input, new Vec2(0.0F, 1.0F));
       if (this.jump && input.keyPresses != null) {

         input.keyPresses = new Input(
            input.keyPresses.forward(),
            input.keyPresses.backward(),
            input.keyPresses.left(),
            input.keyPresses.right(),
            true,
            input.keyPresses.shift(),
            input.keyPresses.sprint()
         );
      }
   }

   private void recompute() {
      if (this.goal == null || this.mc.player == null || this.mc.level == null) {
         return;
      }

      PathFinder.Result result = PathFinder.find(this.mc.level, this.mc.player.blockPosition(), this.goal, 2500, 96.0);
      if (result == null || result.path().isEmpty()) {
         this.path = null;
         this.index = 0;
         this.repath = 40;
      } else {
         this.path = result.path();
         this.index = 0;
      }
   }

   public void lookAt(Vec3 point) {
      Rotation rotation = RotationUtils.fromVec3d(point);
       RotationStorage.updateRaw(rotation, this.yawSpeed, this.pitchSpeed, this.yawSpeed, this.pitchSpeed, 20, 3, false);

   }

   public boolean facing(Vec3 point) {
      if (this.mc.player == null) {
         return false;
      }

      Rotation rotation = RotationUtils.fromVec3d(point);
      float yawError = Math.abs(Mth.wrapDegrees(rotation.getYaw() - RotationStorage.instance.serverYaw()));
      float pitchError = Math.abs(rotation.getPitch() - RotationStorage.instance.serverPitch());
      return yawError < 18.0F && pitchError < 18.0F;
   }
}
