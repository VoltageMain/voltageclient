package dev.voltage.modules.impl.render.cosmetics;

import java.io.InputStream;
import net.minecraft.resources.Identifier;

public final class CosmeticEntry {
   private final String slug;
   private final String name;
   private final CosmeticCategory category;
   private final String modelPath;
   private final String texturePath;
   private final String previewPath;
   private final String animationPath;
   private final CosmeticSlot slot;
   private final float x;
   private final float y;
   private final float z;
   private final float yaw;
   private final float pitch;
   private final float roll;
   private final float scaleX;
   private final float scaleY;
   private final float scaleZ;
   private BedrockModel model;
   private CosmeticAnimation animation;
   private boolean modelLoaded;
   private boolean animationLoaded;
   private final long animationStarted = System.currentTimeMillis();
   private Identifier textureId;

   public CosmeticEntry(
      String slug,
      String name,
      CosmeticCategory category,
      String modelPath,
      String texturePath,
      String previewPath,
      String animationPath,
      CosmeticSlot slot,
      float x,
      float y,
      float z,
      float yaw,
      float pitch,
      float roll,
      float scaleX,
      float scaleY,
      float scaleZ
   ) {
      this.slug = slug;
      this.name = name;
      this.category = category;
      this.modelPath = modelPath;
      this.texturePath = texturePath;
      this.previewPath = previewPath;
      this.animationPath = animationPath;
      this.slot = slot;
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = yaw;
      this.pitch = pitch;
      this.roll = roll;
      this.scaleX = scaleX;
      this.scaleY = scaleY;
      this.scaleZ = scaleZ;
   }

   public String slug() {
      return this.slug;
   }

   public String name() {
      return this.name;
   }

   public CosmeticCategory category() {
      return this.category;
   }

   public String previewPath() {
      return this.previewPath;
   }

   public CosmeticSlot slot() {
      return this.slot;
   }

   public float x() {
      return this.x;
   }

   public float y() {
      return this.y;
   }

   public float z() {
      return this.z;
   }

   public float yaw() {
      return this.yaw;
   }

   public float pitch() {
      return this.pitch;
   }

   public float roll() {
      return this.roll;
   }

   public float scaleX() {
      return this.scaleX;
   }

   public float scaleY() {
      return this.scaleY;
   }

   public float scaleZ() {
      return this.scaleZ;
   }

   public Identifier textureId() {
      if (this.texturePath == null) {
         return null;
      }

      if (this.textureId == null) {
         this.textureId = Identifier.fromNamespaceAndPath("voltage", this.texturePath);
      }

      return this.textureId;
   }

   public BedrockModel model() {
      if (!this.modelLoaded) {
         this.modelLoaded = true;
         if (this.modelPath != null) {
            try (InputStream stream = CosmeticEntry.class.getResourceAsStream("/assets/voltage/" + this.modelPath)) {
               if (stream != null) {
                  this.model = BedrockModelParser.parse(stream);
               }
            } catch (Exception ignored) {
            }
         }
      }

      return this.model;
   }

   public CosmeticAnimation animation() {
      if (!this.animationLoaded) {
         this.animationLoaded = true;
         if (this.animationPath != null) {
            try (InputStream stream = CosmeticEntry.class.getResourceAsStream("/assets/voltage/" + this.animationPath)) {
               if (stream != null) {
                  this.animation = CosmeticAnimation.parse(stream);
               }
            } catch (Exception ignored) {
            }
         }
      }

      return this.animation;
   }

   public float animationTime() {
      CosmeticAnimation value = this.animation();
      return value == null ? 0.0F : value.time(this.animationStarted);
   }
}
