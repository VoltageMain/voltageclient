package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

/**
 * PhaseTP — пошагово протаскивает игрока вниз сквозь блоки.
 * <p>
 * Включение = рывок: запоминаем X/Z и текущую высоту, дальше каждый тик
 * (с настраиваемой задержкой) опускаемся на «Шаг» и сразу отправляем
 * серверу позицию пакетом. Так сервер видит серию коротких перемещений
 * вниз, а не один телепорт на всю глубину.
 */
public final class PhaseTP extends Module {
   public static PhaseTP INSTANCE;

   private final SliderSetting depth = this.setting(new SliderSetting("Глубина", "Основное", 5.0, 1.0, 50.0, 0.5));
   private final SliderSetting step = this.setting(new SliderSetting("Шаг", "Основное", 0.3, 0.1, 2.0, 0.05));
   private final SliderSetting delay = this.setting(new SliderSetting("Задержка (тики)", "Основное", 1.0, 0.0, 10.0, 1.0));
   private final BooleanSetting autoDisable = this.setting(new BooleanSetting("Авто-выключение", "Основное", true));

   private Vec3 startPos;
   private double targetY;
   private double currentY;
   private boolean teleporting;
   private int tickCounter;

   public PhaseTP() {
      super("PhaseTP", "Пошагово протаскивает игрока вниз сквозь блоки", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.teleporting = false;
         return;
      }

      this.startPos = mc.player.position();
      this.currentY = this.startPos.y;
      this.targetY = this.startPos.y - this.depth.get();
      this.teleporting = true;
      this.tickCounter = 0;
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && this.startPos != null) {
         this.sendPosition(mc, this.startPos.x, this.currentY, this.startPos.z);
      }

      this.startPos = null;
      this.teleporting = false;
      this.tickCounter = 0;
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || !this.teleporting || this.startPos == null) {
         return;
      }

      int delayTicks = (int)Math.round(this.delay.get());
      if (delayTicks > 0) {
         if (++this.tickCounter < delayTicks) {
            return;
         }

         this.tickCounter = 0;
      }

      if (this.currentY <= this.targetY) {
         this.teleporting = false;
         if (this.autoDisable.get()) {
            this.setEnabled(false);
         }

         return;
      }

      double nextY = Math.max(this.targetY, this.currentY - this.step.get());
      mc.player.setPos(this.startPos.x, nextY, this.startPos.z);
      this.sendPosition(mc, this.startPos.x, nextY, this.startPos.z);
      this.currentY = nextY;
   }

   private void sendPosition(Minecraft mc, double x, double y, double z) {
      if (mc.getConnection() != null && mc.player != null) {
         mc.getConnection().send(new ServerboundMovePlayerPacket.Pos(x, y, z, false, mc.player.horizontalCollision));
      }
   }
}
