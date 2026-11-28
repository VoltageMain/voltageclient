package dev.voltage.render.hands;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import net.minecraft.client.Minecraft;
import org.joml.Vector4f;

public final class HandCompositor {
   private static final Vector4f CLEAR = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
   private final HandEffect effect;
   private final HandEffect.Context reusableContext = new HandEffect.Context();
   private TextureTarget maskBuffer;
   private TextureTarget sceneBuffer;

   public HandCompositor(HandEffect effect) {
      this.effect = effect;
   }

   public boolean process(Runnable handRenderer) {
      return this.process(handRenderer, false);
   }

   public boolean process(Runnable handRenderer, boolean drawOriginal) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget mainTarget = mc.gameRenderer != null ? mc.gameRenderer.mainRenderTarget() : null;
      if (handRenderer != null && mainTarget != null && mainTarget.getColorTexture() != null) {
         int width = mainTarget.width;
         int height = mainTarget.height;
         if (width > 0 && height > 0) {
            this.ensureBuffers(width, height);
            if (this.maskBuffer != null && this.maskBuffer.getColorTexture() != null) {
               GpuTextureView previousColor = RenderSystem.outputColorTextureOverride;
               GpuTextureView previousDepth = RenderSystem.outputDepthTextureOverride;

               try {
                  CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                  if (this.effect.requiresScene()) {
                     enc.copyTextureToTexture(mainTarget.getColorTexture(), this.sceneBuffer.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                  }

                  enc.clearColorAndDepthTextures(this.maskBuffer.getColorTexture(), CLEAR, this.maskBuffer.getDepthTexture(), 0.0);
                  RenderSystem.outputColorTextureOverride = this.maskBuffer.getColorTextureView();
                  RenderSystem.outputDepthTextureOverride = this.maskBuffer.getDepthTextureView();
                  handRenderer.run();
                  RenderSystem.outputColorTextureOverride = previousColor;
                  RenderSystem.outputDepthTextureOverride = previousDepth;
                  if (drawOriginal) {
                     this.maskBuffer.blitAndBlendToTexture(mainTarget.getColorTextureView(), mainTarget.getDepthTextureView());
                  }

                  HandEffect.Context context = this.reusableContext;
                  context.maskTexture = this.maskBuffer.getColorTextureView();
                  context.sceneTexture = this.effect.requiresScene() ? this.sceneBuffer.getColorTextureView() : null;
                  context.sceneTarget = this.effect.requiresScene() ? this.sceneBuffer : null;
                  context.output = mainTarget;
                  context.width = width;
                  context.height = height;
                  this.effect.apply(context);
                  return true;
               } catch (Throwable t) {
                  Voltage.LOGGER.error("HandCompositor: process failed", t);
                  return false;
               } finally {
                  RenderSystem.outputColorTextureOverride = previousColor;
                  RenderSystem.outputDepthTextureOverride = previousDepth;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void ensureBuffers(int width, int height) {
      if (this.maskBuffer == null) {
         this.maskBuffer = new TextureTarget("voltage-hands-mask", width, height, true, GpuFormat.RGBA8_UNORM);
      } else if (this.maskBuffer.width != width || this.maskBuffer.height != height) {
         this.maskBuffer.resize(width, height);
      }

      if (this.effect.requiresScene()) {
         if (this.sceneBuffer == null) {
            this.sceneBuffer = new TextureTarget("voltage-hands-scene", width, height, false, GpuFormat.RGBA8_UNORM);
         } else if (this.sceneBuffer.width != width || this.sceneBuffer.height != height) {
            this.sceneBuffer.resize(width, height);
         }
      }
   }

   public void cleanup() {
      if (this.maskBuffer != null) {
         this.maskBuffer.destroyBuffers();
         this.maskBuffer = null;
      }

      if (this.sceneBuffer != null) {
         this.sceneBuffer.destroyBuffers();
         this.sceneBuffer = null;
      }

      this.effect.cleanup();
   }
}
