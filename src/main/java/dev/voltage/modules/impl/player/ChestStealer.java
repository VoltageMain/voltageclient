package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.Slot;

public class ChestStealer extends Module {
   public static ChestStealer INSTANCE;
   private final SliderSetting stealDelay = this.setting(new SliderSetting("Задержка", "Основное", 100.0, 0.0, 1000.0, 1.0));
   private final BooleanSetting randomize = this.setting(new BooleanSetting("Рандомизация", "Основное", false));
   private long lastStealTime = 0L;

   public ChestStealer() {
      super("ChestStealer", "Автоматически открывает сундуки и забирает из них предметы", Category.PLAYER, "Инвентарь");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         AbstractContainerMenu openContainer = mc.player.containerMenu;
         if (openContainer != null && openContainer != mc.player.inventoryMenu) {
            if (openContainer instanceof ChestMenu || openContainer instanceof HopperMenu) {
               long currentTime = System.currentTimeMillis();
               long delay = this.stealDelay.get().longValue();
               if (currentTime - this.lastStealTime >= delay) {
                  List<Slot> slots = openContainer.slots;
                  this.findValidItem(slots, openContainer).ifPresent(slot -> {
                     if (mc.player.containerMenu == openContainer) {
                        mc.gameMode.handleContainerInput(openContainer.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, mc.player);
                        this.lastStealTime = currentTime;
                     }
                  });
               }
            }
         }
      }
   }

   private Optional<Slot> findValidItem(List<Slot> slots, AbstractContainerMenu handler) {
      int containerSlotCount = this.getContainerSlotCount(handler);
      if (containerSlotCount > 0 && containerSlotCount <= slots.size()) {
         List<Slot> containerSlots = slots.subList(0, containerSlotCount);
         List<Slot> validSlots = new ArrayList<>();
         Minecraft mc = Minecraft.getInstance();

         for (Slot slot : containerSlots) {
            if (slot.hasItem() && !slot.getItem().isEmpty() && !mc.player.getCooldowns().isOnCooldown(slot.getItem())) {
               validSlots.add(slot);
            }
         }

         if (validSlots.isEmpty()) {
            return Optional.empty();
         } else if (this.randomize.get()) {
            int randomIndex = ThreadLocalRandom.current().nextInt(validSlots.size());
            return Optional.of(validSlots.get(randomIndex));
         } else {
            return Optional.of(validSlots.get(0));
         }
      } else {
         return Optional.empty();
      }
   }

   private int getContainerSlotCount(AbstractContainerMenu handler) {
      if (handler instanceof ChestMenu container) {
         Container inventory = container.getContainer();
         return inventory.getContainerSize();
      } else {
         return handler instanceof HopperMenu ? 5 : 0;
      }
   }

   @Override
   public void onDisable() {
      this.lastStealTime = 0L;
      super.onDisable();
   }
}
