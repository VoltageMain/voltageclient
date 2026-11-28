package dev.voltage.mixin;

import dev.voltage.modules.impl.render.Beautifully;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudTabListMixin extends Object {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private PlayerTabOverlay tabList;
   @Unique
   private final Animation voltage$tabAnim = new Animation(0.0F);

   @Inject(method = "extractTabList", at = @At("HEAD"), cancellable = true)
   private void voltage$animatedTabList(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      if (!Beautifully.shouldAnimateTab()) {
         this.voltage$tabAnim.set(0.0F);
      } else if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null && graphics != null) {
         Scoreboard scoreboard = this.minecraft.level.getScoreboard();
         Objective objective = scoreboard.getDisplayObjective(DisplaySlot.LIST);
         boolean keyPressed = this.minecraft.options.keyPlayerList.isDown();
         boolean shouldShow = keyPressed
            && (!this.minecraft.isLocalServer() || this.minecraft.player.connection.getListedOnlinePlayers().size() > 1 || objective != null);
         float rate = shouldShow ? 9.0F : 8.0F;
         this.voltage$tabAnim.approach(shouldShow ? 1.0F : 0.0F, rate);
         float raw = Easing.clamp01(this.voltage$tabAnim.value());
         float progress = shouldShow ? Easing.outExpo(raw) : Easing.inCubic(raw);
         boolean shouldRender = shouldShow || raw > 0.015F;
         if (shouldRender) {
            this.tabList.setVisible(true);
            graphics.nextStratum();
            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            float pivotX = graphics.guiWidth() * 0.5F;
            float yOffset = -28.0F * (1.0F - progress);
            float scale = Beautifully.shouldSoftText() ? 0.9F + progress * 0.1F : 0.96F + progress * 0.04F;
            pose.translate(pivotX, yOffset);
            pose.scale(scale, scale);
            pose.translate(-pivotX, 0.0F);
            this.tabList.extractRenderState(graphics, graphics.guiWidth(), scoreboard, objective);
            pose.popMatrix();
         } else {
            this.tabList.setVisible(false);
         }

         ci.cancel();
      }
   }
}
