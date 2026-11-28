package dev.voltage.modules.impl.player;

import dev.voltage.gui.AutoBuyScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.autobuy.AutoBuyController;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class AutoBuy extends Module {
   public static AutoBuy INSTANCE;
   private final ModeSetting mode = this.setting(
      new ModeSetting("Режим работы", "Основное", "Главная страница (/ah)", "Главная страница (/ah)", "Поиск по очереди (/ah search)")
   );
   private final SliderSetting defaultDiscount = this.setting(new SliderSetting("Скидка от рынка (%)", "Экономика", 30.0, 5.0, 70.0, 5.0));
   private final SliderSetting minDurability = this.setting(new SliderSetting("Мин. прочность (ед)", "Броня", 230.0, 0.0, 1000.0, 10.0));
   private final BooleanSetting autoRefresh = this.setting(new BooleanSetting("Авто-обновление (Изумруд)", "Основное", true));
   private final SliderSetting refreshDelay = this.setting(new SliderSetting("Задержка обновления", "Тайминги", 350.0, 100.0, 2000.0, 25.0));
   private final SliderSetting buyDelay = this.setting(new SliderSetting("Задержка покупки", "Тайминги", 200.0, 50.0, 1500.0, 25.0));
   private final SliderSetting searchSwitchDelay = this.setting(new SliderSetting("Время на предмет (сек)", "Тайминги", 3.0, 1.0, 10.0, 0.5));
   private final BooleanSetting cameraRotate = this.setting(new BooleanSetting("Вращение камеры", "Камера", true));
   private final SliderSetting rotatePause = this.setting(new SliderSetting("Пауза вращения (сек)", "Камера", 2.0, 0.5, 10.0, 0.5));
   private final BooleanSetting autoSell = this.setting(new BooleanSetting("Авто-продажа", "Автоселл", false));
   private final SliderSetting autoSellInterval = this.setting(new SliderSetting("Интервал (мин)", "Автоселл", 30.0, 1.0, 120.0, 1.0));
   private final BooleanSetting autoPay = this.setting(new BooleanSetting("Авто-Pay", "Авто-Pay", false));
   private final TextSetting autoPayTarget = this.setting(new TextSetting("Ник получателя", "Авто-Pay", ""));
   private final SliderSetting autoPayInterval = this.setting(new SliderSetting("Интервал Pay (мин)", "Авто-Pay", 15.0, 1.0, 120.0, 1.0));
   private final BindSetting openKey = this.setting(new BindSetting("Кнопка меню", "Основное", -1));
   private final ActionSetting openGui = this.setting(new ActionSetting("Открыть редактор", "Основное", this::openScreen));

   public AutoBuy() {
      super("AutoBuy", "Автоматическая скупка выгодных предметов на аукционе HolyWorld с умным парсером цен, скидок и прочности", Category.PLAYER, "Аукцион");
      INSTANCE = this;
   }

   public void openScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null) {
         mc.gui.setScreen(new AutoBuyScreen());
      }
   }

   @Override
   public void onKeyPress(int key) {
      Minecraft mc = Minecraft.getInstance();
      if (key != -1 && key == this.openKey.get() && mc.player != null && mc.level != null && mc.gui.screen() == null) {
         this.openScreen();
      }
   }

   @Override
   protected void onEnable() {
      AutoBuyController.INSTANCE.onEnable();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      AutoBuyController.INSTANCE.onDisable();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      if (this.isEnabled()) {
         AutoBuyController.INSTANCE.tick();
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.isEnabled()) {
         if (packet instanceof ClientboundSystemChatPacket chatPacket) {
            String text = chatPacket.content().getString();
            AutoBuyController.INSTANCE.onChatMessage(text);
         } else if (packet instanceof ClientboundPlayerChatPacket playerChat) {
            String text = playerChat.unsignedContent() != null ? playerChat.unsignedContent().getString() : playerChat.body().content();
            AutoBuyController.INSTANCE.onChatMessage(text);
         } else if (packet instanceof ClientboundDisguisedChatPacket disguised) {
            String text = disguised.message().getString();
            AutoBuyController.INSTANCE.onChatMessage(text);
         }
      }
   }

   public String getMode() {
      return this.mode.get();
   }

   public double getDefaultDiscount() {
      return this.defaultDiscount.get();
   }

   public void setDefaultDiscount(double discount) {
      this.defaultDiscount.set(discount);
   }

   public double getMinDurability() {
      return this.minDurability.get();
   }

   public void setMinDurability(double durability) {
      this.minDurability.set(durability);
   }

   public boolean isAutoRefresh() {
      return this.autoRefresh.get();
   }

   public long getRefreshDelay() {
      return this.refreshDelay.get().longValue();
   }

   public long getBuyDelay() {
      return this.buyDelay.get().longValue();
   }

   public double getSearchSwitchDelay() {
      return this.searchSwitchDelay.get();
   }

   public boolean isCameraRotate() {
      return this.cameraRotate.get();
   }

   public double getRotatePause() {
      return this.rotatePause.get();
   }

   public boolean isAutoSell() {
      return this.autoSell.get();
   }

   public double getAutoSellInterval() {
      return this.autoSellInterval.get();
   }

   public boolean isAutoPay() {
      return this.autoPay.get();
   }

   public String getAutoPayTarget() {
      return this.autoPayTarget.get();
   }

   public double getAutoPayInterval() {
      return this.autoPayInterval.get();
   }

   public void setAutoSell(boolean v) {
      this.autoSell.set(v);
   }

   public void setAutoPay(boolean v) {
      this.autoPay.set(v);
   }

   public void setAutoPayTarget(String target) {
      this.autoPayTarget.set(target);
   }

   public void setAutoRefresh(boolean v) {
      this.autoRefresh.set(v);
   }

   public void setCameraRotate(boolean v) {
      this.cameraRotate.set(v);
   }
}
