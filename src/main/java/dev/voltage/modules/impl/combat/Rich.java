package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Rich — спуф позиции перед ударом ауры, как в эталонном клиенте
 * (Aura.attack, "GrimAC Reach (5-6b)"). Сервер считает reach по последней
 * принятой позиции игрока, поэтому перед атакой отправляем позицию в
 * 2.5 блоках от цели, а сразу после удара — возврат на реальную позицию.
 */
public final class Rich extends Module {
   public static Rich INSTANCE;

   private final ModeSetting anticheat = this.setting(new ModeSetting("Античит", "Основное", "Matrix", "Matrix", "Grim"));
   private final SliderSetting distance = this.setting(new SliderSetting("Дистанция спуфа", "Основное", 2.5, 1.0, 4.5, 0.05));
   private final SliderSetting jitter = this.setting(new SliderSetting("Разброс", "Основное", 0.015, 0.0, 0.1, 0.005));
   private final BooleanSetting rotationInPacket = this.setting(
      new BooleanSetting("Ротация в пакете", "Основное", true).visibleWhen(() -> this.anticheat.is("Matrix"))
   );
   private final BooleanSetting restore = this.setting(new BooleanSetting("Возврат позиции", "Основное", true));

   private Vec3 original;
   private boolean spoofed;

   public Rich() {
      super("Rich", "Спуф позиции для ауры на 5-6 блоков (Matrix / Grim)", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      if (this.spoofed) {
         this.postAttack();
      }
      super.onDisable();
   }

   /** Вызывается до mc.gameMode.attack(). */
   public void preAttack(Entity target) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.getConnection() == null || target == null || this.spoofed) {
         return;
      }

      Vec3 pos = mc.player.position();
      Vec3 targetPos = target.position();
      Vec3 dir = targetPos.subtract(pos);
      double length = dir.length();
      if (length < 1.0E-4) {
         return;
      }

      dir = dir.scale(1.0 / length);
      double rnd = (Math.random() - 0.5) * this.jitter.get();
      Vec3 spoof = targetPos.subtract(dir.scale(this.distance.get())).add(rnd, 0.0, rnd);
      this.original = pos;
      this.spoofed = true;
      this.sendPosition(mc, spoof);
   }

   /** Вызывается сразу после mc.gameMode.attack(). */
   public void postAttack() {
      boolean needRestore = this.spoofed && this.restore.get();
      this.spoofed = false;
      if (needRestore && this.original != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.getConnection() != null) {
            double rnd = (Math.random() - 0.5) * this.jitter.get();
            this.sendPosition(mc, this.original.add(rnd, 0.0, rnd));
         }
      }

      this.original = null;
   }

   private void sendPosition(Minecraft mc, Vec3 pos) {
      boolean onGround = mc.player.onGround();
      boolean horizontalCollision = mc.player.horizontalCollision;
      if (this.anticheat.is("Matrix") && this.rotationInPacket.get()) {
         RotationStorage storage = RotationStorage.instance;
         float yaw = storage.isRotating() ? storage.serverYaw() : mc.player.getYRot();
         float pitch = storage.isRotating() ? storage.serverPitch() : mc.player.getXRot();
         mc.getConnection().send(
            new ServerboundMovePlayerPacket.PosRot(pos.x, pos.y, pos.z, yaw, pitch, onGround, horizontalCollision)
         );
      } else {
         mc.getConnection().send(
            new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, onGround, horizontalCollision)
         );
      }
   }
}
