package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

public class AntiBot extends Module {
   public static AntiBot INSTANCE;
   public static final List<Entity> isBot = new ArrayList<>();

   public AntiBot() {
      super("AntiBot", "Определяет ботов на сервере", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      this.newMatrix();
   }

   public void newMatrix() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Player player && player != mc.player) {
               if (player.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                  || player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                  || player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                  || player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                  || !player.getItemBySlot(EquipmentSlot.FEET).isEnchantable()
                  || !player.getItemBySlot(EquipmentSlot.LEGS).isEnchantable()
                  || !player.getItemBySlot(EquipmentSlot.CHEST).isEnchantable()
                  || !player.getItemBySlot(EquipmentSlot.HEAD).isEnchantable()
                  || !player.getOffhandItem().isEmpty()
                  || !player.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS)
                     && !player.getItemBySlot(EquipmentSlot.LEGS).is(Items.LEATHER_LEGGINGS)
                     && !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE)
                     && !player.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)
                     && !player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS)
                     && !player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS)
                     && !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
                     && !player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                  || player.getMainHandItem().isEmpty()
                  || player.getItemBySlot(EquipmentSlot.FEET).isDamaged()
                  || player.getItemBySlot(EquipmentSlot.LEGS).isDamaged()
                  || player.getItemBySlot(EquipmentSlot.CHEST).isDamaged()
                  || player.getItemBySlot(EquipmentSlot.HEAD).isDamaged()
                  || player.getFoodData().getFoodLevel() != 20) {
                  isBot.remove(player);
               } else if (!isBot.contains(player)) {
                  isBot.add(player);
               }
            }
         }
      }
   }

   public static boolean checkBot(LivingEntity entity) {
      return INSTANCE != null && INSTANCE.isEnabled() ? entity instanceof Player && isBot.contains(entity) : false;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      isBot.clear();
   }
}
