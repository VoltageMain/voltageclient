package dev.voltage.render.kill;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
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
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Рендер шейдерной звезды KillEffect: билборд в view-space, вся форма и
 * распад на осколки считаются во фрагментном шейдере.
 */
public final class KillEffectRenderer {
   private static final int UNIFORM_SIZE = 64;
   private static final int VERTEX_BUFFER_SIZE = 6 * DefaultVertexFormat.POSITION_TEX.getVertexSize();
   private static final BindGroupLayout STAR_LAYOUT = BindGroupLayout.builder()
      .withUniform("KillStarUniforms", UniformType.UNIFORM_BUFFER)
      .build();
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.parse("voltage:pipeline/world/kill_star"))
         .withVertexShader(Identifier.parse("voltage:core/kill_star"))
         .withFragmentShader(Identifier.parse("voltage:core/kill_star"))
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(STAR_LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withCull(false)
         .build()
   );

   private GpuBuffer vertexBuffer;
   private GpuBuffer uniformBuffer;
   private ByteBuffer uniformData;
   private ByteBufferBuilder meshAllocator;

   public void render(
      Vec3 center,
      float size,
      float progress,
      float alpha,
      float shatter,
      float spin,
      int colorA,
      int colorB,
      float spread,
      float seed
   ) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null || size <= 0.001F || alpha <= 0.003F) {
         return;
      }

      RenderTarget target = mc.gameRenderer.mainRenderTarget();
      if (target == null || target.getColorTextureView() == null) {
         return;
      }

      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cameraPos = camera.position();
      Matrix4f view = camera.getViewRotationMatrix(new Matrix4f());
      Vector4f centerView = toViewSpace(center, cameraPos, view);

      this.ensureBuffers();
      MeshData mesh = this.buildMesh(centerView, size);
      GpuDevice device = RenderSystem.getDevice();

      try {
         device.createCommandEncoder().writeToBuffer(this.vertexBuffer.slice(), mesh.vertexBuffer());
         this.uploadUniform(colorA, colorB, progress, alpha, shatter, spin, spread, seed);

         RenderPass pass;
         if (target.getDepthTextureView() != null) {
            pass = device.createCommandEncoder()
               .createRenderPass(
                  () -> "Voltage Kill Star",
                  target.getColorTextureView(),
                  Optional.empty(),
                  target.getDepthTextureView(),
                  OptionalDouble.empty()
               );
         } else {
            pass = device.createCommandEncoder().createRenderPass(() -> "Voltage Kill Star", target.getColorTextureView(), Optional.empty());
         }

         try {
            pass.setPipeline(PIPELINE);
            pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
            pass.setUniform("KillStarUniforms", this.uniformBuffer);
            pass.setVertexBuffer(0, this.vertexBuffer.slice());
            pass.draw(6, 1, 0, 0);
         } finally {
            pass.close();
         }
      } finally {
         mesh.close();
      }
   }

   private void ensureBuffers() {
      if (this.meshAllocator == null) {
         this.meshAllocator = new ByteBufferBuilder(256);
      }

      if (this.uniformData == null) {
         this.uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);
      }

      GpuDevice device = RenderSystem.getDevice();
      if (this.vertexBuffer == null) {
         this.vertexBuffer = device.createBuffer(() -> "Voltage Kill Star Vertices", 40, VERTEX_BUFFER_SIZE);
      }

      if (this.uniformBuffer == null) {
         this.uniformBuffer = device.createBuffer(() -> "Voltage Kill Star UBO", 136, UNIFORM_SIZE);
      }
   }

   private void uploadUniform(
      int colorA, int colorB, float progress, float alpha, float shatter, float spin, float spread, float seed
   ) {
      this.uniformData.clear();
      Std140Builder builder = Std140Builder.intoBuffer(this.uniformData);
      putColor(builder, colorA);
      putColor(builder, colorB);
      builder.putVec4(progress, alpha, shatter, spin);
      builder.putVec4(seed, spread, 1.0F, 0.0F);
      this.uniformData.flip();
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.uniformBuffer.slice(), this.uniformData);
   }

   private static void putColor(Std140Builder builder, int color) {
      builder.putVec4(
         (color >> 16 & 0xFF) / 255.0F,
         (color >> 8 & 0xFF) / 255.0F,
         (color & 0xFF) / 255.0F,
         (color >>> 24 & 0xFF) / 255.0F
      );
   }

   private MeshData buildMesh(Vector4f centerView, float size) {
      float z = centerView.z;
      float s = size;
      BufferBuilder builder = new BufferBuilder(this.meshAllocator, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
      builder.addVertex(centerView.x - s, centerView.y - s, z).setUv(0.0F, 0.0F);
      builder.addVertex(centerView.x + s, centerView.y - s, z).setUv(1.0F, 0.0F);
      builder.addVertex(centerView.x + s, centerView.y + s, z).setUv(1.0F, 1.0F);
      builder.addVertex(centerView.x - s, centerView.y - s, z).setUv(0.0F, 0.0F);
      builder.addVertex(centerView.x + s, centerView.y + s, z).setUv(1.0F, 1.0F);
      builder.addVertex(centerView.x - s, centerView.y + s, z).setUv(0.0F, 1.0F);
      return builder.build();
   }

   private static Vector4f toViewSpace(Vec3 world, Vec3 cameraPos, Matrix4f view) {
      Vector4f vec = new Vector4f((float)(world.x - cameraPos.x), (float)(world.y - cameraPos.y), (float)(world.z - cameraPos.z), 1.0F);
      vec.mul(view);
      return vec;
   }

   public void close() {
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
}
