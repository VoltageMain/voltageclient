package dev.voltage.modules.impl.movement;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;

public final class ElytraSpeed extends Module {
   public static ElytraSpeed INSTANCE;
   private static final int ROT_PRIORITY = 2;
   private final BooleanSetting autoTakeoff = this.setting(new BooleanSetting("Авто-взлет", "Основное", true));
   private final BooleanSetting sprintSetting = this.setting(new BooleanSetting("Спринт при взлете", "Основное", false).visibleWhen(this.autoTakeoff::get));
   private final BooleanSetting diveDown = this.setting(new BooleanSetting("Пикирование", "Основное", true));
   private final SliderSetting pitchDown = this.setting(
      new SliderSetting("Наклон пикирования", "Основное", 90.0, 30.0, 90.0, 1.0).visibleWhen(this.diveDown::get)
   );
   private final SliderSetting pitchBounce = this.setting(
      new SliderSetting("Наклон при отпрыге", "Основное", 35.0, -30.0, 85.0, 1.0).visibleWhen(this.diveDown::get)
   );
   private final SliderSetting bounceTicks = this.setting(new SliderSetting("Тики отпрыга", "Основное", 6.0, 1.0, 20.0, 1.0).visibleWhen(this.diveDown::get));
   private final BooleanSetting antiWall = this.setting(new BooleanSetting("Стоп при ударе", "Основное", true));
   private boolean holdingDive = false;
   private int bounceTimer = 0;

   public ElytraSpeed() {
      super("ElytraSpeed", "Разгон на элитре с пикированием", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.holdingDive = false;
      this.bounceTimer = 0;
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.bounceTimer = 0;
      this.stopDiveRotation();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
         if (!chest.is(Items.ELYTRA)) {
            this.stopDiveRotation();
            this.bounceTimer = 0;
         } else {
            boolean onGround = mc.player.onGround();
            boolean fallFlying = mc.player.isFallFlying();
            if (onGround) {
               this.bounceTimer = this.bounceTicks.get().intValue();
            } else if (this.bounceTimer > 0) {
               this.bounceTimer--;
            }

            boolean isBouncing = this.bounceTimer > 0 || mc.player.getDeltaMovement().y > 0.0 && !fallFlying;
            boolean active = this.diveDown.get() && (fallFlying || !onGround || this.autoTakeoff.get() && onGround);
            if (active) {
               this.holdingDive = true;
               float targetPitch = isBouncing ? this.pitchBounce.get().floatValue() : this.pitchDown.get().floatValue();
               RotationStorage.updateRaw(new Rotation(mc.player.getYRot(), targetPitch), 180.0F, 180.0F, 180.0F, 180.0F, 3, 2, false);
            } else {
               this.stopDiveRotation();
            }
         }
      } else {
         this.holdingDive = false;
         this.bounceTimer = 0;
      }
   }

   private void stopDiveRotation() {
      if (this.holdingDive) {
         this.holdingDive = false;
         if (RotationStorage.instance.isRotating() && RotationStorage.instance.currentPriority() <= 2) {
            RotationStorage.instance.startSmoothReset(28.0F, 22.0F);
         }
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.isAlive()) {
         if (mc.player.containerMenu == null || mc.player.containerMenu.containerId == 0) {
            if (this.autoTakeoff.get()) {
               ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
               if (chest.is(Items.ELYTRA)) {
                  if (mc.player.onGround()) {
                     if (input.keyPresses != null && !input.keyPresses.jump()) {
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
                  } else if (!mc.player.isFallFlying()) {
                     if (this.sprintSetting.get()
                        && (mc.player.getFoodData().getFoodLevel() > 6 || mc.player.getAbilities().mayfly)
                        && !mc.player.horizontalCollision
                        && !mc.player.hasEffect(MobEffects.BLINDNESS)
                        && !mc.player.isUsingItem()
                        && !mc.player.isInWater()) {
                        mc.player.setSprinting(true);
                     }

                     boolean lastJump = mc.player.input != null && mc.player.input.keyPresses != null && mc.player.input.keyPresses.jump();
                     if (input.keyPresses != null) {
                        input.keyPresses = new Input(
                           input.keyPresses.forward(),
                           input.keyPresses.backward(),
                           input.keyPresses.left(),
                           input.keyPresses.right(),
                           !lastJump,
                           input.keyPresses.shift(),
                           input.keyPresses.sprint()
                        );
                     }

                     if (mc.player.getDeltaMovement().y < 0.0 && !mc.player.isFallFlying()) {
                        mc.player.startFallFlying();
                        if (mc.getConnection() != null) {
                           mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
                        }
                     }
                  } else if (mc.player.isFallFlying() && mc.player.horizontalCollision && this.antiWall.get()) {
                     MovingUtil.setMoveVector(input, new Vec2(input.getMoveVector().x, 0.0F));
                     if (input.keyPresses != null) {
                        input.keyPresses = new Input(
                           false,
                           input.keyPresses.backward(),
                           input.keyPresses.left(),
                           input.keyPresses.right(),
                           input.keyPresses.jump(),
                           input.keyPresses.shift(),
                           input.keyPresses.sprint()
                        );
                     }
                  }
               }
            }
         }
      }
   }
}
