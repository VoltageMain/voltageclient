package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Velocity: контроль отдачи от ударов (ClientboundSetEntityMotion на себя).
 * Отмена — полное игнорирование, Уменьшение — масштабирование в процентах.
 */
public final class Velocity extends Module {
   public static Velocity INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Отмена", "Отмена", "Уменьшение"));
   private final SliderSetting horizontal = this.setting(
      new SliderSetting("Горизонталь %", "Основное", 40.0, 0.0, 100.0, 5.0).visibleWhen(() -> this.mode.is("Уменьшение"))
   );
   private final SliderSetting vertical = this.setting(
      new SliderSetting("Вертикаль %", "Основное", 60.0, 0.0, 100.0, 5.0).visibleWhen(() -> this.mode.is("Уменьшение"))
   );

   public Velocity() {
      super("Velocity", "Отменяет или уменьшает отдачу от ударов", Category.COMBAT, "Функции");
      INSTANCE = this;
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (!(packet instanceof ClientboundSetEntityMotionPacket motion)) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || motion.id() != mc.player.getId()) {
         return;
      }

      if (this.mode.is("Отмена")) {
         ci.cancel();
      } else if (this.mode.is("Уменьшение")) {
         Vec3 movement = motion.movement();
         double h = this.horizontal.get() / 100.0;
         double v = this.vertical.get() / 100.0;
         ci.cancel();
         mc.player.setDeltaMovement(movement.x * h, movement.y * v, movement.z * h);
      }
   }
}
