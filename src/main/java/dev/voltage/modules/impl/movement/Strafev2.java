package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Strafev2 для cherry.pizza — усиленный стрейф.
 * Rage: жёсткий контроль скорости по направлению ввода в воздухе и на земле.
 * С прыжком: то же + автопрыжок при резкой смене направления.
 * Лонгджамп: усиление горизонтального импульса в момент прыжка.
 */
public final class Strafev2 extends Module {
   public static Strafev2 INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Rage", "Rage", "С прыжком", "Лонгджамп"));
   private final SliderSetting speed = this.setting(
      new SliderSetting("Скорость", "Основное", 0.6, 0.2, 1.5, 0.05).visibleWhen(() -> !this.mode.is("Лонгджамп"))
   );
   private final SliderSetting boost = this.setting(
      new SliderSetting("Усиление", "Основное", 1.6, 1.0, 3.0, 0.05).visibleWhen(() -> this.mode.is("Лонгджамп"))
   );
   private Vec2 lastInputDir = Vec2.ZERO;
   private boolean wasOnGround = true;

   public Strafev2() {
      super("Strafev2", "Усиленный стрейф для cherry.pizza", Category.MOVEMENT, "Функции");
      INSTANCE = this;
      this.setDeveloperOnly();
   }

   @Override
   protected void onDisable() {
      this.lastInputDir = Vec2.ZERO;
      this.wasOnGround = true;
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return;
      }

      if (this.mode.is("Лонгджамп")) {
         boolean onGround = mc.player.onGround();
         if (!onGround && this.wasOnGround) {
            Vec3 motion = mc.player.getDeltaMovement();
            double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            if (horizontal > 0.15) {
               double scale = this.boost.get();
               mc.player.setDeltaMovement(motion.x * scale, motion.y, motion.z * scale);
            }
         }

         this.wasOnGround = onGround;
         return;
      }

      float forward = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) - (mc.options.keyDown.isDown() ? 1.0F : 0.0F);
      float strafe = (mc.options.keyLeft.isDown() ? 1.0F : 0.0F) - (mc.options.keyRight.isDown() ? 1.0F : 0.0F);
      if (forward == 0.0F && strafe == 0.0F) {
         this.lastInputDir = Vec2.ZERO;
         return;
      }

      float yawRad = mc.player.getYRot() * (float) (Math.PI / 180.0);
      float sinYaw = (float)Math.sin(yawRad);
      float cosYaw = (float)Math.cos(yawRad);
      Vec3 dir = new Vec3(strafe * cosYaw - forward * sinYaw, 0.0, forward * cosYaw + strafe * sinYaw);
      double inputLen = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
      dir = new Vec3(dir.x / inputLen, 0.0, dir.z / inputLen);
      double targetSpeed = this.speed.get();
      // Сохраняем вертикальную составляющую, горизонталь задаём жёстко по вводу
      mc.player.setDeltaMovement(dir.x * targetSpeed, mc.player.getDeltaMovement().y, dir.z * targetSpeed);

      if (this.mode.is("С прыжком") && mc.player.onGround()) {
         Vec2 current = new Vec2((float)dir.x, (float)dir.z);
         float dot = current.x * this.lastInputDir.x + current.y * this.lastInputDir.y;
         if (this.lastInputDir.lengthSquared() > 0.2F && dot < 0.35F) {
            // Резкая смена направления — прыжок для сохранения скорости
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.42, mc.player.getDeltaMovement().z);
         }

         this.lastInputDir = current;
      }
   }
}
