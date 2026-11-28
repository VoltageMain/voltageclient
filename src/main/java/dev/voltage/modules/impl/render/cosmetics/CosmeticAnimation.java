package dev.voltage.modules.impl.render.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

public final class CosmeticAnimation {
   private float length = 1.0F;
   private boolean looping = true;
   private final Map<String, CosmeticAnimation.BoneTrack> tracks = new LinkedHashMap<>();

   public static CosmeticAnimation parse(InputStream stream) {
      try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
         JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
         if (!root.has("animations") || !root.get("animations").isJsonObject()) {
            return null;
         }

         JsonObject animations = root.getAsJsonObject("animations");
         JsonObject chosen = null;
         if (animations.has("idle") && animations.get("idle").isJsonObject()) {
            chosen = animations.getAsJsonObject("idle");
         } else {
            for (Map.Entry<String, JsonElement> entry : animations.entrySet()) {
               if (entry.getValue().isJsonObject()) {
                  chosen = entry.getValue().getAsJsonObject();
                  break;
               }
            }
         }

         if (chosen == null) {
            return null;
         }

         CosmeticAnimation animation = new CosmeticAnimation();
         if (chosen.has("animation_length")) {
            animation.length = Math.max(0.01F, chosen.get("animation_length").getAsFloat());
         }

         animation.looping = !chosen.has("loop") || chosen.get("loop").getAsBoolean();
         if (!chosen.has("bones") || !chosen.get("bones").isJsonObject()) {
            return animation;
         }

         for (Map.Entry<String, JsonElement> boneEntry : chosen.getAsJsonObject("bones").entrySet()) {
            if (!boneEntry.getValue().isJsonObject()) {
               continue;
            }

            JsonObject boneObject = boneEntry.getValue().getAsJsonObject();
            CosmeticAnimation.BoneTrack track = new CosmeticAnimation.BoneTrack();
            readTrack(boneObject, "rotation", track.rotation);
            readTrack(boneObject, "position", track.position);
            readTrack(boneObject, "scale", track.scale);
            animation.tracks.put(boneEntry.getKey(), track);
         }

         return animation;
      } catch (Exception exception) {
         return null;
      }
   }

   private static void readTrack(JsonObject bone, String key, TreeMap<Float, float[]> target) {
      if (!bone.has(key)) {
         return;
      }

      JsonElement element = bone.get(key);
      if (element.isJsonArray()) {
         target.put(0.0F, readVector(element));
      } else if (element.isJsonObject()) {
         for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            try {
               target.put(Float.parseFloat(entry.getKey()), readVector(entry.getValue()));
            } catch (RuntimeException ignored) {
            }
         }
      }
   }

   private static float[] readVector(JsonElement element) {
      if (element.isJsonObject() && element.getAsJsonObject().has("vector")) {
         element = element.getAsJsonObject().get("vector");
      }

      if (element.isJsonArray()) {
         float[] result = new float[]{0.0F, 0.0F, 0.0F};
         for (int i = 0; i < Math.min(3, element.getAsJsonArray().size()); i++) {
            result[i] = element.getAsJsonArray().get(i).getAsFloat();
         }

         return result;
      }

      return new float[]{0.0F, 0.0F, 0.0F};
   }

   public float time(long startedAt) {
      float elapsed = (float)(System.currentTimeMillis() - startedAt) / 1000.0F;
      if (this.looping && this.length > 0.0F) {
         return elapsed % this.length;
      }

      return Math.min(elapsed, this.length);
   }

   public CosmeticAnimation.BoneTrack track(String bone) {
      return this.tracks.get(bone);
   }

   public static final class BoneTrack {
      public final TreeMap<Float, float[]> rotation = new TreeMap<>();
      public final TreeMap<Float, float[]> position = new TreeMap<>();
      public final TreeMap<Float, float[]> scale = new TreeMap<>();
   }

   public static void sample(TreeMap<Float, float[]> keyframes, float time, float[] out) {
      if (keyframes.isEmpty()) {
         out[0] = 0.0F;
         out[1] = 0.0F;
         out[2] = 0.0F;
         return;
      }

      Map.Entry<Float, float[]> before = keyframes.floorEntry(time);
      Map.Entry<Float, float[]> after = keyframes.ceilingEntry(time);
      if (before == null) {
         float[] value = after.getValue();
         out[0] = value[0];
         out[1] = value[1];
         out[2] = value[2];
         return;
      }

      if (after == null || before.getKey().equals(after.getKey())) {
         float[] value = before.getValue();
         out[0] = value[0];
         out[1] = value[1];
         out[2] = value[2];
         return;
      }

      float span = after.getKey() - before.getKey();
      float t = span <= 0.0F ? 0.0F : (time - before.getKey()) / span;
      float[] a = before.getValue();
      float[] b = after.getValue();
      out[0] = a[0] + (b[0] - a[0]) * t;
      out[1] = a[1] + (b[1] - a[1]) * t;
      out[2] = a[2] + (b[2] - a[2]) * t;
   }
}
