package dev.voltage.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;

public final class KawaseBlur {
   private static PostChain kawaseChain;
   private static Field resourcePoolField;
   private static Field persistentTargetsField;
   private static GpuTextureView blurredTextureView;
   private static boolean frameCaptured;

   private KawaseBlur() {
   }

   public static void init() {
      try {
         resourcePoolField = GameRenderer.class.getDeclaredField("resourcePool");
         resourcePoolField.setAccessible(true);
         persistentTargetsField = PostChain.class.getDeclaredField("persistentTargets");
         persistentTargetsField.setAccessible(true);
      } catch (Exception e) {
         throw new RuntimeException("Failed to initialize KawaseBlur reflection", e);
      }
   }

   public static void captureFrame(RenderTarget mainTarget) {
      updateBlurInternal(mainTarget);
      frameCaptured = blurredTextureView != null;
   }

   public static void updateBlur(RenderTarget mainTarget) {
      if (!frameCaptured || blurredTextureView == null) {
         updateBlurInternal(mainTarget);
         frameCaptured = blurredTextureView != null;
      }
   }

   private static void updateBlurInternal(RenderTarget mainTarget) {
      if (resourcePoolField == null) {
         init();
      }

      if (mainTarget != null && mainTarget.getColorTextureView() != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameRenderer == null) {
               return;
            }

            ShaderManager shaderManager = mc.getShaderManager();
            if (kawaseChain == null) {
               kawaseChain = shaderManager.getPostChain(Identifier.fromNamespaceAndPath("voltage", "kawase"), LevelTargetBundle.MAIN_TARGETS);
            }

            CrossFrameResourcePool pool = (CrossFrameResourcePool)resourcePoolField.get(mc.gameRenderer);
            kawaseChain.process(mainTarget, pool);
            Map<Object, Object> persistentTargets = (Map<Object, Object>)persistentTargetsField.get(kawaseChain);
            RenderTarget target = null;
            if (persistentTargets != null) {
               Object targetObj = persistentTargets.get(Identifier.fromNamespaceAndPath("minecraft", "kawase_down_0"));
               if (targetObj == null) {
                  targetObj = persistentTargets.get(Identifier.fromNamespaceAndPath("voltage", "kawase_down_0"));
               }

               if (targetObj instanceof RenderTarget) {
                  target = (RenderTarget)targetObj;
               } else if (targetObj != null) {
                  Voltage.LOGGER.warn("KawaseBlur WARNING - targetObj is not RenderTarget: {}", targetObj.getClass().getName());
               }
            }

            if (target != null) {
               blurredTextureView = target.getColorTextureView();
            } else {
               Voltage.LOGGER.warn("KawaseBlur WARNING - blurredTarget is null; keeping previous view.");
            }
         } catch (Throwable t) {
            Voltage.LOGGER.error("KawaseBlur CRITICAL EXCEPTION: ", t);
         }
      }
   }

   public static GpuTextureView getBlurredTexture(RenderTarget mainTarget) {
      if (frameCaptured && blurredTextureView != null) {
         return blurredTextureView;
      }

      updateBlurInternal(mainTarget);
      frameCaptured = blurredTextureView != null;
      return blurredTextureView;
   }
}
