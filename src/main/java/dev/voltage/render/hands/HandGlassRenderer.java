package dev.voltage.render.hands;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.voltage.Voltage;
import dev.voltage.gui.ClientSettings;
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

public final class HandGlassRenderer implements HandEffect {
   private static final int UBO_SIZE = 80;
   private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
      .withSampler("MaskSampler")
      .withSampler("SceneSampler")
      .withUniform("GlassData", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/hands/glass"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/hands/glass"))
         .withBindGroupLayout(LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private GpuBuffer ubo;
   private ByteBuffer data;
   private boolean errored;
   private float time;
   private float opacity = 0.75F;
   private float darkness = 0.6F;
   private float blur = 8.0F;
   private int tint = -4929281;
   private float refraction = 0.0F;
   private float sheen = 0.35F;
   private float chroma = 0.2F;
   private boolean outline = true;
   private int outlineColor = -2735873;
   private float thickness = 0.5F;
   private float glow = 0.9F;

   public void setTime(float value) {
      this.time = value;
   }

   public void setOpacity(float value) {
      this.opacity = value;
   }

   public void setDarkness(float value) {
      this.darkness = value;
   }

   public void setBlur(float value) {
      this.blur = value;
   }

   public void setTint(int value) {
      this.tint = value;
   }

   public void setRefraction(float value) {
      this.refraction = value;
   }

   public void setSheen(float value) {
      this.sheen = value;
   }

   public void setChroma(float value) {
      this.chroma = value;
   }

   public void setOutline(boolean value) {
      this.outline = value;
   }

   public void setOutlineColor(int value) {
      this.outlineColor = value;
   }

   public void setThickness(float value) {
      this.thickness = value;
   }

   public void setGlow(float value) {
      this.glow = value;
   }

   @Override
   public boolean requiresScene() {
      return true;
   }

   private void ensureBuffers() {
      if (this.data == null) {
         this.data = MemoryUtil.memAlloc(80);
      }

      if (this.ubo == null) {
         this.ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-hands-glass-ubo", 136, 80L);
      }
   }

   @Override
   public void apply(HandEffect.Context context) {
      if (!this.errored
         && context.maskTexture != null
         && context.sceneTexture != null
         && context.output != null
         && context.output.getColorTextureView() != null) {
         try {
            this.ensureBuffers();
            float tr = (this.tint >> 16 & 0xFF) / 255.0F;
            float tg = (this.tint >> 8 & 0xFF) / 255.0F;
            float tb = (this.tint & 0xFF) / 255.0F;
            float or = (this.outlineColor >> 16 & 0xFF) / 255.0F;
            float og = (this.outlineColor >> 8 & 0xFF) / 255.0F;
            float ob = (this.outlineColor & 0xFF) / 255.0F;
            this.data.clear();
            Std140Builder.intoBuffer(this.data)
               .putVec4(context.width, context.height, this.time, this.opacity)
               .putVec4(tr, tg, tb, this.refraction)
               .putVec4(this.blur, this.sheen, this.chroma, this.outline ? 1.0F : 0.0F)
               .putVec4(or, og, ob, this.thickness)
               .putVec4(ClientSettings.fpsBoost() ? 0.0F : this.glow, this.darkness, 0.0F, 0.0F);
            this.data.flip();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.writeToBuffer(this.ubo.slice(), this.data);
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            RenderPass pass = encoder.createRenderPass(() -> "voltage-hands-glass", context.output.getColorTextureView(), Optional.empty());

            try {
               pass.setPipeline(PIPELINE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("GlassData", this.ubo);
               pass.bindTexture("MaskSampler", context.maskTexture, sampler);
               pass.bindTexture("SceneSampler", context.sceneTexture, sampler);
               pass.draw(3, 1, 0, 0);
            } catch (Throwable var14) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var13) {
                     var14.addSuppressed(var13);
                  }
               }

               throw var14;
            }

            if (pass != null) {
               pass.close();
            }
         } catch (Throwable t) {
            this.errored = true;
            Voltage.LOGGER.error("Hands glass effect failed (disabled until re-enabled)", t);
         }
      }
   }

   @Override
   public void cleanup() {
      this.errored = false;
      if (this.ubo != null) {
         this.ubo.close();
         this.ubo = null;
      }

      if (this.data != null) {
         MemoryUtil.memFree(this.data);
         this.data = null;
      }
   }
}
