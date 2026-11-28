package dev.voltage.render.saturation;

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
import dev.voltage.modules.impl.render.Saturation;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

public final class SaturationRenderer {
   private static final int UBO_SIZE = 16;
   private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
      .withSampler("InSampler")
      .withUniform("SaturationData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/saturation"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/saturation"))
         .withBindGroupLayout(LAYOUT)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private static GpuBuffer ubo;
   private static ByteBuffer data;
   private static TextureTarget output;
   private static boolean errored;

   private SaturationRenderer() {
   }

   public static void apply(RenderTarget main) {
      if (!errored && main != null) {
         Saturation module = Saturation.get();
         if (module != null && module.isActive()) {
            if (main.getColorTexture() != null && main.getColorTextureView() != null) {
               Minecraft mc = Minecraft.getInstance();
               if (mc.level != null && mc.gameRenderer != null) {
                  int width = main.width;
                  int height = main.height;
                  if (width > 0 && height > 0) {
                     float sat = module.saturationFactor();
                     float bright = module.brightnessFactor();
                     float contrast = module.contrastFactor();
                     float vib = module.vibranceFactor();
                     if (!isNear(sat, 1.0F) || !isNear(bright, 1.0F) || !isNear(contrast, 1.0F) || !(vib <= 0.001F)) {
                        try {
                           ensureBuffers();
                           ensureTarget(width, height);
                           if (ubo == null || data == null || output == null || output.getColorTexture() == null) {
                              return;
                           }

                           data.clear();
                           Std140Builder.intoBuffer(data).putVec4(sat, bright, contrast, vib);
                           data.flip();
                           CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                           enc.writeToBuffer(ubo.slice(), data);
                           GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                           RenderPass pass = enc.createRenderPass(() -> "voltage-saturation", output.getColorTextureView(), Optional.empty());

                           try {
                              pass.setPipeline(PIPELINE);
                              RenderSystem.bindDefaultUniforms(pass);
                              pass.setUniform("SaturationData", ubo);
                              pass.bindTexture("InSampler", main.getColorTextureView(), sampler);
                              pass.draw(3, 1, 0, 0);
                           } catch (Throwable var15) {
                              if (pass != null) {
                                 try {
                                    pass.close();
                                 } catch (Throwable var14) {
                                    var15.addSuppressed(var14);
                                 }
                              }

                              throw var15;
                           }

                           if (pass != null) {
                              pass.close();
                           }

                           enc.copyTextureToTexture(output.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                        } catch (Throwable t) {
                           errored = true;
                           Voltage.LOGGER.error("Saturation post-process failed (disabled until restart)", t);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isNear(float a, float b) {
      return Math.abs(a - b) < 0.001F;
   }

   private static void ensureBuffers() {
      if (data == null) {
         data = MemoryUtil.memAlloc(16);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-saturation-ubo", 136, 16L);
      }
   }

   private static void ensureTarget(int width, int height) {
      if (output == null) {
         output = new TextureTarget("voltage-saturation", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (output.width != width || output.height != height) {
         output.resize(width, height);
      }
   }

   public static void cleanup() {
      errored = false;
      if (ubo != null) {
         ubo.close();
         ubo = null;
      }

      if (data != null) {
         MemoryUtil.memFree(data);
         data = null;
      }

      if (output != null) {
         output.destroyBuffers();
         output = null;
      }
   }
}
