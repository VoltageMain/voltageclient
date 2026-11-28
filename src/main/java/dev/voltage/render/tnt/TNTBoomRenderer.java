package dev.voltage.render.tnt;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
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
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

public final class TNTBoomRenderer {
   private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4().get();
   private static final BindGroupLayout DISTORTION_LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneSampler")
      .withUniform("TNTBoomUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline DISTORTION_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.parse("voltage:pipeline/world/tnt_boom_distortion"))
         .withVertexShader(Identifier.parse("voltage:core/tnt_boom"))
         .withFragmentShader(Identifier.parse("voltage:core/tnt_boom_distortion"))
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(DISTORTION_LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build()
   );
   private static final int VERTEX_BUFFER_SIZE = 6 * DefaultVertexFormat.POSITION_TEX.getVertexSize();
   private TextureTarget sceneTarget;
   private GpuBuffer vertexBuffer;
   private GpuBuffer uniformBuffer;
   private ByteBufferBuilder meshAllocator;

   public boolean beginDistortionFrame() {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget target = mc.gameRenderer.mainRenderTarget();
      if (target != null && target.getColorTexture() != null && target.width >= 2 && target.height >= 2) {
         if (this.sceneTarget == null) {
            this.sceneTarget = new TextureTarget("Voltage TNT shockwave scene", target.width, target.height, false, GpuFormat.RGBA8_UNORM);
         } else if (this.sceneTarget.width != target.width || this.sceneTarget.height != target.height) {
            this.sceneTarget.resize(target.width, target.height);
         }

         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(target.getColorTexture(), this.sceneTarget.getColorTexture(), 0, 0, 0, 0, 0, target.width, target.height);
         return true;
      } else {
         return false;
      }
   }

   public void cleanup() {
      if (this.sceneTarget != null) {
         this.sceneTarget.destroyBuffers();
         this.sceneTarget = null;
      }

      if (this.vertexBuffer != null) {
         this.vertexBuffer.close();
         this.vertexBuffer = null;
      }

      if (this.uniformBuffer != null) {
         this.uniformBuffer.close();
         this.uniformBuffer = null;
      }

      if (this.meshAllocator != null) {
         this.meshAllocator.close();
         this.meshAllocator = null;
      }
   }

   private void ensureBuffers() {
      if (this.meshAllocator == null) {
         this.meshAllocator = new ByteBufferBuilder(256);
      }

      GpuDevice device = RenderSystem.getDevice();
      if (this.vertexBuffer == null) {
         this.vertexBuffer = device.createBuffer(() -> "Voltage TNT Shockwave Vertices", 40, VERTEX_BUFFER_SIZE);
      }

      if (this.uniformBuffer == null) {
         this.uniformBuffer = device.createBuffer(() -> "Voltage TNT Shockwave UBO", 136, UNIFORM_SIZE);
      }
   }

   public void renderShockwave(
      Vec3 center,
      float currentRadius,
      float maxRadius,
      float progress,
      float alpha,
      float time,
      int color,
      float strength,
      float thickness,
      float shapeMode,
      boolean chroma
   ) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null && !(currentRadius <= 0.01F) && !(alpha <= 0.003F)) {
         RenderTarget target = mc.gameRenderer.mainRenderTarget();
         GpuTextureView colorView = target != null ? target.getColorTextureView() : null;
         if (colorView != null && this.sceneTarget != null && this.sceneTarget.getColorTextureView() != null) {
            Camera camera = mc.gameRenderer.mainCamera();
            Vec3 cameraPos = camera.position();
            Matrix4f viewMatrix = camera.getViewRotationMatrix(new Matrix4f());
            Vector4f centerView = toViewSpace(center, cameraPos, viewMatrix);
            Vector3f viewUp = new Vector3f(0.0F, 1.0F, 0.0F);
            viewMatrix.transformDirection(viewUp);
            this.ensureBuffers();
            MeshData meshData = this.buildMesh(mc, center, currentRadius, centerView);
            GpuDevice device = RenderSystem.getDevice();

            try {
               device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(), meshData.vertexBuffer());
               this.uploadUniform(
                  color, time, progress, currentRadius, alpha, strength, thickness, shapeMode, chroma, target.width, target.height, centerView, viewUp
               );
               GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
               GpuTextureView depthView = target.getDepthTextureView();
               RenderPass pass = depthView != null
                  ? device.createCommandEncoder()
                     .createRenderPass(() -> "TNT Shockwave Distortion Pass", colorView, Optional.empty(), depthView, OptionalDouble.empty())
                  : device.createCommandEncoder().createRenderPass(() -> "TNT Shockwave Distortion Pass", colorView, Optional.empty());

               try {
                  pass.setPipeline(DISTORTION_PIPELINE);
                  pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                  pass.setUniform("TNTBoomUniforms", this.uniformBuffer);
                  pass.bindTexture("SceneSampler", this.sceneTarget.getColorTextureView(), sampler);
                  pass.setVertexBuffer(0, this.vertexBuffer.slice());
                  pass.draw(6, 1, 0, 0);
               } finally {
                  pass.close();
               }
            } finally {
               meshData.close();
            }
         }
      }
   }

   private MeshData buildMesh(Minecraft mc, Vec3 center, float radius, Vector4f centerView) {
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cameraPos = camera.position();
      float distToCenter = (float)center.distanceTo(cameraPos);
      boolean camNearOrInside = distToCenter < radius * 1.8F;
      BufferBuilder builder = new BufferBuilder(this.meshAllocator, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
      if (camNearOrInside) {
         float zNear = -0.12F;
         float extent = 3.0F;
         this.addVertex(builder, new Vector4f(-extent, -extent, zNear, 1.0F), 0.0F, 0.0F);
         this.addVertex(builder, new Vector4f(extent, -extent, zNear, 1.0F), 1.0F, 0.0F);
         this.addVertex(builder, new Vector4f(extent, extent, zNear, 1.0F), 1.0F, 1.0F);
         this.addVertex(builder, new Vector4f(-extent, -extent, zNear, 1.0F), 0.0F, 0.0F);
         this.addVertex(builder, new Vector4f(extent, extent, zNear, 1.0F), 1.0F, 1.0F);
         this.addVertex(builder, new Vector4f(-extent, extent, zNear, 1.0F), 0.0F, 1.0F);
      } else {
         float halfSize = radius * 1.4F;
         float cx = centerView.x;
         float cy = centerView.y;
         float cz = centerView.z;
         float quadZ = cz > -radius ? cz : cz + radius * 0.5F;
         Vector4f p1 = new Vector4f(cx + halfSize, cy + halfSize, quadZ, 1.0F);
         Vector4f p2 = new Vector4f(cx + halfSize, cy - halfSize, quadZ, 1.0F);
         Vector4f p3 = new Vector4f(cx - halfSize, cy - halfSize, quadZ, 1.0F);
         Vector4f p4 = new Vector4f(cx - halfSize, cy + halfSize, quadZ, 1.0F);
         this.addVertex(builder, p1, 1.0F, 1.0F);
         this.addVertex(builder, p2, 1.0F, 0.0F);
         this.addVertex(builder, p3, 0.0F, 0.0F);
         this.addVertex(builder, p1, 1.0F, 1.0F);
         this.addVertex(builder, p3, 0.0F, 0.0F);
         this.addVertex(builder, p4, 0.0F, 1.0F);
      }

      return builder.buildOrThrow();
   }

   private static Vector4f toViewSpace(Vec3 point, Vec3 cameraPos, Matrix4f pose) {
      return new Vector4f((float)(point.x - cameraPos.x), (float)(point.y - cameraPos.y), (float)(point.z - cameraPos.z), 1.0F).mul(pose);
   }

   private void addVertex(BufferBuilder builder, Vector4f point, float u, float v) {
      builder.addVertex(point.x, point.y, point.z).setUv(u, v);
   }

   private void uploadUniform(
      int color,
      float time,
      float progress,
      float currentRadius,
      float alpha,
      float strength,
      float thickness,
      float shapeMode,
      boolean chroma,
      int width,
      int height,
      Vector4f centerView,
      Vector3f viewUp
   ) {
      GpuDevice device = RenderSystem.getDevice();
      MemoryStack stack = MemoryStack.stackPush();

      try {
         ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
            .putVec4((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F)
            .putVec4(time, progress, currentRadius, alpha)
            .putVec4(width, height, strength, chroma ? 1.0F : 0.0F)
            .putVec4(centerView.x, centerView.y, centerView.z, shapeMode)
            .putVec4(viewUp.x, viewUp.y, viewUp.z, thickness)
            .get();
         device.createCommandEncoder().writeToBuffer(this.uniformBuffer.slice(), data);
      } catch (Throwable var19) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var18) {
               var19.addSuppressed(var18);
            }
         }

         throw var19;
      }

      if (stack != null) {
         stack.close();
      }
   }
}
