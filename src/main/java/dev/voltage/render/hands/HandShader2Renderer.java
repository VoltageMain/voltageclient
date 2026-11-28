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
import java.nio.ByteBuffer;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

public final class HandShader2Renderer implements HandEffect {
   private static final int UBO_SIZE = 64;
   private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
      .withSampler("InSampler")
      .withUniform("Shader2Data", UniformType.UNIFORM_BUFFER)
      .build();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/hands/shader2"))
         .withVertexShader("core/screenquad")
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/hands/shader2"))
         .withBindGroupLayout(LAYOUT)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(Optional.empty())
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private GpuBuffer ubo;
   private ByteBuffer data;
   private boolean errored;
   private int color1 = -34280;
   private int color2 = -5261;
   private float time;
   private float speed = 0.5F;
   private boolean fill = true;
   private float distortion = 1.0F;

   public void setColor1(int v) {
      this.color1 = v;
   }

   public void setColor2(int v) {
      this.color2 = v;
   }

   public void setTime(float v) {
      this.time = v;
   }

   public void setSpeed(float v) {
      this.speed = v;
   }

   public void setFill(boolean v) {
      this.fill = v;
   }

   public void setDistortion(float v) {
      this.distortion = v;
   }

   private void ensureBuffers() {
      if (this.data == null) {
         this.data = MemoryUtil.memAlloc(64);
      }

      if (this.ubo == null) {
         this.ubo = RenderSystem.getDevice().createBuffer(() -> "voltage-hands-shader2-ubo", 136, 64L);
      }
   }

   private void writeData(int w, int h) {
      this.data.clear();
      float r1 = (this.color1 >> 16 & 0xFF) / 255.0F;
      float g1 = (this.color1 >> 8 & 0xFF) / 255.0F;
      float b1 = (this.color1 & 0xFF) / 255.0F;
      float a1 = (this.color1 >>> 24 & 0xFF) / 255.0F;
      if (a1 <= 0.001F) {
         a1 = 1.0F;
      }

      float r2 = (this.color2 >> 16 & 0xFF) / 255.0F;
      float g2 = (this.color2 >> 8 & 0xFF) / 255.0F;
      float b2 = (this.color2 & 0xFF) / 255.0F;
      float a2 = (this.color2 >>> 24 & 0xFF) / 255.0F;
      if (a2 <= 0.001F) {
         a2 = 1.0F;
      }

      Std140Builder.intoBuffer(this.data)
         .putVec4(w, h, 0.0F, 0.0F)
         .putVec4(r1, g1, b1, a1)
         .putVec4(r2, g2, b2, a2)
         .putVec4(this.time, Math.max(this.speed, 0.02F), this.fill ? 1.0F : 0.0F, this.distortion);
      this.data.flip();
   }

   @Override
   public void apply(HandEffect.Context context) {
      if (!this.errored) {
         this.ensureBuffers();
         if (this.ubo != null && this.data != null) {
            if (context.output != null && context.output.getColorTextureView() != null) {
               if (context.maskTexture != null) {
                  try {
                     this.writeData(context.width, context.height);
                     CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
                     enc.writeToBuffer(this.ubo.slice(), this.data);
                     GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                     RenderPass pass = enc.createRenderPass(() -> "voltage-hands-shader2", context.output.getColorTextureView(), Optional.empty());

                     try {
                        pass.setPipeline(PIPELINE);
                        RenderSystem.bindDefaultUniforms(pass);
                        pass.setUniform("Shader2Data", this.ubo);
                        pass.bindTexture("InSampler", context.maskTexture, sampler);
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
                     this.errored = true;
                     Voltage.LOGGER.error("Hands shader2 effect failed (disabled until re-enabled)", t);
                  }
               }
            }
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
