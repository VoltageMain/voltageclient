package dev.voltage.render.jump;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import dev.voltage.render.sky.CustomSkyRenderer;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class JumpCircleRenderer {
   public static final int MAX_SHOCKWAVES = 12;
   private static final int SHOCKWAVE_UBO_SIZE = 112;
   private static final BindGroupLayout SHOCKWAVE_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneColorSampler")
      .withSampler("SceneDepthSampler")
      .withUniform("JumpShockwaveUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline SHOCKWAVE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/jump_shockwave"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/jump_shockwave"))
         .withBindGroupLayout(SHOCKWAVE_LAYOUT)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private static final float QUAD_SCALE = 1.35F;
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final BindGroupLayout PROJECTION_LAYOUT = BindGroupLayout.builder().withUniform("Projection", UniformType.UNIFORM_BUFFER).build();
   private static final BindGroupLayout FREQUENCY_LAYOUT = BindGroupLayout.builder()
      .withSampler("iChannel0")
      .withUniform("JumpCircleUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final BindGroupLayout FIRE_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneSampler")
      .withUniform("JumpCircleUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.parse("voltage:pipeline/world/jump_circle"))
         .withVertexShader(Identifier.parse("voltage:core/jump_circle"))
         .withFragmentShader(Identifier.parse("voltage:core/jump_circle"))
         .withBindGroupLayout(PROJECTION_LAYOUT)
         .withBindGroupLayout(FREQUENCY_LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build()
   );
   private static final RenderPipeline FIRE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.parse("voltage:pipeline/world/jump_circle_fire"))
         .withVertexShader(Identifier.parse("voltage:core/jump_circle"))
         .withFragmentShader(Identifier.parse("voltage:core/jump_circle_fire"))
         .withBindGroupLayout(PROJECTION_LAYOUT)
         .withBindGroupLayout(FIRE_LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build()
   );
   private static final int VERTEX_BUFFER_SIZE = 6 * DefaultVertexFormat.POSITION_TEX.getVertexSize();
   private static final int MESH_UBO_SIZE = 64;
   private TextureTarget targetA;
   private TextureTarget targetB;
   private final GpuBuffer[] shockwaveUbos = new GpuBuffer[12];
   private ByteBuffer shockwaveData;
   private TextureTarget fireSceneTarget;
   private GpuBuffer vertexBuffer;
   private GpuBuffer uniformBuffer;
   private ByteBuffer uniformData;
   private ByteBufferBuilder meshAllocator;

   public void renderShockwaves(List<JumpCircleRenderer.ShockwaveRenderData> circles) {
      if (circles != null && !circles.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.gameRenderer != null) {
            RenderTarget main = mc.gameRenderer.mainRenderTarget();
            if (main != null
               && main.getColorTexture() != null
               && main.getColorTextureView() != null
               && main.getDepthTexture() != null
               && main.getDepthTextureView() != null) {
               int width = main.width;
               int height = main.height;
               if (width > 0 && height > 0) {
                  Matrix4f projection = CustomSkyRenderer.levelProjection();
                  CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
                  if (projection != null && cameraState != null && cameraState.initialized && cameraState.viewRotationMatrix != null) {
                     Matrix4f invViewProj = new Matrix4f(projection).mul(cameraState.viewRotationMatrix).invert();
                     boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
                     int count = Math.min(circles.size(), 12);
                     this.ensureShockwaveTargets(width, height);
                     this.ensureShockwaveBuffers();
                     TextureTarget[] targets = new TextureTarget[]{this.targetA, this.targetB};
                     GpuTextureView currentSource = main.getColorTextureView();
                     TextureTarget currentDest = null;
                     int targetIdx = 0;
                     CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
                     GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                     GpuSampler pointSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

                     for (int i = 0; i < count; i++) {
                        JumpCircleRenderer.ShockwaveRenderData c = circles.get(i);
                        currentDest = targets[targetIdx];
                        this.shockwaveData.clear();
                        Std140Builder.intoBuffer(this.shockwaveData)
                           .putMat4f(invViewProj)
                           .putVec4(c.cx, c.cy, c.cz, zZeroToOne ? 1.0F : 0.0F)
                           .putVec4(c.r, c.g, c.b, c.a)
                           .putVec4(c.worldRadius, c.thickness, c.strength, 0.0F);
                        this.shockwaveData.flip();
                        GpuBuffer ubo = this.shockwaveUbos[i];
                        encoder.writeToBuffer(ubo.slice(), this.shockwaveData);
                        RenderPass pass = encoder.createRenderPass(() -> "voltage-jump-shockwave", currentDest.getColorTextureView(), Optional.empty());

                        try {
                           pass.setPipeline(SHOCKWAVE_PIPELINE);
                           RenderSystem.bindDefaultUniforms(pass);
                           pass.setUniform("JumpShockwaveUniforms", ubo);
                           pass.bindTexture("SceneColorSampler", currentSource, linearSampler);
                           pass.bindTexture("SceneDepthSampler", main.getDepthTextureView(), pointSampler);
                           pass.draw(3, 1, 0, 0);
                        } catch (Throwable var25) {
                           if (pass != null) {
                              try {
                                 pass.close();
                              } catch (Throwable var24) {
                                 var25.addSuppressed(var24);
                              }
                           }

                           throw var25;
                        }

                        if (pass != null) {
                           pass.close();
                        }

                        currentSource = currentDest.getColorTextureView();
                        targetIdx ^= 1;
                     }

                     if (currentDest != null) {
                        encoder.copyTextureToTexture(currentDest.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, width, height);
                     }
                  }
               }
            }
         }
      }
   }

   private void ensureShockwaveTargets(int width, int height) {
      if (this.targetA == null) {
         this.targetA = new TextureTarget("Voltage Jump Shockwave A", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (this.targetA.width != width || this.targetA.height != height) {
         this.targetA.resize(width, height);
      }

      if (this.targetB == null) {
         this.targetB = new TextureTarget("Voltage Jump Shockwave B", width, height, false, GpuFormat.RGBA8_UNORM);
      } else if (this.targetB.width != width || this.targetB.height != height) {
         this.targetB.resize(width, height);
      }
   }

   private void ensureShockwaveBuffers() {
      if (this.shockwaveData == null) {
         this.shockwaveData = MemoryUtil.memAlloc(112);
      }

      GpuDevice device = RenderSystem.getDevice();

      for (int i = 0; i < 12; i++) {
         if (this.shockwaveUbos[i] == null) {
            int idx = i;
            this.shockwaveUbos[i] = device.createBuffer(() -> "Voltage Jump Shockwave UBO " + idx, 136, 112L);
         }
      }
   }

   public boolean beginFireFrame() {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget target = mc.gameRenderer.mainRenderTarget();
      if (target != null && target.getColorTexture() != null && target.width >= 2 && target.height >= 2) {
         if (this.fireSceneTarget == null) {
            this.fireSceneTarget = new TextureTarget("Voltage jump-circle fire scene", target.width, target.height, false, GpuFormat.RGBA8_UNORM);
         } else if (this.fireSceneTarget.width != target.width || this.fireSceneTarget.height != target.height) {
            this.fireSceneTarget.resize(target.width, target.height);
         }

         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(target.getColorTexture(), this.fireSceneTarget.getColorTexture(), 0, 0, 0, 0, 0, target.width, target.height);
         return true;
      } else {
         return false;
      }
   }

   public void renderMeshPass(Vec3 center, float radius, float alpha, float time, int colorA, int colorB, boolean isFire) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null && !(radius <= 0.01F) && !(alpha <= 0.003F)) {
         RenderTarget target = mc.gameRenderer.mainRenderTarget();
         GpuTextureView colorView = target != null ? target.getColorTextureView() : null;
         if (colorView != null) {
            if (!isFire || this.fireSceneTarget != null && this.fireSceneTarget.getColorTextureView() != null || this.beginFireFrame()) {
               GpuTextureView frequencyView = null;
               if (!isFire) {
                  AbstractTexture frequencyTexture = mc.getTextureManager().getTexture(Identifier.parse("voltage:textures/shader/jump_frequency.png"));
                  frequencyView = frequencyTexture != null ? frequencyTexture.getTextureView() : null;
                  if (frequencyView == null) {
                     return;
                  }
               }

               this.ensureMeshBuffers();
               GpuDevice device = RenderSystem.getDevice();
               MeshData meshData = this.buildMesh(mc, center, isFire ? radius * 1.35F : radius);

               try {
                  device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(), meshData.vertexBuffer());
                  this.uploadMeshUniform(colorA, colorB, time, alpha, isFire ? 0.7407407F : 1.0F);
                  GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                  GpuTextureView depthView = target.getDepthTextureView();
                  if (depthView != null) {
                     RenderPass pass = device.createCommandEncoder()
                        .createRenderPass(() -> "Voltage Jump Circle Mesh Pass", colorView, Optional.empty(), depthView, OptionalDouble.empty());

                     try {
                        pass.setPipeline(isFire ? FIRE_PIPELINE : PIPELINE);
                        pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                        pass.setUniform("JumpCircleUniforms", this.uniformBuffer);
                        if (isFire) {
                           pass.bindTexture("SceneSampler", this.fireSceneTarget.getColorTextureView(), sampler);
                        } else {
                           pass.bindTexture("iChannel0", frequencyView, sampler);
                        }

                        pass.setVertexBuffer(0, this.vertexBuffer.slice());
                        pass.draw(6, 1, 0, 0);
                        return;
                     } finally {
                        pass.close();
                     }
                  }
               } finally {
                  meshData.close();
               }
            }
         }
      }
   }

   private void ensureMeshBuffers() {
      if (this.meshAllocator == null) {
         this.meshAllocator = new ByteBufferBuilder(256);
      }

      if (this.uniformData == null) {
         this.uniformData = MemoryUtil.memAlloc(64);
      }

      GpuDevice device = RenderSystem.getDevice();
      if (this.vertexBuffer == null) {
         this.vertexBuffer = device.createBuffer(() -> "Voltage Jump Circle Vertices", 40, VERTEX_BUFFER_SIZE);
      }

      if (this.uniformBuffer == null) {
         this.uniformBuffer = device.createBuffer(() -> "Voltage Jump Circle Uniforms", 136, 64L);
      }
   }

   private void uploadMeshUniform(int colorA, int colorB, float time, float alpha, float ringLocal) {
      this.uniformData.clear();
      Std140Builder builder = Std140Builder.intoBuffer(this.uniformData);
      float a1 = (colorA >> 24 & 0xFF) / 255.0F;
      float r1 = (colorA >> 16 & 0xFF) / 255.0F;
      float g1 = (colorA >> 8 & 0xFF) / 255.0F;
      float b1 = (colorA & 0xFF) / 255.0F;
      builder.putVec4(r1, g1, b1, a1);
      float a2 = (colorB >> 24 & 0xFF) / 255.0F;
      float r2 = (colorB >> 16 & 0xFF) / 255.0F;
      float g2 = (colorB >> 8 & 0xFF) / 255.0F;
      float b2 = (colorB & 0xFF) / 255.0F;
      builder.putVec4(r2, g2, b2, a2);
      builder.putVec4(time, 1.0F, 0.0F, alpha);
      builder.putVec4(0.0F, 0.0F, 1.0F, ringLocal);
      this.uniformData.flip();
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
   }

   private MeshData buildMesh(Minecraft mc, Vec3 center, float radius) {
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cameraPos = camera.position();
      Matrix4f pose = camera.getViewRotationMatrix(new Matrix4f());
      Vec3 xAxis = new Vec3(radius, 0.0, 0.0);
      Vec3 zAxis = new Vec3(0.0, 0.0, radius);
      Vec3 lifted = center.add(0.0, 0.04, 0.0);
      Vector4f p1 = toViewSpace(lifted.add(xAxis).add(zAxis), cameraPos, pose);
      Vector4f p2 = toViewSpace(lifted.add(xAxis).subtract(zAxis), cameraPos, pose);
      Vector4f p3 = toViewSpace(lifted.subtract(xAxis).subtract(zAxis), cameraPos, pose);
      Vector4f p4 = toViewSpace(lifted.subtract(xAxis).add(zAxis), cameraPos, pose);
      BufferBuilder builder = new BufferBuilder(this.meshAllocator, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
      builder.addVertex(p1.x, p1.y, p1.z).setUv(1.0F, 1.0F);
      builder.addVertex(p2.x, p2.y, p2.z).setUv(1.0F, 0.0F);
      builder.addVertex(p3.x, p3.y, p3.z).setUv(0.0F, 0.0F);
      builder.addVertex(p1.x, p1.y, p1.z).setUv(1.0F, 1.0F);
      builder.addVertex(p3.x, p3.y, p3.z).setUv(0.0F, 0.0F);
      builder.addVertex(p4.x, p4.y, p4.z).setUv(0.0F, 1.0F);
      return builder.build();
   }

   private static Vector4f toViewSpace(Vec3 worldPos, Vec3 camPos, Matrix4f pose) {
      Vector4f vec = new Vector4f((float)(worldPos.x - camPos.x), (float)(worldPos.y - camPos.y), (float)(worldPos.z - camPos.z), 1.0F);
      vec.mul(pose);
      return vec;
   }

   public void cleanup() {
      if (this.targetA != null) {
         this.targetA.destroyBuffers();
         this.targetA = null;
      }

      if (this.targetB != null) {
         this.targetB.destroyBuffers();
         this.targetB = null;
      }

      for (int i = 0; i < 12; i++) {
         if (this.shockwaveUbos[i] != null) {
            this.shockwaveUbos[i].close();
            this.shockwaveUbos[i] = null;
         }
      }

      if (this.shockwaveData != null) {
         MemoryUtil.memFree(this.shockwaveData);
         this.shockwaveData = null;
      }

      if (this.fireSceneTarget != null) {
         this.fireSceneTarget.destroyBuffers();
         this.fireSceneTarget = null;
      }

      if (this.vertexBuffer != null) {
         this.vertexBuffer.close();
         this.vertexBuffer = null;
      }

      if (this.uniformBuffer != null) {
         this.uniformBuffer.close();
         this.uniformBuffer = null;
      }

      if (this.uniformData != null) {
         MemoryUtil.memFree(this.uniformData);
         this.uniformData = null;
      }

      if (this.meshAllocator != null) {
         this.meshAllocator.close();
         this.meshAllocator = null;
      }
   }

   public record ShockwaveRenderData(
      float cx,
      float cy,
      float cz,
      float worldRadius,
      float thickness,
      float r,
      float g,
      float b,
      float a,
      float strength
   ) {
      public ShockwaveRenderData {
      }
   }
}
