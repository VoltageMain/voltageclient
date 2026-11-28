package dev.voltage.mixin;

import dev.voltage.Voltage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.Fonts;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.screens.Overlay;

@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin extends Overlay {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private ReloadInstance reload;
   @Shadow
   @Final
   private Consumer<Optional<Throwable>> onFinish;
   @Shadow
   @Final
   private boolean fadeIn;
   @Shadow
   private float currentProgress;
   @Shadow
   private long fadeOutStart;
   @Shadow
   private long fadeInStart;
   @Unique
   private static long overlayStartTime = -1L;
   @Unique
   private long lastTime = -1L;
   @Unique
   private float animTime = 0.0F;

   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void onExtractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      ci.cancel();
      if (Thread.currentThread().getPriority() != 10) {
         try {
            Thread.currentThread().setPriority(10);
         } catch (Throwable var41) {
         }
      }

      int width = this.minecraft.getWindow().getGuiScaledWidth();
      int height = this.minecraft.getWindow().getGuiScaledHeight();
      long currentTime = Util.getMillis();
      if (this.fadeIn && this.fadeInStart == -1L) {
         this.fadeInStart = currentTime;
      }

      if (overlayStartTime == -1L) {
         overlayStartTime = currentTime;
      }

      long elapsed = currentTime - overlayStartTime;
      boolean isStartup = this.minecraft.gui.screen() == null;
      long animStartDelay = isStartup ? 1200L : 0L;
      if (this.lastTime == -1L) {
         this.lastTime = currentTime;
      }

      float deltaTime = (float)(currentTime - this.lastTime) / 1000.0F;
      this.lastTime = currentTime;
      float progressDelta = Math.min(deltaTime, 0.03F);
      if (elapsed >= animStartDelay) {
         this.animTime += progressDelta;
      }

      float targetProgress;
      if (elapsed < animStartDelay) {
         targetProgress = 0.0F;
      } else if (!this.reload.isDone()) {
         float progressTime = Math.max(0.0F, (float)(elapsed - animStartDelay) / 1000.0F);
         float simulated = Mth.clamp(progressTime * 0.51F, 0.0F, 0.92F);
         targetProgress = Math.max(simulated, this.reload.getActualProgress() * 0.92F);
      } else {
         targetProgress = 1.0F;
      }

      float catchUpSpeed = !this.reload.isDone() ? 0.2F : 0.5F;
      if (this.currentProgress < targetProgress) {
         this.currentProgress = Math.min(this.currentProgress + catchUpSpeed * progressDelta, targetProgress);
      } else {
         this.currentProgress = Mth.clamp(this.currentProgress * 0.98F + targetProgress * 0.02F, 0.0F, 1.0F);
      }

      if (this.reload.isDone() && this.fadeOutStart == -1L && (this.currentProgress >= 0.98F || elapsed >= 3000L)) {
         try {
            this.reload.checkExceptions();
         } catch (Throwable throwable) {
            Voltage.LOGGER.warn("Resource reload completed with suppressed warning: {}", throwable.getMessage());
         }

         this.onFinish.accept(Optional.empty());
         this.fadeOutStart = currentTime;
         if (this.minecraft.gui.screen() != null) {
            this.minecraft.gui.screen().init(width, height);
         }
      }

      float fadeOutProgress = this.fadeOutStart > -1L ? (float)(currentTime - this.fadeOutStart) / 1200.0F : 0.0F;
      if (fadeOutProgress >= 1.0F) {
         this.minecraft.gui.setOverlay(null);
         overlayStartTime = -1L;
      } else {
         if (this.reload.isDone() && this.minecraft.gui.screen() != null) {
            this.minecraft.gui.screen().extractRenderStateWithTooltipAndSubtitles(guiGraphicsExtractor, mouseX, mouseY, partialTick);
         }

         float alpha = 1.0F;
         if (this.fadeOutStart > -1L) {
            alpha = Mth.clamp(1.0F - fadeOutProgress, 0.0F, 1.0F);
         } else if (this.fadeIn && this.fadeInStart > -1L) {
            float fadeInProgress = (float)(currentTime - this.fadeInStart) / 600.0F;
            alpha = Mth.clamp(fadeInProgress, 0.0F, 1.0F);
         }

         if (!(alpha <= 0.001F)) {
            Renderer2D r = new Renderer2D(guiGraphicsExtractor, 1.0F);
            r.image("textures/menu/greenhouse.png", 0.0F, 0.0F, width, height, ColorUtil.rgba(255, 255, 255, Math.round(255.0F * alpha)));
            r.gradient(
               0.0F,
               0.0F,
               width,
               height,
               0.0F,
               ColorUtil.rgba(5, 8, 14, Math.round(62.0F * alpha)),
               ColorUtil.rgba(8, 11, 18, Math.round(45.0F * alpha)),
               ColorUtil.rgba(2, 6, 13, Math.round(110.0F * alpha)),
               ColorUtil.rgba(1, 4, 10, Math.round(126.0F * alpha))
            );
            float logoSize = 64.0F;
            float logoW = Fonts.LOGO.width("A", logoSize);
            float logoX = (width - logoW) * 0.5F;
            float baseLogoY = height * 0.44F - 16.0F;
            if (this.fadeOutStart > -1L) {
               baseLogoY -= 15.0F * fadeOutProgress;
            }

            int logoColor = ColorUtil.withAlpha(Theme.ACCENT, Math.round(255.0F * alpha));
            FontAlign.drawAtMid(Fonts.LOGO, r, "A", logoX, baseLogoY, logoSize, logoColor);
            float barWidth = 210.0F;
            float barHeight = 4.0F;
            float barX = (width - barWidth) * 0.5F;
            float barY = baseLogoY + 48.0F;
            if (this.fadeOutStart > -1L) {
               barY += 15.0F * fadeOutProgress;
            }

            int trackColor = ColorUtil.rgba(18, 22, 32, Math.round(210.0F * alpha));
            r.rounded(barX, barY, barWidth, barHeight, 2.0F, trackColor);
            float fillWidth = barWidth * this.currentProgress;
            if (fillWidth > 0.0F) {
               int accent1 = ColorUtil.withAlpha(Theme.GRADIENT_START != 0 ? Theme.GRADIENT_START : Theme.ACCENT, Math.round(255.0F * alpha));
               int accent2 = ColorUtil.withAlpha(Theme.GRADIENT_END != 0 ? Theme.GRADIENT_END : Theme.ACCENT, Math.round(255.0F * alpha));
               r.horizontalGradient(barX, barY, fillWidth, barHeight, 2.0F, accent1, accent2);
               float glareWidth = 45.0F;
               float glareProgress = (float)(currentTime % 1500L) / 1500.0F;
               float glareX = barX + (fillWidth + glareWidth) * glareProgress - glareWidth;
               float drawGlareX = Math.max(barX, glareX);
               float drawGlareWidth = Math.min(barX + fillWidth, glareX + glareWidth) - drawGlareX;
               if (drawGlareWidth > 0.0F) {
                  r.rounded(drawGlareX, barY, drawGlareWidth, barHeight, 2.0F, ColorUtil.rgba(255, 255, 255, Math.round(75.0F * alpha)));
               }
            }
         }
      }
   }
}
