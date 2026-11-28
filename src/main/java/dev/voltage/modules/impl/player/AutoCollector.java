package dev.voltage.modules.impl.player;

import dev.voltage.gui.AutoCollectorScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.collector.AutoCollectorTask;
import dev.voltage.modules.impl.player.collector.CollectorPreset;
import dev.voltage.modules.impl.player.collector.CollectorStorage;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import net.minecraft.client.Minecraft;

public final class AutoCollector extends Module {
   public static AutoCollector INSTANCE;
   private final BindSetting menuKey = this.setting(new BindSetting("Кнопка меню", "Основное", -1));
   private final BooleanSetting autoBuy = this.setting(new BooleanSetting("Авто-скупка (/ah)", "Основное", true));
   private final BooleanSetting autoSort = this.setting(new BooleanSetting("Авто-раскладка", "Основное", true));
   private final BooleanSetting autoArmor = this.setting(new BooleanSetting("Надевать броню", "Основное", true));
   private final SliderSetting searchDelay = this.setting(new SliderSetting("Задержка поиска (/ah)", "Тайминги", 600.0, 100.0, 3000.0, 50.0));
   private final SliderSetting buyDelay = this.setting(new SliderSetting("Задержка покупки", "Тайминги", 300.0, 50.0, 2000.0, 25.0));
   private final SliderSetting sortDelay = this.setting(new SliderSetting("Задержка раскладки", "Тайминги", 80.0, 20.0, 500.0, 10.0));
   private final SliderSetting maxPrice = this.setting(new SliderSetting("Макс. цена за лот", "Экономика", 0.0, 0.0, 1000000.0, 100.0));
   private final ActionSetting openGui = this.setting(new ActionSetting("Открыть меню", "Основное", this::openMenu));
   private AutoCollectorTask currentTask;

   public AutoCollector() {
      super("AutoCollector", "Автоматическая скупка предметов по пресету на аукционе и раскладка по слотам", Category.PLAYER, "Инвентарь");
      INSTANCE = this;
   }

   public void openMenu() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null) {
         mc.gui.setScreen(new AutoCollectorScreen());
      }
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key != -1 && key == this.menuKey.get() && mc.player != null && mc.level != null && mc.gui.screen() == null) {
         this.openMenu();
      }
   }

   @Override
   public void onClientTick() {
      if (this.currentTask != null && this.currentTask.isRunning()) {
         this.currentTask.tick();
      }
   }

   public void toggleCollection(CollectorPreset preset) {
      if (this.currentTask != null && this.currentTask.isRunning()) {
         this.currentTask.stop();
         this.currentTask = null;
         NotificationManager.notify("AutoCollector остановлен", NotificationManager.Kind.OFF);
      } else {
         if (preset == null) {
            preset = CollectorStorage.INSTANCE.getActivePreset();
         }

         if (preset == null) {
            NotificationManager.fail("Выберите или создайте пресет для сбора!");
         } else {
            if (!this.isEnabled()) {
               this.setEnabled(true);
            }

            this.currentTask = new AutoCollectorTask(
               preset,
               this.autoBuy.get(),
               this.autoSort.get(),
               this.autoArmor.get(),
               this.searchDelay.get().longValue(),
               this.buyDelay.get().longValue(),
               this.sortDelay.get().longValue(),
               this.maxPrice.get()
            );
            this.currentTask.start();
         }
      }
   }

   public AutoCollectorTask getCurrentTask() {
      return this.currentTask;
   }

   @Override
   protected void onDisable() {
      if (this.currentTask != null) {
         this.currentTask.stop();
         this.currentTask = null;
      }

      super.onDisable();
   }
}
