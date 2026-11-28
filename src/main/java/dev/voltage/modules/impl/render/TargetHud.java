package dev.voltage.modules.impl.render;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.TriggerBot;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class TargetHud extends Module {
   public static TargetHud INSTANCE;
   private static final int PANEL_COLOR = ColorUtil.rgba(10, 12, 16, 216);
   private static final int TEXT_COLOR = ColorUtil.rgba(238, 241, 246, 255);
   private static final int VALUE_COLOR = ColorUtil.rgba(203, 209, 222, 255);
   private static final int TOTEM_GOLD = ColorUtil.rgba(242, 202, 92, 255);
   private static final int TOTEM_GOLD_DARK = ColorUtil.rgba(184, 134, 43, 255);
   private static final long TOTEM_FLASH_NS = 1500000000L;
   private static final float CIRCLE_SCALE = 1.0F;
   private volatile int totemPopEntityId = -1;
   private volatile long totemPopAtNs = 0L;
   private static final float HUD_SCALE = 0.9F;
   private static final float SET_SIDE_PAD = 4.0F;
   private static final float SET_TOP_PAD = 4.0F;
   private static final float SET_ROW_H = 19.0F;
   private static final float SET_ROW_PITCH = 22.0F;
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 150.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 150.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final ModeSetting mode = this.setting(new ModeSetting("Режим", "Внешний вид", "Круг", "Круг", "Полоска"));
   public final BooleanSetting particlesSetting = this.setting(new BooleanSetting("Частицы", "Внешний вид", true));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 8.0, 0.0, 30.0, 0.5));
   private final TextSetting elementOrder = this.setting(new TextSetting("TargetHUD order", "Position", "HEAD,TEXT,HEALTH").visibleWhen(() -> false));
   private final TargetHud.AnimationUtils alphaAnimation = new TargetHud.AnimationUtils(0.0F, 9.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils unusualRevealAnimation = new TargetHud.AnimationUtils(0.0F, 4.6F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils hpAnimation = new TargetHud.AnimationUtils(1.0F, 9.2F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils hpTrailAnimation = new TargetHud.AnimationUtils(1.0F, 7.4F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils hpValueAnimation = new TargetHud.AnimationUtils(20.0F, 12.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils ABValueAnimation = new TargetHud.AnimationUtils(0.0F, 7.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils goldenHpAnimation = new TargetHud.AnimationUtils(0.0F, 9.2F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils goldenHpTrailAnimation = new TargetHud.AnimationUtils(0.0F, 7.4F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils goldenAlphaAnimation = new TargetHud.AnimationUtils(0.0F, 9.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils useAlphaAnimation = new TargetHud.AnimationUtils(0.0F, 11.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils useProgressAnimation = new TargetHud.AnimationUtils(0.0F, 18.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils armorAnimation = new TargetHud.AnimationUtils(0.0F, 5.7F, TargetHud.Easings.QUAD_OUT);
   private boolean settingsOpen = false;
   private final TargetHud.AnimationUtils settingsAnim = new TargetHud.AnimationUtils(0.0F, 12.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils circleHoverAnim = new TargetHud.AnimationUtils(0.0F, 14.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils barHoverAnim = new TargetHud.AnimationUtils(0.0F, 14.0F, TargetHud.Easings.QUAD_OUT);
   private final TargetHud.AnimationUtils settingsRailAnim = new TargetHud.AnimationUtils(0.0F, 13.0F, TargetHud.Easings.QUAD_OUT);
   private float lastPopupX = 0.0F;
   private float lastPopupY = 0.0F;
   private float lastPopupW = 0.0F;
   private float lastPopupH = 0.0F;
   private float setRowX = 0.0F;
   private float setRowW = 0.0F;
   private float setRowH = 0.0F;
   private float setRow1Y = 0.0F;
   private float setRow2Y = 0.0F;
   private final List<TargetHud.HeadParticle> headParticles = new ArrayList<>();
   private final List<TargetHud.Element> order = new ArrayList<>(List.of(TargetHud.Element.HEAD, TargetHud.Element.TEXT, TargetHud.Element.HEALTH));
   private final EnumMap<TargetHud.Element, Float> visualXs = new EnumMap<>(TargetHud.Element.class);
   private final EnumMap<TargetHud.Element, Float> hitWidths = new EnumMap<>(TargetHud.Element.class);
   private LivingEntity lastTarget;
   private float maxAbsorption = 20.0F;
   private long lastParticleUpdateNs = System.nanoTime();
   private LivingEntity particleTarget;
   private int lastTargetHurtTime = 0;
   private int cachedBarThemeColor = ColorUtil.rgba(124, 91, 242, 255);
   private int cachedBarThemeColor2 = ColorUtil.rgba(93, 67, 175, 255);
   private LivingEntity useIndicatorTarget;
   private ItemStack cachedUseStack = ItemStack.EMPTY;
   private float cachedUseProgress;
   private static final int ITEM_SLOT_COUNT = 6;
   private static final float HEALTH_ROLL_DURATION_SECONDS = 0.11F;
   private String previousHealthText;
   private String currentHealthText;
   private long healthTextChangedAtNs;
   private TargetHud.Element draggedElement;
   private float elementDragOffsetX = 0.0F;
   private float elementDragMouseX = 0.0F;
   private boolean dragging = false;
   private float dragOffsetX = 0.0F;
   private float dragOffsetY = 0.0F;
   private float currentWidth = 120.0F;
   private float currentHeight = 32.0F;

   public TargetHud() {
      super("TargetHUD", "Отображает интерфейс цели под атакой.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.lastTarget = null;
      this.particleTarget = null;
      this.useIndicatorTarget = null;
      this.headParticles.clear();
      this.cachedUseStack = ItemStack.EMPTY;
      this.armorAnimation.setValue(0.0F);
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

   public void toggleSettings() {
      this.settingsOpen = !this.settingsOpen;
   }

   public void openSettings() {
      this.settingsOpen = true;
   }

   public void closeSettings() {
      this.settingsOpen = false;
   }

   public boolean isSettingsOpen() {
      return this.settingsOpen || this.settingsAnim.getValue() > 0.01F;
   }

   public boolean isInsideSettings(double mouseX, double mouseY) {
      return !this.settingsOpen && this.settingsAnim.getValue() <= 0.01F
         ? false
         : mouseX >= this.lastPopupX && mouseX <= this.lastPopupX + this.lastPopupW && mouseY >= this.lastPopupY && mouseY <= this.lastPopupY + this.lastPopupH;
   }

   public boolean handleSettingsClick(double mouseX, double mouseY, int button) {
      if (!this.isInsideSettings(mouseX, mouseY)) {
         return false;
      } else if (mouseX >= this.setRowX && mouseX <= this.setRowX + this.setRowW && mouseY >= this.setRow1Y && mouseY <= this.setRow1Y + this.setRowH) {
         this.mode.set("Круг");
         saveAutocfg();
         return true;
      } else if (mouseX >= this.setRowX && mouseX <= this.setRowX + this.setRowW && mouseY >= this.setRow2Y && mouseY <= this.setRow2Y + this.setRowH) {
         this.mode.set("Полоска");
         saveAutocfg();
         return true;
      } else {
         return true;
      }
   }

   private static void saveAutocfg() {
      try {
         ConfigStorage.saveActive();
      } catch (Exception e) {
         e.printStackTrace();
      }
   }

   public boolean beginElementDrag(float mouseX, float mouseY) {
      if (this.mode.is("Полоска")) {
         return false;
      }

      if (!(mouseY < this.y()) && !(mouseY > this.y() + this.currentHeight)) {
         this.syncElementOrder();

         for (TargetHud.Element element : this.order) {
            Float left = this.visualXs.get(element);
            Float width = this.hitWidths.get(element);
            if (left != null && width != null && mouseX >= left && mouseX <= left + width) {
               this.draggedElement = element;
               this.elementDragOffsetX = mouseX - left;
               this.elementDragMouseX = mouseX;
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean isElementDragging() {
      return this.draggedElement != null;
   }

   public void updateElementDrag(float mouseX) {
      if (this.draggedElement != null) {
         this.elementDragMouseX = mouseX;
         List<TargetHud.Element> visible = new ArrayList<>(this.order);
         int oldVisible = visible.indexOf(this.draggedElement);
         if (oldVisible >= 0) {
            int targetVisible = oldVisible;

            for (int i = 0; i < visible.size(); i++) {
               TargetHud.Element other = visible.get(i);
               if (other != this.draggedElement) {
                  Float left = this.visualXs.get(other);
                  Float width = this.hitWidths.get(other);
                  if (left != null && width != null) {
                     if (mouseX > left + width * 0.5F) {
                        targetVisible = Math.max(targetVisible, i);
                     }

                     if (mouseX < left + width * 0.5F) {
                        targetVisible = Math.min(targetVisible, i);
                     }
                  }
               }
            }

            TargetHud.Element targetElement = visible.get(targetVisible);
            int old = this.order.indexOf(this.draggedElement);
            int target = this.order.indexOf(targetElement);
            if (old != target) {
               this.order.remove(old);
               this.order.add(target, this.draggedElement);
               this.saveElementOrder();
            }
         }
      }
   }

   public void endElementDrag() {
      this.draggedElement = null;
      this.saveElementOrder();
   }

   private int scaledAlpha(float alpha, float maxAlpha) {
      return Mth.clamp((int)(maxAlpha * Mth.clamp(alpha, 0.0F, 1.0F)), 1, 255);
   }

   private int interpolateColor(int color1, int color2, float ratio) {
      ratio = Mth.clamp(ratio, 0.0F, 1.0F);
      int r1 = color1 >> 16 & 0xFF;
      int g1 = color1 >> 8 & 0xFF;
      int b1 = color1 & 0xFF;
      int a1 = color1 >> 24 & 0xFF;
      int r2 = color2 >> 16 & 0xFF;
      int g2 = color2 >> 8 & 0xFF;
      int b2 = color2 & 0xFF;
      int a2 = color2 >> 24 & 0xFF;
      int r = (int)(r1 + (r2 - r1) * ratio);
      int g = (int)(g1 + (g2 - g1) * ratio);
      int b = (int)(b1 + (b2 - b1) * ratio);
      int a = (int)(a1 + (a2 - a1) * ratio);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static String formatHp(float hp) {
      int whole = (int)hp;
      int decimal = Math.round((hp - whole) * 10.0F);
      if (decimal >= 10) {
         return Integer.toString(whole + 1);
      } else {
         return decimal <= 0 ? Integer.toString(whole) : whole + "." + decimal;
      }
   }

   private boolean hasEquipment(LivingEntity entity) {
      if (entity == null) {
         return false;
      }

      if (entity.getMainHandItem().isEmpty() && entity.getOffhandItem().isEmpty()) {
         for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == Type.HUMANOID_ARMOR && !entity.getItemBySlot(slot).isEmpty()) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private Identifier getPlayerSkin(LivingEntity entity) {
      if (entity instanceof Player player) {
         PlayerSkin skin = DefaultPlayerSkin.get(player.getUUID());
         if (skin != null && skin.body() != null) {
            return skin.body().id();
         }
      }

      return null;
   }

   private void updateAndRenderHeadParticles(Renderer2D renderer, LivingEntity target, float headX, float headY, float headSize, float alpha, int themeColor) {
      if (target != null && !(alpha <= 0.02F)) {
         long now = System.nanoTime();
         float deltaTicks = Mth.clamp((float)(now - this.lastParticleUpdateNs) / 1.0E9F * 60.0F, 0.2F, 3.0F);
         this.lastParticleUpdateNs = now;
         if (this.particleTarget != target) {
            this.headParticles.clear();
            this.particleTarget = target;
            this.lastTargetHurtTime = Math.max(0, target.hurtTime);
         }

         ThreadLocalRandom random = ThreadLocalRandom.current();
         float centerX = headX + headSize * 0.5F;
         float centerY = headY + headSize * 0.5F;
         int hurtTime = Math.max(0, target.hurtTime);
         boolean spawnBurst = hurtTime > 0 && (hurtTime > this.lastTargetHurtTime || hurtTime % 3 == 0);
         this.lastTargetHurtTime = hurtTime;
         if (spawnBurst) {
            int burstCount = 1 + random.nextInt(2);

            for (int n = 0; n < burstCount && this.headParticles.size() < 14; n++) {
               float angle = (float)(random.nextDouble() * Math.PI * 2.0);
               float radius = random.nextFloat() * headSize * 0.24F;
               float spreadAngle = (float)(random.nextDouble() * Math.PI * 2.0);
               float speed = 0.58F + random.nextFloat() * 0.9F;
               TargetHud.HeadParticle p = new TargetHud.HeadParticle();
               p.x = centerX + Mth.cos(angle) * radius;
               p.y = centerY + Mth.sin(angle) * radius;
               p.vx = Mth.cos(spreadAngle) * speed + (p.x - centerX) * 0.025F;
               p.vy = Mth.sin(spreadAngle) * speed + (p.y - centerY) * 0.025F;
               p.size = 3.8F + random.nextFloat() * 1.4F;
               p.age = 0.0F;
               p.maxAge = 74.0F + random.nextFloat() * 42.0F;
               this.headParticles.add(p);
            }
         }

         for (int i = this.headParticles.size() - 1; i >= 0; i--) {
            TargetHud.HeadParticle p = this.headParticles.get(i);
            p.age += deltaTicks;
            if (p.age >= p.maxAge) {
               this.headParticles.remove(i);
            } else {
               p.x = p.x + p.vx * deltaTicks;
               p.y = p.y + p.vy * deltaTicks;
               p.vx = p.vx * (float)Math.pow(0.975F, deltaTicks);
               p.vy = p.vy * (float)Math.pow(0.975F, deltaTicks);
               p.vy += 0.0012F * deltaTicks;
               float life = 1.0F - p.age / p.maxAge;
               float smoothLife = life * life * (3.0F - 2.0F * life);
               float particleAlpha = alpha * smoothLife;
               if (!(particleAlpha <= 0.02F)) {
                  float drawX = p.x - p.size * 0.5F;
                  float drawY = p.y - p.size * 0.5F;
                  int coreColor = ColorUtil.withAlpha(themeColor, (int)(particleAlpha * 0.58F * 255.0F));
                  renderer.rounded(drawX, drawY, p.size, p.size, p.size * 0.45F, coreColor);
               }
            }
         }
      } else {
         this.headParticles.clear();
         this.particleTarget = target;
         this.lastTargetHurtTime = 0;
      }
   }

   private void drawTargetHudItemDirect(Renderer2D renderer, ItemStack stack, float slotX, float slotY, float itemScale, float alpha) {
      if (!stack.isEmpty()) {
         renderer.itemOnly(stack, slotX, slotY, itemScale);
      }
   }

   private void ringArcGradient(
      Renderer2D renderer, float cx, float cy, float radius, float thickness, float startAngleDeg, float endAngleDeg, int colStart, int colEnd
   ) {
      float sweep = endAngleDeg - startAngleDeg;
      if (!(Math.abs(sweep) < 0.05F)) {
         int segs = Math.max(1, (int)Math.ceil(Math.abs(sweep) / 6.0F));
         float segLen = sweep / segs;

         for (int i = 0; i < segs; i++) {
            float a0 = startAngleDeg + segLen * i;
            float a1 = a0 + segLen;
            float mid = (a0 + a1) * 0.5F;
            double r = Math.toRadians(mid);
            float t = Mth.clamp((float)((Math.cos(r) + Math.sin(r)) / 2.828F) + 0.5F, 0.0F, 1.0F);
            int col = ColorUtil.lerp(colStart, colEnd, t);
            float drawEnd = i < segs - 1 ? a1 + Math.copySign(0.4F, segLen) : a1;
            renderer.ringArc(cx, cy, radius, thickness, a0, drawEnd, col);
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundEntityEventPacket event && event.getEventId() == 35) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            Entity entity = event.getEntity(mc.level);
            if (entity instanceof LivingEntity) {
               this.totemPopEntityId = entity.getId();
               this.totemPopAtNs = System.nanoTime();
            }
         }
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         Aura aura = Aura.INSTANCE;
         boolean chatOpen = mc.gui != null && mc.gui.screen() instanceof ChatScreen;
         LivingEntity auraTarget = aura != null ? Aura.target : null;
         LivingEntity triggerTarget = TriggerBot.shouldShowTargetHUD() && TriggerBot.INSTANCE != null ? TriggerBot.INSTANCE.getTarget() : null;
         LivingEntity activeTarget = auraTarget != null ? auraTarget : triggerTarget;
         boolean showTargetHud = chatOpen || activeTarget != null;
         this.alphaAnimation.setSpeed(showTargetHud ? 9.0F : 5.0F);
         this.alphaAnimation.update(showTargetHud ? 1.0F : 0.0F);
         float alpha = Mth.clamp(this.alphaAnimation.getValue(), 0.0F, 1.0F);
         float renderProgress = alpha;
         LivingEntity currentTarget = (LivingEntity)(showTargetHud ? (chatOpen ? mc.player : activeTarget) : this.lastTarget);
         if (currentTarget != null && currentTarget != this.lastTarget) {
            float initHp = Mth.clamp(currentTarget.getHealth() / Math.max(1.0F, currentTarget.getMaxHealth()), 0.0F, 1.0F);
            this.hpAnimation.setValue(initHp);
            this.hpTrailAnimation.setValue(initHp);
            float initAbs = currentTarget.getAbsorptionAmount() > 0.0F
               ? Mth.clamp(currentTarget.getAbsorptionAmount() / Math.max(1.0F, currentTarget.getMaxHealth()), 0.0F, 1.0F)
               : 0.0F;
            this.goldenHpAnimation.setValue(initAbs);
            this.goldenHpTrailAnimation.setValue(initAbs);
            this.armorAnimation.setValue(this.hasEquipment(currentTarget) ? 1.0F : 0.0F);
         }

         if (showTargetHud) {
            this.lastTarget = (LivingEntity)(chatOpen ? mc.player : activeTarget);
         }

         LivingEntity target = (LivingEntity)(showTargetHud ? (chatOpen ? mc.player : activeTarget) : this.lastTarget);
         if (target != null && !(renderProgress <= 0.01F) && (target == mc.player || !target.isRemoved() && target.isAlive())) {
            ItemStack activeUseStack = target.getUseItem();
            ItemUseAnimation useAction = activeUseStack.isEmpty() ? ItemUseAnimation.NONE : activeUseStack.getUseAnimation();
            boolean consuming = showTargetHud && target.isUsingItem() && (useAction == ItemUseAnimation.EAT || useAction == ItemUseAnimation.DRINK);
            if (this.useIndicatorTarget != target) {
               this.useIndicatorTarget = target;
               this.useProgressAnimation.setValue(0.0F);
               this.cachedUseProgress = 0.0F;
               this.cachedUseStack = ItemStack.EMPTY;
            }

            this.useAlphaAnimation.setSpeed(consuming ? 11.0F : 7.0F);
            this.useAlphaAnimation.update(consuming ? 1.0F : 0.0F);
            float useAlpha = Mth.clamp(this.useAlphaAnimation.getValue(), 0.0F, 1.0F);
            if (consuming) {
               int useDuration = Math.max(1, activeUseStack.getUseDuration(target));
               float useProgress = Mth.clamp((float)target.getTicksUsingItem() / useDuration, 0.0F, 1.0F);
               this.useProgressAnimation.update(useProgress);
               this.cachedUseProgress = Mth.clamp(this.useProgressAnimation.getValue(), 0.0F, 1.0F);
               this.cachedUseStack = activeUseStack.copy();
            } else if (useAlpha <= 0.01F) {
               this.useProgressAnimation.setValue(0.0F);
               this.cachedUseProgress = 0.0F;
               this.cachedUseStack = ItemStack.EMPTY;
            }

            float currentAbsorption = target.getAbsorptionAmount();
            boolean hasAbsorption = currentAbsorption > 0.01F;
            this.goldenAlphaAnimation.setSpeed(hasAbsorption ? 9.0F : 5.0F);
            this.goldenAlphaAnimation.update(hasAbsorption ? 1.0F : 0.0F);
            float goldenAlpha = Mth.clamp(this.goldenAlphaAnimation.getValue(), 0.0F, 1.0F);
            float x = Math.round(this.x());
            float y = Math.round(this.y());
            int colorTheme = Theme.ACCENT;
            int colorTheme2 = ColorUtil.darken(Theme.ACCENT, 0.4F);
            if (showTargetHud) {
               this.cachedBarThemeColor = colorTheme;
               this.cachedBarThemeColor2 = colorTheme2;
            }

            int barThemeColor = showTargetHud ? colorTheme : this.cachedBarThemeColor;
            if (!showTargetHud) {
               ;
            }

            float currentHealth = target.getHealth();
            float maxHealth = Math.max(1.0F, Math.max(target.getMaxHealth(), currentHealth));
            float maxAB = Math.max(1.0F, this.maxAbsorption);
            float targetHealthForAnim = showTargetHud ? currentHealth : 0.0F;
            float targetABForAnim = showTargetHud && hasAbsorption ? currentAbsorption : 0.0F;
            this.hpValueAnimation.update(targetHealthForAnim);
            this.ABValueAnimation.update(targetABForAnim);
            float animatedHealthValue = Mth.clamp(this.hpValueAnimation.getValue(), 0.0F, maxHealth);
            float healthProgress = Mth.clamp(targetHealthForAnim / maxHealth, 0.0F, 1.0F);
            float absProgress = showTargetHud && hasAbsorption ? Mth.clamp(targetABForAnim / maxHealth, 0.0F, 1.0F) : 0.0F;
            float hpProgressAnimated;
            float hpTrailProgressAnimated;
            float goldenProgressAnimated;
            float goldenTrailProgressAnimated;
            if (this.mode.is("Полоска")) {
               this.hpAnimation.update(healthProgress, 0.5, TargetHud.Easings.EXPO_OUT);
               this.hpTrailAnimation.update(healthProgress, 2.5, TargetHud.Easings.EXPO_OUT);
               if (this.hpAnimation.getValue() > this.hpTrailAnimation.getValue()) {
                  this.hpTrailAnimation.setValue(this.hpAnimation.getValue());
               }

               hpProgressAnimated = Mth.clamp(this.hpAnimation.getValue(), 0.0F, 1.0F);
               hpTrailProgressAnimated = Mth.clamp(this.hpTrailAnimation.getValue(), 0.0F, 1.0F);
               if (hasAbsorption) {
                  this.goldenHpAnimation.update(absProgress, 0.5, TargetHud.Easings.EXPO_OUT);
                  this.goldenHpTrailAnimation.update(absProgress, 2.5, TargetHud.Easings.EXPO_OUT);
                  if (this.goldenHpAnimation.getValue() > this.goldenHpTrailAnimation.getValue()) {
                     this.goldenHpTrailAnimation.setValue(this.goldenHpAnimation.getValue());
                  }
               } else {
                  this.goldenHpAnimation.setValue(0.0F);
                  this.goldenHpTrailAnimation.setValue(0.0F);
               }

               goldenProgressAnimated = Mth.clamp(this.goldenHpAnimation.getValue(), 0.0F, 1.0F);
               goldenTrailProgressAnimated = Mth.clamp(this.goldenHpTrailAnimation.getValue(), 0.0F, 1.0F);
            } else {
               this.hpAnimation.update(healthProgress);
               hpProgressAnimated = Mth.clamp(this.hpAnimation.getValue(), 0.0F, 1.0F);
               if (hpProgressAnimated > this.hpTrailAnimation.getValue()) {
                  this.hpTrailAnimation.setValue(Mth.lerp(0.78F, this.hpTrailAnimation.getValue(), hpProgressAnimated));
               } else {
                  this.hpTrailAnimation.update(hpProgressAnimated);
               }

               hpTrailProgressAnimated = Mth.clamp(this.hpTrailAnimation.getValue(), 0.0F, 1.0F);
               boolean hidingHud = !showTargetHud;
               if (hidingHud) {
                  hpTrailProgressAnimated = hpProgressAnimated;
               }

               float absorptionProgress = Mth.clamp(currentAbsorption / maxAB, 0.0F, 1.0F);
               this.goldenHpAnimation.update(absorptionProgress);
               goldenProgressAnimated = Mth.clamp(this.goldenHpAnimation.getValue(), 0.0F, 1.0F);
               if (goldenProgressAnimated > this.goldenHpTrailAnimation.getValue()) {
                  this.goldenHpTrailAnimation.setValue(Mth.lerp(0.78F, this.goldenHpTrailAnimation.getValue(), goldenProgressAnimated));
               } else {
                  this.goldenHpTrailAnimation.update(goldenProgressAnimated);
               }

               goldenTrailProgressAnimated = Mth.clamp(this.goldenHpTrailAnimation.getValue(), 0.0F, 1.0F);
               if (hidingHud || !hasAbsorption) {
                  goldenTrailProgressAnimated = goldenProgressAnimated;
               }
            }

            String name = target.getName().getString();
            String hpText = String.valueOf(Math.round(targetHealthForAnim));
            this.updateHealthTextAnimation(hpText);
            this.syncElementOrder();
            float guiScale = mc.getWindow().getGuiScale();
            ItemStack[] items = new ItemStack[]{
               target.getMainHandItem(),
               target.getItemBySlot(EquipmentSlot.HEAD),
               target.getItemBySlot(EquipmentSlot.CHEST),
               target.getItemBySlot(EquipmentSlot.LEGS),
               target.getItemBySlot(EquipmentSlot.FEET),
               target.getOffhandItem()
            };
            int drawAlphaInt = (int)(255.0F * alpha);
            if (this.mode.is("Полоска")) {
               float width = 100.0F;
               float height = 34.0F;
               float pad = 5.0F;
               float headSize = 24.0F;
               float headRadius = 4.0F;
               float contentStartX = x + 34.0F;
               float barW = 61.0F;
               float barH = 5.0F;
               float barRadius = 2.5F;
               float cardRadius = Math.min(this.rounding.get().floatValue(), height * 0.5F);
               if (ClickGuiScreen.isOccludedByWindow(x, y, width, height)) {
                  return;
               }

               renderer.shadow(x, y, width, height, cardRadius, 6.0F, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alpha)));
               renderer.blurRect(this.liquid.get(), x, y, width, height, cardRadius, ColorUtil.multiplyAlpha(PANEL_COLOR, alpha));
               float hurtPercent = 0.0F;
               if (target.hurtTime > 0) {
                  hurtPercent = Mth.clamp(target.hurtTime / 10.0F * 0.55F, 0.0F, 0.55F);
               }

               float headX = x + pad;
               float headY = y + pad;
               float headShakeX = 0.0F;
               if (target.hurtTime > 0) {
                  float shakeStrength = Mth.clamp(target.hurtTime / 10.0F, 0.0F, 1.0F);
                  float shakePhase = (float)(System.nanoTime() / 1.0E9 * 42.0);
                  headShakeX = Mth.sin(shakePhase) * 2.2F * shakeStrength;
               }

               float headDrawX = headX + headShakeX;
               if (this.particlesSetting.get()) {
                  this.updateAndRenderHeadParticles(renderer, target, headX, headY, headSize, alpha, barThemeColor);
               } else {
                  this.headParticles.clear();
               }

               Identifier skinTexture = this.getPlayerSkin(target);
               if (skinTexture != null) {
                  renderer.playerHead(skinTexture, headDrawX, headY, headSize, headRadius, alpha, hurtPercent);
               } else {
                  renderer.image("textures/avatar/ava.png", headDrawX, headY, headSize, headSize, ColorUtil.withAlpha(-1, drawAlphaInt));
               }

               renderer.roundedOutline(headDrawX, headY, headSize, headSize, headRadius, 0.5F, ColorUtil.rgba(255, 255, 255, (int)(25.0F * alpha)));
               if (useAlpha > 0.01F && !this.cachedUseStack.isEmpty()) {
                  float eatItemSize = 8.0F;
                  float eatItemX = headX + headSize - eatItemSize * 0.6F;
                  float eatItemY = headY + headSize - eatItemSize * 0.6F;
                  double time = System.currentTimeMillis() * 0.0157;
                  float bobY = eatItemY - (float)Math.abs(Math.cos(time)) * 2.5F;
                  this.drawTargetHudItemDirect(renderer, this.cachedUseStack, eatItemX, bobY, eatItemSize / 16.0F, alpha * useAlpha);
               }

               boolean hasEquip = this.hasEquipment(target);
               this.armorAnimation.update(hasEquip ? 1.0F : 0.0F, 0.35, TargetHud.Easings.QUAD_OUT);
               float armorProgress = this.armorAnimation.getValue();
               float nameY = Mth.lerp(armorProgress, y + 8.5F, y + 4.5F);
               float armorY = Mth.lerp(armorProgress, y + 15.0F, y + 14.0F);
               float barY = Mth.lerp(armorProgress, y + 20.0F, y + 25.0F);
               float heartSize = 7.0F;
               float hpTextSize = 6.0F;
               String hpStr = formatHp(targetHealthForAnim);
               float hpTextWidth = Fonts.SF_SEMIBOLD.width(hpStr, hpTextSize);
               float heartX = x + 100.0F - 5.0F - heartSize;
               float nameMidY = nameY + 3.75F;
               float heartMidY = nameMidY;
               float hpTextX = heartX - 2.0F - hpTextWidth;
               float hpTextY = nameY + 0.75F;
               int hpTextColor = ColorUtil.lerp(ColorUtil.rgba(235, 75, 75, 255), ColorUtil.rgba(110, 215, 120, 255), Mth.clamp(hpProgressAnimated, 0.0F, 1.0F));
               int hpColorAlpha = ColorUtil.withAlpha(hpTextColor, Math.round(255.0F * alpha));
               Fonts.SF_SEMIBOLD.draw(renderer, hpStr, hpTextX, hpTextY, hpTextSize, hpColorAlpha);
               FontAlign.drawAtMid(Fonts.HEART_ICON, renderer, "A", heartX, heartMidY, heartSize, hpColorAlpha, 0.44F);
               float nameSize = 7.5F;
               float maxNameW = hpTextX - contentStartX - 3.0F;
               float nameWidth = Fonts.SF_SEMIBOLD.width(name, nameSize);
               if (nameWidth > maxNameW && maxNameW > 5.0F) {
                  renderer.pushScissor(contentStartX, nameY - 1.0F, maxNameW, 11.0F);
                  Fonts.SF_SEMIBOLD.draw(renderer, name, contentStartX, nameY, nameSize, ColorUtil.multiplyAlpha(TEXT_COLOR, alpha));
                  renderer.popScissor();
               } else {
                  Fonts.SF_SEMIBOLD.draw(renderer, name, contentStartX, nameY, nameSize, ColorUtil.multiplyAlpha(TEXT_COLOR, alpha));
               }

               if (armorProgress > 0.01F) {
                  float slotSize = 8.0F;
                  float slotGap = 0.5F;
                  float itemScale = slotSize / 16.0F;
                  float armorAlpha = alpha * armorProgress;
                  EquipmentSlot[] armorSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

                  for (int i = 0; i < armorSlots.length; i++) {
                     float slotX = contentStartX + i * (slotSize + slotGap);
                     ItemStack stack = target.getItemBySlot(armorSlots[i]);
                     if (stack.isEmpty()) {
                        float dotSize = 3.0F;
                        float dotX = slotX + (slotSize - dotSize) * 0.5F;
                        float dotY = armorY + (slotSize - dotSize) * 0.5F;
                        renderer.circle(
                           dotX + dotSize * 0.5F, dotY + dotSize * 0.5F, dotSize * 0.5F, ColorUtil.rgba(255, 255, 255, Math.round(115.0F * armorAlpha))
                        );
                     } else {
                        this.drawTargetHudItemDirect(renderer, stack, slotX, armorY, itemScale, armorAlpha);
                     }
                  }

                  float handsW = 2.0F * slotSize + slotGap;
                  float handsStartX = contentStartX + barW - handsW;
                  ItemStack mainHand = target.getMainHandItem();
                  ItemStack offHand = target.getOffhandItem();
                  if (mainHand.isEmpty()) {
                     float dotSize = 3.0F;
                     float dotX = handsStartX + (slotSize - dotSize) * 0.5F;
                     float dotY = armorY + (slotSize - dotSize) * 0.5F;
                     renderer.circle(
                        dotX + dotSize * 0.5F, dotY + dotSize * 0.5F, dotSize * 0.5F, ColorUtil.rgba(255, 255, 255, Math.round(115.0F * armorAlpha))
                     );
                  } else {
                     this.drawTargetHudItemDirect(renderer, mainHand, handsStartX, armorY, itemScale, armorAlpha);
                  }

                  if (offHand.isEmpty()) {
                     float dotSize = 3.0F;
                     float dotX = handsStartX + slotSize + slotGap + (slotSize - dotSize) * 0.5F;
                     float dotY = armorY + (slotSize - dotSize) * 0.5F;
                     renderer.circle(
                        dotX + dotSize * 0.5F, dotY + dotSize * 0.5F, dotSize * 0.5F, ColorUtil.rgba(255, 255, 255, Math.round(115.0F * armorAlpha))
                     );
                  } else {
                     this.drawTargetHudItemDirect(renderer, offHand, handsStartX + slotSize + slotGap, armorY, itemScale, armorAlpha);
                  }
               }

               float barX = contentStartX;
               int var7 = barThemeColor;
               int var8 = ColorUtil.darken(var7, 0.65F);
               int var9 = ColorUtil.multiplyAlpha(var7, alpha * 0.35F);
               int var10 = ColorUtil.multiplyAlpha(var8, alpha * 0.35F);
               int var11 = ColorUtil.multiplyAlpha(var7, alpha * 0.15F);
               int var12 = ColorUtil.multiplyAlpha(var8, alpha * 0.15F);
               float var13 = barW * Mth.clamp(hpTrailProgressAnimated, 0.0F, 1.0F);
               if (var13 > 0.5F) {
                  renderer.horizontalGradient(barX, barY, var13, 5.0F, barRadius, var10, var9);
               }

               renderer.horizontalGradient(barX, barY, barW, 5.0F, barRadius, var12, var11);
               int var14 = ColorUtil.multiplyAlpha(var7, alpha);
               int var15 = ColorUtil.multiplyAlpha(var8, alpha);
               float var16 = barW * Mth.clamp(hpProgressAnimated, 0.0F, 1.0F);
               if (var16 > 0.5F) {
                  renderer.horizontalGradient(barX, barY, var16, 5.0F, barRadius, var15, var14);
               }

               if (hasAbsorption) {
                  int absDark = ColorUtil.rgb(130, 79, 4);
                  int absLight = ColorUtil.rgb(235, 161, 52);
                  int var17 = ColorUtil.multiplyAlpha(absDark, alpha * 0.9F);
                  int var18 = ColorUtil.multiplyAlpha(absLight, alpha * 0.9F);
                  int var19 = ColorUtil.multiplyAlpha(absDark, alpha * 0.7F);
                  int var20 = ColorUtil.multiplyAlpha(absLight, alpha * 0.7F);
                  float var21 = barW * Mth.clamp(goldenTrailProgressAnimated, 0.0F, 1.0F);
                  if (var21 > 0.5F) {
                     renderer.horizontalGradient(barX + barW - var21, barY, var21, 5.0F, barRadius, var20, var19);
                  }

                  float var22 = barW * Mth.clamp(goldenProgressAnimated, 0.0F, 1.0F);
                  if (var22 > 0.5F) {
                     renderer.horizontalGradient(barX + barW - var22, barY, var22, 5.0F, barRadius, var18, var17);
                  }
               }

               this.currentWidth = width;
               this.currentHeight = height;
            } else {
               float s = 0.9F;
               float headSize = 26.0F * s;
               float height = 36.0F * s;
               float blockTop = y + 5.0F * s;
               float nameSize = 8.5F * s;
               float nameWidth = Fonts.SF_SEMIBOLD.width(name, nameSize);
               float itemPitch = 10.5F * s;
               float itemsWidth = 6.0F * itemPitch - 1.7F * s;
               float textBlockWidth = Math.max(nameWidth, itemsWidth);
               float ringSize = 26.0F * s;
               float hpSize = 8.5F * s;
               float healthBlockWidth = ringSize;
               float thickness = 2.0F * s;
               float gap = 6.0F * s;
               float width = 10.0F * s;

               for (int i = 0; i < this.order.size(); i++) {
                  width += this.elementWidth(this.order.get(i), headSize, textBlockWidth, healthBlockWidth);
                  if (i + 1 < this.order.size()) {
                     width += gap;
                  }
               }

               float cardRadius = Math.min(this.rounding.get().floatValue() * s, height * 0.5F);
               if (ClickGuiScreen.isOccludedByWindow(x, y, width, height)) {
                  return;
               }

               renderer.shadow(x, y, width, height, cardRadius, 6.0F * s, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * alpha)));
               renderer.blurRect(this.liquid.get(), x, y, width, height, cardRadius, ColorUtil.multiplyAlpha(PANEL_COLOR, alpha));
               if (useAlpha > 0.01F && !this.cachedUseStack.isEmpty()) {
                  float usePanelSize = height;
                  float useGap = 4.0F * s;
                  float useX = x - usePanelSize - useGap + (1.0F - useAlpha) * 5.0F;
                  float useY = y;
                  float indicatorAlpha = alpha * useAlpha;
                  int indicatorAlphaInt = Math.round(255.0F * indicatorAlpha);
                  float useRadius = usePanelSize * 0.5F;
                  renderer.shadow(useX, useY, usePanelSize, usePanelSize, useRadius, 6.0F * s, ColorUtil.rgba(0, 0, 0, Math.round(70.0F * indicatorAlpha)));
                  renderer.blurRect(this.liquid.get(), useX, useY, usePanelSize, usePanelSize, useRadius, ColorUtil.multiplyAlpha(PANEL_COLOR, indicatorAlpha));
                  float centerX = useX + usePanelSize * 0.5F;
                  float centerY = useY + usePanelSize * 0.5F;
                  float useRingRadius = 13.0F * s;
                  float useThickness = 2.0F * s * guiScale;
                  renderer.ringArc(
                     centerX, centerY, useRingRadius, useThickness, -90.0F, 270.0F, ColorUtil.rgba(255, 255, 255, Math.round(20.0F * indicatorAlpha))
                  );
                  renderer.ringArc(
                     centerX,
                     centerY,
                     useRingRadius,
                     useThickness,
                     -90.0F,
                     -90.0F + 360.0F * this.cachedUseProgress,
                     ColorUtil.withAlpha(barThemeColor, indicatorAlphaInt)
                  );
                  float itemScale = 0.7F * s * Mth.clamp(useAlpha * 1.35F, 0.0F, 1.0F);
                  float itemSize = 16.0F * itemScale;
                  renderer.itemOnly(this.cachedUseStack, centerX - itemSize * 0.5F, centerY - itemSize * 0.5F, itemScale);
               }

               float hurtPercent = 0.0F;
               if (target.hurtTime > 0) {
                  hurtPercent = Mth.clamp(target.hurtTime / 10.0F * 0.55F, 0.0F, 0.55F);
               }

               float cursorX = x + 5.0F * s;
               float minBlockX = x + 5.0F * s;
               float maxBlockX = x + width - 5.0F * s;
               this.visualXs.clear();
               this.hitWidths.clear();

               for (int i = 0; i < this.order.size(); i++) {
                  TargetHud.Element element = this.order.get(i);
                  float elementWidth = this.elementWidth(element, headSize, textBlockWidth, healthBlockWidth);
                  float elementX = cursorX;
                  if (element == this.draggedElement) {
                     elementX = Mth.clamp(this.elementDragMouseX - this.elementDragOffsetX, minBlockX, maxBlockX - elementWidth);
                  }

                  this.visualXs.put(element, elementX);
                  this.hitWidths.put(element, elementWidth);
                  switch (element) {
                     case HEAD:
                        float headShakeX = 0.0F;
                        if (target.hurtTime > 0) {
                           float shakeStrength = Mth.clamp(target.hurtTime / 10.0F, 0.0F, 1.0F);
                           float shakePhase = (float)(System.nanoTime() / 1.0E9 * 42.0);
                           headShakeX = Mth.sin(shakePhase) * 2.2F * s * shakeStrength;
                        }

                        float headDrawX = elementX + headShakeX;
                        if (this.particlesSetting.get()) {
                           this.updateAndRenderHeadParticles(renderer, target, elementX, blockTop, headSize, alpha, barThemeColor);
                        } else {
                           this.headParticles.clear();
                        }

                        Identifier skinTexture = this.getPlayerSkin(target);
                        float headRadius = Math.min(cardRadius, 6.0F * s);
                        if (skinTexture != null) {
                           renderer.playerHead(skinTexture, headDrawX, blockTop, headSize, headRadius, alpha, hurtPercent);
                        } else {
                           renderer.image("textures/avatar/ava.png", headDrawX, blockTop, headSize, headSize, ColorUtil.withAlpha(-1, drawAlphaInt));
                        }

                        renderer.roundedOutline(headDrawX, blockTop, headSize, headSize, headRadius, 0.5F, ColorUtil.rgba(255, 255, 255, (int)(25.0F * alpha)));
                        break;
                     case TEXT:
                        Fonts.SF_SEMIBOLD.draw(renderer, name, elementX, blockTop + 1.0F * s, nameSize, ColorUtil.multiplyAlpha(TEXT_COLOR, alpha));
                        float itemStartY = blockTop + 15.0F * s;
                        float itemVisualSize = 8.8F * s;
                        float itemCenterY = itemStartY + itemVisualSize * 0.5F;
                        int slot = 0;

                        for (; slot < 6; slot++) {
                           float itemX = elementX + slot * itemPitch;
                           ItemStack stack = items[slot];
                           if (stack != null && !stack.isEmpty()) {
                              renderer.itemOnly(stack, itemX, itemStartY, 0.55F * s);
                           } else {
                              String emptySlot = "x";
                              float emptySize = 7.0F * s;
                              float emptyX = itemX + (itemVisualSize - Fonts.SF_SEMIBOLD.width(emptySlot, emptySize)) * 0.5F;
                              float emptyY = FontAlign.top(Fonts.SF_SEMIBOLD, emptySize, itemCenterY, 0.36F);
                              Fonts.SF_SEMIBOLD.draw(renderer, emptySlot, emptyX, emptyY, emptySize, ColorUtil.rgba(203, 209, 222, (int)(130.0F * alpha)));
                           }
                        }
                        break;
                     case HEALTH:
                        float ringCenterX = elementX + ringSize * 0.5F;
                        float ringCenterY = blockTop + ringSize * 0.5F;
                        float ringRadius = ringSize * 0.5F;
                        float ringThickness = thickness * guiScale;
                        renderer.ringArc(
                           ringCenterX, ringCenterY, ringRadius, ringThickness, -90.0F, 270.0F, ColorUtil.rgba(255, 255, 255, Math.round(20.0F * alpha))
                        );
                        float activePercent = Mth.clamp(hpProgressAnimated, 0.0F, 1.0F);
                        float activeEndAngle = -90.0F + 360.0F * activePercent;
                        int activeCol = ColorUtil.withAlpha(barThemeColor, drawAlphaInt);
                        renderer.ringArc(ringCenterX, ringCenterY, ringRadius, ringThickness, -90.0F, activeEndAngle, activeCol);
                        if (goldenAlpha > 0.01F && hasAbsorption) {
                           float goldenBarAlpha = goldenAlpha * alpha;
                           int goldenCol = ColorUtil.withAlpha(ColorUtil.rgba(236, 183, 39, 255), (int)(goldenBarAlpha * 255.0F));
                           float goldenPercent = Mth.clamp(goldenProgressAnimated, 0.0F, 1.0F);
                           float goldenEndAngle = -90.0F + 360.0F * goldenPercent;
                           renderer.ringArc(ringCenterX, ringCenterY, ringRadius, ringThickness, -90.0F, goldenEndAngle, goldenCol);
                        }

                        float hpTop = FontAlign.top(Fonts.SF_SEMIBOLD, hpSize, ringCenterY, 0.36F);
                        this.renderRollingHealth(renderer, hpText, elementX + elementWidth * 0.5F, hpTop, hpSize, drawAlphaInt);
                  }

                  cursorX += elementWidth;
                  if (i + 1 < this.order.size()) {
                     cursorX += gap;
                  }
               }

               if (!this.order.contains(TargetHud.Element.HEAD)) {
                  this.headParticles.clear();
               }

               this.currentWidth = width;
               this.currentHeight = height;
            }

            if (chatOpen) {
               this.settingsAnim.update(this.settingsOpen ? 1.0F : 0.0F);
            } else {
               this.settingsOpen = false;
               this.settingsAnim.update(0.0F);
            }

            float popupProgress = this.settingsAnim.getValue();
            if (popupProgress > 0.005F) {
               int baseDark = ColorUtil.rgba(8, 12, 18, 255);
               int themedDark = ColorUtil.lerp(baseDark, Theme.ACCENT, 0.12F);
               this.renderSettingsPopup(renderer, x, y, this.currentWidth, alpha * popupProgress, themedDark);
            }
         } else {
            this.lastTarget = null;
            this.particleTarget = null;
            this.headParticles.clear();
            this.lastTargetHurtTime = 0;
            this.currentWidth = 0.0F;
            this.currentHeight = 0.0F;
            this.goldenAlphaAnimation.setValue(0.0F);
            this.ABValueAnimation.setValue(0.0F);
            this.goldenHpAnimation.setValue(0.0F);
            this.goldenHpTrailAnimation.setValue(0.0F);
            this.useAlphaAnimation.setValue(0.0F);
            this.useProgressAnimation.setValue(0.0F);
            this.armorAnimation.setValue(0.0F);
            this.useIndicatorTarget = null;
            this.cachedUseStack = ItemStack.EMPTY;
            this.cachedUseProgress = 0.0F;
         }
      } else {
         this.lastTarget = null;
         this.particleTarget = null;
         this.useIndicatorTarget = null;
         this.headParticles.clear();
         this.cachedUseStack = ItemStack.EMPTY;
         this.lastTargetHurtTime = 0;
         this.currentWidth = 0.0F;
         this.currentHeight = 0.0F;
      }
   }

   private float elementWidth(TargetHud.Element element, float headSize, float textBlockWidth, float healthBlockWidth) {
      if (element == TargetHud.Element.HEAD) {
         return headSize;
      } else if (element == TargetHud.Element.TEXT) {
         return textBlockWidth;
      } else {
         return element == TargetHud.Element.HEALTH ? healthBlockWidth : 0.0F;
      }
   }

   private void syncElementOrder() {
      List<TargetHud.Element> restored = new ArrayList<>();

      for (String value : this.elementOrder.get().split(",")) {
         try {
            TargetHud.Element item = TargetHud.Element.valueOf(value.trim());
            if (!restored.contains(item)) {
               restored.add(item);
            }
         } catch (IllegalArgumentException var7) {
         }
      }

      for (TargetHud.Element item : TargetHud.Element.values()) {
         if (!restored.contains(item)) {
            restored.add(item);
         }
      }

      if (!restored.equals(this.order)) {
         this.order.clear();
         this.order.addAll(restored);
      }
   }

   private void saveElementOrder() {
      StringBuilder out = new StringBuilder();

      for (TargetHud.Element item : this.order) {
         if (!out.isEmpty()) {
            out.append(',');
         }

         out.append(item.name());
      }

      this.elementOrder.set(out.toString());
   }

   private void updateHealthTextAnimation(String healthText) {
      if (this.currentHealthText == null) {
         this.previousHealthText = healthText;
         this.currentHealthText = healthText;
      } else {
         if (!healthText.equals(this.currentHealthText)) {
            this.previousHealthText = this.currentHealthText;
            this.currentHealthText = healthText;
            this.healthTextChangedAtNs = System.nanoTime();
         }
      }
   }

   private void renderRollingHealth(Renderer2D renderer, String healthText, float centerX, float top, float size, int alpha) {
      float progress = this.healthTextChangedAtNs == 0L
         ? 1.0F
         : Mth.clamp((float)(System.nanoTime() - this.healthTextChangedAtNs) / 1.0E9F / 0.11F, 0.0F, 1.0F);
      if (progress >= 1.0F) {
         this.previousHealthText = this.currentHealthText;
      }

      String from = this.previousHealthText == null ? healthText : this.previousHealthText;
      String to = this.currentHealthText == null ? healthText : this.currentHealthText;
      float lineHeight = size + 1.0F;
      float clipWidth = this.ringSizeForHealthText(from, to, size) + 2.0F;
      float clipX = centerX - clipWidth * 0.5F;
      int color = ColorUtil.multiplyAlpha(TEXT_COLOR, alpha);
      renderer.pushScissor(clipX, top, clipWidth, lineHeight);
      if (from.length() != to.length()) {
         this.drawCenteredHealth(renderer, from, centerX, top - lineHeight * progress, size, color);
         this.drawCenteredHealth(renderer, to, centerX, top + lineHeight * (1.0F - progress), size, color);
      } else {
         float startX = centerX - Fonts.SF_SEMIBOLD.width(to, size) * 0.5F;

         for (int i = 0; i < to.length(); i++) {
            String oldDigit = String.valueOf(from.charAt(i));
            String newDigit = String.valueOf(to.charAt(i));
            float digitWidth = Fonts.SF_SEMIBOLD.width(newDigit, size);
            if (oldDigit.equals(newDigit)) {
               Fonts.SF_SEMIBOLD.draw(renderer, newDigit, startX, top, size, color);
            } else {
               Fonts.SF_SEMIBOLD.draw(renderer, oldDigit, startX, top - lineHeight * progress, size, color);
               Fonts.SF_SEMIBOLD.draw(renderer, newDigit, startX, top + lineHeight * (1.0F - progress), size, color);
            }

            startX += digitWidth;
         }
      }

      renderer.popScissor();
   }

   private float ringSizeForHealthText(String first, String second, float size) {
      return Math.max(Fonts.SF_SEMIBOLD.width(first, size), Fonts.SF_SEMIBOLD.width(second, size));
   }

   private void drawCenteredHealth(Renderer2D renderer, String text, float centerX, float y, float size, int color) {
      Fonts.SF_SEMIBOLD.drawCentered(renderer, text, centerX, y, size, color);
   }

   private String formatHudNumber(float value) {
      int rounded = Math.round(value);
      return Math.abs(value - rounded) < 0.05F ? String.valueOf(rounded) : String.format(Locale.ROOT, "%.1f", value);
   }

   private void renderSettingsPopup(Renderer2D renderer, float hudX, float hudY, float hudW, float popAlpha, int themedDark) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getWindow() != null) {
         float screenW = mc.getWindow().getGuiScaledWidth();
         float screenH = mc.getWindow().getGuiScaledHeight();
         double screenPhysicalW = mc.getWindow().getScreenWidth();
         double screenPhysicalH = mc.getWindow().getScreenHeight();
         double scaledMouseX = screenPhysicalW > 0.0 ? mc.mouseHandler.xpos() * screenW / screenPhysicalW : 0.0;
         double scaledMouseY = screenPhysicalH > 0.0 ? mc.mouseHandler.ypos() * screenH / screenPhysicalH : 0.0;
         float s = 0.9F;
         float textSize = 9.0F * s;
         float sidePad = 4.0F * s;
         float topPad = 4.0F * s;
         float rowH = 19.0F * s;
         float rowPitch = 22.0F * s;
         float textIndent = 10.0F * s;
         float maxOptW = Math.max(Fonts.SF_SEMIBOLD.width("Круг", textSize), Fonts.SF_SEMIBOLD.width("Полоска", textSize));
         float popupW = Math.max(94.0F * s, maxOptW + textIndent + 16.0F * s);
         float popupH = 2.0F * rowPitch + 8.0F * s;
         float radius = Math.min(12.0F * s, popupH * 0.5F);
         float popupX = hudX + hudW + 6.0F * s;
         if (popupX + popupW > screenW - 6.0F) {
            popupX = hudX - popupW - 6.0F * s;
         }

         float popupY = Math.max(6.0F, Math.min(screenH - popupH - 6.0F, hudY - 2.0F));
         this.lastPopupX = popupX;
         this.lastPopupY = popupY;
         this.lastPopupW = popupW;
         this.lastPopupH = popupH;
         this.setRowX = popupX + sidePad;
         this.setRowW = popupW - sidePad * 2.0F;
         this.setRowH = rowH;
         this.setRow1Y = popupY + topPad;
         this.setRow2Y = popupY + topPad + rowPitch;
         float open = this.settingsAnim.getValue();
         float slideOffsetY = (1.0F - open) * 6.0F * s;
         float drawPopupY = popupY + slideOffsetY;
         int popAlphaInt = Math.round(255.0F * popAlpha);
         renderer.shadow(popupX, drawPopupY, popupW, popupH, radius, 14.0F * s, ColorUtil.rgba(0, 0, 0, Math.round(130.0F * popAlpha)));
         renderer.blurRect(this.liquid.get(), popupX, drawPopupY, popupW, popupH, radius, ColorUtil.multiplyAlpha(ColorUtil.rgba(16, 18, 24, 246), popAlpha));
         renderer.roundedOutline(popupX, drawPopupY, popupW, popupH, radius, 1.0F, ColorUtil.rgba(255, 255, 255, Math.round(14.0F * popAlpha)));
         renderer.pushScissor(popupX, drawPopupY, popupW, popupH);
         float rowX = popupX + sidePad;
         float rowW = popupW - sidePad * 2.0F;
         float itemRadius = 6.0F * s;
         float reveal0 = Mth.clamp(open / 0.72F, 0.0F, 1.0F);
         float row0Y = drawPopupY + topPad + (1.0F - reveal0) * 7.0F * s;
         boolean circleSelected = this.mode.is("Круг");
         boolean circleHover = this.isMouseOver(scaledMouseX, scaledMouseY, rowX, row0Y, rowW, rowH);
         this.circleHoverAnim.update(circleHover && !circleSelected ? 1.0F : 0.0F);
         float circleHovVal = this.circleHoverAnim.getValue();
         float circleTextY = FontAlign.top(Fonts.SF_SEMIBOLD, textSize, row0Y + rowH * 0.5F, 0.36F);
         if (circleSelected) {
            renderer.rounded(rowX, row0Y, rowW, rowH, itemRadius, ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 24), popAlpha));
            Fonts.SF_SEMIBOLD.draw(renderer, "Круг", rowX + textIndent, circleTextY, textSize, ColorUtil.multiplyAlpha(TEXT_COLOR, popAlpha));
         } else {
            if (circleHovVal > 0.01F) {
               renderer.rounded(rowX, row0Y, rowW, rowH, itemRadius, ColorUtil.rgba(255, 255, 255, Math.round(14.0F * circleHovVal * popAlpha)));
            }

            int optCol = ColorUtil.lerp(ColorUtil.rgba(196, 199, 208, Math.round(170.0F * popAlpha)), TEXT_COLOR, circleHovVal);
            Fonts.SF_SEMIBOLD.draw(renderer, "Круг", rowX + textIndent, circleTextY, textSize, optCol);
         }

         float reveal1 = Mth.clamp((open - 0.12F) / 0.72F, 0.0F, 1.0F);
         float row1Y = drawPopupY + topPad + rowPitch + (1.0F - reveal1) * 7.0F * s;
         boolean barSelected = this.mode.is("Полоска");
         boolean barHover = this.isMouseOver(scaledMouseX, scaledMouseY, rowX, row1Y, rowW, rowH);
         this.barHoverAnim.update(barHover && !barSelected ? 1.0F : 0.0F);
         float barHovVal = this.barHoverAnim.getValue();
         float barTextY = FontAlign.top(Fonts.SF_SEMIBOLD, textSize, row1Y + rowH * 0.5F, 0.36F);
         if (barSelected) {
            renderer.rounded(rowX, row1Y, rowW, rowH, itemRadius, ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 24), popAlpha));
            Fonts.SF_SEMIBOLD.draw(renderer, "Полоска", rowX + textIndent, barTextY, textSize, ColorUtil.multiplyAlpha(TEXT_COLOR, popAlpha));
         } else {
            if (barHovVal > 0.01F) {
               renderer.rounded(rowX, row1Y, rowW, rowH, itemRadius, ColorUtil.rgba(255, 255, 255, Math.round(14.0F * barHovVal * popAlpha)));
            }

            int optCol = ColorUtil.lerp(ColorUtil.rgba(196, 199, 208, Math.round(170.0F * popAlpha)), TEXT_COLOR, barHovVal);
            Fonts.SF_SEMIBOLD.draw(renderer, "Полоска", rowX + textIndent, barTextY, textSize, optCol);
         }

         int selIndex = barSelected ? 1 : 0;
         this.settingsRailAnim.update(selIndex * rowPitch);
         float railH = 14.0F * s;
         float railInset = (rowH - railH) * 0.5F;
         float railY = drawPopupY + topPad + railInset + this.settingsRailAnim.getValue();
         renderer.rounded(popupX + 1.5F * s, railY, 2.2F * s, railH, 1.1F * s, ColorUtil.withAlpha(Theme.ACCENT, popAlphaInt));
         renderer.popScissor();
      }
   }

   private boolean isMouseOver(double mx, double my, float rx, float ry, float rw, float rh) {
      return mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rh;
   }

   private static final class AnimationUtils {
      private float currentValue;
      private float targetValue;
      private float fromValue;
      private float speed;
      private TargetHud.Easing easing;
      private long startTime;
      private double duration;
      private boolean isRunning;

      public AnimationUtils(float initialValue, float speed, TargetHud.Easing easing) {
         this.currentValue = initialValue;
         this.targetValue = initialValue;
         this.fromValue = initialValue;
         this.speed = speed;
         this.easing = easing != null ? easing : TargetHud.Easings.LINEAR;
         this.startTime = 0L;
         this.duration = 0.0;
         this.isRunning = false;
      }

      public void update(float target) {
         if (Math.abs(this.targetValue - target) > 1.0E-5F) {
            this.targetValue = target;
            this.fromValue = this.currentValue;
            this.startTime = System.nanoTime();
            this.duration = 1.0 / this.speed * 2.0;
            this.isRunning = true;
         }

         if (!this.isRunning) {
            this.currentValue = this.targetValue;
         } else if (this.isDone()) {
            this.currentValue = this.targetValue;
            this.isRunning = false;
         } else {
            double part = this.calculatePart();
            float easedPart = (float)this.easing.ease(part);
            this.currentValue = Mth.lerp(easedPart, this.fromValue, this.targetValue);
         }
      }

      public void update(float target, double durationSeconds, TargetHud.Easing easing) {
         if (Math.abs(this.targetValue - target) > 1.0E-5F) {
            this.targetValue = target;
            this.fromValue = this.currentValue;
            this.startTime = System.nanoTime();
            this.duration = durationSeconds;
            this.easing = easing != null ? easing : this.easing;
            this.isRunning = true;
         }

         if (!this.isRunning) {
            this.currentValue = this.targetValue;
         } else if (this.isDone()) {
            this.currentValue = this.targetValue;
            this.isRunning = false;
         } else {
            double part = this.calculatePart();
            float easedPart = (float)this.easing.ease(part);
            this.currentValue = Mth.lerp(easedPart, this.fromValue, this.targetValue);
         }
      }

      private double calculatePart() {
         if (!this.isRunning) {
            return 1.0;
         }

         long now = System.nanoTime();
         double elapsed = (now - this.startTime) / 1.0E9;
         return this.duration <= 0.0 ? 1.0 : Mth.clamp(elapsed / this.duration, 0.0, 1.0);
      }

      public float getValue() {
         return this.currentValue;
      }

      public void setValue(float value) {
         this.currentValue = value;
         this.targetValue = value;
         this.fromValue = value;
         this.isRunning = false;
      }

      public void setSpeed(float speed) {
         this.speed = speed;
         this.duration = 1.0 / speed;
      }

      public boolean isDone() {
         return this.calculatePart() >= 1.0;
      }
   }

   private interface Easing {
      double ease(double var1);
   }

   private static final class Easings {
      static final TargetHud.Easing LINEAR = value -> value;
      static final TargetHud.Easing QUAD_OUT = value -> 1.0 - Math.pow(1.0 - value, 2.0);
      static final TargetHud.Easing EXPO_OUT = value -> value >= 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * value);
   }

   private enum Element {
      HEAD,
      TEXT,
      HEALTH;
   }

   private static final class HeadParticle {
      float x;
      float y;
      float vx;
      float vy;
      float size;
      float age;
      float maxAge;
   }
}
