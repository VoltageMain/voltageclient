package dev.voltage.render.motionblur;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.voltage.Voltage;
import dev.voltage.modules.impl.render.MotionBlur;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

public final class MotionBlurRenderer {
   private static final int UBO_SIZE = 16;
   private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
      .withSampler("CurrentSampler")
      .withSampler("HistorySampler")
      .withUniform("MotionBlurData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/motion_blur"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/motion_blur"))
         .withBindGroupLayout(LAYOUT)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private static GpuBuffer ubo;
   private static ByteBuffer data;
   private static TextureTarget history;
   private static TextureTarget output;
   private static boolean historyValid;
   private static boolean errored;
   private static Object lastLevel;
   private static CameraType lastCameraType;

   private MotionBlurRenderer() {
   }

   public static void applyEndMain(RenderTarget main) {
      MotionBlur module = MotionBlur.get();
      if (module != null && module.isEnabled() && !module.blurHands.get()) {
         apply(main);
      }
   }

   public static void applyLevelTail(RenderTarget main) {
      MotionBlur module = MotionBlur.get();
      if (module != null && module.isEnabled() && module.blurHands.get()) {
         apply(main);
      }
   }

   public static void apply(RenderTarget main) {
      MotionBlur module = MotionBlur.get();
      Minecraft mc = Minecraft.getInstance();
      if (!errored
         && module != null
         && module.isEnabled()
         && main != null
         && mc.level != null
         && main.getColorTexture() != null
         && main.getColorTextureView() != null) {
         if ((mc.gui == null || mc.gui.screen() == null) && !mc.isPaused()) {
            float trail = module.persistence();
            if (trail <= 0.001F) {
               historyValid = false;
            } else {
               int width = main.width;
               int height = main.height;
               if (width > 0 && height > 0) {
                  try {
                     ensureResources(width, height);
                     if (ubo == null
                        || data == null
                        || history == null
                        || output == null
                        || history.getColorTexture() == null
                        || output.getColorTexture() == null) {
                        return;
                     }

                     CameraType currentCam = mc.options != null ? mc.options.getCameraType() : null;
                     if (lastLevel != mc.level || lastCameraType != currentCam) {
                        historyValid = false;
                        lastLevel = mc.level;
                        lastCameraType = currentCam;
                     }

                     if (!historyValid) {
                        RenderSystem.getDevice()
                           .createCommandEncoder()
                           .copyTextureToTexture(main.getColorTexture(), history.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                        historyValid = true;
                        return;
                     }

                     data.clear();
                     Std140Builder.intoBuffer(data).putVec4(trail, 0.0F, 0.0F, 0.0F);
                     data.flip();
                     CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
                     encoder.writeToBuffer(ubo.slice(), data);
                     GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                     RenderPass pass = encoder.createRenderPass(() -> "voltage-motion-blur", output.getColorTextureView(), Optional.empty());

                     try {
                        pass.setPipeline(PIPELINE);
                        RenderSystem.bindDefaultUniforms(pass);
                        pass.setUniform("MotionBlurData", ubo);
                        pass.bindTexture("CurrentSampler", main.getColorTextureView(), sampler);
                        pass.bindTexture("HistorySampler", history.getColorTextureView(), sampler);
                        pass.draw(3, 1, 0, 0);
                     } catch (Throwable var13) {
                        if (pass != null) {
                           try {
                              pass.close();
                           } catch (Throwable var12) {
                              var13.addSuppressed(var12);
                           }
                        }

                        throw var13;
                     }

                     if (pass != null) {
                        pass.close();
                     }

                     encoder.copyTextureToTexture(output.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                     TextureTarget previousHistory = history;
                     history = output;
                     output = previousHistory;
                  } catch (Throwable t) {
                     errored = true;
                     Voltage.LOGGER.error("Motion blur post-process failed (disabled until toggle/restart)", t);
                  }
               }
            }
         } else {
            historyValid = false;
         }
      }
   }

   public static void reset() {
      historyValid = false;
      lastLevel = null;
      lastCameraType = null;
   }

   public static void cleanup() {
      errored = false;
      if (history != null) {
         history.destroyBuffers();
         history = null;
      }

      if (output != null) {
         output.destroyBuffers();
         output = null;
      }

      if (ubo != null) {
         ubo.close();
         ubo = null;
      }

      if (data != null) {
         MemoryUtil.memFree(data);
         data = null;
      }

      historyValid = false;
      lastLevel = null;
      lastCameraType = null;
   }

   private static void ensureResources(int width, int height) {
      if (data == null) {
         data = MemoryUtil.memAlloc(16);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-motion-blur-ubo", 136, 16L);
      }

      if (history == null) {
         history = new TextureTarget("voltage-motion-history", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (history.width != width || history.height != height) {
         history.resize(width, height);
         historyValid = false;
      }

      if (output == null) {
         output = new TextureTarget("voltage-motion-output", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (output.width != width || output.height != height) {
         output.resize(width, height);
      }
   }
}
