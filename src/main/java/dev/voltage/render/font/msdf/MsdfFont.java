package dev.voltage.render.font.msdf;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.voltage.render.TextureCache;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class MsdfFont {
   private final String name;
   private final String file;
   private final Map<Integer, MsdfFont.Glyph> glyphs = new HashMap<>();
   private GpuTextureView atlas;
   private GpuSampler sampler;
   private float distanceRange;
   private float atlasEmSize = 64.0F;
   private int atlasWidth;
   private int atlasHeight;
   private float lineHeight;
   private float ascender;
   private boolean loaded;

   public MsdfFont(String name) {
      this(name, "font");
   }

   public MsdfFont(String name, String file) {
      this.name = name;
      this.file = file;
   }

   public void ensureLoaded() {
      if (!this.loaded) {
         this.loaded = true;
         this.readDescriptor();
         TextureCache.TextureHandle handle = TextureCache.get("fonts/msdf/" + this.name + "/" + this.file + ".png");
         this.atlas = handle.view();
         this.sampler = handle.sampler();
      }
   }

   private void readDescriptor() {
      String resource = "/assets/voltage/fonts/msdf/" + this.name + "/" + this.file + ".json";

      try (InputStream stream = MsdfFont.class.getResourceAsStream(resource)) {
         if (stream == null) {
            throw new IllegalStateException("Missing MSDF descriptor: " + resource);
         }

         JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
         JsonObject atlasObject = root.getAsJsonObject("atlas");
         this.distanceRange = atlasObject.get("distanceRange").getAsFloat();
         if (atlasObject.has("size")) {
            this.atlasEmSize = Math.max(1.0F, atlasObject.get("size").getAsFloat());
         }

         this.atlasWidth = atlasObject.get("width").getAsInt();
         this.atlasHeight = atlasObject.get("height").getAsInt();
         JsonObject metrics = root.getAsJsonObject("metrics");
         this.lineHeight = metrics.get("lineHeight").getAsFloat();
         this.ascender = metrics.get("ascender").getAsFloat();

         for (JsonElement element : root.getAsJsonArray("glyphs")) {
            JsonObject item = element.getAsJsonObject();
            int unicode = item.get("unicode").getAsInt();
            float advance = item.has("advance") ? item.get("advance").getAsFloat() : 0.0F;
            if (item.has("planeBounds") && item.has("atlasBounds")) {
               JsonObject plane = item.getAsJsonObject("planeBounds");
               JsonObject atlasBounds = item.getAsJsonObject("atlasBounds");
               this.glyphs
                  .put(
                     unicode,
                     new MsdfFont.Glyph(
                        advance,
                        plane.get("left").getAsFloat(),
                        plane.get("bottom").getAsFloat(),
                        plane.get("right").getAsFloat(),
                        plane.get("top").getAsFloat(),
                        atlasBounds.get("left").getAsFloat(),
                        atlasBounds.get("bottom").getAsFloat(),
                        atlasBounds.get("right").getAsFloat(),
                        atlasBounds.get("top").getAsFloat(),
                        true
                     )
                  );
            } else {
               this.glyphs.put(unicode, new MsdfFont.Glyph(advance, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, false));
            }
         }
      } catch (Exception exception) {
         throw new RuntimeException("Failed to read MSDF font " + this.name, exception);
      }
   }

   public MsdfFont.Glyph glyph(int codePoint) {
      return this.glyphs.get(codePoint);
   }

   public GpuTextureView atlas() {
      return this.atlas;
   }

   public GpuSampler sampler() {
      return this.sampler;
   }

   public float distanceRange() {
      return this.distanceRange;
   }

   public float atlasEmSize() {
      return this.atlasEmSize;
   }

   public float screenPxRange(float size, float guiScale) {
      float emPx = Math.max(0.01F, this.atlasEmSize);
      float scale = Math.max(0.01F, size) * Math.max(0.01F, guiScale);
      return Math.max(1.35F, this.distanceRange * scale / emPx);
   }

   public int atlasWidth() {
      return this.atlasWidth;
   }

   public int atlasHeight() {
      return this.atlasHeight;
   }

   public float lineHeight() {
      return this.lineHeight;
   }

   public float ascender() {
      return this.ascender;
   }

   public record Glyph(
      float advance,
      float planeLeft,
      float planeBottom,
      float planeRight,
      float planeTop,
      float atlasLeft,
      float atlasBottom,
      float atlasRight,
      float atlasTop,
      boolean drawable
   ) {
      public Glyph {
      }
   }
}
