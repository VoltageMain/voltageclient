package dev.voltage.render.sky;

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
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import dev.voltage.Voltage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.render.Ambience;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class CustomSkyRenderer {
   private static final int SKY_UBO_SIZE = 128;
   private static final GpuFormat SKY_CLOUDS_FORMAT = GpuFormat.RGBA16_FLOAT;
   private static final int CLOUDS_DOWNSCALE = 4;
   private static final BindGroupLayout WORLD_SKY_CLOUDS_LAYOUT = BindGroupLayout.builder()
      .withSampler("DepthSampler")
      .withUniform("WorldSkyUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final BindGroupLayout WORLD_SKY_LAYOUT = BindGroupLayout.builder()
      .withSampler("DepthSampler")
      .withSampler("CloudSampler")
      .withUniform("WorldSkyUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   public static final RenderPipeline WORLD_SKY_CLOUDS_DEEP_SPACE = skyCloudsPipeline("sky_clouds_deep_space", "world/sky/clouds_deep_space");
   public static final RenderPipeline WORLD_SKY_CLOUDS_NEBULA = skyCloudsPipeline("sky_clouds_nebula", "world/sky/clouds_nebula");
   public static final RenderPipeline WORLD_SKY_CLOUDS_PLASMA = skyCloudsPipeline("sky_clouds_plasma", "world/sky/clouds_plasma");
   public static final RenderPipeline WORLD_SKY_CLOUDS_AURORA = skyCloudsPipeline("sky_clouds_aurora", "world/sky/clouds_aurora");
   public static final RenderPipeline WORLD_SKY_CLOUDS_STARRY_NIGHT = skyCloudsPipeline("sky_clouds_starry_night", "world/sky/clouds_starry_night");
   public static final RenderPipeline WORLD_SKY_CLOUDS_DREAM = skyCloudsPipeline("sky_clouds_dream", "world/sky/clouds_dream");
   public static final RenderPipeline WORLD_SKY_DEEP_SPACE = skyCompositePipeline("sky_deep_space", "world/sky/deep_space");
   public static final RenderPipeline WORLD_SKY_NEBULA = skyCompositePipeline("sky_nebula", "world/sky/nebula");
   public static final RenderPipeline WORLD_SKY_PLASMA = skyCompositePipeline("sky_plasma", "world/sky/plasma");
   public static final RenderPipeline WORLD_SKY_AURORA = skyCompositePipeline("sky_aurora", "world/sky/aurora");
   public static final RenderPipeline WORLD_SKY_STARRY_NIGHT = skyCompositePipeline("sky_starry_night", "world/sky/starry_night");
   public static final RenderPipeline WORLD_SKY_DREAM = skyCompositePipeline("sky_dream", "world/sky/dream");
   private static final Matrix4f REUSABLE_INV_VP = new Matrix4f();
   private static Matrix4f capturedLevelProjection;
   private static GpuBuffer skyUbo;
   private static ByteBuffer skyData;
   private static TextureTarget skyClouds;
   private static GpuBuffer quadBuffer;
   private static int quadVertexCount;
   private static boolean errored;
   private static String lastLoggedMode;

   private CustomSkyRenderer() {
   }

   public static void captureLevelProjection(Matrix4f projection) {
      if (projection != null) {
         if (capturedLevelProjection == null) {
            capturedLevelProjection = new Matrix4f(projection);
         } else {
            capturedLevelProjection.set(projection);
         }
      }
   }

   public static Matrix4f levelProjection() {
      return capturedLevelProjection;
   }

   public static void apply(RenderTarget target) {
      Minecraft mc = Minecraft.getInstance();
      if (!errored && target != null && mc.gameRenderer != null) {
         CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
         if (cameraState != null && cameraState.initialized && capturedLevelProjection != null) {
            Ambience amb = Ambience.get();
            if (amb != null && amb.isCustomSkyShaderActive()) {
               if (target.getColorTexture() != null
                  && target.getDepthTexture() != null
                  && target.getColorTextureView() != null
                  && target.getDepthTextureView() != null) {
                  int width = target.width;
                  int height = target.height;
                  if (width > 0 && height > 0) {
                     try {
                        ensureBuffers();
                        ensureSkyClouds(width, height);
                        if (skyUbo == null || skyData == null || skyClouds == null) {
                           return;
                        }

                        REUSABLE_INV_VP.set(capturedLevelProjection).mul(cameraState.viewRotationMatrix).invert();
                        writeSkyUniforms(amb, REUSABLE_INV_VP, width, height);
                        CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                        enc.writeToBuffer(skyUbo.slice(), skyData);
                        RenderPipeline[] pipelines = pipelinesFor(amb.skyEffect.get());
                        if (!amb.skyEffect.get().equals(lastLoggedMode)) {
                           lastLoggedMode = amb.skyEffect.get();
                           Voltage.LOGGER
                              .info(
                                 "Custom sky mode '{}' -> clouds={}, composite={}",
                                 new Object[]{lastLoggedMode, pipelines[0].getLocation(), pipelines[1].getLocation()}
                              );
                        }

                        RenderPipeline cloudsPipeline = pipelines[0];
                        RenderPipeline compositePipeline = pipelines[1];
                        GpuSampler depthSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
                        GpuSampler cloudSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                        RenderPass pass = enc.createRenderPass(() -> "voltage-sky-clouds", skyClouds.getColorTextureView(), Optional.empty());

                        try {
                           pass.setPipeline(cloudsPipeline);
                           RenderSystem.bindDefaultUniforms(pass);
                           pass.setUniform("WorldSkyUniforms", skyUbo);
                           pass.bindTexture("DepthSampler", target.getDepthTextureView(), depthSampler);
                           drawFullscreen(pass);
                        } catch (Throwable var18) {
                           if (pass != null) {
                              try {
                                 pass.close();
                              } catch (Throwable var16) {
                                 var18.addSuppressed(var16);
                              }
                           }

                           throw var18;
                        }

                        if (pass != null) {
                           pass.close();
                        }

                        pass = enc.createRenderPass(() -> "voltage-sky-composite", target.getColorTextureView(), Optional.empty());

                        try {
                           pass.setPipeline(compositePipeline);
                           RenderSystem.bindDefaultUniforms(pass);
                           pass.setUniform("WorldSkyUniforms", skyUbo);
                           pass.bindTexture("DepthSampler", target.getDepthTextureView(), depthSampler);
                           pass.bindTexture("CloudSampler", skyClouds.getColorTextureView(), cloudSampler);
                           drawFullscreen(pass);
                        } catch (Throwable var17) {
                           if (pass != null) {
                              try {
                                 pass.close();
                              } catch (Throwable var15) {
                                 var17.addSuppressed(var15);
                              }
                           }

                           throw var17;
                        }

                        if (pass != null) {
                           pass.close();
                        }
                     } catch (Throwable t) {
                        errored = true;
                        Voltage.LOGGER.error("Custom sky rendering failed (disabled until restart)", t);
                     }
                  }
               }
            }
         }
      }
   }

   private static RenderPipeline[] pipelinesFor(String effectMode) {
      if ("Nebula".equalsIgnoreCase(effectMode)) {
         return new RenderPipeline[]{WORLD_SKY_CLOUDS_NEBULA, WORLD_SKY_NEBULA};
      } else if ("Plasma".equalsIgnoreCase(effectMode)) {
         return new RenderPipeline[]{WORLD_SKY_CLOUDS_PLASMA, WORLD_SKY_PLASMA};
      } else if ("Aurora".equalsIgnoreCase(effectMode)) {
         return new RenderPipeline[]{WORLD_SKY_CLOUDS_AURORA, WORLD_SKY_AURORA};
      } else if ("Starry Night".equalsIgnoreCase(effectMode)) {
         return new RenderPipeline[]{WORLD_SKY_CLOUDS_STARRY_NIGHT, WORLD_SKY_STARRY_NIGHT};
      } else {
         return "Dream".equalsIgnoreCase(effectMode)
            ? new RenderPipeline[]{WORLD_SKY_CLOUDS_DREAM, WORLD_SKY_DREAM}
            : new RenderPipeline[]{WORLD_SKY_CLOUDS_DEEP_SPACE, WORLD_SKY_DEEP_SPACE};
      }
   }

   private static void writeSkyUniforms(Ambience amb, Matrix4f inverseViewProjection, int width, int height) {
      int primary;
      int secondary;
      if ("Тема".equalsIgnoreCase(amb.skyColorMode.get())) {
         primary = Theme.GRADIENT_START;
         secondary = Theme.GRADIENT_END;
      } else {
         primary = amb.skyColor1.get();
         secondary = amb.skyColor2.get();
      }

      float time = (float)(System.nanoTime() % 1000000000000L) / 1.0E9F;
      float intensity = amb.skyIntensity.get().floatValue();
      float speed = amb.skySpeed.get().floatValue();
      boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
      skyData.clear();
      Std140Builder.intoBuffer(skyData)
         .putMat4f(inverseViewProjection)
         .putVec4((primary >> 16 & 0xFF) / 255.0F, (primary >> 8 & 0xFF) / 255.0F, (primary & 0xFF) / 255.0F, 1.0F)
         .putVec4((secondary >> 16 & 0xFF) / 255.0F, (secondary >> 8 & 0xFF) / 255.0F, (secondary & 0xFF) / 255.0F, 1.0F)
         .putVec4(time, intensity, speed, zZeroToOne ? 1.0F : 0.0F)
         .putVec4(1.0F / width, 1.0F / height, 0.0F, 0.0F);
      skyData.flip();
   }

   private static void ensureQuad() {
      if (quadBuffer == null) {
         BufferBuilder builder = new BufferBuilder(
            ByteBufferBuilder.exactlySized(6 * DefaultVertexFormat.POSITION_TEX.getVertexSize()), PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX
         );
         builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, 0.0F);
         builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, 0.0F);
         builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, 1.0F);
         builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, 1.0F);
         builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, 1.0F);
         builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, 0.0F);
         MeshData mesh = builder.buildOrThrow();

         try {
            quadVertexCount = mesh.drawState().vertexCount();
            quadBuffer = RenderSystem.getDevice().createBuffer(() -> "Voltage custom sky quad", 32, mesh.vertexBuffer());
         } catch (Throwable var5) {
            if (mesh != null) {
               try {
                  mesh.close();
               } catch (Throwable var4) {
                  var5.addSuppressed(var4);
               }
            }

            throw var5;
         }

         if (mesh != null) {
            mesh.close();
         }
      }
   }

   private static void drawFullscreen(RenderPass pass) {
      ensureQuad();
      if (quadBuffer != null && quadVertexCount > 0) {
         pass.setVertexBuffer(0, quadBuffer.slice());
         pass.draw(quadVertexCount, 1, 0, 0);
      }
   }

   private static RenderPipeline skyCloudsPipeline(String name, String fragment) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[0])
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world/" + name))
            .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "post/kawase_common"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", fragment))
            .withBindGroupLayout(WORLD_SKY_CLOUDS_LAYOUT)
            .withColorTargetState(new ColorTargetState(Optional.empty(), SKY_CLOUDS_FORMAT, 15))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build()
      );
   }

   private static RenderPipeline skyCompositePipeline(String name, String fragment) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[0])
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/world/" + name))
            .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "post/kawase_common"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", fragment))
            .withBindGroupLayout(WORLD_SKY_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build()
      );
   }

   private static void ensureBuffers() {
      if (skyData == null) {
         skyData = MemoryUtil.memAlloc(128);
      }

      if (skyUbo == null) {
         skyUbo = RenderSystem.getDevice().createBuffer(() -> "voltage-sky-ubo", 136, 128L);
      }
   }

   private static void ensureSkyClouds(int width, int height) {
      int scaledWidth = Math.max(1, width / 4);
      int scaledHeight = Math.max(1, height / 4);
      if (skyClouds == null) {
         skyClouds = new TextureTarget("voltage-sky-clouds", scaledWidth, scaledHeight, false, SKY_CLOUDS_FORMAT);
      } else if (skyClouds.width != scaledWidth || skyClouds.height != scaledHeight) {
         skyClouds.resize(scaledWidth, scaledHeight);
      }
   }

   public static void resetError() {
      errored = false;
   }

   public static void cleanup() {
      errored = false;
      lastLoggedMode = null;
      if (quadBuffer != null) {
         quadBuffer.close();
         quadBuffer = null;
         quadVertexCount = 0;
      }

      if (skyUbo != null) {
         skyUbo.close();
         skyUbo = null;
      }

      if (skyData != null) {
         MemoryUtil.memFree(skyData);
         skyData = null;
      }

      if (skyClouds != null) {
         skyClouds.destroyBuffers();
         skyClouds = null;
      }
   }
}
