package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class AutoFish extends Module {
   public static AutoFish INSTANCE;
   private final BooleanSetting takeRod = this.setting(new BooleanSetting("Автоматически брать удочку", "Основное", true));
   private volatile boolean isCached = false;
   private boolean needCached = false;
   private int rodHotbarSlot = -1;
   private long lastActionTime = 0L;
   private volatile long catchTime = 0L;

   public AutoFish() {
      super("AutoFish", "Автоматизирует процесс рыбалки", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onDisable() {
      this.isCached = false;
      this.needCached = false;
      this.rodHotbarSlot = -1;
      this.lastActionTime = 0L;
      this.catchTime = 0L;
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         if (this.takeRod.get() && this.rodHotbarSlot == -1) {
            this.findBestFishingRodInHotbar();
         }

         if (this.rodHotbarSlot != -1 && mc.player.getInventory().getSelectedSlot() != this.rodHotbarSlot) {
            mc.player.getInventory().setSelectedSlot(this.rodHotbarSlot);
            if (mc.getConnection() != null) {
               mc.getConnection().send(new ServerboundSetCarriedItemPacket(this.rodHotbarSlot));
            }
         }

         long currentTime = System.currentTimeMillis();
         if (this.isCached && currentTime - this.catchTime >= 600L) {
            this.useFishingRod();
            this.isCached = false;
            this.needCached = true;
            this.lastActionTime = currentTime;
         }

         if (this.needCached && currentTime - this.lastActionTime >= 300L) {
            this.useFishingRod();
            this.needCached = false;
            this.lastActionTime = currentTime;
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundSoundPacket soundPacket && soundPacket.getSound().value() == SoundEvents.FISHING_BOBBER_SPLASH) {
         this.isCached = true;
         this.catchTime = System.currentTimeMillis();
      }
   }

   private void useFishingRod() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         if (this.rodHotbarSlot != -1 && this.rodHotbarSlot < 9) {
            ItemStack stack = mc.player.getInventory().getItem(this.rodHotbarSlot);
            if (stack.getItem() instanceof FishingRodItem) {
               if (mc.player.getInventory().getSelectedSlot() != this.rodHotbarSlot) {
                  mc.player.getInventory().setSelectedSlot(this.rodHotbarSlot);
                  if (mc.getConnection() != null) {
                     mc.getConnection().send(new ServerboundSetCarriedItemPacket(this.rodHotbarSlot));
                  }
               }

               mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            }
         }
      }
   }

   private void findBestFishingRodInHotbar() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         int bestRodSlot = -1;
         int maxEnchantments = -1;

         for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.getItem() instanceof FishingRodItem) {
               int enchantmentCount = stack.getEnchantments().size();
               if (enchantmentCount > maxEnchantments) {
                  maxEnchantments = enchantmentCount;
                  bestRodSlot = i;
               }
            }
         }

         if (bestRodSlot != -1) {
            this.rodHotbarSlot = bestRodSlot;
         }
      }
   }
}
