package dev.voltage.modules.impl.movement;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.rotate.Rotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Phase — проход сквозь блоки.
 * <p>
 * Портировано из Mio ({@code PhaseModule}):
 * <ul>
 *    <li><b>Pearl</b> — бросок эндер-жемчуга вниз-вперёд изнутри блока:
 *    сервер двигает игрока на свободную сторону, клиент остаётся в блоке;</li>
 *    <li><b>Clip</b> — микросдвиг позиции на 1e-8 в сторону взгляда, сервер
 *    не успевает скорректировать и игрок проскальзывает внутрь блока.</li>
 * </ul>
 */
public class Phase extends Module {
   public static Phase INSTANCE;

   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Pearl", "Pearl", "Clip"));
   private final BooleanSetting auto = this.setting(
      new BooleanSetting("Auto", "Clip", false).visibleWhen(() -> this.mode.is("Clip"))
   );
   private final SliderSetting delay = this.setting(
      new SliderSetting("Задержка", "Clip", 1.0, 0.0, 3.0, 0.1).visibleWhen(() -> this.mode.is("Clip") && this.auto.get())
   );
   private final ModeSetting attack = this.setting(
      new ModeSetting("Атака", "Pearl", "Оба", "Нет", "Сущности", "Блоки", "Оба").visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting dynamic = this.setting(
      new BooleanSetting("Dynamic", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting ncp = this.setting(new BooleanSetting("NCP", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl")));
   private final BooleanSetting always = this.setting(
      new BooleanSetting("Always", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting inBlocks = this.setting(
      new BooleanSetting("InBlocks", "Pearl", true).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting inCrawl = this.setting(
      new BooleanSetting("InCrawl", "Pearl", true).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting avoid = this.setting(
      new BooleanSetting("Avoid", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting compat121 = this.setting(
      new BooleanSetting("1.21", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting place = this.setting(
      new BooleanSetting("Place", "Pearl", false).visibleWhen(() -> this.mode.is("Pearl"))
   );
   private final BooleanSetting await = this.setting(
      new BooleanSetting("Await", "Pearl", true).visibleWhen(() -> this.mode.is("Pearl") && this.place.get())
   );
   private final BooleanSetting flatten = this.setting(
      new BooleanSetting("Flatten", "Pearl", true).visibleWhen(() -> this.mode.is("Pearl") && this.place.get())
   );

   private long lastPearlMillis;
   private long lastClipMillis;
   private int groundedTicks;
   private Vec3 lastClipTarget;

   public Phase() {
      super("Phase", "Проход сквозь блоки (Pearl / Clip)", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return;
      }

      this.lastPearlMillis = 0L;
      this.lastClipMillis = 0L;
      this.groundedTicks = 0;

      if (this.mode.is("Clip")) {
         if (!this.auto.get()) {
            this.clipForward(mc.player.getYRot());
            this.setEnabled(false);
         }
      } else {
         this.pearlPhase();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return;
      }

      if (mc.player.onGround()) {
         this.groundedTicks++;
      } else {
         this.groundedTicks = 0;
      }

      if (this.mode.is("Clip")) {
         this.tickClip(mc);
      } else {
         this.tickPearl(mc);
      }
   }

   // =================================================================== clip

   private void tickClip(Minecraft mc) {
      if (!this.auto.get() || this.groundedTicks < 5 || !mc.player.horizontalCollision) {
         return;
      }

      if (System.currentTimeMillis() - this.lastClipMillis < (long)(this.delay.get() * 1000.0)) {
         return;
      }

      Vec3 projected = mc.player.position().add(mc.player.getDeltaMovement().x * 4.0, 0.0, mc.player.getDeltaMovement().z * 4.0);
      Vec3 target = new Vec3(Math.floor(projected.x) + 0.5, 0.0, Math.floor(projected.z) + 0.5);
      Vec3 blockCenter = new Vec3(Math.floor(mc.player.getX()) + 0.5, 0.0, Math.floor(mc.player.getZ()) + 0.5);
      if (target.distanceTo(blockCenter) < 0.05 || target.equals(this.lastClipTarget)) {
         return;
      }

      float yaw = rotationsTo(blockCenter, target)[0] + 180.0F;
      this.clipForward(yaw);
      this.lastClipTarget = target;
      this.lastClipMillis = System.currentTimeMillis();
   }

   private void clipForward(float yaw) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.getConnection() == null) {
         return;
      }

      double radians = Math.toRadians(yaw + 90.0F);
      double dx = Math.cos(radians) * 1.0E-8;
      double dz = Math.sin(radians) * 1.0E-8;
      mc.player.setPos(mc.player.getX() + dx, mc.player.getY(), mc.player.getZ() + dz);
      mc.getConnection()
         .send(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(), true, false));
   }

   // ================================================================== pearl

   private void tickPearl(Minecraft mc) {
      if (!this.always.get()) {
         return;
      }

      if (!mc.player.horizontalCollision || !mc.player.onGround()) {
         return;
      }

      this.pearlPhase();
   }

   private void pearlPhase() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.getConnection() == null) {
         return;
      }

      if (System.currentTimeMillis() - this.lastPearlMillis < 1000L) {
         return;
      }

      int pearlSlot = this.findPearlSlot();
      if (pearlSlot == -1) {
         this.setEnabled(false);
         return;
      }

      BlockPos playerPos = mc.player.blockPosition();
      BlockState state = mc.level.getBlockState(playerPos);
      boolean lowSupport = state.is(Blocks.LADDER) || state.is(Blocks.SNOW);

      float[] rotation = this.pearlRotation(lowSupport);
      BlockPos forward = this.forwardBlock(rotation[0]);
      boolean canPlaceSupport = this.canPlaceAt(forward) || !mc.level.getBlockState(forward).canBeReplaced();
      if (this.place.get() && this.await.get() && !canPlaceSupport) {
         return;
      }

      boolean inBlock = !mc.level.getBlockState(playerPos).getCollisionShape(mc.level, playerPos).isEmpty();
      if (!inBlock && !lowSupport && !this.inBlocks.get()) {
         this.setEnabled(false);
         return;
      }

      if (mc.player.isVisuallyCrawling() && !this.inCrawl.get()) {
         this.setEnabled(false);
         return;
      }

      if (this.attack.is("Сущности") || this.attack.is("Оба")) {
         this.attackEntities(mc, playerPos);
      }

      if (this.attack.is("Блоки") || this.attack.is("Оба")) {
         this.instantMine(mc, playerPos);
      }

      if (this.place.get()) {
         this.placeSupport(rotation[0]);
      }

      if (this.ncp.get()) {
         this.interactSupport();
      }

      RotationStorage.updateRaw(new Rotation(rotation[0], rotation[1]), 180.0F, 180.0F, 180.0F, 180.0F, 2, 9, false);

      if (this.compat121.get()) {
         this.sendPositionRotation(rotation[0], rotation[1]);
      }

      int previous = mc.player.getInventory().getSelectedSlot();
      this.swapTo(pearlSlot);
      mc.getConnection()
         .send(
            new ServerboundUseItemPacket(
               InteractionHand.MAIN_HAND, 0, rotation[0], rotation[1]
            )
         );
      this.swapBack(previous, pearlSlot);

      if (!this.compat121.get()) {
         this.sendPositionRotation(rotation[0], rotation[1]);
      }

      this.lastPearlMillis = System.currentTimeMillis();
      if (!this.always.get()) {
         this.setEnabled(false);
      }
   }

   private float[] pearlRotation(boolean lowSupport) {
      Minecraft mc = Minecraft.getInstance();
      AABB bounds = mc.player.getBoundingBox().inflate(0.2, 0.0, 0.2);
      Vec3 center = new Vec3((bounds.minX + bounds.maxX) * 0.5, 0.0, (bounds.minZ + bounds.maxZ) * 0.5);
      Vec3 blockCenter = new Vec3(Math.floor(mc.player.getX()) + 0.5, 0.0, Math.floor(mc.player.getZ()) + 0.5);

      float yaw = rotationsTo(center, blockCenter)[0] + 180.0F;
      float pitch = 81.0F;

      if (mc.player.isVisuallyCrawling() && !this.inCrawl.get()) {
         pitch = -10.0F;
      }

      if (this.compat121.get() && mc.player.getBoundingBox().getYsize() <= 1.0) {
         pitch = 0.0F;
      }

      if (this.avoid.get() && mc.player.getY() <= mc.level.getMinY() + 1.5) {
         pitch = 75.0F;
      }

      if (lowSupport) {
         pitch = 80.0F;
      }

      if (this.dynamic.get()) {
         Optional<Vec3> target = this.dynamicTarget();
         if (target.isPresent()) {
            yaw = rotationsTo(mc.player.getEyePosition(), target.get())[0];
            pitch = rotationsTo(mc.player.getEyePosition(), target.get())[1];
            if (pitch == 81.0F) {
               pitch = Math.min(rotationsTo(mc.player.getEyePosition(), target.get())[1] + 10.0F, 81.0F);
            }
         }
      }

      return new float[]{yaw, pitch};
   }

   private Optional<Vec3> dynamicTarget() {
      Minecraft mc = Minecraft.getInstance();
      Vec3 projected = mc.player.position().add(mc.player.getDeltaMovement().x, 0.0, mc.player.getDeltaMovement().z);
      List<Vec3> candidates = new ArrayList<>();

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) {
               continue;
            }

            BlockPos pos = mc.player.blockPosition().offset(dx, 0, dz);
            if (mc.level.getBlockState(pos).canBeReplaced()) {
               continue;
            }

            for (int cx = 0; cx <= 1; cx++) {
               for (int cz = 0; cz <= 1; cz++) {
                  candidates.add(new Vec3(pos.getX() + cx, pos.getY(), pos.getZ() + cz));
               }
            }
         }
      }

      return candidates.stream().min(Comparator.comparingDouble(projected::distanceTo));
   }

   private void placeSupport(float yaw) {
      Minecraft mc = Minecraft.getInstance();
      BlockPos forward = this.forwardBlock(yaw);
      int obsidian = this.findHotbar(Items.OBSIDIAN);
      if (obsidian == -1 || mc.player.getBoundingBox().getYsize() < 1.0 && !this.inCrawl.get()) {
         return;
      }

      List<BlockPos> positions = new ArrayList<>();
      if (this.flatten.get()) {
         positions.add(forward.below());
      }

      if (this.flatten.get() || !mc.level.getBlockState(forward.below()).canBeReplaced()) {
         positions.add(forward);
      }

      positions.removeIf(pos -> !this.canPlaceAt(pos));
      if (positions.isEmpty()) {
         return;
      }

      int previous = mc.player.getInventory().getSelectedSlot();
      this.swapTo(obsidian);

      for (BlockPos pos : positions) {
         Direction direction = this.supportDirection(pos);
         if (direction == null) {
            continue;
         }

         BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), direction, pos.relative(direction.getOpposite()), false);
         mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      }

      this.swapBack(previous, obsidian);
   }

   private void interactSupport() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !mc.player.onGround()) {
         return;
      }

      BlockPos below = mc.player.blockPosition().below();
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0.0, 0.5, 0.0), Direction.UP, below, false);
      mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
   }

   private void attackEntities(Minecraft mc, BlockPos playerPos) {
      AABB box = mc.player.getBoundingBox().setMaxY(mc.player.getY() + 1.1);
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof ItemFrame) && !(entity instanceof Painting)) {
            continue;
         }

         if (!entity.getBoundingBox().intersects(box)) {
            continue;
         }

         mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundAttackPacket(entity.getId()));
      }
   }

   private void instantMine(Minecraft mc, BlockPos pos) {
      BlockState state = mc.level.getBlockState(pos);
      if (state.getCollisionShape(mc.level, pos).isEmpty()) {
         return;
      }

      float speed = state.getDestroySpeed(mc.level, pos);
      if (speed > 0.0F && speed < 50.0F) {
         mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, Direction.UP));
         mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, pos, Direction.UP));
      }
   }

   // ================================================================ утилиты

   private BlockPos forwardBlock(float yaw) {
      Minecraft mc = Minecraft.getInstance();
      double radians = Math.toRadians(yaw + 90.0F);
      Vec3 forward = mc.player.position().add(Math.cos(radians) * 0.75, 0.0, Math.sin(radians) * 0.75);
      return BlockPos.containing(forward);
   }

   private boolean canPlaceAt(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || !mc.level.getBlockState(pos).canBeReplaced()) {
         return false;
      }

      return this.supportDirection(pos) != null;
   }

   private Direction supportDirection(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      for (Direction direction : Direction.values()) {
         BlockPos neighbor = pos.relative(direction);
         if (!mc.level.getBlockState(neighbor).canBeReplaced() && !mc.level.getBlockState(neighbor).getCollisionShape(mc.level, neighbor).isEmpty()) {
            return direction;
         }
      }

      return null;
   }

   private int findPearlSlot() {
      Minecraft mc = Minecraft.getInstance();
      for (int i = 0; i < 9; i++) {
         if (mc.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      for (int i = 9; i < 36; i++) {
         if (mc.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      return -1;
   }

   private int findHotbar(Item item) {
      Minecraft mc = Minecraft.getInstance();
      for (int i = 0; i < 9; i++) {
         if (mc.player.getInventory().getItem(i).is(item)) {
            return i;
         }
      }

      return -1;
   }

   private void swapTo(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (slot < 9) {
         mc.player.getInventory().setSelectedSlot(slot);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
         }
      } else {
         mc.gameMode.handleContainerInput(0, slot, 0, net.minecraft.world.inventory.ContainerInput.SWAP, mc.player);
      }
   }

   private void swapBack(int previous, int used) {
      Minecraft mc = Minecraft.getInstance();
      if (used >= 9) {
         mc.gameMode.handleContainerInput(0, used, 0, net.minecraft.world.inventory.ContainerInput.SWAP, mc.player);
      }

      if (previous >= 0 && previous < 9) {
         mc.player.getInventory().setSelectedSlot(previous);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(previous));
         }
      }
   }

   private void sendPositionRotation(float yaw, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() == null) {
         return;
      }

      mc.getConnection()
         .send(
            new ServerboundMovePlayerPacket.PosRot(
               mc.player.getX(), mc.player.getY(), mc.player.getZ(), yaw, pitch, mc.player.onGround(), false
            )
         );
   }

   private static float[] rotationsTo(Vec3 from, Vec3 to) {
      double dx = to.x - from.x;
      double dy = to.y - from.y;
      double dz = to.z - from.z;
      double horizontal = Math.hypot(dx, dz);
      float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      return new float[]{yaw, pitch};
   }
}
