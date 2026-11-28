package dev.voltage.modules.impl.render;

import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public final class Armor extends Module {
   public static Armor INSTANCE;
   private static final float PAD = 3.0F;
   private static final float CELL = 14.0F;
   private static final float GAP = 1.0F;
   private static final float ITEM_SCALE = 0.75F;
   private static final float ITEM_SIZE = 12.0F;
   private static final float LONG_SIDE = 65.0F;
   private static final float SHORT_SIDE = 20.0F;
   private static final float EDGE_ZONE = 30.0F;
   private static final float EDGE_HYSTERESIS = 5.0F;
   public final SliderSetting xCoord = this.setting(new SliderSetting("xCoord", "Position", 160.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting yCoord = this.setting(new SliderSetting("yCoord", "Position", 200.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 7.0, 0.0, 30.0, 0.5));
   private boolean dragging;
   private float dragOffsetX;
   private float dragOffsetY;
   private boolean vertical;
   private float currentWidth = 65.0F;
   private float currentHeight = 20.0F;
   private final float[] slotPresence = new float[4];
   private final boolean[] slotWasPresent = new boolean[4];
   private final long[] slotEquippedAt = new long[4];
   private final float[] slotDamageFlash = new float[4];
   private final int[] slotDurability = new int[4];
   private static final float EQUIP_POP_MS = 340.0F;
   private static final float DAMAGE_FLASH_MS = 420.0F;

   public Armor() {
      super("Armor", "Показывает надетую броню и её прочность.", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
      this.setEnabled(true);
   }

   public float x() {
      return this.xCoord.get().floatValue();
   }

   public void setX(float value) {
      this.xCoord.set(value);
   }

   public float y() {
      return this.yCoord.get().floatValue();
   }

   public void setY(float value) {
      this.yCoord.set(value);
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

   public void setDragging(boolean value) {
      this.dragging = value;
   }

   public float getDragOffsetX() {
      return this.dragOffsetX;
   }

   public void setDragOffsetX(float value) {
      this.dragOffsetX = value;
   }

   public float getDragOffsetY() {
      return this.dragOffsetY;
   }

   public void setDragOffsetY(float value) {
      this.dragOffsetY = value;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getWindow() != null) {
         float sw = mc.getWindow().getGuiScaledWidth();
         float sh = mc.getWindow().getGuiScaledHeight();
         float oldW = this.currentWidth;
         float oldH = this.currentHeight;
         float px = this.x();
         float py = this.y();
         float distanceX = Math.min(Math.abs(px), Math.abs(sw - (px + oldW)));
         float distanceY = Math.min(Math.abs(py), Math.abs(sh - (py + oldH)));
         if (distanceX <= 30.0F && distanceX + 5.0F < distanceY) {
            this.vertical = true;
         } else if (distanceY <= 30.0F && distanceY + 5.0F < distanceX) {
            this.vertical = false;
         } else if (distanceX <= 30.0F && distanceY <= 30.0F) {
            this.vertical = distanceX < distanceY;
         }

         this.currentWidth = this.vertical ? 20.0F : 65.0F;
         this.currentHeight = this.vertical ? 65.0F : 20.0F;
         if (this.dragging && oldW > 0.01F && oldH > 0.01F) {
            this.dragOffsetX = clamp(this.dragOffsetX / oldW, 0.0F, 1.0F) * this.currentWidth;
            this.dragOffsetY = clamp(this.dragOffsetY / oldH, 0.0F, 1.0F) * this.currentHeight;
         }

         if (Math.abs(sw - (px + oldW)) <= 2.0F) {
            px = sw - this.currentWidth;
         }

         if (Math.abs(sh - (py + oldH)) <= 2.0F) {
            py = sh - this.currentHeight;
         }

         px = clamp(px, 0.0F, Math.max(0.0F, sw - this.currentWidth));
         py = clamp(py, 0.0F, Math.max(0.0F, sh - this.currentHeight));
         this.setX(px);
         this.setY(py);
         float x = Math.round(px);
         float y = Math.round(py);
         float w = this.currentWidth;
         float h = this.currentHeight;
         if (!ClickGuiScreen.isOccludedByWindow(x, y, w, h)) {
            float radius = this.rounding.get().floatValue();
            renderer.blurRect(this.liquid.get(), x, y, w, h, radius, 10.0F, ColorUtil.rgba(7, 7, 10, 205));
            ItemStack[] armour = new ItemStack[]{
               mc.player.getItemBySlot(EquipmentSlot.FEET),
               mc.player.getItemBySlot(EquipmentSlot.LEGS),
               mc.player.getItemBySlot(EquipmentSlot.CHEST),
               mc.player.getItemBySlot(EquipmentSlot.HEAD)
            };
            long nowMs = System.currentTimeMillis();

            for (int i = 0; i < armour.length; i++) {
               float cellX = x + 3.0F + (this.vertical ? 0.0F : i * 15.0F);
               float cellY = y + 3.0F + (this.vertical ? i * 15.0F : 0.0F);
               ItemStack stack = armour[i];
               boolean present = !stack.isEmpty();
               float targetPresence = present ? 1.0F : 0.0F;
               this.slotPresence[i] = this.slotPresence[i] + (targetPresence - this.slotPresence[i]) * 0.18F;
               if (Math.abs(targetPresence - this.slotPresence[i]) < 0.004F) {
                  this.slotPresence[i] = targetPresence;
               }

               if (present) {
                  int durability = stack.getMaxDamage() - stack.getDamageValue();
                  if (durability < this.slotDurability[i]) {
                     this.slotDamageFlash[i] = (float)nowMs;
                  }

                  this.slotDurability[i] = durability;
               }

               if (present && !this.slotWasPresent[i]) {
                  this.slotEquippedAt[i] = nowMs;
               }

               if (!present) {
                  this.slotEquippedAt[i] = 0L;
                  this.slotDurability[i] = 0;
               }

               this.slotWasPresent[i] = present;
               float presence = this.slotPresence[i];
               if (present && presence > 0.02F) {
                  float equipAge = Easing.clamp01((float)(nowMs - this.slotEquippedAt[i]) / 340.0F);
                  float popScale = 1.0F + 0.3F * (float)Math.sin(Math.PI * Math.min(1.0F, equipAge)) * (1.0F - equipAge * 0.55F);
                  float damageT = Easing.clamp01(((float)nowMs - this.slotDamageFlash[i]) / 420.0F);
                  float damageGlow = damageT < 1.0F ? (float)Math.sin(Math.PI * damageT) : 0.0F;
                  Matrix3x2fStack pose = renderer.poseStack();
                  pose.pushMatrix();
                  float cx = cellX + 7.0F;
                  float cy = cellY + 7.0F;
                  pose.translate(cx, cy);
                  pose.scale(presence * popScale, presence * popScale);
                  pose.translate(-cx, -cy);

                  try {
                     float itemX = Math.round(cellX + 1.0F);
                     float itemY = Math.round(cellY + 1.0F);
                     renderer.item(stack, itemX, itemY, 0.75F);
                  } finally {
                     pose.popMatrix();
                  }

                  if (stack.isDamageableItem()) {
                     float ratio = (stack.getMaxDamage() - stack.getDamageValue()) / Math.max(1.0F, stack.getMaxDamage());
                     if (ratio < 0.25F) {
                        float warn = 0.5F + 0.5F * (float)Math.sin(nowMs * 0.0065);
                        float urgency = (0.25F - ratio) / 0.25F;
                        renderer.roundedOutline(
                           cellX + 1.0F,
                           cellY + 1.0F,
                           12.0F,
                           12.0F,
                           this.rounding.get().floatValue() * 0.35F,
                           1.0F,
                           ColorUtil.rgba(255, 70, 70, Math.round((26.0F + 40.0F * warn) * urgency))
                        );
                     }
                  }

                  if (damageGlow > 0.01F) {
                     renderer.rounded(
                        cellX + 0.5F,
                        cellY + 0.5F,
                        13.0F,
                        13.0F,
                        this.rounding.get().floatValue() * 0.35F,
                        ColorUtil.rgba(255, 60, 60, Math.round(52.0F * damageGlow))
                     );
                  }
               } else {
                  float ghostAlpha = 22.0F * (1.0F - presence);
                  renderer.rounded(cellX + 5.0F, cellY + 5.0F, 4.0F, 4.0F, 2.0F, ColorUtil.rgba(255, 255, 255, Math.max(0, Math.round(ghostAlpha))));
               }
            }
         }
      }
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }
}
