package dev.voltage.render.fog;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.voltage.Voltage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.render.Ambience;
import dev.voltage.render.sky.CustomSkyRenderer;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class VolumetricFogRenderer {
   private static final int UBO_SIZE = 144;
   private static final int HALF_RES_DOWNSCALE = 2;
   private static final BindGroupLayout FOG_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneDepthSampler")
      .withSampler("NoiseSampler")
      .withUniform("VolumetricFogUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final BindGroupLayout COMPOSITE_LAYOUT = BindGroupLayout.builder().withSampler("FogSampler").build();
   public static final RenderPipeline RAYMARCH_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world/volumetric_fog_raymarch"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/volumetric_fog_raymarch"))
         .withBindGroupLayout(FOG_LAYOUT)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   public static final RenderPipeline COMPOSITE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world/volumetric_fog_composite"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/volumetric_fog_composite"))
         .withBindGroupLayout(COMPOSITE_LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private static final Matrix4f VIEW_PROJ = new Matrix4f();
   private static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
   private static GpuBuffer ubo;
   private static ByteBuffer uboData;
   private static TextureTarget fogTarget;
   private static DynamicTexture noiseTexture;
   private static GpuSampler repeatSampler;
   private static boolean errored;

   private VolumetricFogRenderer() {
   }

   public static void apply(RenderTarget main) {
      if (!errored && main != null) {
         Ambience amb = Ambience.get();
         if (amb != null && amb.isVolumetricFogActive()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.gameRenderer != null && mc.gameRenderer.mainRenderTarget() == main) {
               if (main.getColorTexture() != null && main.getColorTextureView() != null && main.getDepthTexture() != null && main.getDepthTextureView() != null
                  )
                {
                  int width = main.width;
                  int height = main.height;
                  if (width > 0 && height > 0) {
                     Matrix4f projection = CustomSkyRenderer.levelProjection();
                     CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
                     if (projection != null && cameraState != null && cameraState.initialized && cameraState.viewRotationMatrix != null) {
                        try {
                           boolean isHighQuality = "Высокое".equalsIgnoreCase(amb.fogQuality.get());
                           int targetW = isHighQuality ? width : Math.max(1, width / 2);
                           int targetH = isHighQuality ? height : Math.max(1, height / 2);
                           ensureBuffers();
                           ensureFogTarget(targetW, targetH);
                           ensureNoiseTexture();
                           if (ubo == null || uboData == null || fogTarget == null || noiseTexture == null || repeatSampler == null) {
                              return;
                           }

                           VIEW_PROJ.set(projection).mul(cameraState.viewRotationMatrix);
                           INV_VIEW_PROJ.set(VIEW_PROJ).invert();
                           boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
                           Vec3 camPos = mc.gameRenderer.mainCamera().position();
                           float camX = wrap(camPos.x, 1152.0F);
                           float camY = (float)camPos.y;
                           float camZ = wrap(camPos.z, 1152.0F);
                           String colorMode = amb.fogColorMode.get();
                           float cr;
                           float cg;
                           float cb;
                           if ("Тема".equalsIgnoreCase(colorMode)) {
                              int color = Theme.GRADIENT_START;
                              cr = (color >> 16 & 0xFF) / 255.0F;
                              cg = (color >> 8 & 0xFF) / 255.0F;
                              cb = (color & 0xFF) / 255.0F;
                           } else if ("Свой".equalsIgnoreCase(colorMode)) {
                              int color = amb.fogColor.get();
                              cr = (color >> 16 & 0xFF) / 255.0F;
                              cg = (color >> 8 & 0xFF) / 255.0F;
                              cb = (color & 0xFF) / 255.0F;
                           } else {
                              try {
                                 int color = (Integer)mc.level.environmentAttributes().getValue(EnvironmentAttributes.FOG_COLOR, camPos);
                                 int r = color >> 16 & 0xFF;
                                 int g = color >> 8 & 0xFF;
                                 int b = color & 0xFF;
                                 r = Math.clamp(Math.round(r + (255 - r) * 0.55F), 0, 255);
                                 g = Math.clamp(Math.round(g + (255 - g) * 0.55F), 0, 255);
                                 b = Math.clamp(Math.round(b + (255 - b) * 0.55F), 0, 255);
                                 cr = r / 255.0F;
                                 cg = g / 255.0F;
                                 cb = b / 255.0F;
                              } catch (Throwable ignored) {
                                 cr = 0.8039216F;
                                 cg = 0.8235294F;
                                 cb = 0.8627451F;
                              }
                           }

                           float density = amb.fogDensity.get().floatValue() / 100.0F * 0.012F;
                           float coverage = 0.75F - amb.fogCoverage.get().floatValue() / 100.0F * 0.55F;
                           float layerY = amb.fogHeight.get().floatValue();
                           float thickness = amb.fogThickness.get().floatValue();
                           float maxDistance = Math.min(160.0F, mc.options.getEffectiveRenderDistance() * 16.0F);
                           float tileScale = 0.0034722222F;
                           double dTime = System.currentTimeMillis() % 3600000L / 1000.0;
                           float flowX = wrap(0.0224 * dTime, 288.0F);
                           float flowY = wrap(0.0152 * dTime, 288.0F);
                           float flowPatchX = wrap(-0.0091 * dTime, 1152.0F);
                           float flowPatchY = wrap(0.0134 * dTime, 1152.0F);
                           float stepWorld = isHighQuality ? 3.5F : 5.0F;
                           uboData.clear();
                           Std140Builder.intoBuffer(uboData)
                              .putMat4f(INV_VIEW_PROJ)
                              .putVec4(camX, camY, camZ, zZeroToOne ? 1.0F : 0.0F)
                              .putVec4(cr, cg, cb, 0.0F)
                              .putVec4(flowX, flowY, flowPatchX, flowPatchY)
                              .putVec4(density, layerY, thickness, maxDistance)
                              .putVec4(coverage, tileScale, stepWorld, 0.0F);
                           uboData.flip();
                           CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                           enc.writeToBuffer(ubo.slice(), uboData);
                           GpuSampler pointSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
                           GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                           RenderPass pass = enc.createRenderPass(
                              () -> "voltage-volumetric-fog-raymarch", fogTarget.getColorTextureView(), Optional.empty()
                           );

                           try {
                              pass.setPipeline(RAYMARCH_PIPELINE);
                              RenderSystem.bindDefaultUniforms(pass);
                              pass.setUniform("VolumetricFogUniforms", ubo);
                              pass.bindTexture("SceneDepthSampler", main.getDepthTextureView(), pointSampler);
                              pass.bindTexture("NoiseSampler", noiseTexture.getTextureView(), repeatSampler);
                              pass.draw(3, 1, 0, 0);
                           } catch (Throwable var42) {
                              if (pass != null) {
                                 try {
                                    pass.close();
                                 } catch (Throwable var39) {
                                    var42.addSuppressed(var39);
                                 }
                              }

                              throw var42;
                           }

                           if (pass != null) {
                              pass.close();
                           }

                           pass = enc.createRenderPass(() -> "voltage-volumetric-fog-composite", main.getColorTextureView(), Optional.empty());

                           try {
                              pass.setPipeline(COMPOSITE_PIPELINE);
                              RenderSystem.bindDefaultUniforms(pass);
                              pass.bindTexture("FogSampler", fogTarget.getColorTextureView(), linearSampler);
                              pass.draw(3, 1, 0, 0);
                           } catch (Throwable var41) {
                              if (pass != null) {
                                 try {
                                    pass.close();
                                 } catch (Throwable var38) {
                                    var41.addSuppressed(var38);
                                 }
                              }

                              throw var41;
                           }

                           if (pass != null) {
                              pass.close();
                           }
                        } catch (Throwable t) {
                           errored = true;
                           Voltage.LOGGER.error("[VolumetricFog] pass failed (disabled until restart)", t);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static float wrap(double d, float period) {
      return (float)(d - Math.floor(d / period) * period);
   }

   private static void ensureFogTarget(int width, int height) {
      if (fogTarget == null) {
         fogTarget = new TextureTarget("voltage-volumetric-fog-half", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (fogTarget.width != width || fogTarget.height != height) {
         fogTarget.resize(width, height);
      }
   }

   private static void ensureBuffers() {
      if (uboData == null) {
         uboData = MemoryUtil.memAlloc(144);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-volumetric-fog-ubo", 136, 144L);
      }
   }

   private static void ensureNoiseTexture() {
      if (noiseTexture == null || repeatSampler == null) {
         NativeImage img = generateSeamlessNoise(512);
         noiseTexture = new DynamicTexture(() -> "voltage/volumetric_fog_noise", img);
         repeatSampler = RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, false);
      }
   }

   private static NativeImage generateSeamlessNoise(int size) {
      NativeImage nativeImage = new NativeImage(size, size, false);

      for (int i = 0; i < size; i++) {
         for (int j = 0; j < size; j++) {
            float f2 = 0.0F;
            float f3 = 0.0F;
            float f4 = 0.0F;
            float f5 = 0.6F;
            int n = 16;

            for (int k = 0; k < 4; k++) {
               float f = sampleNoise(j, i, n, k * 131);
               f2 += f * f5;
               f3 += (k < 2 ? f : 0.5F) * f5;
               f4 += f5;
               f5 *= 0.45F;
               n <<= 1;
            }

            float f6 = 0.0F;
            float f = 0.0F;
            f5 = 0.6F;
            int var16 = 16;

            for (int k = 0; k < 3; k++) {
               f6 += sampleNoise(j, i, var16, 7919 + k * 131) * f5;
               f += f5;
               f5 *= 0.45F;
               var16 <<= 1;
            }

            int r = clamp255(f2 / f4);
            int g = clamp255(f3 / f4);
            int b = clamp255(f6 / f);
            nativeImage.setPixel(j, i, 0xFF000000 | r << 16 | g << 8 | b);
         }
      }

      return nativeImage;
   }

   private static float sampleNoise(int x, int y, int freq, int seed) {
      float fx = x * freq / 512.0F;
      float fy = y * freq / 512.0F;
      int ix = (int)Math.floor(fx);
      int iy = (int)Math.floor(fy);
      float tx = smoothHermite(fx - ix);
      float ty = smoothHermite(fy - iy);
      int mask = freq - 1;
      int x0 = ix & mask;
      int x1 = ix + 1 & mask;
      int y0 = iy & mask;
      int y1 = iy + 1 & mask;
      float v0 = lerp(hash(x0, y0, seed), hash(x1, y0, seed), tx);
      float v1 = lerp(hash(x0, y1, seed), hash(x1, y1, seed), tx);
      return lerp(v0, v1, ty);
   }

   private static float hash(int x, int y, int seed) {
      int n = x * 374761393 + y * 668265263 + seed * 1274126177;
      n = (n ^ n >>> 13) * 1274126177;
      n ^= n >>> 16;
      return (n & 16777215) / 1.6777215E7F;
   }

   private static float smoothHermite(float f) {
      return f * f * (3.0F - 2.0F * f);
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private static int clamp255(float f) {
      return Math.max(0, Math.min(255, Math.round(f * 255.0F)));
   }

   public static void reset() {
      errored = false;
   }

   public static void resetError() {
      errored = false;
   }

   public static void cleanup() {
      errored = false;
      if (fogTarget != null) {
         fogTarget.destroyBuffers();
         fogTarget = null;
      }

      if (ubo != null) {
         ubo.close();
         ubo = null;
      }

      if (uboData != null) {
         MemoryUtil.memFree(uboData);
         uboData = null;
      }

      if (noiseTexture != null) {
         noiseTexture.close();
         noiseTexture = null;
      }

      repeatSampler = null;
   }
}
