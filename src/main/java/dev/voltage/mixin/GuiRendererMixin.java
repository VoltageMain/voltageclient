package dev.voltage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import dev.voltage.debug.OpenFrameDebugger;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.render.GuiBackdrop;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.UiPipelines;
import dev.voltage.render.blur.DualKawaseBlur;
import dev.voltage.render.state.BlurElement;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState.TraverseRange;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin extends Object {
   @Shadow
   @Final
   private List<?> draws;
   @Unique
   private final IntList voltage$glassSplits = new IntArrayList();
   @Unique
   private boolean voltage$inGlassRun;
   @Unique
   private boolean voltage$runHasLiveGlass;
   @Unique
   private int voltage$candidateSplit = -1;
   @Unique
   private WindowRenderState voltage$window;

   @Unique
   private WindowRenderState voltage$window() {
      WindowRenderState cached = this.voltage$window;
      return cached != null ? cached : Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void voltage$cacheWindowState(CallbackInfo ci) {
      this.voltage$window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
   }

   @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;prepare()V", shift = Shift.BEFORE))
   private void voltage$captureMenuBackdropNow(CallbackInfo ci) {
      DualKawaseBlur.processIfRequested();
      DualKawaseBlur.captureCompletedMenuFrame();
   }

   @Inject(method = "prepare", at = @At("HEAD"))
   private void voltage$clearStaleGlassSplits(CallbackInfo ci) {
      this.voltage$glassSplits.clear();
   }

   @Inject(method = "addElementsToMeshes", at = @At("HEAD"))
   private void voltage$resetGlassRunTracking(TraverseRange range, CallbackInfo ci) {
      this.voltage$inGlassRun = false;
      this.voltage$runHasLiveGlass = false;
      this.voltage$candidateSplit = -1;
   }

   @Inject(method = "addElementToMesh", at = @At("HEAD"), cancellable = true)
   private void voltage$markGlassRuns(GuiElementRenderState element, CallbackInfo ci) {
      ScreenRectangle scissor = element.scissorArea();
      if (scissor != null) {
         WindowRenderState window = this.voltage$window();
         int scale = Math.max(1, window.guiScale);
         long left = (long)scissor.left() * scale;
         long top = (long)scissor.top() * scale;
         long right = (long)scissor.right() * scale;
         long bottom = (long)scissor.bottom() * scale;
         if (right <= 0L || bottom <= 0L || left >= window.width || top >= window.height) {
            ci.cancel();
            return;
         }
      }

      boolean live = voltage$isLiveGlass(element);
      boolean shadowish = element.pipeline() == UiPipelines.GLASS_SHADOW;
      boolean glass = live || shadowish;
      if (glass) {
         if (!this.voltage$inGlassRun) {
            this.voltage$candidateSplit = this.draws.size();
            this.voltage$runHasLiveGlass = false;
         }

         if (live && this.voltage$candidateSplit >= 0) {
            this.voltage$glassSplits.add(this.voltage$candidateSplit);
            this.voltage$candidateSplit = -1;
            this.voltage$runHasLiveGlass = true;
         }

         this.voltage$inGlassRun = true;
      } else {
         this.voltage$inGlassRun = false;
         this.voltage$candidateSplit = -1;
      }
   }

   @Unique
   private static boolean voltage$isLiveGlass(GuiElementRenderState element) {
      if (GuiBackdrop.isUnavailable()) {
         return false;
      } else {
         RenderPipeline pipeline = element.pipeline();
         if (pipeline == UiPipelines.BLADE_BLUR_RECT) {
            return true;
         } else {
            return element instanceof BlurElement blur && blur.liveCapture()
               ? pipeline == UiPipelines.ROUNDED_BLUR || pipeline == UiPipelines.ROUNDED_LIQUID_BLUR
               : false;
         }
      }
   }

   @WrapOperation(
      method = "draw",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;executeDrawRange(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/pipeline/RenderTarget;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;II)V"
      )
   )
   private void voltage$captureBeforeGlass(
      GuiRenderer instance, Supplier<String> label, RenderTarget target, GpuBufferSlice transforms, int start, int end, Operation<Void> original
   ) {
      if (!GuiBackdrop.isUnavailable() && !this.voltage$glassSplits.isEmpty()) {
         int cursor = start;

         for (int i = 0; i < this.voltage$glassSplits.size(); i++) {
            int split = this.voltage$glassSplits.getInt(i);
            if (split > cursor && split < end) {
               original.call(new Object[]{instance, label, target, transforms, cursor, split});
               GuiBackdrop.captureNow(target);
               cursor = split;
            }
         }

         if (cursor < end) {
            original.call(new Object[]{instance, label, target, transforms, cursor, end});
         }
      } else {
         original.call(new Object[]{instance, label, target, transforms, start, end});
      }
   }

   @Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true)
   private void voltage$clampScissor(ScreenRectangle rectangle, RenderPass renderPass, CallbackInfo ci) {
      WindowRenderState window = this.voltage$window();
      int framebufferWidth = Math.max(1, window.width);
      int framebufferHeight = Math.max(1, window.height);
      int guiScale = Math.max(1, window.guiScale);
      long rawLeft = (long)rectangle.left() * guiScale;
      long rawTop = (long)rectangle.top() * guiScale;
      long rawRight = (long)rectangle.right() * guiScale;
      long rawBottom = (long)rectangle.bottom() * guiScale;
      int left = (int)Math.max(0L, Math.min(rawLeft, framebufferWidth));
      int top = (int)Math.max(0L, Math.min(rawTop, framebufferHeight));
      int right = (int)Math.max(0L, Math.min(rawRight, framebufferWidth));
      int bottom = (int)Math.max(0L, Math.min(rawBottom, framebufferHeight));
      if (right > left && bottom > top) {
         renderPass.enableScissor(left, framebufferHeight - bottom, right - left, bottom - top);
      } else {
         renderPass.enableScissor(0, 0, 1, 1);
      }

      ci.cancel();
   }

   @Inject(method = "render", at = @At("TAIL"))
   private void voltage$capturePopupBackdrop(CallbackInfo ci) {
      Renderer2D.endFrameGlassTracking();
      OpenFrameDebugger.endFrame();
      GuiBackdrop.resetFrame();
      if (Minecraft.getInstance().gui.screen() instanceof ClickGuiScreen && !ClickGuiScreen.isOverlayBackdropFrozen()) {
         DualKawaseBlur.captureCompletedGuiFrame();
      }
   }
}
