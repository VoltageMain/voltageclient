package dev.voltage.utils.prediction;

import dev.voltage.utils.player.InventoryUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FallPredictor {
   public static float predictFallDamage(Player player, int futureTicks) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 pos = player.position();
      Vec3 vel = player.getDeltaMovement();
      AABB bbox = player.getBoundingBox();
      double fallDist = 0.0;

      for (int t = 0; t < futureTicks; t++) {
         vel = vel.add(0.0, -0.08, 0.0).scale(0.98);
         pos = pos.add(vel);
         bbox = bbox.move(vel);
         if (mc.level != null && !mc.level.noCollision(bbox.move(0.0, -0.001, 0.0))) {
            break;
         }

         if (vel.y < 0.0) {
            fallDist -= vel.y;
         }
      }

      float raw = (float)fallDist;
      if (raw <= 3.0F) {
         return 0.0F;
      }

      int distanceBlocks = Mth.floor(raw - 3.0F);
      float damage = distanceBlocks;
      ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
      int ffLevel = InventoryUtils.getEnchantmentLevel(boots, Enchantments.FEATHER_FALLING);
      if (ffLevel > 0) {
         damage = Math.max(damage - damage * 0.15F * ffLevel, 0.0F);
      }

      return player.hasEffect(MobEffects.SLOW_FALLING) ? 0.0F : damage;
   }

   private FallPredictor() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
