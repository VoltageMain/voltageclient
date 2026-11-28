package dev.voltage.render.colorplus;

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
import dev.voltage.gui.ClientSettings;
import dev.voltage.modules.impl.render.ColorPlus;
import dev.voltage.render.sky.CustomSkyRenderer;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class ColorPlusRenderer {
   private static final int UBO_SIZE = 160;
   private static final int BLOOM_DOWNSCALE = 2;
   private static final BindGroupLayout SKY_LAYOUT = BindGroupLayout.builder()
      .withSampler("DepthSampler")
      .withUniform("ColorPlusData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final BindGroupLayout BLOOM_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneSampler")
      .withUniform("ColorPlusData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final BindGroupLayout COMPOSITE_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneSampler")
      .withSampler("BloomSampler")
      .withSampler("DepthSampler")
      .withUniform("ColorPlusData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline SKY_PIPELINE = pipeline("colorplus_sky", "core/colorplus_sky", SKY_LAYOUT, ColorTargetState.DEFAULT);
   private static final RenderPipeline BLOOM_PIPELINE = pipeline(
      "colorplus_bloom", "core/colorplus_bloom", BLOOM_LAYOUT, new ColorTargetState(Optional.empty(), GpuFormat.RGBA16_FLOAT, 15)
   );
   private static final RenderPipeline COMPOSITE_PIPELINE = pipeline(
      "colorplus_composite", "core/colorplus_composite", COMPOSITE_LAYOUT, ColorTargetState.DEFAULT
   );
   private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
   private static final Matrix4f INV_VIEW_PROJECTION = new Matrix4f();
   private static final Vector4f SUN_CLIP = new Vector4f();
   private static GpuBuffer ubo;
   private static ByteBuffer uboData;
   private static TextureTarget bloomTarget;
   private static TextureTarget outputTarget;
   private static boolean errored;

   private ColorPlusRenderer() {
   }

   public static void applySky(RenderTarget main) {
      ColorPlus module = activeModule();
      if (module != null && valid(main)) {
         try {
            if (!prepareFrame(module, main.width, main.height)) {
               return;
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.writeToBuffer(ubo.slice(), uboData);
            GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            RenderPass pass = encoder.createRenderPass(() -> "voltage-colorplus-sky", main.getColorTextureView(), Optional.empty());

            try {
               pass.setPipeline(SKY_PIPELINE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("ColorPlusData", ubo);
               pass.bindTexture("DepthSampler", main.getDepthTextureView(), nearest);
               pass.draw(3, 1, 0, 0);
            } catch (Throwable var8) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var7) {
                     var8.addSuppressed(var7);
                  }
               }

               throw var8;
            }

            if (pass != null) {
               pass.close();
            }
         } catch (Throwable t) {
            fail("sky", t);
         }
      }
   }

   public static void apply(RenderTarget main) {
      ColorPlus module = activeModule();
      if (module != null && valid(main)) {
         try {
            if (!prepareFrame(module, main.width, main.height)) {
               return;
            }

            ensureTargets(main.width, main.height);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.writeToBuffer(ubo.slice(), uboData);
            GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            RenderPass pass = encoder.createRenderPass(() -> "voltage-colorplus-bloom", bloomTarget.getColorTextureView(), Optional.empty());

            try {
               pass.setPipeline(BLOOM_PIPELINE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("ColorPlusData", ubo);
               pass.bindTexture("SceneSampler", main.getColorTextureView(), linear);
               pass.draw(3, 1, 0, 0);
            } catch (Throwable var11) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var9) {
                     var11.addSuppressed(var9);
                  }
               }

               throw var11;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "voltage-colorplus-composite", outputTarget.getColorTextureView(), Optional.empty());

            try {
               pass.setPipeline(COMPOSITE_PIPELINE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("ColorPlusData", ubo);
               pass.bindTexture("SceneSampler", main.getColorTextureView(), linear);
               pass.bindTexture("BloomSampler", bloomTarget.getColorTextureView(), linear);
               pass.bindTexture("DepthSampler", main.getDepthTextureView(), nearest);
               pass.draw(3, 1, 0, 0);
            } catch (Throwable var10) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var8) {
                     var10.addSuppressed(var8);
                  }
               }

               throw var10;
            }

            if (pass != null) {
               pass.close();
            }

            encoder.copyTextureToTexture(outputTarget.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
         } catch (Throwable t) {
            fail("composite", t);
         }
      }
   }

   private static ColorPlus activeModule() {
      ColorPlus module = ColorPlus.INSTANCE;
      return !errored && module != null && module.isEnabled() ? module : null;
   }

   private static boolean valid(RenderTarget target) {
      Minecraft mc = Minecraft.getInstance();
      return target != null
         && target.width > 0
         && target.height > 0
         && mc.level != null
         && mc.gameRenderer != null
         && target.getColorTexture() != null
         && target.getColorTextureView() != null
         && target.getDepthTexture() != null
         && target.getDepthTextureView() != null;
   }

   private static boolean prepareFrame(ColorPlus module, int width, int height) {
      Minecraft mc = Minecraft.getInstance();
      Matrix4f projection = CustomSkyRenderer.levelProjection();
      CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
      if (projection != null && camera != null && camera.initialized && camera.viewRotationMatrix != null) {
         ensureBuffer();
         VIEW_PROJECTION.set(projection).mul(camera.viewRotationMatrix);
         INV_VIEW_PROJECTION.set(VIEW_PROJECTION).invert();
         long ticks = module.goldenHour.get() ? module.time.get().longValue() : mc.level.getDefaultClockTime();
         float day = (float)Math.floorMod(ticks, 24000L) / 24000.0F;
         float theta = day * (float) (Math.PI * 2);
         float sunX = 0.0F;
         float sunY = (float)Math.sin(theta);
         float sunZ = -((float)Math.cos(theta));
         SUN_CLIP.set(sunX, sunY, sunZ, 0.0F).mul(VIEW_PROJECTION);
         float sunVisible = SUN_CLIP.w > 0.001F ? 1.0F : 0.0F;
         float sunU = sunVisible > 0.0F ? SUN_CLIP.x / SUN_CLIP.w * 0.5F + 0.5F : -10.0F;
         float sunV = sunVisible > 0.0F ? SUN_CLIP.y / SUN_CLIP.w * 0.5F + 0.5F : -10.0F;
         float rain = mc.level.getRainLevel(1.0F);
         boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
         uboData.clear();
         Std140Builder.intoBuffer(uboData)
            .putMat4f(INV_VIEW_PROJECTION)
            .putVec4(sunX, sunY, sunZ, sunVisible)
            .putVec4(module.warmth.get().floatValue(), module.haze.get().floatValue(), module.saturation.get().floatValue(), module.exposure.get().floatValue())
            .putVec4(
               ClientSettings.fpsBoost() ? 0.0F : module.bloom.get().floatValue(),
               module.sunSize.get().floatValue(),
               ClientSettings.fpsBoost() ? 0.0F : module.sunGlow.get().floatValue(),
               ClientSettings.fpsBoost() ? 0.0F : module.rays.get().floatValue()
            )
            .putVec4(module.flare.get().floatValue(), rain, zZeroToOne ? 1.0F : 0.0F, day)
            .putVec4(sunU, sunV, sunVisible, 0.0F)
            .putVec4(1.0F / width, 1.0F / height, width, height);
         uboData.flip();
         return true;
      } else {
         return false;
      }
   }

   private static void ensureBuffer() {
      if (uboData == null) {
         uboData = MemoryUtil.memAlloc(160);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-colorplus-ubo", 136, 160L);
      }
   }

   private static void ensureTargets(int width, int height) {
      int bw = Math.max(1, width / 2);
      int bh = Math.max(1, height / 2);
      if (bloomTarget == null) {
         bloomTarget = new TextureTarget("voltage-colorplus-bloom", bw, bh, false, GpuFormat.RGBA16_FLOAT);
      } else if (bloomTarget.width != bw || bloomTarget.height != bh) {
         bloomTarget.resize(bw, bh);
      }

      if (outputTarget == null) {
         outputTarget = new TextureTarget("voltage-colorplus-output", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (outputTarget.width != width || outputTarget.height != height) {
         outputTarget.resize(width, height);
      }
   }

   private static RenderPipeline pipeline(String name, String fragment, BindGroupLayout layout, ColorTargetState color) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/" + name))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", fragment))
            .withBindGroupLayout(layout)
            .withColorTargetState(color)
            .withDepthStencilState(Optional.empty())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build()
      );
   }

   private static void fail(String stage, Throwable t) {
      errored = true;
      Voltage.LOGGER.error("ColorPlus {} pass failed (disabled until restart)", stage, t);
   }

   public static void cleanup() {
      errored = false;
      if (ubo != null) {
         ubo.close();
         ubo = null;
      }

      if (uboData != null) {
         MemoryUtil.memFree(uboData);
         uboData = null;
      }

      if (bloomTarget != null) {
         bloomTarget.destroyBuffers();
         bloomTarget = null;
      }

      if (outputTarget != null) {
         outputTarget.destroyBuffers();
         outputTarget = null;
      }
   }
}
