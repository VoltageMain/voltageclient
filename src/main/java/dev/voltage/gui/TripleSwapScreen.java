package dev.voltage.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.combat.TripleSwap;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

public final class TripleSwapScreen extends Screen {
   private static final float RADIUS = 90.0F;
   private static final float THICKNESS = 30.0F;
   private static final float HALF_ARC = 43.0F;
   private static final float[] ANGLES = new float[]{210.0F, -30.0F, 90.0F};
   private static final int IDLE = ColorUtil.rgba(24, 24, 30, 255);
   private static final int SELECTED = ColorUtil.rgba(190, 78, 86, 255);
   private final TripleSwap module;
   private final int bind;
   private int hovered = -1;
   private int mouseX;
   private int mouseY;
   private int age;
   private boolean editedSlot;
   private final Animation open = new Animation(0.0F);
   private final Animation[] sectorHover = new Animation[]{new Animation(0.0F), new Animation(0.0F), new Animation(0.0F)};

   public TripleSwapScreen(TripleSwap module, int bind) {
      super(Component.literal("TripleSwap"));
      this.module = module;
      this.bind = bind;
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean isInGameUi() {
      return true;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void tick() {
      super.tick();
      this.age++;
      if (this.age > 1 && !this.isBindDown()) {
         int choice = this.hovered;
         super.onClose();
         if (!this.editedSlot && choice != -1 && this.module.hasSlot(choice)) {
            this.module.select(choice);
         }
      }
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      float cx = this.width * 0.5F;
      float cy = this.height * 0.5F;
      this.hovered = hitSector(mouseX, mouseY, cx, cy);
      Renderer2D renderer = new Renderer2D(graphics, 1.0F);
      float openValue = Easing.outBack(this.open.update(1.0F, 10.5F));
      openValue = Math.min(1.08F, Math.max(0.0F, openValue));

      for (int i = 0; i < 3; i++) {
         boolean offhandSelected = this.module.isOffhandSelected(i);
         boolean hoverSelected = this.hovered == i && !offhandSelected;
         float hoverValue = this.sectorHover[i].spring(hoverSelected ? 1.0F : 0.0F, 260.0F, 25.0F);
         hoverValue = Easing.clamp01(hoverValue);
         int hoverColor = ColorUtil.lerp(Theme.ACCENT, ColorUtil.rgba(235, 236, 241, 255), 0.1F);
         int color = offhandSelected ? SELECTED : ColorUtil.lerp(IDLE, hoverColor, hoverValue);
         color = ColorUtil.multiplyAlpha(color, Math.min(1.0F, openValue));
         float sectorRadius = 90.0F * (0.72F + openValue * 0.28F) + hoverValue * 3.5F;
         float sectorThickness = 30.0F + hoverValue * 3.5F;
         drawSector(renderer, cx, cy, sectorRadius, sectorThickness, ANGLES[i] - 43.0F, ANGLES[i] + 43.0F, color);
         double radians = Math.toRadians(ANGLES[i]);
         float ix = Math.round(cx + (float)Math.cos(radians) * sectorRadius);
         float iy = Math.round(cy + (float)Math.sin(radians) * sectorRadius);
         ItemStack stack = this.module.preview(i);
         if (stack.isEmpty()) {
            FontAlign.drawAtMid(Fonts.REGULAR, renderer, "+", ix - Fonts.REGULAR.width("+", 24.0F) * 0.5F, iy, 24.0F, ColorUtil.rgba(242, 243, 246, 255));
         } else {
            renderer.item(stack, ix - 13.0F, iy - 13.0F, 1.6F);
         }
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      int sector = hitSector(event.x(), event.y(), this.width * 0.5F, this.height * 0.5F);
      if (sector == -1) {
         return true;
      }

      if (event.button() == 1) {
         if (this.module.hasSlot(sector)) {
            this.module.clearSlot(sector);
            this.editedSlot = true;
         }
      } else if (event.button() == 0 && !this.module.hasSlot(sector)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) {
            this.editedSlot = true;
         }

         this.module.assignFromMainHand(sector);
      }

      return true;
   }

   public void onClose() {
      super.onClose();
   }

   private boolean isBindDown() {
      Minecraft mc = Minecraft.getInstance();
      long window = mc.getWindow().handle();
      return this.bind >= 0 && this.bind <= 7 ? GLFW.glfwGetMouseButton(window, this.bind) == 1 : InputConstants.isKeyDown(mc.getWindow(), this.bind);
   }

   private static void drawSector(Renderer2D renderer, float cx, float cy, float radius, float thickness, float start, float end, int color) {
      float step = 1.0F;
      float segmentLength = (float)Math.toRadians(step) * radius + 0.9F;
      Matrix3x2fStack pose = renderer.poseStack();

      for (float angle = start; angle <= end + 0.001F; angle += step) {
         double radians = Math.toRadians(Math.min(angle, end));
         float x = cx + (float)Math.cos(radians) * radius;
         float y = cy + (float)Math.sin(radians) * radius;
         pose.pushMatrix();
         pose.translate(x, y);
         pose.rotate((float)radians + (float) (Math.PI / 2));
         renderer.trueRounded(-segmentLength * 0.5F, -thickness * 0.5F, segmentLength, thickness, 0.0F, color);
         pose.popMatrix();
      }

      drawEndCap(renderer, cx, cy, radius, thickness, start, color);
      drawEndCap(renderer, cx, cy, radius, thickness, end, color);
   }

   private static void drawEndCap(Renderer2D renderer, float cx, float cy, float radius, float thickness, float angle, int color) {
      double radians = Math.toRadians(angle);
      float x = cx + (float)Math.cos(radians) * radius;
      float y = cy + (float)Math.sin(radians) * radius;
      float capRadius = thickness * 0.5F;
      renderer.trueCircle(x, y, capRadius, color);
   }

   private static int hitSector(double mx, double my, float cx, float cy) {
      double dx = mx - cx;
      double dy = my - cy;
      double distance = Math.sqrt(dx * dx + dy * dy);
      if (distance < 12.0) {
         return -1;
      }

      float angle = (float)Math.toDegrees(Math.atan2(dy, dx));
      if (angle < 0.0F) {
         angle += 360.0F;
      }

      int closest = -1;
      float closestDelta = Float.MAX_VALUE;

      for (int i = 0; i < ANGLES.length; i++) {
         float sectorAngle = ANGLES[i] < 0.0F ? ANGLES[i] + 360.0F : ANGLES[i];
         float delta = Math.abs(angle - sectorAngle);
         delta = Math.min(delta, 360.0F - delta);
         if (delta < closestDelta) {
            closestDelta = delta;
            closest = i;
         }
      }

      return closest;
   }
}
