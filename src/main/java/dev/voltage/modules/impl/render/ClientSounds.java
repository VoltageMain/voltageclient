package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ClientSounds extends Module {
   public static ClientSounds INSTANCE;
   private static final String[] PACKS = new String[]{"Akrien", "Blop", "Celestial", "Nursultan", "Smooth", "Tech"};
   public final ModeSetting sound = this.setting(new ModeSetting("Звук", "Основное", "Akrien", PACKS));
   public final SliderSetting volume = this.setting(new SliderSetting("Громкость", "Основное", 1.0, 0.0, 1.0, 0.05));

   public ClientSounds() {
      super("ClientSounds", "Звуки включения/выключения модулей (on/off).", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
   }

   public static void onModuleToggle(Module module, boolean enabled) {
      ClientSounds self = INSTANCE;
      if (self != null) {
         try {
            if (ClientCore.INSTANCE.configStorage().isLoading()) {
               return;
            }
         } catch (Throwable var4) {
         }

         if (module == self || self.isEnabled()) {
            self.play(enabled);
         }
      }
   }

   private void play(boolean enabled) {
      float vol = this.volume.get().floatValue();
      if (!(vol <= 0.0F)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getSoundManager() != null) {
            String pack = this.sound.get().toLowerCase(Locale.ROOT);
            String suffix = enabled ? "on" : "off";
            Identifier id = Identifier.fromNamespaceAndPath("voltage", pack + "_" + suffix);
            SoundEvent event = SoundEvent.createVariableRangeEvent(id);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0F, vol));
         }
      }
   }
}
