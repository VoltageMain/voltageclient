package dev.voltage.render.hands;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTextureView;

public interface HandEffect {
   void apply(HandEffect.Context var1);

   default boolean requiresScene() {
      return false;
   }

   default void cleanup() {
   }

   final class Context {
      public GpuTextureView maskTexture;
      public GpuTextureView sceneTexture;
      public RenderTarget sceneTarget;
      public RenderTarget output;
      public int width;
      public int height;
   }
}
