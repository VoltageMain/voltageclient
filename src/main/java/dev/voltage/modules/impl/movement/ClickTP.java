package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ClickTP extends Module {
   public static ClickTP INSTANCE;

   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Основное", 100.0, 1.0, 200.0, 1.0));

   public ClickTP() {
      super("ClickTP", "Телепортация в точку взгляда по правому клику", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   public void onMouseButton(int button, int action) {
      Minecraft mc = Minecraft.getInstance();
      if (button != 1 || action != 1 || mc.player == null || mc.level == null || mc.gui.screen() != null) {
         return;
      }

      HitResult hit = mc.player.pick(this.range.get(), 0.0F, false);
      if (hit.getType() != HitResult.Type.BLOCK) {
         return;
      }

      Vec3 location = ((BlockHitResult)hit).getLocation();
      mc.player.setPos(location.x, location.y + 1.0, location.z);
   }
}
