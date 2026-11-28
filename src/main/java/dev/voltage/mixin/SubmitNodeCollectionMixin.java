package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.render.AfterTerrainTypes;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer.Submit;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin extends Object {
   @Shadow
   @Final
   public SimpleFeatureRenderPhase outline;
   @Shadow
   @Final
   public SimpleFeatureRenderPhase translucentCustomGeometry;
   @Shadow
   @Final
   public SimpleFeatureRenderPhase solid;
   @Shadow
   @Final
   public SimpleFeatureRenderPhase afterTerrain;
   @Shadow
   @Final
   public SimpleFeatureRenderPhase alwaysOnTop;

   @Inject(method = "submitCustomGeometry", at = @At("HEAD"), cancellable = true)
   private void voltage$onSubmitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer customGeometryRenderer, CallbackInfo ci) {
      ci.cancel();
      Submit submit = new Submit(poseStack.last().copy(), renderType, customGeometryRenderer);
      if (renderType.isOutline()) {
         this.outline.submit(submit);
      } else if (AfterTerrainTypes.isAlwaysOnTop(renderType)) {
         this.alwaysOnTop.submit(submit);
      } else if (AfterTerrainTypes.contains(renderType)) {
         this.afterTerrain.submit(submit);
      } else if (renderType.hasBlending()) {
         this.translucentCustomGeometry.submit(submit);
      } else {
         this.solid.submit(submit);
      }
   }
}
