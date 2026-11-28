package dev.voltage.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class UiPipelines {
   public static final RenderPipeline ROUNDED = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_rounded")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline RECT = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_rect")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rect"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rect"))
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
         .withVertexBinding(0, UiVertexFormats.BLADE_UI)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withCull(false)
         .build()
   );
   public static final RenderPipeline TRUE_ROUND_RECT = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_true_round_rect")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rect"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/round_rect"))
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
         .withVertexBinding(0, UiVertexFormats.BLADE_UI)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withCull(false)
         .build()
   );
   public static final RenderPipeline SHADOW = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_shadow")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/shadow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/shadow"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline GLASS_SHADOW = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_glass_shadow")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rect"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rect"))
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
         .withVertexBinding(0, UiVertexFormats.BLADE_UI)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withCull(false)
         .build()
   );
   public static final RenderPipeline MSDF = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_msdf")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/msdf"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/msdf"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline TTF = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_ttf")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/ttf"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/ttf"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline BLUR = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_blur")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/blur"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/blur"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline ROUNDED_BLUR = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_rounded_blur")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_blur"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline ROUNDED_LIQUID_BLUR = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_rounded_liquid_blur")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_liquid_blur"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline WORLD_ROUNDED_BLUR = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_world_rounded_blur")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_blur"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline WORLD_ROUNDED_LIQUID_BLUR = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_world_rounded_liquid_blur")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_liquid_blur"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline BLADE_BLUR_RECT = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_blade_blur_rect")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/blade_blur_rect"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/blade_blur_rect"))
         .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
         .withVertexBinding(0, UiVertexFormats.BLADE_UI)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withCull(false)
         .build()
   );
   public static final RenderPipeline RING_ARC = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_SNIPPET})
         .withLocation("pipeline/voltage_ring_arc")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/ring_arc"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline ROUNDED_IMAGE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_rounded_image")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_image"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );
   public static final RenderPipeline ROUNDED_TEXTURE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET})
         .withLocation("pipeline/voltage_rounded_texture")
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/rounded_tex"))
         .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
         .build()
   );

   private UiPipelines() {
   }

   public static void init() {
   }
}
