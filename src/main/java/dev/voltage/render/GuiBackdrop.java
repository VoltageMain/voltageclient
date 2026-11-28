package dev.voltage.render;

import com.mojang.blaze3d.GpuDeviceLossException;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import dev.voltage.render.blur.DualKawaseBlur;
import net.minecraft.client.Minecraft;

public final class GuiBackdrop {
   private static TextureTarget halfTarget;
   private static TextureTarget sourceTarget;
   private static float requestedRadius;
   private static float activeRadius = 16.0F;
   private static boolean unavailable;
   private static boolean reportedUnavailable;
   private static boolean primed;

   private GuiBackdrop() {
   }

   public static boolean isUnavailable() {
      return unavailable;
   }

   private static void ensureTargets(int width, int height) {
      int w = Math.max(1, width / 2);
      int h = Math.max(1, height / 2);
      if (halfTarget == null
         || halfTarget.width != w
         || halfTarget.height != h
         || sourceTarget == null
         || sourceTarget.width != width
         || sourceTarget.height != height) {
         if (halfTarget != null) {
            halfTarget.destroyBuffers();
         }

         if (sourceTarget != null) {
            sourceTarget.destroyBuffers();
         }

         sourceTarget = new TextureTarget("Voltage GUI backdrop source", width, height, false, GpuFormat.RGBA8_UNORM);
         halfTarget = new TextureTarget("Voltage GUI backdrop half", w, h, false, GpuFormat.RGBA8_UNORM);
         primed = false;
      }
   }

   public static GpuTextureView acquireView() {
      if (unavailable) {
         return null;
      }

      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && RenderSystem.tryGetDevice() != null) {
            RenderTarget main = mc.gameRenderer.mainRenderTarget();
            if (main != null && main.getColorTexture() != null && main.width > 1 && main.height > 1) {
               ensureTargets(main.width, main.height);
               if (!primed) {
                  primeNow(main);
               }

               return primed && halfTarget != null ? halfTarget.getColorTextureView() : null;
            } else {
               return null;
            }
         } else {
            return null;
         }
      } catch (RuntimeException error) {
         disable(error);
         return null;
      }
   }

   private static void primeNow(RenderTarget main) {
      try {
         DualKawaseBlur.processSnapshot(main, halfTarget, activeRadius);
         primed = true;
      } catch (RuntimeException error) {
         disable(error);
      }
   }

   public static void requestBlurRadius(float radiusPx) {
      requestedRadius = Math.max(requestedRadius, radiusPx);
   }

   public static void resetFrame() {
      primed = false;
   }

   public static void captureNow(RenderTarget source) {
      if (!unavailable) {
         try {
            if (source == null || source.getColorTexture() == null || source.width <= 1 || source.height <= 1) {
               return;
            }

            ensureTargets(source.width, source.height);
            if (requestedRadius > 0.0F) {
               activeRadius = requestedRadius;
               requestedRadius = 0.0F;
            }

            if (activeRadius <= 0.0F) {
               activeRadius = 12.0F;
            }

            RenderSystem.getDevice()
               .createCommandEncoder()
               .copyTextureToTexture(source.getColorTexture(), sourceTarget.getColorTexture(), 0, 0, 0, 0, 0, source.width, source.height);
            DualKawaseBlur.processSnapshot(sourceTarget, halfTarget, activeRadius);
            primed = true;
         } catch (GpuDeviceLossException | IllegalStateException error) {
            disable(new RuntimeException(error));
         } catch (RuntimeException error) {
            disable(error);
         }
      }
   }

   private static void disable(RuntimeException error) {
      unavailable = true;
      if (!reportedUnavailable) {
         reportedUnavailable = true;
         Voltage.LOGGER.warn("GuiBackdrop error, falling back to DualKawaseBlur: ", error);
      }

      primed = false;
   }
}
