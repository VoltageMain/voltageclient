package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class TNTTimer extends Module {
   public static TNTTimer INSTANCE;
   private final Map<Integer, long[]> entityAnims = new HashMap<>();
   private final Map<Integer, String> lastFuseText = new HashMap<>();
   private final Map<Integer, Long> tickThump = new HashMap<>();
   private static final String COLOR_WHITE = "Белый";
   private static final String COLOR_TIME = "По времени";
   private static final String COLOR_THEME = "Тема";
   private static final String COLOR_CUSTOM = "Свой";
   private static final String FORMAT_RU = "1,0 сек";
   private static final String FORMAT_EN = "1.0s";
   private static final String FORMAT_NUM = "1.0";
   private final SliderSetting scale = this.setting(new SliderSetting("Масштаб", "Основное", 1.0, 0.5, 2.0, 0.05));
   private final SliderSetting rounding = this.setting(new SliderSetting("Скругление", "Основное", 4.0, 0.0, 15.0, 0.5));
   private final SliderSetting yOffset = this.setting(new SliderSetting("Высота", "Основное", 0.3, 0.0, 2.0, 0.05));
   private final BooleanSetting showIcon = this.setting(new BooleanSetting("Иконка TNT", "Основное", true));
   private final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Основное", false));
   private final SliderSetting maxDistance = this.setting(new SliderSetting("Дистанция", "Основное", 64.0, 10.0, 128.0, 2.0));
   private final ModeSetting formatMode = this.setting(new ModeSetting("Формат", "Текст", "1,0 сек", "1,0 сек", "1.0s", "1.0"));
   private final ModeSetting colorMode = this.setting(new ModeSetting("Цвет текста", "Цвет", "Белый", "Белый", "По времени", "Тема", "Свой"));
   private final ColorSetting customColor = this.setting(
      new ColorSetting("Свой цвет", "Цвет", ColorUtil.rgb(255, 255, 255)).visibleWhen(() -> this.colorMode.is("Свой"))
   );
   private final SliderSetting bgAlpha = this.setting(new SliderSetting("Прозрачность фона", "Цвет", 140.0, 0.0, 255.0, 5.0));
   private ItemStack cachedTntStack;

   public TNTTimer() {
      super("TNTTimer", "Отображает таймер до взрыва динамита с блюром и иконкой.", Category.VISUALS, "Геймплей");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.entityAnims.clear();
      this.lastFuseText.clear();
      this.tickThump.clear();
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(true);
         float userScale = this.scale.get().floatValue();
         float maxDist = this.maxDistance.get().floatValue();
         float maxDistSq = maxDist * maxDist;
         float heightOffset = this.yOffset.get().floatValue();
         boolean hasIcon = this.showIcon.get();
         boolean isLiquid = this.liquid.get();
         float roundRadius = this.rounding.get().floatValue();
         int panelAlpha = (int)Math.clamp(this.bgAlpha.get().floatValue(), 0.0F, 255.0F);
         int bgColor = ColorUtil.rgba(7, 7, 7, panelAlpha);
         if (hasIcon && this.cachedTntStack == null) {
            this.cachedTntStack = new ItemStack(Items.TNT);
         }

         ItemStack tntStack = hasIcon ? this.cachedTntStack : null;

         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PrimedTnt tnt && !tnt.isRemoved()) {
               double distSq = mc.player.distanceToSqr(tnt);
               if (!(distSq > maxDistSq)) {
                  double x = Mth.lerp(tickDelta, tnt.xo, tnt.getX());
                  double y = Mth.lerp(tickDelta, tnt.yo, tnt.getY()) + tnt.getBbHeight() + heightOffset;
                  double z = Mth.lerp(tickDelta, tnt.zo, tnt.getZ());
                  Vec2 screenPos = this.worldToScreen(mc, x, y, z);
                  if (screenPos != null && !ClickGuiScreen.isOccludedByWindow(screenPos.x, screenPos.y)) {
                     float dist = (float)Math.sqrt(distSq);
                     float distFactor = Mth.clamp(1.0F - dist / 35.0F, 0.55F, 1.0F);
                     float totalScale = distFactor * userScale;
                     int fuseTicks = tnt.getFuse();
                     float seconds = Math.max(0.0F, fuseTicks / 20.0F);
                     String formattedNumber = String.format(Locale.ROOT, "%.1f", seconds);
                     String timeText;
                     if (this.formatMode.is("1,0 сек")) {
                        timeText = formattedNumber.replace('.', ',') + " сек";
                     } else if (this.formatMode.is("1.0s")) {
                        timeText = formattedNumber + "s";
                     } else {
                        timeText = formattedNumber;
                     }

                     long nowMs = System.currentTimeMillis();
                     long[] state = this.entityAnims.get(tnt.getId());
                     if (state == null) {
                        state = new long[]{nowMs};
                        this.entityAnims.put(tnt.getId(), state);
                     }

                     float appearT = Easing.clamp01((float)(nowMs - state[0]) / 240.0F);
                     float appearScale = 0.62F + 0.38F * (1.0F + 1.9F * (float)Math.pow(appearT - 1.0, 3.0) + 1.4F * (float)Math.pow(appearT - 1.0, 2.0));
                     float urgency = Mth.clamp(1.0F - seconds / 4.0F, 0.0F, 1.0F);
                     float periodMs = Math.max(120.0F, 1100.0F - 820.0F * urgency * urgency);
                     float beatPhase = (float)(nowMs % (long)periodMs) / periodMs;
                     float beat = (float)Math.pow(Math.sin(Math.PI * beatPhase), 3.0) * urgency;
                     String lastShown = this.lastFuseText.get(tnt.getId());
                     if (lastShown != null && !lastShown.equals(formattedNumber)) {
                        this.tickThump.put(tnt.getId(), nowMs);
                     }

                     this.lastFuseText.put(tnt.getId(), formattedNumber);
                     Long thumpAt = this.tickThump.get(tnt.getId());
                     float thump = 0.0F;
                     if (thumpAt != null) {
                        float t = (float)(nowMs - thumpAt) / 190.0F;
                        if (t >= 1.0F) {
                           this.tickThump.remove(tnt.getId());
                        } else {
                           thump = (float)Math.sin(Math.PI * t);
                        }
                     }

                     float motionScale = appearScale * (1.0F + 0.05F * beat + 0.035F * thump);
                     float fontSize = 9.5F * totalScale;
                     float textW = Fonts.SF_SEMIBOLD.width(timeText, fontSize);
                     float textH = Fonts.SF_SEMIBOLD.lineHeight(fontSize);
                     float itemSize = 12.0F * totalScale;
                     float itemScale = itemSize / 16.0F;
                     float gap = 4.0F * totalScale;
                     float padX = 5.0F * totalScale;
                     float padY = 3.0F * totalScale;
                     float contentW = (hasIcon ? itemSize + gap : 0.0F) + textW;
                     float w = padX * 2.0F + contentW;
                     float h = Math.max(itemSize, textH) + padY * 2.0F;
                     float radius = roundRadius * totalScale;
                     float bgX = screenPos.x - w / 2.0F;
                     float bgY = screenPos.y - h / 2.0F;
                     Matrix3x2fStack pose = renderer.poseStack();
                     pose.pushMatrix();
                     pose.translate(screenPos.x, screenPos.y);
                     pose.scale(motionScale, motionScale);
                     pose.translate(-screenPos.x, -screenPos.y);

                     try {
                        renderer.blurRect(isLiquid, bgX, bgY, w, h, radius, bgColor);
                        if (hasIcon && tntStack != null) {
                           float iconX = bgX + padX;
                           float iconY = bgY + (h - itemSize) / 2.0F;
                           float iconShiver = beat * 0.06F * (float)Math.sin(nowMs * 0.045);
                           Matrix3x2fStack iconPose = renderer.poseStack();
                           iconPose.pushMatrix();
                           iconPose.translate(iconX + itemSize / 2.0F, iconY + itemSize / 2.0F);
                           iconPose.rotate(iconShiver);
                           iconPose.translate(-(iconX + itemSize / 2.0F), -(iconY + itemSize / 2.0F));

                           try {
                              renderer.itemOnly(tntStack, iconX, iconY, itemScale * (1.0F + 0.08F * beat));
                           } finally {
                              iconPose.popMatrix();
                           }
                        }

                        float textX = hasIcon ? bgX + padX + itemSize + gap : bgX + padX;
                        float textY = bgY + (h - textH) / 2.0F;
                        int textColor = this.resolveTextColor(seconds);
                        Fonts.SF_SEMIBOLD.draw(renderer, timeText, textX, textY, fontSize, textColor);
                     } finally {
                        pose.popMatrix();
                     }
                  }
               }
            }
         }

         if (this.entityAnims.size() > 96 || mc.level.getGameTime() % 200L == 0L) {
            long nowMs = System.currentTimeMillis();
            Iterator<Entry<Integer, long[]>> it = this.entityAnims.entrySet().iterator();

            while (it.hasNext()) {
               if (nowMs - it.next().getValue()[0] > 8000L) {
                  it.remove();
               }
            }

            this.lastFuseText.clear();
         }
      } else {
         this.entityAnims.clear();
         this.lastFuseText.clear();
         this.tickThump.clear();
      }
   }

   private int resolveTextColor(float seconds) {
      if (this.colorMode.is("Белый")) {
         return -1;
      }

      if (this.colorMode.is("Тема")) {
         return Theme.ACCENT;
      }

      if (this.colorMode.is("Свой")) {
         return this.customColor.get();
      }

      if (this.colorMode.is("По времени")) {
         float ratio = Math.clamp(seconds / 4.0F, 0.0F, 1.0F);
         if (ratio > 0.5F) {
            float t = (ratio - 0.5F) * 2.0F;
            return ColorUtil.lerp(ColorUtil.rgb(255, 220, 60), ColorUtil.rgb(80, 255, 80), t);
         } else {
            float t = ratio * 2.0F;
            return ColorUtil.lerp(ColorUtil.rgb(255, 60, 60), ColorUtil.rgb(255, 220, 60), t);
         }
      } else {
         return -1;
      }
   }

   private Vec2 worldToScreen(Minecraft mc, double worldX, double worldY, double worldZ) {
      if (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Vec3 camPos = mc.gameRenderer.mainCamera().position();
         double dx = worldX - camPos.x;
         double dy = worldY - camPos.y;
         double dz = worldZ - camPos.z;
         Quaternionf rotation = mc.gameRenderer.mainCamera().rotation();
         Vector3f relativePos = new Vector3f((float)dx, (float)dy, (float)dz);
         Quaternionf conjugate = new Quaternionf(rotation).conjugate();
         relativePos.rotate(conjugate);
         if (mc.getCameraEntity() instanceof LivingEntity living) {
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            float f = living.hurtTime - tickDelta;
            if (f > 0.0F) {
               f /= living.hurtDuration;
               f = Mth.sin(f * f * f * f * (float) Math.PI);
               float g = living.getHurtDir();
               float tiltScale = ((Double)mc.options.damageTiltStrength().get()).floatValue();
               relativePos.rotateY((float)Math.toRadians(-g));
               relativePos.rotateZ((float)Math.toRadians(-f * 14.0F * tiltScale));
               relativePos.rotateY((float)Math.toRadians(g));
            }
         }

         float depth = -relativePos.z;
         if (depth <= 0.05F) {
            return null;
         }

         float fov = mc.gameRenderer.mainCamera().getFov();
         if (Zoom.INSTANCE != null) {
            fov = Zoom.INSTANCE.getEffectiveFov(fov);
         }

         double halfFovRad = Math.toRadians(fov * 0.5);
         double h = depth * Math.tan(halfFovRad);
         double screenWidth = mc.getWindow().getGuiScaledWidth();
         double screenHeight = mc.getWindow().getGuiScaledHeight();
         float aspect = (float)(screenWidth / screenHeight);
         if (AspectRatio.INSTANCE != null && AspectRatio.INSTANCE.isActive()) {
            aspect = AspectRatio.INSTANCE.getRatio();
         }

         double sx = screenWidth / 2.0 + relativePos.x / (h * aspect) * (screenWidth / 2.0);
         double sy = screenHeight / 2.0 - relativePos.y / h * (screenHeight / 2.0);
         return !(sx < -200.0) && !(sx > screenWidth + 200.0) && !(sy < -200.0) && !(sy > screenHeight + 200.0) ? new Vec2((float)sx, (float)sy) : null;
      } else {
         return null;
      }
   }
}
