package dev.voltage.modules.impl.pve;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class AutoFarmRW extends Module {
   public static AutoFarmRW INSTANCE;

   private enum State {
      READY,
      WARP,
      FARM
   }

   private static final int SEARCH_RADIUS = 16;
   private static final int VERTICAL_RADIUS = 3;
    private static final double REACH = 4.5;
    private static final float FARM_ROTATION_SPEED = 6.0F;

    private final SliderSetting sellInterval = this.setting(new SliderSetting("Интервал продажи (мин)", "Фарм", 3.0, 1.0, 60.0, 1.0));
    private final Minecraft mc = Minecraft.getInstance();
    private final PveNavigator navigator = new PveNavigator();
    private final Set<BlockPos> clickedCrops = new HashSet<>();
    private BlockPos breakingCrop;


   private State state = State.READY;
   private long warpTimer;
   private long sellTimer;
   private volatile boolean warped;
   private BlockPos target;
   private int scanCooldown;

   public AutoFarmRW() {
      super("AutoFarmRW", "Плавный сбор урожая рядом с игроком и продажа", Category.PVE, "Фарм");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.reset();
      if (this.mc.player != null) {
         PveHelper.select(Items.NETHERITE_AXE, Items.DIAMOND_AXE, Items.IRON_AXE, Items.STONE_AXE, Items.GOLDEN_AXE, Items.WOODEN_AXE);
      }
      this.state = State.READY;
      NotificationManager.success("AutoFarmRW запущен");
   }

   @Override
   protected void onDisable() {
       if (this.mc.gameMode != null) {
          this.mc.gameMode.stopDestroyBlock();
       }
       this.breakingCrop = null;
       this.navigator.stop();
       this.reset();
       RotationStorage.instance.stopRotation();

   }

   private void reset() {
      this.warpTimer = 0L;
      this.sellTimer = System.currentTimeMillis();
      this.warped = false;
       this.target = null;
       this.scanCooldown = 0;
       this.clickedCrops.clear();
       this.navigator.stop();

   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.state == State.WARP && packet instanceof ClientboundPlayerPositionPacket) {
         this.warped = true;
      }
   }

   @Override
   public void onClientTick() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return;
      }
      if (!this.mc.player.isAlive()) {
         this.setEnabled(false);
         return;
      }

      long now = System.currentTimeMillis();
      if (this.state == State.READY) {
         if (!PveHelper.busy()) {
            this.warpTimer = now;
            this.warped = false;
            this.state = State.WARP;
            PveHelper.command("warp farm");
         }
         return;
      }
      if (this.state == State.WARP) {
         if (this.warped) {
            this.state = State.FARM;
            this.sellTimer = now;
            this.target = null;
            this.scanCooldown = 0;
         } else if (now - this.warpTimer > 15000L) {
            NotificationManager.fail("AutoFarmRW: /warp farm не сработал");
            this.setEnabled(false);
         }
         return;
      }
      this.farm(now);
   }

   private void farm(long now) {
       if (now - this.sellTimer >= (long)(this.sellInterval.get() * 60000.0)) {
          this.sellTimer = now;
          this.target = null;
          this.stopBreaking();
          PveHelper.command("sellfarm");
          return;
       }

       if (PveHelper.busy()) {
          this.target = null;
          this.stopBreaking();
          return;
       }
       if (MovingUtil.hasPlayerMovement()) {
          this.stopBreaking();
          this.navigator.stop();
          RotationStorage.instance.stopRotation();
          return;
       }

       this.clickedCrops.removeIf(pos -> !this.isCrop(pos));

       if (this.target != null && (this.clickedCrops.contains(this.target) || !this.isCrop(this.target))) {
          this.target = null;
       }
       if (--this.scanCooldown <= 0) {
         BlockPos nearest = this.findNearestCrop();
         if (nearest != null) {
            this.target = nearest;
         } else if (this.target == null || !this.isCrop(this.target)) {
            this.target = null;
         }
         this.scanCooldown = 2;
      }
       if (this.target == null) {
          this.stopBreaking();
          this.navigator.stop();
          return;
       }
       if (!this.isCrop(this.target)) {
          this.target = null;
          this.stopBreaking();
          this.navigator.stop();
          return;
       }

       Vec3 crop = Vec3.atCenterOf(this.target);
       double distance = this.mc.player.position().distanceToSqr(crop);
       if (distance > REACH * REACH) {
          this.stopBreaking();
          this.navigator.setRotationSpeed(FARM_ROTATION_SPEED, FARM_ROTATION_SPEED);
          this.navigator.setGoal(this.target);
          this.navigator.tick();
          return;
       }

       this.navigator.stop();
       Vec3 aimPoint = new Vec3(crop.x, crop.y + 0.25, crop.z);
       Rotation desired = RotationUtils.fromVec3d(aimPoint);
       RotationStorage.updateRaw(desired, FARM_ROTATION_SPEED, FARM_ROTATION_SPEED, FARM_ROTATION_SPEED, FARM_ROTATION_SPEED, 20, 3, false);
       if (!RotationStorage.instance.isTargetRotationReached()) {
          this.stopBreaking();
          return;
       }


       HitResult result = this.rayTrace();
       if (result instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(this.target)) {
          BlockPos clicked = this.target.immutable();
          if (!clicked.equals(this.breakingCrop)) {
             this.mc.gameMode.stopDestroyBlock();
             this.breakingCrop = clicked;
             this.mc.gameMode.startDestroyBlock(clicked, blockHit.getDirection());
          } else {
             this.mc.gameMode.continueDestroyBlock(clicked, blockHit.getDirection());
          }
          this.mc.player.swing(InteractionHand.MAIN_HAND);
          if (!this.isCrop(clicked)) {
             this.clickedCrops.add(clicked);
             this.breakingCrop = null;
             this.target = null;
             this.mc.gameMode.stopDestroyBlock();
          }
       } else {
          this.stopBreaking();
       }

   }

   private BlockPos findNearestCrop() {
      BlockPos origin = this.mc.player.blockPosition();
       BlockPos nearest = null;
       double nearestDistance = SEARCH_RADIUS * SEARCH_RADIUS;

      for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
         for (int dy = -VERTICAL_RADIUS; dy <= VERTICAL_RADIUS; dy++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
               if (dx * dx + dz * dz > SEARCH_RADIUS * SEARCH_RADIUS) {
                  continue;
               }
               BlockPos pos = origin.offset(dx, dy, dz);
               if (!this.mc.level.hasChunkAt(pos) || this.clickedCrops.contains(pos) || !this.isCrop(pos)) {
                  continue;
               }
               double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(pos));
               if (distance < nearestDistance) {
                  nearestDistance = distance;
                  nearest = pos.immutable();
               }
            }
         }
      }
      return nearest;
   }

   private boolean isCrop(BlockPos pos) {
       BlockState state = this.mc.level.getBlockState(pos);
       var block = state.getBlock();
       if (block instanceof CropBlock crop) {
          return crop.isMaxAge(state);
       }
       if (block instanceof NetherWartBlock) {
          return state.getValue(NetherWartBlock.AGE) >= 3;
       }
       return block == Blocks.MELON || block == Blocks.PUMPKIN;

   }

   private HitResult rayTrace() {
      Vec3 start = this.mc.player.getEyePosition();
      Vec3 end = start.add(
         new Rotation(RotationStorage.instance.serverYaw(), RotationStorage.instance.serverPitch()).toVector().scale(REACH)
      );
      return this.mc.level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this.mc.player));
   }

    private void stopBreaking() {
       if (this.breakingCrop != null && this.mc.gameMode != null) {
          this.mc.gameMode.stopDestroyBlock();
          this.breakingCrop = null;
       }
    }

    @Override
    public void onMoveInput(ClientInput input) {
       if (this.state != State.FARM || this.mc.player == null || PveHelper.busy()) {
          return;
       }
       if (MovingUtil.hasPlayerMovement()) {
          this.navigator.stop();
          return;
       }
       if (this.target == null || !this.isCrop(this.target)) {
          return;
       }
       Vec3 crop = Vec3.atCenterOf(this.target);
       if (this.mc.player.position().distanceToSqr(crop) <= REACH * REACH) {
          return;
       }
       this.navigator.applyInput(input);
       this.mc.player.setSprinting(false);
    }

}
