package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.autoah.AutoAhSellManager;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;

public final class AutoAhSell extends Module {
   public static AutoAhSell INSTANCE;
   private final ModeSetting pricingMode = this.setting(
      new ModeSetting("Режим цены", "Основное", "Самая дешёвая", "Самая дешёвая", "Средняя", "Медиана", "Выгодная (Умная)", "Демпинг (Мин - 1)")
   );
   private final BooleanSetting respectDurability = this.setting(new BooleanSetting("Учитывать прочность", "Основное", true));
   private final SliderSetting discountPercent = this.setting(new SliderSetting("Скидка (%)", "Основное", 0.0, 0.0, 50.0, 1.0));
   private final SliderSetting scanDelay = this.setting(new SliderSetting("Задержка сканирования", "Тайминги", 200.0, 50.0, 1000.0, 25.0));
   private final BindSetting sellKey = this.setting(new BindSetting("Кнопка продажи", "Основное", -1));
   private final ActionSetting triggerAction = this.setting(new ActionSetting("Оценить и продать", "Основное", this::triggerSell));

   public AutoAhSell() {
      super("AutoAhSell", "Автоматическая оценка рыночной цены на аукционе (/ah) по прочности и выставление на продажу", Category.PLAYER, "Аукцион");
      INSTANCE = this;
   }

   public void triggerSell() {
      AutoAhSellManager.INSTANCE.startAutoAh();
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key != -1 && key == this.sellKey.get() && mc.player != null && mc.level != null && mc.gui.screen() == null) {
         this.triggerSell();
      }
   }

   public String getPricingMode() {
      return this.pricingMode.get();
   }

   public boolean isRespectDurability() {
      return this.respectDurability.get();
   }

   public double getDiscountPercent() {
      return this.discountPercent.get();
   }

   public long getScanDelay() {
      return this.scanDelay.get().longValue();
   }
}
