package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.player.SlotSearchResult;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * ElytraMace — набирает высоту как ElytraFly, а на заданной высоте пикирует
 * к цели с булавой в руке; дальше удар наносит Aura ( fall distance булавы
 * копится за счёт снижения ).
 */
public final class ElytraMace extends Module {
   public static ElytraMace INSTANCE;
   private static final int ROTATION_PRIORITY = 10;

   private final SliderSetting height = this.setting(new SliderSetting("Высота", "Основное", 20.0, 5.0, 80.0, 1.0));
   private final SliderSetting lift = this.setting(new SliderSetting("Подъём", "Основное", 0.0305, 0.0, 0.1, 1.0E-4));
   private final SliderSetting diveSpeed = this.setting(new SliderSetting("Скорость снижения", "Основное", 2.5, 0.5, 6.0, 0.1));
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус цели", "Основное", 30.0, 5.0, 100.0, 1.0));
   private final SliderSetting climbPitch = this.setting(new SliderSetting("Питч набора", "Основное", 35.0, 0.0, 90.0, 1.0));
   private final SliderSetting divePitch = this.setting(new SliderSetting("Питч пике", "Основное", 55.0, 0.0, 90.0, 1.0));
   private final BooleanSetting takeMace = this.setting(new BooleanSetting("Брать булаву", "Основное", true));
   private final BooleanSetting autoTakeoff = this.setting(new BooleanSetting("Авто-взлёт", "Основное", true));
   private final BooleanSetting autoDisable = this.setting(new BooleanSetting("Авто-выключение", "Основное", false));

   private enum Phase { CLIMB, DIVE, ATTACK }

   private Phase phase = Phase.CLIMB;
   private LivingEntity target;
   private int savedSlot = -1;
   private int offGroundTicks;

   public ElytraMace() {
      super("ElytraMace", "Набор высоты на элитре и пике к цели с булавой", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.phase = Phase.CLIMB;
      this.target = null;
      this.savedSlot = -1;
      this.offGroundTicks = 0;
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.savedSlot >= 0) {
         HotbarUtil.switchTo(this.savedSlot);
      }
      RotationStorage storage = RotationStorage.instance;
      if (storage.isRotating() && storage.currentPriority() == ROTATION_PRIORITY) {
         storage.stopRotation();
      }
      this.savedSlot = -1;
      this.target = null;
      this.phase = Phase.CLIMB;
      super.onDisable();
   }

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (!autoTakeoff.get() || mc.player == null || !mc.player.isAlive() || !mc.player.onGround()) return;
      ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      if (!chest.is(Items.ELYTRA)) return;
      if (input.keyPresses != null && !input.keyPresses.jump()) {
         input.keyPresses = new Input(
            input.keyPresses.forward(), input.keyPresses.backward(),
            input.keyPresses.left(), input.keyPresses.right(),
            true, input.keyPresses.shift(), input.keyPresses.sprint()
         );
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || !mc.player.isAlive()) return;
      ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      if (!chest.is(Items.ELYTRA)) return;

      if (target == null || !target.isAlive() || mc.player.distanceTo(target) > radius.get()) {
         target = this.findTarget(mc);
      }
      if (target == null) return;

      if (!mc.player.isFallFlying()) {
         this.ensureFlying(mc, chest);
         return;
      }

      this.offGroundTicks = 0;
      double heightAbove = mc.player.getY() - target.getY();
      double distance = mc.player.distanceTo(target);

      if (phase == Phase.CLIMB) {
         this.steer(new Rotation(this.yawToTarget(), -climbPitch.get().floatValue()));
         Vec3 velocity = mc.player.getDeltaMovement();
         mc.player.setDeltaMovement(velocity.x, velocity.y + lift.get(), velocity.z);
         if (heightAbove >= height.get()) {
            phase = Phase.DIVE;
         }
      } else if (phase == Phase.DIVE) {
         this.steer(new Rotation(this.yawToTarget(), divePitch.get().floatValue()));
         Vec3 direction = this.directionToTarget();
         mc.player.setDeltaMovement(direction.scale(diveSpeed.get()));
         this.swapToMace();
         if (distance <= 6.0) {
            phase = Phase.ATTACK;
         }
      } else {
         this.steer(RotationUtils.fromVec3d(new Vec3(target.getX(), target.getY() + 1.0, target.getZ())));
         this.swapToMace();
         Vec3 velocity = mc.player.getDeltaMovement();
         if (velocity.y > -0.5) {
            mc.player.setDeltaMovement(velocity.x, -0.5, velocity.z);
         }
         if (autoDisable.get() && !target.isAlive()) {
            this.setEnabled(false);
         }
      }
   }

   private void ensureFlying(Minecraft mc, ItemStack chest) {
      if (mc.player.onGround()) {
         this.offGroundTicks = 0;
         return;
      }

      if (!mc.player.isFallFlying() && mc.player.getDeltaMovement().y < 0.0
         && ++this.offGroundTicks > 1 && chest.getDamageValue() < chest.getMaxDamage() - 1) {
         mc.player.startFallFlying();
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
         }
      }
   }

   private void steer(Rotation rotation) {
      RotationStorage.updateRaw(rotation, 180.0F, 180.0F, 180.0F, 180.0F, 3, ROTATION_PRIORITY, true);
   }

   private float yawToTarget() {
      Minecraft mc = Minecraft.getInstance();
      double dx = target.getX() - mc.player.getX();
      double dz = target.getZ() - mc.player.getZ();
      return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
   }

   private Vec3 directionToTarget() {
      Minecraft mc = Minecraft.getInstance();
      Vec3 delta = new Vec3(
         target.getX() - mc.player.getX(),
         target.getY() + 1.0 - mc.player.getY(),
         target.getZ() - mc.player.getZ()
      );
      double length = delta.length();
      return length < 1.0E-4 ? new Vec3(0.0, -1.0, 0.0) : delta.scale(1.0 / length);
   }

   private void swapToMace() {
      if (!takeMace.get()) return;
      Minecraft mc = Minecraft.getInstance();
      SlotSearchResult mace = HotbarUtil.findInHotBar(stack -> stack.is(Items.MACE));
      if (!mace.found() || mace.isOffhand() || mace.isHolding()) return;
      if (savedSlot < 0) {
         savedSlot = mc.player.getInventory().getSelectedSlot();
      }
      HotbarUtil.switchTo(mace.slot());
   }

   private LivingEntity findTarget(Minecraft mc) {
      Player best = null;
      double bestDist = radius.get() * radius.get();
      for (Player player : mc.level.players()) {
         if (player == mc.player || !player.isAlive() || player.isSpectator() || player.isCreative()) continue;
         if (ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) continue;
         double dist = mc.player.distanceToSqr(player);
         if (dist <= bestDist) {
            bestDist = dist;
            best = player;
         }
      }
      return best;
   }
}
