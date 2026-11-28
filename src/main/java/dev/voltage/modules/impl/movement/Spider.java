package dev.voltage.modules.impl.movement;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.mixin.MinecraftAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.AutoSwap;
import dev.voltage.modules.impl.player.NoDelayRightClick;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class Spider extends Module {
   public static Spider INSTANCE;
   private static final int ROTATION_PRIORITY = 1000;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "blocks", "blocks", "sphere"));
   private LocalPlayer sessionPlayer;
   private float originalYaw;
   private float originalPitch;
   private int originalHotbarSlot = -1;
   private int spiderHotbarSlot = -1;
   private boolean rotationCaptured;
   private boolean rotationApplied;
   private boolean enabledNoDelay;

   public Spider() {
      super("Spider", "Ставит блоки или сферы под игроком", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.captureSession();
      NoDelayRightClick noDelay = NoDelayRightClick.INSTANCE;
      this.enabledNoDelay = noDelay != null && !noDelay.isEnabled();
      if (this.enabledNoDelay) {
         noDelay.setEnabled(true);
      }
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (this.rotationApplied && RotationStorage.instance != null) {
         RotationStorage.instance.stopRotation();
      }

      if (player != null && this.rotationCaptured && player == this.sessionPlayer) {
         player.setYRot(this.originalYaw);
         player.setXRot(this.originalPitch);
      }

      if (player != null
         && this.originalHotbarSlot >= 0
         && this.originalHotbarSlot < 9
         && this.spiderHotbarSlot >= 0
         && player.getInventory().getSelectedSlot() == this.spiderHotbarSlot) {
         HotbarUtil.switchTo(this.originalHotbarSlot);
      }

      NoDelayRightClick noDelay = NoDelayRightClick.INSTANCE;
      if (this.enabledNoDelay && noDelay != null && noDelay.isEnabled()) {
         noDelay.setEnabled(false);
      }

      this.clearSession();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null && mc.getConnection() != null) {
         if (this.sessionPlayer != mc.player || !this.rotationCaptured) {
            this.captureSession();
         }

         Spider.PlacementData placement = this.findPlacementTarget(mc.player);
         if (placement != null) {
            this.aimAt(mc.player, placement.hitVec());
         } else {
            this.aimAtFrontBelow(mc.player);
         }

         if (mc.gui.screen() == null && mc.player.containerMenu.containerId == 0) {
            if (this.mode.is("sphere")) {
               this.placeSphere(mc.player, placement);
            } else {
               this.placeBlock(mc.player, placement);
            }
         }
      }
   }

   private void captureSession() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         this.clearSession();
      } else {
         this.sessionPlayer = mc.player;
         this.originalYaw = mc.player.getYRot();
         this.originalPitch = mc.player.getXRot();
         this.originalHotbarSlot = mc.player.getInventory().getSelectedSlot();
         this.spiderHotbarSlot = -1;
         this.rotationCaptured = true;
         this.rotationApplied = false;
      }
   }

   private void clearSession() {
      this.sessionPlayer = null;
      this.originalHotbarSlot = -1;
      this.spiderHotbarSlot = -1;
      this.rotationCaptured = false;
      this.rotationApplied = false;
      this.enabledNoDelay = false;
   }

   private void aimAt(LocalPlayer player, Vec3 point) {
      Rotation target = Scaffold.toRotation(player.getEyePosition(), point);
      RotationStorage.updateRaw(target, Float.MAX_VALUE, Float.MAX_VALUE, 0.0F, 0.0F, 100, 1000, true);
      player.setYRot(target.getYaw());
      player.setXRot(target.getPitch());
      this.rotationApplied = true;
   }

   private void aimAtFrontBelow(LocalPlayer player) {
      float yaw = this.getMovementYaw(player);
      double radians = Math.toRadians(yaw);
      Vec3 point = player.position().add(-Math.sin(radians), -0.55, Math.cos(radians));
      this.aimAt(player, point);
   }

   private Spider.PlacementData findPlacementTarget(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      }

      float movementYaw = this.getMovementYaw(player);
      double radians = Math.toRadians(movementYaw);
      int stepX = Math.round((float)(-Math.sin(radians)));
      int stepZ = Math.round((float)Math.cos(radians));
      if (stepX == 0 && stepZ == 0) {
         stepZ = 1;
      }

      int baseY = Mth.floor(player.getY());
      BlockPos feetColumn = BlockPos.containing(player.getX(), baseY, player.getZ());
      BlockPos frontColumn = feetColumn.offset(stepX, 0, stepZ);
      boolean mayClimbAboveFrontBlock = player.horizontalCollision || mc.options.keyJump.isDown() || Scaffold.isPlayerMoving();
      Spider.PlacementData data = this.findPlacementData(frontColumn);
      if (data != null) {
         return data;
      } else {
         return mayClimbAboveFrontBlock ? this.findPlacementData(frontColumn.above()) : null;
      }
   }

   private float getMovementYaw(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      float yaw = this.rotationCaptured && this.sessionPlayer == player ? this.originalYaw : player.getYRot();
      boolean forward = mc.options.keyUp.isDown();
      boolean backward = mc.options.keyDown.isDown();
      boolean left = mc.options.keyLeft.isDown();
      boolean right = mc.options.keyRight.isDown();
      if (forward && !backward) {
         if (left && !right) {
            yaw -= 45.0F;
         } else if (right && !left) {
            yaw += 45.0F;
         }
      } else if (backward && !forward) {
         if (left && !right) {
            yaw -= 135.0F;
         } else if (right && !left) {
            yaw += 135.0F;
         } else {
            yaw += 180.0F;
         }
      } else if (left && !right) {
         yaw -= 90.0F;
      } else if (right && !left) {
         yaw += 90.0F;
      }

      return Mth.wrapDegrees(yaw);
   }

   private Spider.PlacementData findPlacementData(BlockPos target) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.level.getBlockState(target).canBeReplaced()) {
         BlockPos below = target.below();
         if (this.isSolid(below)) {
            return new Spider.PlacementData(target, below, Direction.UP, new Vec3(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5));
         }

         BlockPos north = target.north();
         if (this.isSolid(north)) {
            return new Spider.PlacementData(target, north, Direction.SOUTH, new Vec3(north.getX() + 0.5, north.getY() + 0.5, north.getZ() + 1.0));
         }

         BlockPos south = target.south();
         if (this.isSolid(south)) {
            return new Spider.PlacementData(target, south, Direction.NORTH, new Vec3(south.getX() + 0.5, south.getY() + 0.5, south.getZ()));
         }

         BlockPos west = target.west();
         if (this.isSolid(west)) {
            return new Spider.PlacementData(target, west, Direction.EAST, new Vec3(west.getX() + 1.0, west.getY() + 0.5, west.getZ() + 0.5));
         }

         BlockPos east = target.east();
         return this.isSolid(east) ? new Spider.PlacementData(target, east, Direction.WEST, new Vec3(east.getX(), east.getY() + 0.5, east.getZ() + 0.5)) : null;
      } else {
         return null;
      }
   }

   private boolean isSolid(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return false;
      }

      BlockState state = mc.level.getBlockState(pos);
      return !state.isAir() && !state.canBeReplaced();
   }

   private void placeBlock(LocalPlayer player, Spider.PlacementData placement) {
      if (placement != null) {
         ItemStack mainHand = player.getMainHandItem();
         if (this.isPlaceableBlock(mainHand)) {
            this.tryPlace(player, InteractionHand.MAIN_HAND, placement);
         } else {
            int hotbarSlot = this.findHotbarBlock(player);
            if (hotbarSlot >= 0) {
               if (player.getInventory().getSelectedSlot() != hotbarSlot) {
                  HotbarUtil.switchTo(hotbarSlot);
                  this.spiderHotbarSlot = hotbarSlot;
               }

               if (this.isPlaceableBlock(player.getMainHandItem())) {
                  this.tryPlace(player, InteractionHand.MAIN_HAND, placement);
               }
            } else {
               int inventorySlot = this.findInventoryBlock(player);
               if (inventorySlot >= 0) {
                  AutoSwap.withMainHandInventorySlot(inventorySlot, () -> this.tryPlace(player, InteractionHand.MAIN_HAND, placement));
               }
            }
         }
      }
   }

   private void placeSphere(LocalPlayer player, Spider.PlacementData placement) {
      if (player.getOffhandItem().is(Items.PLAYER_HEAD)) {
         this.tryPlace(player, InteractionHand.OFF_HAND, placement);
      }
   }

   private void tryPlace(LocalPlayer player, InteractionHand hand, Spider.PlacementData placement) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.gameMode != null && placement != null) {
         ItemStack stack = hand == InteractionHand.OFF_HAND ? player.getOffhandItem() : player.getMainHandItem();
         if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
            if (mc.level.getBlockState(placement.target()).canBeReplaced() && this.isSolid(placement.support())) {
               BlockHitResult hit = new BlockHitResult(placement.hitVec(), placement.face(), placement.support(), false);
               InteractionResult result = mc.gameMode.useItemOn(player, hand, hit);
               if (result.consumesAction()) {
                  player.swing(hand);
                  if (mc instanceof MinecraftAccessor accessor) {
                     accessor.setRightClickDelay(0);
                  }
               }
            }
         }
      }
   }

   private int findHotbarBlock(LocalPlayer player) {
      int bestSlot = -1;
      int largestStack = 0;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = player.getInventory().getItem(slot);
         if (this.isPlaceableBlock(stack) && stack.getCount() > largestStack) {
            largestStack = stack.getCount();
            bestSlot = slot;
         }
      }

      return bestSlot;
   }

   private int findInventoryBlock(LocalPlayer player) {
      int bestSlot = -1;
      int largestStack = 0;

      for (int slot = 9; slot < 36; slot++) {
         ItemStack stack = player.getInventory().getItem(slot);
         if (this.isPlaceableBlock(stack) && stack.getCount() > largestStack) {
            largestStack = stack.getCount();
            bestSlot = slot;
         }
      }

      return bestSlot;
   }

   private boolean isPlaceableBlock(ItemStack stack) {
      return !stack.isEmpty() && stack.getItem() instanceof BlockItem && Scaffold.isValidBlock(stack);
   }

   private record PlacementData(BlockPos target, BlockPos support, Direction face, Vec3 hitVec) {
      private PlacementData {
      }
   }
}
