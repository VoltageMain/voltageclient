package dev.voltage.utils.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.voltage.Voltage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWImage.Buffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class WindowIconUtil {
   private static final String[] ICON_PATHS = new String[]{"/assets/voltage/icon.png"};

   private WindowIconUtil() {
   }

   public static void applyCustomIcon(long windowHandle) {
      if (windowHandle != 0L) {
         List<NativeImage> images = new ArrayList<>();
         List<ByteBuffer> allocatedBuffers = new ArrayList<>();

         for (String path : ICON_PATHS) {
            try (InputStream stream = Voltage.class.getResourceAsStream(path)) {
               if (stream != null) {
                  NativeImage img = NativeImage.read(stream);
                  images.add(img);
               }
            } catch (Throwable t) {
               Voltage.LOGGER.warn("Failed to load icon from {}", path, t);
            }
         }

         if (images.isEmpty()) {
            Voltage.LOGGER.warn("No custom window icons found to apply.");
         } else {
            try {
               MemoryStack stack = MemoryStack.stackPush();

               try {
                  Buffer imageBuffer = GLFWImage.malloc(images.size(), stack);

                  for (int i = 0; i < images.size(); i++) {
                     NativeImage img = images.get(i);
                     ByteBuffer byteBuffer = MemoryUtil.memAlloc(img.getWidth() * img.getHeight() * 4);
                     allocatedBuffers.add(byteBuffer);
                     IntBuffer intBuffer = byteBuffer.asIntBuffer();
                     intBuffer.put(img.getPixelsABGR());
                     imageBuffer.position(i);
                     imageBuffer.width(img.getWidth());
                     imageBuffer.height(img.getHeight());
                     imageBuffer.pixels(byteBuffer);
                  }

                  imageBuffer.position(0);
                  GLFW.glfwSetWindowIcon(windowHandle, imageBuffer);
                  Voltage.LOGGER.info("Applied custom window icon with {} resolution(s).", images.size());
               } catch (Throwable var32) {
                  if (stack != null) {
                     try {
                        stack.close();
                     } catch (Throwable var30) {
                        var32.addSuppressed(var30);
                     }
                  }

                  throw var32;
               }

               if (stack != null) {
                  stack.close();
               }
            } catch (Throwable t) {
               Voltage.LOGGER.error("Failed to set GLFW window icon", t);
            } finally {
               for (NativeImage img : images) {
                  try {
                     img.close();
                  } catch (Throwable var29) {
                  }
               }

               for (ByteBuffer buf : allocatedBuffers) {
                  try {
                     MemoryUtil.memFree(buf);
                  } catch (Throwable var28) {
                  }
               }
            }
         }
      }
   }
}
