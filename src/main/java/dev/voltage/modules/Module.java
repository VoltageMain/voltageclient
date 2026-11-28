package dev.voltage.modules;

import dev.voltage.api.storages.ConfigStorage;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.ClientSettings;
import dev.voltage.modules.impl.render.ClientSounds;
import dev.voltage.modules.setting.Setting;
import dev.voltage.render.Renderer2D;
import dev.voltage.utils.client.NotificationManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public abstract class Module {
   private final String name;
   private final String description;
   private final String englishDescription;
   private final Category category;
   private final String group;
   private final List<Setting<?>> settings = new ArrayList<>();
   private boolean enabled;
   private boolean developerOnly;
   private int bind = -1;

   protected Module(String name, String description, Category category, String group) {
      this(name, description, null, category, group);
   }

   protected Module(String name, String description, String englishDescription, Category category, String group) {
      this.name = name;
      this.description = description;
      this.englishDescription = englishDescription;
      this.category = category;
      this.group = group;
   }

   protected final <T extends Setting<?>> T setting(T setting) {
      this.settings.add(setting);
      return setting;
   }

   public String name() {
      return this.name;
   }

   public String description() {
      if (this.englishDescription != null && ClientSettings.language() == ClientSettings.Language.ENGLISH) {
         return this.englishDescription;
      }

      return this.description;
   }

   public String englishDescription() {
      return this.englishDescription != null ? this.englishDescription : this.description;
   }

   public Category category() {
      return this.category;
   }

   public String group() {
      return this.group;
   }

   public List<Setting<?>> settings() {
      return Collections.unmodifiableList(this.settings);
   }

   /**
    * Тестовые модули: видны в GUI только при включённом режиме разработчика.
    */
   public Module setDeveloperOnly() {
      this.developerOnly = true;
      return this;
   }

   public boolean isDeveloperOnly() {
      return this.developerOnly;
   }

   public boolean hasSettings() {
      return this.settings.stream().anyMatch(Setting::visible);
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      if (this.enabled != enabled) {
         this.enabled = enabled;
         if (enabled) {
            this.onEnable();
         } else {
            this.onDisable();
         }

         try {
            boolean loading = ClientCore.INSTANCE.configStorage().isLoading();
            if (!loading) {
               NotificationManager.push(this.name, this.category.iconGlyph(), enabled);
            }
         } catch (Throwable ignored) {
            try {
               NotificationManager.push(this.name, this.category.iconGlyph(), enabled);
            } catch (Throwable var6) {
            }
         }

         try {
            ClientSounds.onModuleToggle(this, enabled);
         } catch (Throwable var5) {
         }

         try {
            if (!ClientCore.INSTANCE.configStorage().isLoading()) {
               ConfigStorage.saveActive();
            }
         } catch (Throwable var4) {
         }
      }
   }

   public void toggle() {
      this.setEnabled(!this.enabled);
   }

   /**
    * Включение/выключение без уведомлений и записи конфига — для
    * render-time мьютов других модулей (портированный LarpOverrides).
    */
   public void setEnabledSilent(boolean enabled) {
      if (this.enabled != enabled) {
         this.enabled = enabled;
         if (enabled) {
            this.onEnable();
         } else {
            this.onDisable();
         }
      }
   }

   public int bind() {
      return this.bind;
   }

   public void setBind(int bind) {
      this.bind = bind;

      try {
         if (!ClientCore.INSTANCE.configStorage().isLoading()) {
            ConfigStorage.saveActive();
         }
      } catch (Throwable var3) {
      }
   }

   public String bindLabel() {
      return this.bind == -1 ? "" : KeyNames.of(this.bind);
   }

   protected void onEnable() {
   }

   protected void onDisable() {
   }

   public void onClientTick() {
   }

   public void onClientTickStart() {
   }

   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
   }

   public void onKeyPress(int key) {
   }

   public void onMouseButton(int button, int action) {
   }

   public void onMoveInput(ClientInput input) {
   }

   public void onRender2DBackground(Renderer2D renderer, DeltaTracker deltaTracker) {
   }

   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
   }

   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
   }

   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
   }

   public void onAttack(Entity target) {
   }
}
