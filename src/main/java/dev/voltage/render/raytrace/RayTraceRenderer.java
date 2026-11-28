package dev.voltage.render.raytrace;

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
import dev.voltage.modules.impl.render.WetWorld;
import dev.voltage.render.sky.CustomSkyRenderer;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class RayTraceRenderer {
   private static final int UBO_SIZE = 224;
   private static final BindGroupLayout SSR_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneColorSampler")
      .withSampler("SceneDepthSampler")
      .withUniform("RayTraceUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline SSR_PIPELINE = registerSsrPipeline("pipeline/world/raytrace_ssr", "core/raytrace_ssr");
   public static final RenderPipeline DEBUG_PIPELINE = registerSsrPipeline("pipeline/world/raytrace_debug", "core/raytrace_debug");
   private static final Matrix4f VIEW_PROJ = new Matrix4f();
   private static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
   private static GpuBuffer ubo;
   private static ByteBuffer uboData;
   private static TextureTarget outputTarget;
   private static boolean loggedActive;
   private static boolean hookRegistered;

   private static RenderPipeline registerSsrPipeline(String location, String fragment) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
            .withLocation(Identifier.fromNamespaceAndPath("voltage", location))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", fragment))
            .withBindGroupLayout(SSR_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.empty())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build()
      );
   }

   private RayTraceRenderer() {
   }

   public static void initHook() {
   }

   public static void apply(RenderTarget main) {
      WetWorld module = WetWorld.get();
      if (module != null && module.isEnabled() && main != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() == main) {
            if (main.getColorTexture() != null && main.getColorTextureView() != null && main.getDepthTexture() != null && main.getDepthTextureView() != null) {
               int width = main.width;
               int height = main.height;
               if (width > 0 && height > 0) {
                  Matrix4f projection = CustomSkyRenderer.levelProjection();
                  CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
                  if (projection != null && cameraState != null && cameraState.initialized && cameraState.viewRotationMatrix != null) {
                     try {
                        ensureBuffers();
                        ensureTarget(width, height);
                        if (ubo == null || uboData == null || outputTarget == null || outputTarget.getColorTexture() == null) {
                           return;
                        }

                        VIEW_PROJ.set(projection).mul(cameraState.viewRotationMatrix);
                        INV_VIEW_PROJ.set(VIEW_PROJ).invert();
                        boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
                        long nowMs = System.currentTimeMillis();
                        float timeSeconds = (float)(nowMs % 1000000L) / 1000.0F;
                        float sunAngle = (float)(mc.level.getGameTime() % 24000L / 24000.0 * Math.PI * 2.0);
                        float sunY = (float)Math.sin(sunAngle);
                        float sunCos = (float)Math.cos(sunAngle);
                        float sunLen = (float)Math.sqrt(sunCos * sunCos + sunY * sunY + 0.0625F);
                        float sunDirX = sunCos / sunLen;
                        float sunDirY = sunY / sunLen;
                        float sunDirZ = 0.25F / sunLen;
                        float daylight = Math.max(0.1F, Math.min(1.0F, sunY * 2.0F + 0.35F));
                        float reflectivity = module.reflectivity.get().floatValue();
                        float wetness = module.wetness.get().floatValue();
                        float ripple = module.ripple.get().floatValue();
                        float gloss = module.gloss.get().floatValue();
                        float upOnly = module.upOnly.get() ? 1.0F : 0.0F;
                        float debug = module.debug.get() ? 1.0F : 0.0F;
                        boolean vulkanBackend = RenderSystem.getDevice().getClass().getName().contains(".vulkan.");
                        float skyR = 0.3F * daylight;
                        float skyG = 0.32F * daylight;
                        float skyB = 0.36F * daylight;
                        Vec3 camPos = mc.gameRenderer.mainCamera().position();
                        uboData.clear();
                        Std140Builder.intoBuffer(uboData)
                           .putMat4f(VIEW_PROJ)
                           .putMat4f(INV_VIEW_PROJ)
                           .putVec4((float)camPos.x, (float)camPos.y, (float)camPos.z, timeSeconds)
                           .putVec4(sunDirX, sunDirY, sunDirZ, daylight)
                           .putVec4(reflectivity, wetness, ripple, gloss)
                           .putVec4(vulkanBackend ? 4.0F : 20.0F, 0.5F, vulkanBackend ? 18.0F : 35.0F, upOnly)
                           .putVec4(zZeroToOne ? 1.0F : 0.0F, skyR, skyG, skyB)
                           .putVec4(debug, 0.0F, 0.0F, 0.0F);
                        uboData.flip();
                        CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                        enc.writeToBuffer(ubo.slice(), uboData);
                        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                        GpuSampler pointSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
                        boolean debugMode = debug > 0.5F;
                        RenderPass pass = enc.createRenderPass(
                           () -> debugMode ? "voltage-raytrace-debug" : "voltage-raytrace-ssr", outputTarget.getColorTextureView(), Optional.empty()
                        );

                        try {
                           pass.setPipeline(debugMode ? DEBUG_PIPELINE : SSR_PIPELINE);
                           RenderSystem.bindDefaultUniforms(pass);
                           pass.setUniform("RayTraceUniforms", ubo);
                           pass.bindTexture("SceneColorSampler", main.getColorTextureView(), linearSampler);
                           pass.bindTexture("SceneDepthSampler", main.getDepthTextureView(), pointSampler);
                           pass.draw(3, 1, 0, 0);
                        } catch (Throwable var38) {
                           if (pass != null) {
                              try {
                                 pass.close();
                              } catch (Throwable var37) {
                                 var38.addSuppressed(var37);
                              }
                           }

                           throw var38;
                        }

                        if (pass != null) {
                           pass.close();
                        }

                        enc.copyTextureToTexture(outputTarget.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                        if (!loggedActive) {
                           loggedActive = true;
                           Voltage.LOGGER
                              .info(
                                 "[SSR] active (debug={}): {}x{}, zZeroToOne={}, refl={} wet={} ripple={} gloss={} upOnly={}",
                                 new Object[]{debugMode, width, height, zZeroToOne, reflectivity, wetness, ripple, gloss, upOnly}
                              );
                        }
                     } catch (Throwable t) {
                        Voltage.LOGGER.error("[SSR] pass failed", t);
                     }
                  }
               }
            }
         }
      }
   }

   private static void ensureBuffers() {
      if (uboData == null) {
         uboData = MemoryUtil.memAlloc(224);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-ssr-ubo", 136, 224L);
      }
   }

   private static void ensureTarget(int width, int height) {
      if (outputTarget == null) {
         outputTarget = new TextureTarget("voltage-raytrace-output", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (outputTarget.width != width || outputTarget.height != height) {
         outputTarget.resize(width, height);
      }
   }

   public static void reset() {
      loggedActive = false;
   }

   public static void cleanup() {
      loggedActive = false;
      if (ubo != null) {
         ubo.close();
         ubo = null;
      }

      if (uboData != null) {
         MemoryUtil.memFree(uboData);
         uboData = null;
      }

      if (outputTarget != null) {
         outputTarget.destroyBuffers();
         outputTarget = null;
      }
   }
}
