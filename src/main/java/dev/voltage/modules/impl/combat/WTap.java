package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.utils.combat.SprintManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class WTap extends Module {
   public static WTap INSTANCE;

   private final BooleanSetting onlyGround = this.setting(new BooleanSetting("Только на земле", "Основное", true));
   private final BooleanSetting fullCooldown = this.setting(new BooleanSetting("Только полный кулдаун", "Основное", true));

   public WTap() {
      super("WTap", "Сбрасывает спринт перед ударом для большего отброса", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   public void onAttack(Entity target) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !(target instanceof LivingEntity) || !mc.player.isSprinting()) {
         return;
      }

      if (this.onlyGround.get() && !mc.player.onGround()) {
         return;
      }

      if (this.fullCooldown.get() && mc.player.getAttackStrengthScale(0.0F) < 1.0F) {
         return;
      }

      SprintManager.requestReset(mc.player, null, false);
   }
}
