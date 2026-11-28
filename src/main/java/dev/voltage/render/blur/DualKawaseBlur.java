package dev.voltage.render.blur;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class DualKawaseBlur {
   private static final BindGroupLayout INPUT_LAYOUT = BindGroupLayout.builder().withSampler("InSampler").build();
   private static final int MAX_STRENGTH_KEY = 40;
   private static final RenderPipeline[] DOWN_PIPELINES = new RenderPipeline[41];
   private static final RenderPipeline[] UP_PIPELINES = new RenderPipeline[41];
   private static TextureTarget halfDown;
   private static TextureTarget quarterDown;
   private static TextureTarget eighth;
   private static TextureTarget quarterUp;
   private static TextureTarget halfUp;
   private static TextureTarget output;
   private static TextureTarget overlayOutput;
   private static TextureTarget menuOutput;
   private static boolean overlayReady;
   private static boolean overlayRequested;
   private static boolean menuReady;
   private static boolean menuRequested;
   private static int requestedMenuStrengthKey;
   private static int activeStrengthKey;
   private static boolean requested;
   private static boolean outputReady;
   private static int requestedStrengthKey;
   private static int targetsWidth = -1;
   private static int targetsHeight = -1;
   private static boolean fullscreenFailureLogged;

   private DualKawaseBlur() {
   }

   public static GpuTextureView request(float strength) {
      RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      ensureTargets(main.width, main.height);
      requested = true;
      requestedStrengthKey = Math.max(requestedStrengthKey, strengthKey(strength));
      return Objects.requireNonNull(output.getColorTextureView());
   }

   public static boolean prepare(float strength) {
      request(strength);
      if (!outputReady) {
         RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
         if (main != null && main.getColorTexture() != null && main.width > 0 && main.height > 0) {
            try {
               ensureTargets(main.width, main.height);
               int strengthKey = strengthKey(strength);
               if (strengthKey <= 0) {
                  strengthKey = 1;
               }

               process(main, output, strengthKey);
               outputReady = true;
               activeStrengthKey = strengthKey;
               requested = false;
               requestedStrengthKey = 0;
            } catch (Throwable var3) {
            }
         }
      }

      return outputReady;
   }

   public static GpuTextureView viewOnly(float strength) {
      RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      ensureTargets(main.width, main.height);
      int key = strengthKey(strength);
      if (key > activeStrengthKey) {
         activeStrengthKey = key;
      }

      return Objects.requireNonNull(output.getColorTextureView());
   }

   public static void prime(float strength) {
      prepareImmediate(strength);
   }

   public static GpuTextureView prepareImmediate(float strength) {
      GpuTextureView view = request(strength);
      if (!outputReady) {
         boolean debug = Boolean.getBoolean("voltage.openDebug");
         long begin = debug ? System.nanoTime() : 0L;
         RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
         if (main != null && main.getColorTexture() != null) {
            process(main, output, strengthKey(strength));
            outputReady = true;
            activeStrengthKey = strengthKey(strength);
            requested = false;
            requestedStrengthKey = 0;
         }

         logSlow(begin);
      }

      return view;
   }

   public static GpuTextureView requestOverlay() {
      RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      ensureTargets(main.width, main.height);
      overlayRequested = true;
      return overlayReady ? Objects.requireNonNull(overlayOutput.getColorTextureView()) : null;
   }

   public static GpuTextureView requestMenuBackdrop(float strength) {
      RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      ensureTargets(main.width, main.height);
      menuRequested = true;
      requestedMenuStrengthKey = Math.max(requestedMenuStrengthKey, strengthKey(strength));
      return Objects.requireNonNull(menuOutput.getColorTextureView());
   }

   public static void captureCompletedMenuFrame() {
      if (menuRequested) {
         menuRequested = false;
         int strengthKey = requestedMenuStrengthKey;
         requestedMenuStrengthKey = 0;

         try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            ensureTargets(main.width, main.height);
            if (main == null || main.getColorTexture() == null) {
               return;
            }

            if (strengthKey == 0) {
               RenderSystem.getDevice()
                  .createCommandEncoder()
                  .copyTextureToTexture(
                     Objects.requireNonNull(main.getColorTexture()),
                     Objects.requireNonNull(menuOutput.getColorTexture()),
                     0,
                     0,
                     0,
                     0,
                     0,
                     main.width,
                     main.height
                  );
            } else {
               process(main, menuOutput, strengthKey);
            }

            menuReady = true;
         } catch (Throwable t) {
            if (!fullscreenFailureLogged) {
               fullscreenFailureLogged = true;
               Voltage.LOGGER.error("captureCompletedMenuFrame failed (further failures suppressed)", t);
            }
         }
      }
   }

   public static void captureCompletedGuiFrame() {
      if (overlayRequested) {
         overlayRequested = false;

         try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            ensureTargets(main.width, main.height);
            if (main == null || main.getColorTexture() == null) {
               return;
            }

            process(main, overlayOutput, activeStrengthKey);
            overlayReady = true;
         } catch (Throwable t) {
            if (!fullscreenFailureLogged) {
               fullscreenFailureLogged = true;
               Voltage.LOGGER.error("captureCompletedGuiFrame failed (further failures suppressed)", t);
            }
         }
      }
   }

   public static void processIfRequested() {
      if (!requested) {
         requested = false;
      } else {
         boolean debug = Boolean.getBoolean("voltage.openDebug");
         long begin = debug ? System.nanoTime() : 0L;
         requested = false;
         int strengthKey = requestedStrengthKey;
         requestedStrengthKey = 0;

         try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            ensureTargets(main.width, main.height);
            if (strengthKey <= 0) {
               strengthKey = 1;
            }

            process(main, output, strengthKey);
            outputReady = true;
            activeStrengthKey = strengthKey;
            logSlow(begin);
         } catch (Throwable t) {
            if (!fullscreenFailureLogged) {
               fullscreenFailureLogged = true;
               Voltage.LOGGER.error("processIfRequested failed (further failures suppressed)", t);
            }
         }
      }
   }

   private static void logSlow(long beginNanos) {
      if (beginNanos > 0L) {
         long spent = System.nanoTime() - beginNanos;
         if (spent > 1000000L) {
            Voltage.LOGGER.info("[OpenDebug] kawase process took {} ms", spent / 1000000L);
         }
      }
   }

   private static void process(RenderTarget main, TextureTarget destination, int strengthKey) {
      int key = Math.max(0, Math.min(40, strengthKey));
      RenderPipeline down = DOWN_PIPELINES[key];
      if (down == null) {
         down = pipeline("dual_kawase_down", key);
         DOWN_PIPELINES[key] = down;
      }

      RenderPipeline up = UP_PIPELINES[key];
      if (up == null) {
         up = pipeline("dual_kawase_up", key);
         UP_PIPELINES[key] = up;
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      boolean halfDest = destination.width <= main.width / 2;
      if (halfDest) {
         if (key <= 12) {
            pass(encoder, down, main, destination);
         } else if (key <= 24) {
            pass(encoder, down, main, halfDown);
            pass(encoder, down, halfDown, quarterDown);
            pass(encoder, up, quarterDown, destination);
         } else {
            pass(encoder, down, main, halfDown);
            pass(encoder, down, halfDown, quarterDown);
            pass(encoder, down, quarterDown, eighth);
            pass(encoder, up, eighth, quarterUp);
            pass(encoder, up, quarterUp, destination);
         }
      } else {
         pass(encoder, down, main, halfDown);
         if (key <= 12) {
            pass(encoder, up, halfDown, destination);
         } else if (key <= 24) {
            pass(encoder, down, halfDown, quarterDown);
            pass(encoder, up, quarterDown, halfUp);
            pass(encoder, up, halfUp, destination);
         } else {
            pass(encoder, down, halfDown, quarterDown);
            pass(encoder, down, quarterDown, eighth);
            pass(encoder, up, eighth, quarterUp);
            pass(encoder, up, quarterUp, halfUp);
            pass(encoder, up, halfUp, destination);
         }
      }
   }

   public static void processSnapshot(RenderTarget source, TextureTarget destination, float strength) {
      if (source != null && destination != null && source.getColorTexture() != null && source.width > 0 && source.height > 0) {
         int strengthKey = strengthKey(strength);
         ensureTargets(source.width, source.height);
         if (strengthKey <= 0) {
            strengthKey = 1;
         }

         process(source, destination, strengthKey);
      }
   }

   public static void processFullscreen(RenderTarget target, float strength) {
      if (target != null && target.getColorTexture() != null && target.width > 0 && target.height > 0) {
         ensureTargets(target.width, target.height);
         int strengthKey = strengthKey(strength);
         if (strengthKey > 0) {
            try {
               process(target, menuOutput, strengthKey);
               RenderSystem.getDevice()
                  .createCommandEncoder()
                  .copyTextureToTexture(
                     Objects.requireNonNull(menuOutput.getColorTexture()),
                     Objects.requireNonNull(target.getColorTexture()),
                     0,
                     0,
                     0,
                     0,
                     0,
                     target.width,
                     target.height
                  );
            } catch (Throwable throwable) {
               if (!fullscreenFailureLogged) {
                  fullscreenFailureLogged = true;
                  Voltage.LOGGER.error("Fullscreen blur failed (further failures suppressed)", throwable);
               }
            }
         }
      }
   }

   private static RenderPipeline pipeline(String name, int strengthKey) {
      float offset = strengthKey * 0.0625F;
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.GLOBALS_SNIPPET})
            .withLocation(id("pipeline/" + name + "_" + strengthKey))
            .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
            .withFragmentShader(id("core/" + name))
            .withShaderDefine("BLUR_OFFSET", offset)
            .withBindGroupLayout(INPUT_LAYOUT)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build()
      );
   }

   private static int strengthKey(float strength) {
      return Float.isFinite(strength) && !(strength < 0.0F) ? Math.max(0, Math.min(40, Math.round(strength * 2.0F))) : 0;
   }

   private static void pass(CommandEncoder encoder, RenderPipeline pipeline, RenderTarget source, RenderTarget destination) {
      RenderPass pass = encoder.createRenderPass(
         () -> pipeline.getLocation().toString(), Objects.requireNonNull(destination.getColorTextureView()), Optional.empty()
      );

      try {
         pass.setPipeline(pipeline);
         RenderSystem.bindDefaultUniforms(pass);
         pass.bindTexture("InSampler", Objects.requireNonNull(source.getColorTextureView()), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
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
   }

   private static void ensureTargets(int width, int height) {
      if (width != targetsWidth || height != targetsHeight || output == null) {
         boolean resized = output == null || output.width != width || output.height != height;
         if (resized) {
            outputReady = false;
            overlayReady = false;
            menuReady = false;
            activeStrengthKey = 0;
         }

         int halfWidth = Math.max(1, width / 2);
         int halfHeight = Math.max(1, height / 2);
         int quarterWidth = Math.max(1, width / 4);
         int quarterHeight = Math.max(1, height / 4);
         int eighthWidth = Math.max(1, width / 8);
         int eighthHeight = Math.max(1, height / 8);
         halfDown = target(halfDown, "Dual Kawase Half Down", halfWidth, halfHeight);
         quarterDown = target(quarterDown, "Dual Kawase Quarter Down", quarterWidth, quarterHeight);
         eighth = target(eighth, "Dual Kawase Eighth", eighthWidth, eighthHeight);
         quarterUp = target(quarterUp, "Dual Kawase Quarter Up", quarterWidth, quarterHeight);
         halfUp = target(halfUp, "Dual Kawase Half Up", halfWidth, halfHeight);
         output = target(output, "Dual Kawase Output", width, height);
         overlayOutput = target(overlayOutput, "Dual Kawase GUI Output", width, height);
         menuOutput = target(menuOutput, "Dual Kawase Menu Output", width, height);
         targetsWidth = width;
         targetsHeight = height;
      }
   }

   private static TextureTarget target(TextureTarget current, String label, int width, int height) {
      if (current == null) {
         return new TextureTarget(label, width, height, false, GpuFormat.RGBA8_UNORM);
      }

      if (current.width != width || current.height != height) {
         current.resize(width, height);
      }

      return current;
   }

   private static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("voltage", path);
   }
}
