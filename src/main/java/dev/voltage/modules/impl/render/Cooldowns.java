package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import dev.voltage.render.font.RollingTextAnimation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemCooldowns.CooldownInstance;

public final class Cooldowns extends Module {
   public static Cooldowns INSTANCE;
   private static final float HEADER_HEIGHT = 14.5F;
   private static final float ROW_HEIGHT = 11.0F;
   private static final float GAP_Y = 2.0F;
   private static final float ROW_GAP = 1.0F;
   private static final float PAD_X = 4.0F;
   private static final float PAD_BOTTOM = 2.0F;
   private static final float ITEM_ICON_SIZE = 8.0F;
   private static final float ITEM_ICON_SCALE = 0.5F;
   private static final float ICON_NAME_GAP = 2.5F;
   private static final float NAME_TIMER_GAP = 5.0F;
   private static final float TITLE_SIZE = 7.5F;
   private static final float NAME_SIZE = 7.5F;
   private static final float TIMER_SIZE = 7.5F;
   private static final long STAGGER_MS = 45L;
   private static final Identifier EXAMPLE_KEY = Identifier.fromNamespaceAndPath("voltage", "example_trap");
   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(238, 241, 246, 255);
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 220.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final ModeSetting titleText = this.setting(new ModeSetting("Title", "Main", "Кулдауны", "Кулдауны", "Cooldowns", "Cooldown"));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 5.0, 0.0, 30.0, 0.5));
   private final Map<Identifier, Cooldowns.RowAnim> rowAnimations = new LinkedHashMap<>();
   private final Map<Identifier, ItemStack> knownStacks = new LinkedHashMap<>();
   private final Cooldowns.Spring panelSpring = new Cooldowns.Spring(0.0F, 190.0F, 17.5F);
   private final Cooldowns.Spring widthSpring = new Cooldowns.Spring(0.0F, 170.0F, 20.0F);
   private final List<Cooldowns.RowSpec> cachedSpecs = new ArrayList<>();
   private final Set<Identifier> activeKeys = new HashSet<>();
   private final List<Identifier> toRemoveKeys = new ArrayList<>();
   private long lastFrameNano = System.nanoTime();
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private float currentWidth;
   private float currentHeight;

   public Cooldowns() {
      super("Cooldowns", "Показывает активные перезарядки предметов.", Category.VISUALS, "Интерфейс");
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

   private List<Cooldowns.RowSpec> buildSpecs(boolean showExample) {
      this.cachedSpecs.clear();
      if (showExample) {
         ItemStack example = new ItemStack(Items.PRISMARINE_SHARD);
         example.set(DataComponents.CUSTOM_NAME, Component.literal("Взрывная трапка"));
         this.cachedSpecs.add(new Cooldowns.RowSpec(EXAMPLE_KEY, example, "Взрывная трапка", "12s", 12.0F));
         return this.cachedSpecs;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return this.cachedSpecs;
      }

      ItemCooldowns cooldowns = mc.player.getCooldowns();
      if (cooldowns == null) {
         return this.cachedSpecs;
      }

      Map<Identifier, ItemStack> stacksByGroup = new LinkedHashMap<>();

      for (int slot = 0; slot < 36; slot++) {
         this.addStack(stacksByGroup, cooldowns, mc.player.getInventory().getItem(slot));
      }

      this.addStack(stacksByGroup, cooldowns, mc.player.getOffhandItem());

      for (Entry<Identifier, ItemStack> entry : stacksByGroup.entrySet()) {
         ItemStack previous = this.knownStacks.get(entry.getKey());
         ItemStack current = entry.getValue();
         if (previous == null || current.has(DataComponents.CUSTOM_NAME) || !previous.has(DataComponents.CUSTOM_NAME)) {
            this.knownStacks.put(entry.getKey(), current.copy());
         }
      }

      if (cooldowns.cooldowns == null) {
         return this.cachedSpecs;
      }

      for (Entry<Identifier, CooldownInstance> entry : cooldowns.cooldowns.entrySet()) {
         Identifier group = entry.getKey();
         ItemStack stack = stacksByGroup.get(group);
         if (stack == null) {
            stack = this.knownStacks.get(group);
         }

         if (stack == null) {
            Item item = (Item)BuiltInRegistries.ITEM.getValue(group);
            if (item != null && item != Items.AIR) {
               stack = new ItemStack(item);
            }
         }

         if (stack != null && !stack.isEmpty()) {
            Cooldowns.CooldownInfo info = this.cooldownInfo(cooldowns, group, stack);
            if (info.active) {
               stack = stack.copy();
               stack.setCount(1);
               this.cachedSpecs
                  .add(new Cooldowns.RowSpec(group, stack, stack.getHoverName().getString(), formatTime(info.remainingSeconds), info.remainingSeconds));
            }
         }
      }

      this.knownStacks.keySet().removeIf(groupx -> !stacksByGroup.containsKey(groupx) && !cooldowns.cooldowns.containsKey(groupx));
      return this.cachedSpecs;
   }

   private void addStack(Map<Identifier, ItemStack> stacksByGroup, ItemCooldowns cooldowns, ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         Identifier group;
         try {
            group = cooldowns.getCooldownGroup(stack);
         } catch (Throwable ignored) {
            return;
         }

         if (group != null) {
            ItemStack current = stacksByGroup.get(group);
            if (current == null || !current.has(DataComponents.CUSTOM_NAME) && stack.has(DataComponents.CUSTOM_NAME)) {
               stacksByGroup.put(group, stack);
            }
         }
      }
   }

   private Cooldowns.CooldownInfo cooldownInfo(ItemCooldowns cooldowns, Identifier group, ItemStack stack) {
      try {
         CooldownInstance instance = (CooldownInstance)cooldowns.cooldowns.get(group);
         if (instance != null) {
            int remainingTicks = Math.max(0, instance.endTime() - cooldowns.tickCount);
            return new Cooldowns.CooldownInfo(remainingTicks > 0, remainingTicks / 20.0F);
         }
      } catch (Throwable var6) {
      }

      float percent = cooldowns.getCooldownPercent(stack, 0.0F);
      return new Cooldowns.CooldownInfo(percent > 0.0F, percent * 10.0F);
   }

   private void updateRowAnimations(List<Cooldowns.RowSpec> specs, long now, float dt) {
      this.activeKeys.clear();
      int index = 0;

      for (Cooldowns.RowSpec spec : specs) {
         this.activeKeys.add(spec.key);
         Cooldowns.RowAnim anim = this.rowAnimations.get(spec.key);
         if (anim == null) {
            anim = new Cooldowns.RowAnim(now + index * 45L);
            this.rowAnimations.put(spec.key, anim);
         }

         anim.stack = spec.stack;
         anim.name = spec.name;
         anim.duration = spec.duration;
         anim.remainingSeconds = spec.remainingSeconds;
         index++;
      }

      this.toRemoveKeys.clear();

      for (Entry<Identifier, Cooldowns.RowAnim> entry : this.rowAnimations.entrySet()) {
         Cooldowns.RowAnim anim = entry.getValue();
         boolean present = this.activeKeys.contains(entry.getKey());
         anim.spring.setTarget(present && now >= anim.appearAt ? 1.0F : 0.0F);
         anim.spring.update(dt);
         if (!present && anim.spring.settled() && anim.spring.get() <= 0.001F) {
            this.toRemoveKeys.add(entry.getKey());
         }
      }

      for (Identifier key : this.toRemoveKeys) {
         this.rowAnimations.remove(key);
      }
   }

   private float rowWidth(Cooldowns.RowSpec spec) {
      return 14.5F + Fonts.SF_SEMIBOLD.width(spec.name, 7.5F) + 5.0F + Fonts.SF_SEMIBOLD.width(spec.duration, 7.5F) + 4.0F;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      long now = System.currentTimeMillis();
      long nano = System.nanoTime();
      float dt = Math.min(0.05F, Math.max(0.0F, (float)(nano - this.lastFrameNano) / 1.0E9F));
      this.lastFrameNano = nano;
      Minecraft mc = Minecraft.getInstance();
      List<Cooldowns.RowSpec> specs = this.buildSpecs(false);
      boolean onlyExample = this.rowAnimations.isEmpty() || this.rowAnimations.keySet().stream().allMatch(EXAMPLE_KEY::equals);
      boolean chatOpen = mc.gui != null && mc.gui.screen() instanceof ChatScreen;
      boolean showExample = specs.isEmpty() && chatOpen && onlyExample;
      if (showExample) {
         specs = this.buildSpecs(true);
      }

      this.updateRowAnimations(specs, now, dt);
      boolean hasContent = !specs.isEmpty() || !this.rowAnimations.isEmpty();
      this.panelSpring.setTarget(hasContent ? 1.0F : 0.0F);
      this.panelSpring.update(dt);
      float panelT = this.panelSpring.get();
      if (panelT <= 0.01F) {
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
      } else {
         String title = this.titleText.get();
         float headerW = 4.0F + Fonts.SF_SEMIBOLD.width(title, 7.5F) + 3.0F + Fonts.HUD_ICONS.width("C", 9.0F) + 4.0F;
         float maxRowWidth = 0.0F;

         for (Cooldowns.RowSpec spec : specs) {
            maxRowWidth = Math.max(maxRowWidth, this.rowWidth(spec));
         }

         float contentW = Math.max(headerW, maxRowWidth);
         this.widthSpring.setTarget(contentW);
         this.widthSpring.update(dt);
         float panelW = Math.max(1.0F, this.widthSpring.get());
         if (Math.abs(panelW - contentW) < 0.3F) {
            panelW = contentW;
         }

         float totalRowHeight = 0.0F;

         for (Cooldowns.RowAnim anim : this.rowAnimations.values()) {
            float t = anim.spring.get();
            if (t > 0.01F) {
               totalRowHeight += t * 12.0F;
            }
         }

         if (totalRowHeight > 0.0F) {
            totalRowHeight--;
         }

         this.currentWidth = panelW;
         this.currentHeight = 14.5F + (totalRowHeight > 0.0F ? 2.0F + totalRowHeight + 2.0F : 0.0F);
         float x = Math.round(this.x());
         float y = Math.round(this.y());
         if (!ClickGuiScreen.isOccludedByWindow(x, y, this.currentWidth, this.currentHeight)) {
            float alphaT = Easing.clamp01(panelT);
            float px = x + (1.0F - alphaT) * -7.0F;
            float radius = this.rounding.get().floatValue();
            renderer.shadow(px, y, panelW, this.currentHeight, radius, 6.0F, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alphaT)));
            renderer.blurRect(this.liquid.get(), px, y, panelW, this.currentHeight, radius, ColorUtil.multiplyAlpha(PANEL_COLOR, alphaT));
            this.drawHeader(renderer, px, panelW, y, title, alphaT);
            if (totalRowHeight > 0.0F) {
               this.drawSeparator(renderer, px, y, panelW, alphaT);
            }

            float rowsClipH = this.currentHeight - 14.5F;
            if (rowsClipH > 0.0F) {
               renderer.pushScissor(px, y + 14.5F, panelW, rowsClipH);
               float rowY = y + 14.5F + 2.0F;

               for (Cooldowns.RowAnim anim : this.rowAnimations.values()) {
                  float t = anim.spring.get();
                  this.drawCooldownRow(renderer, px, panelW, rowY, anim, t, alphaT, nano);
                  rowY += Math.max(0.0F, t) * 12.0F;
               }

               renderer.popScissor();
            }
         }
      }
   }

   private void drawHeader(Renderer2D renderer, float px, float panelW, float y, String title, float alphaT) {
      float midY = y + 7.25F;
      int alpha = Math.round(255.0F * alphaT);
      FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, title, px + 4.0F, midY, 7.5F, ColorUtil.multiplyAlpha(TEXT_COLOR, alpha), 0.36F);
      float iconX = px + panelW - 4.0F - 8.4096F;
      FontAlign.drawAtMid(Fonts.HUD_ICONS, renderer, "C", iconX, midY, 9.0F, ColorUtil.multiplyAlpha(Theme.ACCENT, alpha), 0.44F);
   }

   private void drawSeparator(Renderer2D renderer, float px, float y, float panelW, float alphaT) {
      float sepY = y + 14.5F + 1.0F - 0.25F;
      float sepW = panelW - 8.0F;
      int edge = ColorUtil.rgba(255, 255, 255, Math.round(6.0F * alphaT));
      int mid = ColorUtil.rgba(255, 255, 255, Math.round(16.0F * alphaT));
      renderer.horizontalGradient(px + 4.0F, sepY, sepW * 0.5F, 0.5F, 0.0F, edge, mid);
      renderer.horizontalGradient(px + 4.0F + sepW * 0.5F, sepY, sepW * 0.5F, 0.5F, 0.0F, mid, edge);
   }

   private void drawCooldownRow(Renderer2D renderer, float px, float panelW, float rowY, Cooldowns.RowAnim state, float anim, float panelAlpha, long nano) {
      if (!(anim <= 0.01F)) {
         rowY = Math.round(rowY);
         float revealH = Math.min(11.0F, Math.max(0.0F, anim) * 12.0F);
         if (!(revealH <= 0.1F)) {
            float rowCenterY = rowY + 5.5F;
            int textAlpha = Math.round(255.0F * panelAlpha);
            renderer.pushScissor(px, rowY, panelW, revealH);
            float iconX = px + 4.0F;
            float iconY = rowCenterY - 4.0F;
            if (state.stack != null && !state.stack.isEmpty()) {
               try {
                  renderer.itemOnly(state.stack, iconX, iconY, 0.5F);
               } catch (Throwable var22) {
               }
            }

            float nameX = iconX + 8.0F + 2.5F;
            FontAlign.drawAtMid(Fonts.SF_SEMIBOLD, renderer, state.name, nameX, rowCenterY, 7.5F, ColorUtil.multiplyAlpha(TEXT_COLOR, textAlpha), 0.36F);
            boolean urgent = state.remainingSeconds <= 10.0F;
            float pulse = urgent ? 0.5F + 0.5F * (float)Math.sin(nano * 7.5E-9) : 0.0F;
            int timerColor = urgent ? ColorUtil.lerp(Theme.ACCENT, ColorUtil.rgba(255, 255, 255, 255), 0.25F + 0.45F * pulse) : Theme.ACCENT;
            timerColor = ColorUtil.multiplyAlpha(timerColor, textAlpha);
            float rollW = state.durationRoll.getWidth(Fonts.SF_SEMIBOLD, state.duration, 7.5F);
            float timerX = px + panelW - 4.0F - rollW;
            float timerTop = FontAlign.top(Fonts.SF_SEMIBOLD, 7.5F, rowCenterY, 0.36F);
            state.durationRoll.renderLeft(Fonts.SF_SEMIBOLD, renderer, state.duration, timerX, timerTop, 7.5F, timerColor);
            renderer.popScissor();
         }
      }
   }

   private static String formatTime(float seconds) {
      int total = Math.max(0, (int)Math.ceil(seconds));
      return total >= 60 ? String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60) : total + "s";
   }

   private record CooldownInfo(boolean active, float remainingSeconds) {
      private CooldownInfo {
      }
   }

   private static final class RowAnim {
      final Cooldowns.Spring spring = new Cooldowns.Spring(0.0F, 260.0F, 16.0F);
      final RollingTextAnimation durationRoll = new RollingTextAnimation(0.15F);
      final long appearAt;
      ItemStack stack;
      String name = "";
      String duration = "0s";
      float remainingSeconds;

      RowAnim(long appearAt) {
         this.appearAt = appearAt;
      }
   }

   private record RowSpec(
      Identifier key,
      ItemStack stack,
      String name,
      String duration,
      float remainingSeconds
   ) {
      private RowSpec {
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

      void setTarget(float target) {
         this.target = target;
      }

      void update(float dt) {
         if (!(dt <= 0.0F)) {
            float h = dt / 3.0F;

            for (int i = 0; i < 3; i++) {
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
