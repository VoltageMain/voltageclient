package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.misc.NameProtect;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.player.DonateItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Nametags extends Module {
   public static Nametags INSTANCE;
   private static final FontRenderer FONT = Fonts.SF_SEMIBOLD;
   private final BooleanSetting showHealth = this.setting(new BooleanSetting("Здоровье", "Основное", true));
   private final BooleanSetting selfTag = this.setting(new BooleanSetting("Себя", "Основное", false));
   private final SliderSetting scale = this.setting(new SliderSetting("Масштаб", "Основное", 0.9, 0.4, 2.0, 0.05));
   private final SliderSetting rounding = this.setting(new SliderSetting("Скругление", "Основное", 6.0, 0.0, 15.0, 0.5));
   private final BooleanSetting armor = this.setting(new BooleanSetting("Броня", "Основное", true));
   private final BooleanSetting items = this.setting(new BooleanSetting("Предметы", "Основное", true));
   private final BooleanSetting backItems = this.setting(new BooleanSetting("Фон предметов", "Основное", true).visibleWhen(this.items::get));
   private final BooleanSetting offFriends = this.setting(new BooleanSetting("Скрывать друзей", "Основное", false));
   private final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Основное", false));

   public Nametags() {
      super("Nametags", "Отображает информацию о сущностях над их головами.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         List<Player> players = new ArrayList<>();
         List<ItemEntity> itemEntities = new ArrayList<>();

         for (Player player : mc.level.players()) {
            if ((player != mc.player || this.selfTag.get() && (!mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player))
               && !player.isRemoved()
               && player.isAlive()
               && (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.isEnabled() || !FreeCam.INSTANCE.isCameraPlayer(player))
               && (!this.offFriends.get() || !ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString()))) {
               players.add(player);
            }
         }

         if (this.items.get()) {
            for (Entity entity : mc.level.entitiesForRendering()) {
               if (entity instanceof ItemEntity itemEntity) {
                  itemEntities.add(itemEntity);
               }
            }
         }

         float userScale = this.scale.get().floatValue();

         for (Player player : players) {
            this.renderPlayerNametag(renderer, player, tickDelta, userScale);
         }

         if (this.items.get()) {
            for (ItemEntity item : itemEntities) {
               this.renderItemNametag(renderer, mc, item, tickDelta, userScale);
            }
         }
      }
   }

   private void renderPlayerNametag(Renderer2D renderer, Player player, float tickDelta, float userScale) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Vec3 pos = this.getInterpolatedPos(player, tickDelta).add(0.0, player.getBbHeight() + 0.35, 0.0);
         Vec2 screenPos = this.worldToScreen(mc, pos.x, pos.y, pos.z);
         if (screenPos != null) {
            if (!isCoveredByClickGui(screenPos, 96.0F, 48.0F)) {
               Entity camEntity = (Entity)(mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player);
               float distance = player.distanceTo(camEntity);
               float distFactor = Mth.clamp(1.0F - distance / 26.0F, 0.5F, 1.0F);
               float totalScale = distFactor * userScale * 0.9F;
               Component displayName = player.getDisplayName();
               if (NameProtect.INSTANCE != null && NameProtect.INSTANCE.isEnabled()) {
                  displayName = NameProtect.INSTANCE.patchText(displayName);
               }

               String healthText = "";
               float healthW = 0.0F;
               float fontSize = 8.5F * totalScale;
               if (this.showHealth.get()) {
                  int health = (int)(player.getHealth() + player.getAbsorptionAmount());
                  healthText = " " + health + " HP";
                  healthW = FONT.width(healthText, fontSize);
               }

               float nameW = this.getComponentWidth(displayName, fontSize);
               float totalW = nameW + healthW;
               float h = FONT.lineHeight(fontSize);
               boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString());
               int defaultNameColor = isFriend ? -11141291 : -1;
               float padX = 7.0F * totalScale;
               float padY = 2.5F * totalScale;
               float bgW = totalW + padX * 2.0F;
               float bgH = h + padY * 2.0F;
               float maxRadius = bgH * 0.5F;
               float userRadius = this.rounding.get().floatValue();
               float bgRadius = Math.min(maxRadius, userRadius >= 10.0F ? maxRadius : userRadius);
               float centerY = screenPos.y;
               float bgX = screenPos.x - bgW / 2.0F;
               float bgY = centerY - bgH / 2.0F;
               int panelColor = ColorUtil.rgba(10, 12, 16, 205);
               renderer.circularShadow(bgX, bgY, bgW, bgH, bgRadius, 5.0F * totalScale, ColorUtil.rgba(0, 0, 0, 75));
               renderer.capsuleBlurRect(this.liquid.get(), bgX, bgY, bgW, bgH, bgRadius, panelColor);
               float startX = screenPos.x - totalW / 2.0F;
               float textY = FontAlign.topInBox(FONT, fontSize, bgY, bgH);
               this.drawComponent(renderer, displayName, startX, textY, fontSize, defaultNameColor);
               if (this.showHealth.get()) {
                  float maxHealth = player.getMaxHealth();
                  float currentHealth = player.getHealth();
                  float ratio = maxHealth > 0.0F ? Mth.clamp(currentHealth / maxHealth, 0.0F, 1.0F) : 0.0F;
                  int red = Math.round((1.0F - ratio) * 255.0F);
                  int green = Math.round(ratio * 255.0F);
                  int healthColor = player.getAbsorptionAmount() > 0.0F ? ColorUtil.rgba(255, 215, 0, 255) : ColorUtil.rgba(red, green, 60, 255);
                  FONT.draw(renderer, healthText, startX + nameW, textY, fontSize, healthColor);
               }

               ItemStack offhandItem = player.getOffhandItem();
               if (!offhandItem.isEmpty()) {
                  String donateName = DonateItems.displayName(offhandItem);
                  Component offhandName = (Component)(donateName != null && !donateName.isBlank() ? Component.literal(donateName) : offhandItem.getHoverName());
                  float offhandFontSize = fontSize * 0.85F;
                  float offhandW = this.getComponentWidth(offhandName, offhandFontSize);
                  float offhandLineH = FONT.lineHeight(offhandFontSize);
                  float obgPadX = 5.0F * totalScale;
                  float obgPadY = 2.0F * totalScale;
                  float obgW = offhandW + obgPadX * 2.0F;
                  float obgH = offhandLineH + obgPadY * 2.0F;
                  float obgX = screenPos.x - obgW / 2.0F;
                  float obgY = centerY + bgH / 2.0F + 2.5F * totalScale;
                  float obgRadius = Math.min(obgH * 0.5F, userRadius >= 10.0F ? obgH * 0.5F : userRadius);
                  renderer.circularShadow(obgX, obgY, obgW, obgH, obgRadius, 3.0F * totalScale, ColorUtil.rgba(0, 0, 0, 60));
                  renderer.capsuleBlurRect(this.liquid.get(), obgX, obgY, obgW, obgH, obgRadius, ColorUtil.rgba(10, 12, 16, 190));
                  float oTextY = FontAlign.topInBox(FONT, offhandFontSize, obgY, obgH);
                  this.drawComponent(renderer, offhandName, screenPos.x - offhandW / 2.0F, oTextY, offhandFontSize, -2236963);
               }

               if (this.armor.get()) {
                  List<ItemStack> armorItems = new ArrayList<>();
                  armorItems.add(player.getItemBySlot(EquipmentSlot.HEAD));
                  armorItems.add(player.getItemBySlot(EquipmentSlot.CHEST));
                  armorItems.add(player.getItemBySlot(EquipmentSlot.LEGS));
                  armorItems.add(player.getItemBySlot(EquipmentSlot.FEET));
                  armorItems.add(player.getMainHandItem());
                  armorItems.add(player.getOffhandItem());
                  armorItems.removeIf(ItemStack::isEmpty);
                  int count = armorItems.size();
                  if (count > 0) {
                     float slotW = 15.0F * totalScale;
                     float itemScale = 0.8F * totalScale;
                     float totalItemsW = count * slotW;
                     float startItemX = screenPos.x - totalItemsW / 2.0F;
                     float itemY = centerY - bgH / 2.0F - 16.0F * totalScale;

                     for (int i = 0; i < count; i++) {
                        renderer.itemOnly(armorItems.get(i), startItemX + i * slotW, itemY, itemScale);
                     }
                  }
               }
            }
         }
      }
   }

   private void renderItemNametag(Renderer2D renderer, Minecraft mc, ItemEntity item, float tickDelta, float userScale) {
      Vec3 pos = this.getInterpolatedPos(item, tickDelta).add(0.0, item.getBbHeight() + 0.3, 0.0);
      Vec2 screenPos = this.worldToScreen(mc, pos.x, pos.y, pos.z);
      if (screenPos != null) {
         if (!isCoveredByClickGui(screenPos, 96.0F, 48.0F)) {
            Entity camEntity = (Entity)(mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player);
            float distance = item.distanceTo(camEntity);
            float distFactor = Mth.clamp(1.0F - distance / 22.0F, 0.5F, 1.0F);
            float scaleVal = distFactor * userScale * 0.9F;
            boolean isShulker = item.getItem().getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
            if (isShulker) {
               this.renderShulkerBox(renderer, item, screenPos, scaleVal);
            } else {
               String baseName = DonateItems.displayName(item.getItem());
               if (baseName == null || baseName.isBlank()) {
                  baseName = item.getItem().getHoverName().getString();
               }

               String text = baseName + " x" + item.getItem().getCount();
               float fontSize = 8.0F * scaleVal;
               float w = FONT.width(text, fontSize);
               float h = FONT.lineHeight(fontSize);
               if (this.backItems.get()) {
                  float padX = 6.0F * scaleVal;
                  float padY = 2.0F * scaleVal;
                  float bgW = w + padX * 2.0F;
                  float bgH = h + padY * 2.0F;
                  float bgX = screenPos.x - bgW / 2.0F;
                  float bgY = screenPos.y - bgH / 2.0F;
                  float userRadius = this.rounding.get().floatValue();
                  float bgRadius = Math.min(bgH * 0.5F, userRadius >= 10.0F ? bgH * 0.5F : userRadius);
                  int panelColor = ColorUtil.rgba(10, 12, 16, 200);
                  renderer.circularShadow(bgX, bgY, bgW, bgH, bgRadius, 4.0F * scaleVal, ColorUtil.rgba(0, 0, 0, 70));
                  renderer.capsuleBlurRect(this.liquid.get(), bgX, bgY, bgW, bgH, bgRadius, panelColor);
                  FONT.draw(renderer, text, screenPos.x - w / 2.0F, FontAlign.topInBox(FONT, fontSize, bgY, bgH), fontSize, -1);
               } else {
                  FONT.drawCentered(renderer, text, screenPos.x, FontAlign.top(FONT, fontSize, screenPos.y), fontSize, -1);
               }
            }
         }
      }
   }

   private void renderShulkerBox(Renderer2D renderer, ItemEntity item, Vec2 screenPos, float scaleVal) {
      ItemContainerContents contents = (ItemContainerContents)item.getItem().get(DataComponents.CONTAINER);
      if (contents == null) {
         String text = item.getItem().getHoverName().getString() + " x" + item.getItem().getCount();
         float fontSize = 8.0F * scaleVal;
         float w = FONT.width(text, fontSize);
         float h = FONT.lineHeight(fontSize);
         if (this.backItems.get()) {
            float padX = 6.0F * scaleVal;
            float padY = 2.0F * scaleVal;
            float bgW = w + padX * 2.0F;
            float bgH = h + padY * 2.0F;
            float bgX = screenPos.x - bgW / 2.0F;
            float bgY = screenPos.y - bgH / 2.0F;
            float userRadius = this.rounding.get().floatValue();
            float bgRadius = Math.min(bgH * 0.5F, userRadius >= 10.0F ? bgH * 0.5F : userRadius);
            int panelColor = ColorUtil.rgba(10, 12, 16, 200);
            renderer.circularShadow(bgX, bgY, bgW, bgH, bgRadius, 4.0F * scaleVal, ColorUtil.rgba(0, 0, 0, 70));
            renderer.capsuleBlurRect(this.liquid.get(), bgX, bgY, bgW, bgH, bgRadius, panelColor);
            FONT.draw(renderer, text, screenPos.x - w / 2.0F, FontAlign.topInBox(FONT, fontSize, bgY, bgH), fontSize, -1);
         } else {
            FONT.drawCentered(renderer, text, screenPos.x, FontAlign.top(FONT, fontSize, screenPos.y), fontSize, -1);
         }
      } else {
         List<ItemStack> shulkerItems = new ArrayList<>();
         contents.nonEmptyItems().forEach(template -> shulkerItems.add(template.create()));
         if (shulkerItems.isEmpty()) {
            String text = item.getItem().getHoverName().getString() + " (Пустой)";
            float fontSize = 8.0F * scaleVal;
            float w = FONT.width(text, fontSize);
            float h = FONT.lineHeight(fontSize);
            if (this.backItems.get()) {
               float padX = 6.0F * scaleVal;
               float padY = 2.0F * scaleVal;
               float bgW = w + padX * 2.0F;
               float bgH = h + padY * 2.0F;
               float bgX = screenPos.x - bgW / 2.0F;
               float bgY = screenPos.y - bgH / 2.0F;
               float userRadius = this.rounding.get().floatValue();
               float bgRadius = Math.min(bgH * 0.5F, userRadius >= 10.0F ? bgH * 0.5F : userRadius);
               int panelColor = ColorUtil.rgba(10, 12, 16, 200);
               renderer.circularShadow(bgX, bgY, bgW, bgH, bgRadius, 4.0F * scaleVal, ColorUtil.rgba(0, 0, 0, 70));
               renderer.capsuleBlurRect(this.liquid.get(), bgX, bgY, bgW, bgH, bgRadius, panelColor);
               FONT.draw(renderer, text, screenPos.x - w / 2.0F, FontAlign.topInBox(FONT, fontSize, bgY, bgH), fontSize, -1);
            } else {
               FONT.drawCentered(renderer, text, screenPos.x, FontAlign.top(FONT, fontSize, screenPos.y), fontSize, -1);
            }
         } else {
            int columns = Math.min(shulkerItems.size(), 9);
            int rows = (int)Math.ceil(shulkerItems.size() / 9.0);
            float slotSize = 16.0F * scaleVal;
            float boxW = columns * slotSize + 6.0F * scaleVal;
            float boxH = rows * slotSize + 6.0F * scaleVal;
            String name = item.getItem().getHoverName().getString();
            float nameSize = 8.0F * scaleVal;
            float nameMidY = screenPos.y - boxH - 10.0F * scaleVal;
            FONT.drawCentered(renderer, name, screenPos.x, FontAlign.top(FONT, nameSize, nameMidY), nameSize, -1);
            float boxX = screenPos.x - boxW / 2.0F;
            float boxY = screenPos.y - boxH - 5.0F * scaleVal;
            float userRadius = this.rounding.get().floatValue();
            float boxRadius = Math.min(boxH * 0.5F, Math.max(4.0F * scaleVal, userRadius * scaleVal));
            int panelColor = ColorUtil.rgba(10, 12, 16, 205);
            renderer.circularShadow(boxX, boxY, boxW, boxH, boxRadius, 6.0F * scaleVal, ColorUtil.rgba(0, 0, 0, 80));
            renderer.capsuleBlurRect(this.liquid.get(), boxX, boxY, boxW, boxH, boxRadius, panelColor);

            for (int i = 0; i < shulkerItems.size(); i++) {
               ItemStack stack = shulkerItems.get(i);
               int col = i % 9;
               int row = i / 9;
               float ix = screenPos.x - boxW / 2.0F + 3.0F * scaleVal + col * slotSize;
               float iy = screenPos.y - boxH - 5.0F * scaleVal + 3.0F * scaleVal + row * slotSize;
               renderer.item(stack, ix, iy, scaleVal * 0.9F);
            }
         }
      }
   }

   private static boolean isCoveredByClickGui(Vec2 screenPos, float halfWidth, float halfHeight) {
      return ClickGuiScreen.isOccludedByWindow(screenPos.x - halfWidth, screenPos.y - halfHeight, halfWidth * 2.0F, halfHeight * 2.0F);
   }

   private float drawComponent(Renderer2D renderer, Component component, float x, float y, float size, int defaultColor) {
      float[] pen = new float[]{x};
      component.visit((style, text) -> {
         int color = defaultColor;
         TextColor textColor = style.getColor();
         if (textColor != null) {
            color = textColor.getValue();
            color = color & 16777215 | defaultColor & 0xFF000000;
         }

         pen[0] += this.drawFormattedString(renderer, text, pen[0], y, size, color);
         return Optional.empty();
      }, Style.EMPTY);
      return pen[0] - x;
   }

   private float getComponentWidth(Component component, float size) {
      float[] width = new float[]{0.0F};
      component.visit((style, text) -> {
         width[0] += this.getFormattedStringWidth(text, size);
         return Optional.empty();
      }, Style.EMPTY);
      return width[0];
   }

   private float drawFormattedString(Renderer2D renderer, String text, float x, float y, float size, int defaultColor) {
      float currentX = x;
      int activeColor = defaultColor;
      int length = text.length();
      StringBuilder currentSegment = new StringBuilder();

      for (int i = 0; i < length; i++) {
         char c = text.charAt(i);
         if (c == 167 && i + 1 < length) {
            if (currentSegment.length() > 0) {
               currentX += FONT.draw(renderer, currentSegment.toString(), currentX, y, size, activeColor);
               currentSegment.setLength(0);
            }

            char code = Character.toLowerCase(text.charAt(i + 1));
            int colorFromCode = this.getColorFromFormattingCode(code);
            if (colorFromCode != -1) {
               activeColor = colorFromCode & 16777215 | defaultColor & 0xFF000000;
            } else if (code == 'r') {
               activeColor = defaultColor;
            }

            i++;
         } else {
            currentSegment.append(c);
         }
      }

      if (currentSegment.length() > 0) {
         currentX += FONT.draw(renderer, currentSegment.toString(), currentX, y, size, activeColor);
      }

      return currentX - x;
   }

   private float getFormattedStringWidth(String text, float size) {
      float width = 0.0F;
      int length = text.length();
      StringBuilder currentSegment = new StringBuilder();

      for (int i = 0; i < length; i++) {
         char c = text.charAt(i);
         if (c == 167 && i + 1 < length) {
            if (currentSegment.length() > 0) {
               width += FONT.width(currentSegment.toString(), size);
               currentSegment.setLength(0);
            }

            i++;
         } else {
            currentSegment.append(c);
         }
      }

      if (currentSegment.length() > 0) {
         width += FONT.width(currentSegment.toString(), size);
      }

      return width;
   }

   private int getColorFromFormattingCode(char code) {
      return switch (code) {
         case '0' -> -16777216;
         case '1' -> -16777046;
         case '2' -> -16733696;
         case '3' -> -16733526;
         case '4' -> -5636096;
         case '5' -> -5635926;
         case '6' -> -22016;
         case '7' -> -5592406;
         case '8' -> -11184811;
         case '9' -> -11184641;
         default -> -1;
         case 'a' -> -11141291;
         case 'b' -> -11141121;
         case 'c' -> -43691;
         case 'd' -> -43521;
         case 'e' -> -171;
         case 'f' -> -1;
      };
   }

   private Vec3 getInterpolatedPos(Entity entity, float tickDelta) {
      double x = Mth.lerp(tickDelta, entity.xo, entity.getX());
      double y = Mth.lerp(tickDelta, entity.yo, entity.getY());
      double z = Mth.lerp(tickDelta, entity.zo, entity.getZ());
      return new Vec3(x, y, z);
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
