package dev.voltage;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.voltage.api.storages.ConfigStorage;
import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.AccountManager;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.VoltageMainMenuScreen;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.ClientSettings;
import dev.voltage.gui.hud.GpsOverlay;
import dev.voltage.gui.theme.Theme;
import dev.voltage.integrations.discord.DiscordRichPresence;
import dev.voltage.integrations.session.SessionInfo;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.TriggerBot;
import dev.voltage.modules.impl.combat.aura.neuro.NeuroRecorder;
import dev.voltage.modules.impl.player.autoah.AutoAhSellManager;
import dev.voltage.modules.impl.player.autobuy.TelegramAutoBuyBot;
import dev.voltage.modules.impl.render.JumpCircle;
import dev.voltage.modules.impl.render.KillEffect;
import dev.voltage.modules.impl.render.TNTBoom;
import dev.voltage.modules.impl.render.TargetESP;
import dev.voltage.modules.impl.render.TargetHud;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.blur.DualKawaseBlur;
import dev.voltage.render.chroma.ChromaRenderer;
import dev.voltage.render.colorplus.ColorPlusRenderer;
import dev.voltage.render.fog.VolumetricFogRenderer;
import dev.voltage.render.motionblur.MotionBlurRenderer;
import dev.voltage.render.raytrace.RayTraceRenderer;
import dev.voltage.render.saturation.SaturationRenderer;
import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.ServerUtil;
import java.lang.reflect.Field;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.AllowChat;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.AfterOpaqueTerrain;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.CollectSubmits;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.EndMain;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Voltage implements ClientModInitializer {
   public static final String MOD_ID = "voltage";
   public static final Logger LOGGER = LoggerFactory.getLogger("Voltage");
   private KeyMapping openGui;
   private DiscordRichPresence discordRichPresence;
   private boolean wasRightShiftPressed = false;
   private boolean restoreSavedAccount = true;

   private static Key getBoundKey(KeyMapping mapping) {
      for (Field field : KeyMapping.class.getDeclaredFields()) {
         if (field.getType() == Key.class) {
            try {
               field.setAccessible(true);
               return (Key)field.get(mapping);
            } catch (Exception var6) {
            }
         }
      }

      return mapping.getDefaultKey();
   }

   public static void renderModules(GuiGraphicsExtractor extractor, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.level != null && mc.player != null) {
         Renderer2D renderer = new Renderer2D(extractor, 1.0F);

         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (shouldDispatchModule(module)) {
               module.onRender2DBackground(renderer, deltaTracker);
               module.onRender2D(renderer, deltaTracker);
            }
         }
      }
   }

   private static boolean shouldDispatchModule(Module module) {
      if (module.isEnabled()) {
         return true;
      } else if (module instanceof TargetESP) {
         return TriggerBot.shouldShowTargetESP();
      } else {
         return module instanceof TargetHud ? TriggerBot.shouldShowTargetHUD() : false;
      }
   }

   public void onInitializeClient() {
      SessionInfo.init();
      this.discordRichPresence = new DiscordRichPresence();
      this.discordRichPresence.start();
      ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)client -> {
         this.loadStartupConfig();
      });
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> {
         ConfigStorage.saveActive();
         this.discordRichPresence.stop();
         ColorPlusRenderer.cleanup();
         TelegramAutoBuyBot.INSTANCE.shutdown();
      });
      UiPipelines.init();
      HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("voltage", "modules_overlay"), new HudElement() {
         public void extractRenderState(GuiGraphicsExtractor extractor, DeltaTracker deltaTracker) {
            Voltage.renderModules(extractor, deltaTracker);
            extractor.guiRenderState.nextStratum();
         }
      });
      HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("voltage", "gps_overlay"), new GpsOverlay());
      ClientSendMessageEvents.ALLOW_CHAT.register((AllowChat)message -> {
         String prefix = ClientCore.INSTANCE.commandStorage().getPrefix();
         if (!message.startsWith(prefix)) {
            return true;
         }

         try {
            String cmdString = message.substring(prefix.length()).trim();
            if (cmdString.isEmpty() || cmdString.equalsIgnoreCase("help")) {
               ChatUtils.sendMessage("§bСписок команд клиента:");
               ChatUtils.sendMessage(" §7.bind §f- привязка модулей к клавишам");
               ChatUtils.sendMessage(" §7.config §f- управление конфигурациями");
               ChatUtils.sendMessage(" §7.friend §f- список друзей");
               ChatUtils.sendMessage(" §7.gps §f- навигация по координатам");
               ChatUtils.sendMessage(" §7.vclip §f- вертикальный клип");
               ChatUtils.sendMessage(" §7.fakeplayer §f- спавн фейк-игрока");
               ChatUtils.sendMessage(" §7.rct §f- перезаход на сервер/анархию");
               ChatUtils.sendMessage(" §7.ah §f- автопродажа на аукционе");
               ChatUtils.sendMessage(" §7.lyrics §f- 3D караоке");
               ChatUtils.sendMessage(" §7.neuro §f- запись и обучение ротаций");
               return false;
            }

            ClientCore.INSTANCE.commandStorage().getDispatcher().execute(cmdString, ClientCore.INSTANCE.commandStorage().getSource());
         } catch (CommandSyntaxException e) {
            ChatUtils.sendMessage("§cОшибка синтаксиса команды! Используйте §f.help §cдля списка команд.");
         } catch (Exception e) {
            ChatUtils.sendMessage("§cОшибка при выполнении команды: " + e.getMessage());
            e.printStackTrace();
         }

         return false;
      });
      ClientCore.INSTANCE.modules();
      this.registerModuleDispatch();

      ClientSettings.load();
      LOGGER.info(
         "Loaded UI preferences: theme={}, uiScale={}, glassDensity={}, blurStrength={}",
         new Object[]{Theme.currentTheme.name(), ClientSettings.uiScale(), ClientSettings.glassDensity(), ClientSettings.blurStrength()}
      );
      // Chroma красит только блоки: хук срабатывает после непрозрачного terrain'а,
      // но до отрисовки сущностей, поэтому игроки/мобы/неб остаются цветными.
      LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register((AfterOpaqueTerrain)context -> {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() != null) {
            try {
               ChromaRenderer.apply(mc.gameRenderer.mainRenderTarget());
            } catch (Throwable t) {
               LOGGER.error("Chroma pass error: {}", t.getMessage());
            }
         }
      });
      LevelRenderEvents.END_MAIN.register((EndMain)context -> {
         Minecraft mc = Minecraft.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() != null) {
            RenderTarget main = mc.gameRenderer.mainRenderTarget();
            RayTraceRenderer.apply(main);
            VolumetricFogRenderer.apply(main);
            ColorPlusRenderer.apply(main);

            for (Module module : ClientCore.INSTANCE.modules().modules()) {
               if (module.isEnabled()) {
                  try {
                     if (module instanceof JumpCircle jumpCircles) {
                        jumpCircles.renderShader();
                     } else if (module instanceof TNTBoom tntBoom) {
                        tntBoom.renderShader();
                     } else if (module instanceof KillEffect killEffect) {
                        killEffect.renderShader();
                     }
                  } catch (Throwable t) {
                     LOGGER.error("Error rendering module shader in END_MAIN: {}", module.name(), t);
                  }
               }
            }

            SaturationRenderer.apply(main);
            MotionBlurRenderer.applyEndMain(main);
         }
      });
      this.openGui = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.voltage.open_gui", Type.KEYSYM, 344, Category.MISC));
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)client -> {
               if (client.gui.screen() instanceof TitleScreen) {
                  client.setScreenAndShow(new VoltageMainMenuScreen());
               } else {
                  if (this.restoreSavedAccount && client.getUser() != null) {
                     AccountManager.INSTANCE.restoreLastUsed();
                     this.restoreSavedAccount = false;
                  }

                  while (this.openGui.consumeClick()) {
                  }

                  if (client.getWindow() != null) {
                     Key boundKey = getBoundKey(this.openGui);
                     int keyCode = boundKey.getValue();
                     boolean isPressed = false;
                     if (boundKey.getType() == Type.KEYSYM) {
                        isPressed = InputConstants.isKeyDown(client.getWindow(), keyCode);
                     } else if (boundKey.getType() == Type.MOUSE) {
                        isPressed = GLFW.glfwGetMouseButton(client.getWindow().handle(), keyCode) == 1;
                     }

                     if (isPressed
                        && client.level != null
                        && client.player != null
                        && client.gui.screen() == null
                        && !this.wasRightShiftPressed
                        && !(client.gui.screen() instanceof ClickGuiScreen)) {
                        if (!ClientSettings.fpsBoost()) {
                           DualKawaseBlur.prime(ClientSettings.blurStrength());
                        }

                        client.gui.setScreen(new ClickGuiScreen());
                     }

                     this.wasRightShiftPressed = isPressed;
                  }
               }
            }
         );
      LOGGER.info("Voltage Web GUI loaded for Minecraft {}", "Voltage Client");
   }

   private void loadStartupConfig() {
      ConfigStorage storage = ClientCore.INSTANCE.configStorage();
      String name = storage.resolveStartupConfig();

      if (name == null) {
         try {
            storage.saveConfig("autocfg");
            LOGGER.info("Created new auto-configuration: autocfg.voltage");
         } catch (Exception e) {
            LOGGER.error("Failed to create auto-configuration", e);
         }

         return;
      }

      try {
         storage.loadConfig(name);
         LOGGER.info("Successfully loaded configuration: {}.voltage", name);
      } catch (Exception e) {
         LOGGER.error("Failed to load configuration '{}'", name, e);
      }
   }

   private void registerModuleDispatch() {
      ClientTickEvents.START_CLIENT_TICK.register((StartTick)client -> {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onClientTickStart();
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         ClientCore.INSTANCE.fakePlayers().prune();
         NeuroRecorder.INSTANCE.tick();
         RotationStorage.instance.tick();
         ClientCore.INSTANCE.configStorage().tick();
         ServerUtil.tick();
         ClientCore.INSTANCE.rct().tick();
         TelegramAutoBuyBot.INSTANCE.tick();
         AutoAhSellManager.INSTANCE.tick();

         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (module.isEnabled()) {
               module.onClientTick();
            }
         }
      });
      LevelRenderEvents.COLLECT_SUBMITS.register((CollectSubmits)context -> {
         for (Module module : ClientCore.INSTANCE.modules().modules()) {
            if (shouldDispatchModule(module)) {
               module.onWorldRender(context.poseStack(), context.submitNodeCollector());
            }
         }
      });
   }
}
