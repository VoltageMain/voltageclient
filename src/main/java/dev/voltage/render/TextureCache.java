package dev.voltage.render;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.view.ViewBox;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.Voltage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.DynamicTexture;

public final class TextureCache {
   private static final Map<String, TextureCache.TextureHandle> TEXTURES = new HashMap<>();

   private TextureCache() {
   }

   public static TextureCache.TextureHandle get(String assetPath) {
      TextureCache.TextureHandle cached = TEXTURES.get(assetPath);
      if (cached != null) {
         return cached;
      }

      TextureCache.TextureHandle handle;
      try {
         handle = load(assetPath);
      } catch (RuntimeException exception) {
         handle = white();
         if (handle == null) {
            throw exception;
         }
      }

      TEXTURES.put(assetPath, handle);
      return handle;
   }

   public static TextureCache.TextureHandle white() {
      TextureCache.TextureHandle cached = TEXTURES.get("__internal_white__");
      if (cached != null) {
         return cached;
      }

      try {
         NativeImage image = new NativeImage(Format.RGBA, 16, 16, false);
         image.fillRect(0, 0, 16, 16, -1);
         DynamicTexture texture = new DynamicTexture(() -> "voltage/white", image);
         GpuSampler sampler = linearSampler();
         TextureCache.TextureHandle handle = new TextureCache.TextureHandle(texture.getTextureView(), sampler, 16, 16);
         TEXTURES.put("__internal_white__", handle);
         return handle;
      } catch (Exception e) {
         Voltage.LOGGER.error("Failed to create white pixel texture", e);
         return null;
      }
   }

   public static GpuSampler linearSampler() {
      return RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
   }

   public static GpuSampler nearestSampler() {
      return RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
   }

   private static TextureCache.TextureHandle load(String assetPath) {
      String resource = "/assets/voltage/" + assetPath;

      try (InputStream stream = TextureCache.class.getResourceAsStream(resource)) {
         if (stream == null) {
            throw new IllegalStateException("Missing texture resource: " + resource);
         }

         NativeImage image = assetPath.toLowerCase().endsWith(".svg") ? rasterizeSvg(stream, assetPath, 96, 96) : NativeImage.read(stream);
         DynamicTexture texture = new DynamicTexture(() -> "voltage/" + assetPath, image);
         GpuSampler sampler = linearSampler();
         return new TextureCache.TextureHandle(texture.getTextureView(), sampler, image.getWidth(), image.getHeight());
      } catch (Exception exception) {
         Voltage.LOGGER.error("Texture load failed: {}", resource, exception);
         throw new RuntimeException(exception);
      }
   }

   private static NativeImage rasterizeSvg(InputStream stream, String assetPath, int width, int height) {
      try {
         SVGDocument document = new SVGLoader().load(stream, URI.create("resource://voltage/" + assetPath), LoaderContext.createDefault());
         if (document == null) {
            throw new IllegalStateException("Invalid SVG: " + assetPath);
         }

         int w = width * 2;
         int h = height * 2;
         BufferedImage buffered = new BufferedImage(w, h, 3);
         Graphics2D graphics = buffered.createGraphics();

         try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            document.render(null, graphics, new ViewBox(0.0F, 0.0F, w, h));
         } finally {
            graphics.dispose();
         }

         NativeImage image = new NativeImage(Format.RGBA, w, h, false);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               int argb = buffered.getRGB(x, y);
               if ((argb >>> 24 & 0xFF) == 0) {
                  argb = 16777215;
               }

               image.setPixel(x, y, argb);
            }
         }

         return image;
      } catch (Exception exception) {
         throw new IllegalStateException("Failed to rasterize SVG: " + assetPath, exception);
      }
   }

   private static String sanitize(String path) {
      return path.toLowerCase().replaceAll("[^a-z0-9/._-]", "_");
   }

   // ------------------------------------------------------------- сетевые картинки

   private static final Map<String, TextureCache.TextureHandle> REMOTE = new HashMap<>();
   private static final Map<String, byte[]> REMOTE_BYTES = new ConcurrentHashMap<>();
   private static final Set<String> REMOTE_PENDING = ConcurrentHashMap.newKeySet();
   private static final Set<String> REMOTE_FAILED = ConcurrentHashMap.newKeySet();
   private static final HttpClient HTTP = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(6))
      .followRedirects(HttpClient.Redirect.ALWAYS)
      .build();

   /**
    * Обложка по URL: качается в фоне, текстура создаётся на потоке рендера.
    * Возвращает null, пока картинка не готова.
    */
   public static TextureCache.TextureHandle remote(String url) {
      if (url == null || url.isEmpty() || REMOTE_FAILED.contains(url)) {
         return null;
      }

      TextureCache.TextureHandle cached = REMOTE.get(url);
      if (cached != null) {
         return cached;
      }

      byte[] bytes = REMOTE_BYTES.remove(url);
      if (bytes == null) {
         if (REMOTE_PENDING.add(url)) {
            Thread thread = new Thread(() -> {
               try {
                  HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                     .header("User-Agent", "Mozilla/5.0")
                     .timeout(Duration.ofSeconds(12))
                     .GET()
                     .build();
                  HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                  if (response.statusCode() >= 400 || response.body().length == 0) {
                     REMOTE_FAILED.add(url);
                     return;
                  }

                  REMOTE_BYTES.put(url, response.body());
               } catch (Throwable error) {
                  REMOTE_FAILED.add(url);
               } finally {
                  REMOTE_PENDING.remove(url);
               }
            }, "voltage-artwork");
            thread.setDaemon(true);
            thread.start();
         }

         return null;
      }

      try {
         // NativeImage.read умеет только PNG (проверяет заголовок), а обложки
         // SoundCloud — jpeg, поэтому декодируем через ImageIO.
         BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
         if (source == null) {
            REMOTE_FAILED.add(url);
            return null;
         }

         int width = source.getWidth();
         int height = source.getHeight();
         NativeImage image = new NativeImage(Format.RGBA, width, height, false);

         for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
               image.setPixel(x, y, source.getRGB(x, y));
            }
         }

         DynamicTexture texture = new DynamicTexture(() -> "voltage/remote/" + Integer.toHexString(url.hashCode()), image);
         TextureCache.TextureHandle handle = new TextureCache.TextureHandle(texture.getTextureView(), linearSampler(), width, height);
         REMOTE.put(url, handle);
         return handle;
      } catch (Exception error) {
         REMOTE_FAILED.add(url);
         return null;
      }
   }

   public record TextureHandle(GpuTextureView view, GpuSampler sampler, int width, int height) {
      public TextureHandle {
      }
   }
}
