package dev.voltage.render.chroma;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.voltage.Voltage;
import dev.voltage.modules.impl.render.Chroma;
import dev.voltage.render.sky.CustomSkyRenderer;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class ChromaRenderer {
   private static final int UBO_SIZE = 112;
   private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withUniform("ChromaData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
      .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/chroma"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/chroma"))
      .withBindGroupLayout(LAYOUT)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .withDepthStencilState(Optional.empty())
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withCull(false)
      .build();
   private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
   private static final Matrix4f INV_VIEW_PROJECTION = new Matrix4f();
   private static GpuBuffer ubo;
   private static ByteBuffer data;
   private static TextureTarget output;
   private static boolean errored;

   private ChromaRenderer() {
   }

   /**
    * Пост-обработка кадра: блоки вне радиуса игрока становятся строго серыми.
    *
    * <p>Вызывается из {@code LevelRenderEvents.AFTER_OPAQUE_TERRAIN} — в этот момент в кадре
    * есть только непрозрачный terrain и небо, а сущности (игроки, мобы) рисуются позже,
    * поэтому эффект их не задевает. Небо отсекается по depth (дальняя плоскость).</p>
    *
    * <p>Матрица камеры в 26.2 — только поворот ({@code viewRotationMatrix}), поэтому
    * реконструкция даёт позицию фрагмента ОТНОСИТЕЛЬНО камеры. Позиция игрока берётся
    * в той же системе координат, поэтому смещение камеры сокращается и радиус
    * работает одинаково и от первого, и от третьего лица.</p>
    */
   public static void apply(RenderTarget main) {
      Chroma module = Chroma.get();
      if (errored || module == null || !module.isEnabled()) {
         return;
      }

      if (main == null || main.width <= 0 || main.height <= 0) {
         return;
      }

      if (main.getColorTexture() == null || main.getColorTextureView() == null
         || main.getDepthTexture() == null || main.getDepthTextureView() == null) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.gameRenderer == null || mc.player == null) {
         return;
      }

      Player player = mc.player;
      Matrix4f projection = CustomSkyRenderer.levelProjection();
      CameraRenderState cameraState = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
      if (projection == null || cameraState == null || !cameraState.initialized
         || cameraState.viewRotationMatrix == null || cameraState.pos == null) {
         return;
      }

      try {
         ensureBuffers();
         ensureTarget(main.width, main.height);
         if (ubo == null || data == null || output == null || output.getColorTexture() == null) {
            return;
         }

         VIEW_PROJECTION.set(projection).mul(cameraState.viewRotationMatrix);
         INV_VIEW_PROJECTION.set(VIEW_PROJECTION).invert();

         // Позиция игрока в системе координат камеры.
         Vec3 rel = player.position().subtract(cameraState.pos);
         boolean zZeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();

         data.clear();
         Std140Builder.intoBuffer(data)
            .putMat4f(INV_VIEW_PROJECTION)
            .putVec4((float)rel.x, (float)rel.y, (float)rel.z, module.radiusValue())
            .putVec4(module.strengthFactor(), module.softnessValue(), zZeroToOne ? 1.0F : 0.0F, 0.0F)
            .putVec4(1.0F / main.width, 1.0F / main.height, main.width, main.height);
         data.flip();

         CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
         enc.writeToBuffer(ubo.slice(), data);
         GpuSampler linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
         GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
         RenderPass pass = enc.createRenderPass(() -> "voltage-chroma", output.getColorTextureView(), Optional.empty());

         try {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("ChromaData", ubo);
            pass.bindTexture("SceneSampler", main.getColorTextureView(), linear);
            pass.bindTexture("DepthSampler", main.getDepthTextureView(), nearest);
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

         enc.copyTextureToTexture(output.getColorTexture(), main.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
      } catch (Throwable t) {
         errored = true;
         Voltage.LOGGER.error("Chroma post-process failed (disabled until restart)", t);
      }
   }

   private static void ensureBuffers() {
      if (data == null) {
         data = MemoryUtil.memAlloc(UBO_SIZE);
      }

      if (ubo == null) {
         ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-chroma-ubo", 136, (long)UBO_SIZE);
      }
   }

   private static void ensureTarget(int width, int height) {
      if (output == null) {
         output = new TextureTarget("voltage-chroma", width, height, false, GpuFormat.RGBA8_UNORM);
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
