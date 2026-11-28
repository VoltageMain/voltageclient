package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.KeyNames;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.misc.ServerHelper;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemCooldowns.CooldownInstance;

public final class ServerBinds extends Module {
   public static ServerBinds INSTANCE;
   private static final float ITEM_SPACING = 2.0F;
   private static final float ELEMENT_HEIGHT = 16.0F;
   private static final float ELEMENT_EXTRA_WIDTH = 24.0F;
   private static final float ICON_SCALE = 0.7F;
   private static final float KEY_SIZE = 9.0F;
   private static final long ANIM_MS = 150L;
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 200.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 8.0, 0.0, 30.0, 0.5));
   public final BooleanSetting cooldownTimer = this.setting(new BooleanSetting("Таймер КД", "Main", true));
   private final Map<String, ServerBinds.HudAnim> itemAnimations = new HashMap<>();
   private final Map<String, ServerBinds.CooldownAnimState> cooldownStates = new HashMap<>();
   private long lastFrameNano = System.nanoTime();
   private boolean dragging = false;
   private float dragOffsetX = 0.0F;
   private float dragOffsetY = 0.0F;
   private float currentWidth = 0.0F;
   private float currentHeight = 0.0F;

   public ServerBinds() {
      super("ServerBinds", "Показывает бинды ServerHelper с иконками предметов.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
      this.setEnabled(true);
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public void setX(float x) {
      this.xCoord.set(x);
   }

   public float y() {
      return this.yCoord.get().floatValue();
   }

   public void setY(float y) {
      this.yCoord.set(y);
   }

   public float width() {
      return this.currentWidth;
   }

   public float height() {
      return this.currentHeight;
   }

   public boolean isDragging() {
      return this.dragging;
   }

   public void setDragging(boolean dragging) {
      this.dragging = dragging;
   }

   public float getDragOffsetX() {
      return this.dragOffsetX;
   }

   public void setDragOffsetX(float dragOffsetX) {
      this.dragOffsetX = dragOffsetX;
   }

   public float getDragOffsetY() {
      return this.dragOffsetY;
   }

   public void setDragOffsetY(float dragOffsetY) {
      this.dragOffsetY = dragOffsetY;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      long nowNano = System.nanoTime();
      float dt = (float)(nowNano - this.lastFrameNano) / 1.0E9F;
      this.lastFrameNano = nowNano;
      dt = Math.max(1.0E-4F, Math.min(0.1F, dt));
      List<ServerBinds.BindEntry> binds = this.getVisibleBinds();
      this.updateAnimations(binds);
      Minecraft mc = Minecraft.getInstance();
      boolean showExample = binds.isEmpty() && this.itemAnimations.isEmpty() && mc.gui != null && mc.gui.screen() instanceof ChatScreen;
      List<ServerBinds.BindEntry> renderList = binds;
      if (showExample) {
         renderList = exampleBinds();

         for (ServerBinds.BindEntry entry : renderList) {
            this.itemAnimations.putIfAbsent(entry.animKey(), new ServerBinds.HudAnim(1.0F, 150L));
            this.itemAnimations.get(entry.animKey()).setTarget(1.0F);
         }
      }

      if (renderList.isEmpty() && this.itemAnimations.isEmpty()) {
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
      } else {
         float x = Math.round(this.x());
         float y = Math.round(this.y());
         float offsetX = 0.0F;
         if (!ClickGuiScreen.isOccludedByWindow(x, y, this.currentWidth, this.currentHeight)) {
            List<ServerBinds.BindEntry> drawOrder = new ArrayList<>(renderList);
            if (!showExample) {
               for (Entry<String, ServerBinds.HudAnim> animEntry : this.itemAnimations.entrySet()) {
                  boolean already = false;

                  for (ServerBinds.BindEntry b : drawOrder) {
                     if (b.animKey().equals(animEntry.getKey())) {
                        already = true;
                        break;
                     }
                  }

                  if (!already && animEntry.getValue().get() > 0.01F) {
                  }
               }
            }

            for (ServerBinds.BindEntry bind : drawOrder) {
               float animation = this.getAnimation(bind);
               if (!(animation < 0.01F)) {
                  String keyName = prettyKey(bind.key());
                  float keyWidth = Math.max(9.0F, Fonts.SUISSE.width(keyName, 9.0F));
                  float elementWidth = keyWidth + 24.0F;
                  float currentX = x + offsetX;
                  float radius = this.rounding.get().floatValue();
                  int panelAlpha = Math.round(185.0F * animation);
                  int dividerAlpha = Math.min(35, Math.round(35.0F * animation));
                  int textAlpha = Math.min(255, Math.round(255.0F * animation));
                  renderer.blurRect(this.liquid.get(), currentX, y, elementWidth, 16.0F, radius, ColorUtil.rgba(7, 7, 7, panelAlpha));
                  ItemStack stack = null;

                  try {
                     stack = new ItemStack(bind.item(), Math.max(1, this.countItem(bind.item())));
                     float iconX = currentX + 3.0F;
                     float iconY = y + 2.4F;
                     renderer.itemOnly(stack, iconX, iconY, 0.7F);
                  } catch (Throwable var38) {
                  }

                  renderer.rect(currentX + 16.5F, y + 4.5F, 0.5F, 7.0F, ColorUtil.rgba(255, 255, 255, dividerAlpha));
                  float textX = currentX + 20.0F;
                  float midY = y + 8.0F;
                  FontAlign.drawAtMid(Fonts.SUISSE, renderer, keyName, textX, midY, 9.0F, ColorUtil.rgba(255, 255, 255, textAlpha), 0.36F);
                  if (this.cooldownTimer.get()) {
                     ServerBinds.CooldownInfo cd = this.getCooldownInfo(stack, showExample, bind.name());
                     ServerBinds.CooldownAnimState cdAnim = this.cooldownStates.computeIfAbsent(bind.animKey(), k -> new ServerBinds.CooldownAnimState());
                     cdAnim.update(cd.active(), cd.remainingSec(), dt);
                     float cdBlur = cdAnim.blur();
                     float midX = currentX + elementWidth * 0.5F;
                     if (cdBlur > 0.01F) {
                        renderer.hudSuperellipseBlur(
                           this.liquid.get(),
                           currentX,
                           y,
                           elementWidth,
                           16.0F,
                           radius,
                           cdBlur * 16.0F,
                           ColorUtil.rgba(6, 8, 12, Math.round(210.0F * cdBlur * animation))
                        );
                        renderer.rounded(currentX, y, elementWidth, 16.0F, radius, ColorUtil.rgba(6, 8, 12, Math.round(140.0F * cdBlur * animation)));
                        String timeStr = formatCooldownTime(cd.remainingSec());
                        float baseSize = timeStr.length() > 4 ? 7.5F : (timeStr.length() > 3 ? 8.2F : 9.0F);
                        float textScale = cdAnim.scale() * (1.0F + 0.1F * cdAnim.secondPulse);
                        float finalSize = baseSize * textScale;
                        float tw = Fonts.SUISSE.width(timeStr, finalSize);
                        float numX = midX - tw * 0.5F;
                        FontAlign.drawAtMid(
                           Fonts.SUISSE,
                           renderer,
                           timeStr,
                           numX + 0.5F,
                           midY + 0.5F,
                           finalSize,
                           ColorUtil.rgba(0, 0, 0, Math.round(190.0F * cdBlur * animation)),
                           0.36F
                        );
                        FontAlign.drawAtMid(
                           Fonts.SUISSE,
                           renderer,
                           timeStr,
                           numX,
                           midY,
                           finalSize,
                           ColorUtil.rgba(255, 255, 255, Math.round(255.0F * cdBlur * animation)),
                           0.36F
                        );
                     }

                     if (cdAnim.finishFlash > 0.01F) {
                        int flashAlpha = Math.round(180.0F * cdAnim.finishFlash * animation);
                        renderer.rounded(currentX, y, elementWidth, 16.0F, radius, ColorUtil.rgba(255, 255, 255, flashAlpha));
                        renderer.roundedOutline(
                           currentX - 0.5F, y - 0.5F, elementWidth + 1.0F, 17.0F, radius + 0.5F, 1.0F, ColorUtil.rgba(255, 255, 255, flashAlpha)
                        );
                     }
                  }

                  offsetX += (elementWidth + 2.0F) * animation;
               }
            }

            if (offsetX > 0.0F) {
               offsetX -= 2.0F;
            }

            this.currentWidth = Math.max(0.0F, offsetX);
            this.currentHeight = offsetX > 0.0F ? 16.0F : 0.0F;
         }
      }
   }

   private ServerBinds.CooldownInfo getCooldownInfo(ItemStack stack, boolean showExample, String bindName) {
      if (showExample) {
         if ("ex_magma".equals(bindName)) {
            long now = System.currentTimeMillis();
            long cycle = now / 1000L % 50L;
            if (cycle < 45L) {
               float rem = 45.0F - ((float)cycle + (float)(now % 1000L) / 1000.0F);
               return new ServerBinds.CooldownInfo(true, Math.max(0.1F, rem), 45.0F, rem / 45.0F);
            }
         }

         return ServerBinds.CooldownInfo.NONE;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && stack != null && !stack.isEmpty()) {
            ItemCooldowns cooldowns = mc.player.getCooldowns();
            if (cooldowns != null && cooldowns.isOnCooldown(stack)) {
               try {
                  Identifier group = cooldowns.getCooldownGroup(stack);
                  if (group != null && cooldowns.cooldowns != null) {
                     CooldownInstance inst = (CooldownInstance)cooldowns.cooldowns.get(group);
                     if (inst != null) {
                        int tickCount = cooldowns.tickCount;
                        int remainingTicks = Math.max(0, inst.endTime() - tickCount);
                        int totalTicks = Math.max(1, inst.endTime() - inst.startTime());
                        float remSec = remainingTicks / 20.0F;
                        float totalSec = totalTicks / 20.0F;
                        float progress = Math.max(0.0F, Math.min(1.0F, (float)remainingTicks / totalTicks));
                        return new ServerBinds.CooldownInfo(true, remSec, totalSec, progress);
                     }
                  }
               } catch (Throwable var14) {
               }

               float percent = cooldowns.getCooldownPercent(stack, 0.0F);
               return new ServerBinds.CooldownInfo(true, percent * 10.0F, 10.0F, percent);
            } else {
               return ServerBinds.CooldownInfo.NONE;
            }
         } else {
            return ServerBinds.CooldownInfo.NONE;
         }
      }
   }

   private static String formatCooldownTime(float seconds) {
      if (seconds >= 60.0F) {
         int m = (int)(seconds / 60.0F);
         int s = (int)(seconds % 60.0F);
         return s > 0 ? m + "m" + s : m + "m";
      } else if (seconds >= 10.0F) {
         return (int)Math.ceil(seconds) + "s";
      } else {
         return seconds > 0.05F ? String.format(Locale.ROOT, "%.1fs", seconds) : "0s";
      }
   }

   private List<ServerBinds.BindEntry> getVisibleBinds() {
      List<ServerBinds.BindEntry> result = new ArrayList<>();
      ServerHelper serverHelper = ServerHelper.INSTANCE;
      if (serverHelper == null) {
         return result;
      }

      List<ServerHelper.HelperBind> helperBinds;
      if (serverHelper.isLonyMode()) {
         helperBinds = serverHelper.getLonyHelperBinds();
      } else if (serverHelper.isHolyWorldMode()) {
         helperBinds = serverHelper.getHolyWorldHelperBinds();
      } else if (serverHelper.isFunTimeMode()) {
         helperBinds = serverHelper.getFunTimeHelperBinds();
      } else {
         helperBinds = serverHelper.getSpookyHelperBinds();
      }

      for (ServerHelper.HelperBind bind : helperBinds) {
         int key = bind.bind().get();
         if (key != -1 && key != -1) {
            result.add(new ServerBinds.BindEntry(bind.name(), bind.item(), key));
         }
      }

      return result;
   }

   private static List<ServerBinds.BindEntry> exampleBinds() {
      return List.of(
         new ServerBinds.BindEntry("ex_feather", Items.FEATHER, 88),
         new ServerBinds.BindEntry("ex_magma", Items.MAGMA_CREAM, 67),
         new ServerBinds.BindEntry("ex_obsidian", Items.CRYING_OBSIDIAN, 78),
         new ServerBinds.BindEntry("ex_clay", Items.CLAY_BALL, 66)
      );
   }

   private void updateAnimations(List<ServerBinds.BindEntry> binds) {
      Set<String> active = new HashSet<>();

      for (ServerBinds.BindEntry bind : binds) {
         String key = bind.animKey();
         active.add(key);
         this.itemAnimations.putIfAbsent(key, new ServerBinds.HudAnim(0.0F, 150L));
         this.itemAnimations.get(key).setTarget(1.0F);
      }

      List<String> toRemove = new ArrayList<>();

      for (Entry<String, ServerBinds.HudAnim> entry : this.itemAnimations.entrySet()) {
         if (!active.contains(entry.getKey()) && !entry.getKey().startsWith("ex_")) {
            entry.getValue().setTarget(0.0F);
            if (entry.getValue().isDone() && entry.getValue().get() <= 0.01F) {
               toRemove.add(entry.getKey());
            }
         } else if (!active.contains(entry.getKey()) && entry.getKey().startsWith("ex_")) {
            entry.getValue().setTarget(0.0F);
         }
      }

      toRemove.forEach(this.itemAnimations::remove);
      this.cooldownStates.entrySet().removeIf(e -> !active.contains(e.getKey()) && !e.getKey().startsWith("ex_") && e.getValue().isIdle());
      if (!binds.isEmpty()) {
         this.itemAnimations.entrySet().removeIf(e -> e.getKey().startsWith("ex_"));
         this.cooldownStates.entrySet().removeIf(e -> e.getKey().startsWith("ex_"));
      }
   }

   private float getAnimation(ServerBinds.BindEntry bind) {
      ServerBinds.HudAnim anim = this.itemAnimations.get(bind.animKey());
      return anim != null ? anim.get() : 0.0F;
   }

   private int countItem(Item item) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && item != null) {
         int total = 0;

         for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getItem() == item) {
               total += stack.getCount();
            }
         }

         ItemStack offhand = mc.player.getOffhandItem();
         if (!offhand.isEmpty() && offhand.getItem() == item) {
            total += offhand.getCount();
         }

         return total;
      } else {
         return 0;
      }
   }

   private static String prettyKey(int key) {
      if (key >= 0 && key <= 7) {
         return switch (key) {
            case 0 -> "LMB";
            case 1 -> "RMB";
            case 2 -> "MMB";
            case 3 -> "M4";
            case 4 -> "M5";
            default -> "M" + (key + 1);
         };
      } else {
         String name = KeyNames.of(key);
         if (name != null && !name.isBlank() && !name.equalsIgnoreCase("None") && !name.equalsIgnoreCase("n/a")) {
            String result = name.trim()
               .toUpperCase(Locale.ROOT)
               .replace("LCLICK", "LMB")
               .replace("RCLICK", "RMB")
               .replace("MCLICK", "MMB")
               .replace("CONTROL", "CTRL")
               .replace(" ", "");
            if (result.startsWith("NUM") && result.length() > 3) {
               result = "N" + result.substring(3);
            }

            return result;
         } else {
            return "?";
         }
      }
   }

   private record BindEntry(String name, Item item, int key) {
      private BindEntry {
      }

      String animKey() {
         return this.name + ":" + this.key;
      }
   }

   private static final class CooldownAnimState {
      private final ServerBinds.Spring blurSpring = new ServerBinds.Spring(0.0F, 210.0F, 18.0F);
      private final ServerBinds.Spring scaleSpring = new ServerBinds.Spring(0.0F, 240.0F, 16.0F);
      private float secondPulse = 0.0F;
      private float finishFlash = 0.0F;
      private float lastRemainingSec = 0.0F;
      private boolean wasOnCooldown = false;

      void update(boolean onCooldown, float remainingSec, float dt) {
         if (onCooldown && !this.wasOnCooldown) {
            this.blurSpring.setTarget(1.0F);
            this.scaleSpring.set(0.65F);
            this.scaleSpring.setTarget(1.0F);
            this.secondPulse = 1.0F;
            this.finishFlash = 0.0F;
         } else if (!onCooldown && this.wasOnCooldown) {
            this.blurSpring.setTarget(0.0F);
            this.scaleSpring.setTarget(0.85F);
            this.finishFlash = 1.0F;
         }

         if (onCooldown) {
            int currentFloor = (int)Math.ceil(remainingSec);
            int lastFloor = (int)Math.ceil(this.lastRemainingSec);
            if (currentFloor != lastFloor && currentFloor > 0) {
               this.secondPulse = 1.0F;
            }
         }

         this.wasOnCooldown = onCooldown;
         this.lastRemainingSec = remainingSec;
         this.blurSpring.update(dt);
         this.scaleSpring.update(dt);
         if (this.secondPulse > 0.0F) {
            this.secondPulse = Math.max(0.0F, this.secondPulse - dt * 7.5F);
         }

         if (this.finishFlash > 0.0F) {
            this.finishFlash = Math.max(0.0F, this.finishFlash - dt * 2.8F);
         }
      }

      float blur() {
         return this.blurSpring.get();
      }

      float scale() {
         return this.scaleSpring.get();
      }

      boolean isIdle() {
         return this.blurSpring.settled() && this.blurSpring.get() <= 0.001F && this.finishFlash <= 0.001F;
      }
   }

   private record CooldownInfo(boolean active, float remainingSec, float totalSec, float progress) {
      static final ServerBinds.CooldownInfo NONE = new ServerBinds.CooldownInfo(false, 0.0F, 1.0F, 0.0F);

      private CooldownInfo {
      }
   }

   private static final class HudAnim {
      private final long durationMs;
      private float from;
      private float target;
      private float value;
      private long startedAt;

      HudAnim(float initial, long durationMs) {
         this.durationMs = Math.max(1L, durationMs);
         this.from = initial;
         this.target = initial;
         this.value = initial;
         this.startedAt = System.currentTimeMillis() - durationMs;
      }

      void setTarget(float newTarget) {
         newTarget = Math.max(0.0F, Math.min(1.0F, newTarget));
         if (!(Math.abs(this.target - newTarget) <= 1.0E-4F)) {
            this.from = this.get();
            this.target = newTarget;
            this.startedAt = System.currentTimeMillis();
         }
      }

      float get() {
         float progress = Math.min(1.0F, (float)(System.currentTimeMillis() - this.startedAt) / (float)this.durationMs);
         float eased = 1.0F - (1.0F - progress) * (1.0F - progress) * (1.0F - progress);
         this.value = this.from + (this.target - this.from) * eased;
         if (progress >= 1.0F) {
            this.value = this.target;
         }

         return this.value;
      }

      boolean isDone() {
         return Math.abs(this.get() - this.target) <= 0.001F;
      }
   }

   private static final class Spring {
      private final float stiffness;
      private final float damping;
      private float value;
      private float velocity;
      private float target;

      Spring(float initial, float stiffness, float damping) {
         this.value = initial;
         this.target = initial;
         this.stiffness = stiffness;
         this.damping = damping;
      }

      void set(float value) {
         this.value = value;
         this.velocity = 0.0F;
      }

      void setTarget(float newTarget) {
         this.target = newTarget;
      }

      void update(float dt) {
         if (!(dt <= 0.0F)) {
            int steps = 3;
            float h = dt / steps;

            for (int i = 0; i < steps; i++) {
               float accel = (this.target - this.value) * this.stiffness - this.velocity * this.damping;
               this.velocity += accel * h;
               this.value = this.value + this.velocity * h;
            }

            if (this.target <= 0.0F && this.value < 0.0F) {
               this.value = 0.0F;
               this.velocity = 0.0F;
            }

            if (Math.abs(this.target - this.value) < 4.0E-4F && Math.abs(this.velocity) < 0.003F) {
               this.value = this.target;
               this.velocity = 0.0F;
            }
         }
      }

      float get() {
         return this.value;
      }

      boolean settled() {
         return Math.abs(this.target - this.value) < 0.001F && Math.abs(this.velocity) < 0.01F;
      }
   }
}
