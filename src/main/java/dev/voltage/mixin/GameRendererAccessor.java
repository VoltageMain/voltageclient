package dev.voltage.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
   @Accessor("featureRenderDispatcher")
   FeatureRenderDispatcher voltage$getFeatureRenderDispatcher();

   @Accessor("guiRenderer")
   GuiRenderer voltage$getGuiRenderer();

   @Accessor("useUiLightmap")
   boolean voltage$getUseUiLightmap();

   @Accessor("useUiLightmap")
   void voltage$setUseUiLightmap(boolean var1);
}
