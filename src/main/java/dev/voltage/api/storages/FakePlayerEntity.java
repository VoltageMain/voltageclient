package dev.voltage.api.storages;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class FakePlayerEntity extends RemotePlayer {
   public FakePlayerEntity(ClientLevel level, GameProfile profile) {
      super(level, profile);
      this.noPhysics = true;
      this.setNoGravity(true);
   }

   public boolean isPushable() {
      return false;
   }

   public boolean canCollideWith(Entity entity) {
      return false;
   }

   public void push(Entity entity) {
   }

   public void push(double x, double y, double z) {
   }

   public boolean isPickable() {
      return true;
   }

   public void doWaterSplashEffect() {
   }

   public boolean isPushedByFluid() {
      return false;
   }

   public void tick() {
      super.tick();
      if (!this.isRemoved()) {
         if (this.getHealth() <= 0.0F) {
            this.setHealth(this.getMaxHealth());
            this.hurtTime = 0;
            this.handleEntityEvent((byte)35);
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         }
      }
   }
}
