package dev.voltage.modules.impl.render.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class BedrockModelParser {
   private static final String[] FACES = new String[]{"north", "south", "east", "west", "up", "down"};
   private static final float[][] FACE_NORMALS = new float[][]{
      {0.0F, 0.0F, -1.0F}, {0.0F, 0.0F, 1.0F}, {1.0F, 0.0F, 0.0F}, {-1.0F, 0.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 0.0F}
   };
   private static final float[][] FACE_UV_ORDER = new float[][]{
      {0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F},
      {0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F},
      {0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F},
      {0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F},
      {0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F},
      {0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F}
   };

   private BedrockModelParser() {
   }

   public static BedrockModel parse(InputStream stream) {
      try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
         JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
         JsonArray geometries = root.getAsJsonArray("minecraft:geometry");
         if (geometries == null || geometries.isEmpty()) {
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
               if (entry.getKey().startsWith("geometry.") && entry.getValue().isJsonObject()) {
                  return parseGeometry(entry.getValue().getAsJsonObject());
               }
            }

            return null;
         }

         return parseGeometry(geometries.get(0).getAsJsonObject());
      } catch (Exception exception) {
         return null;
      }
   }

   private static BedrockModel parseGeometry(JsonObject geometry) {
      float textureWidth = 64.0F;
      float textureHeight = 64.0F;
      if (geometry.has("description") && geometry.get("description").isJsonObject()) {
         JsonObject description = geometry.getAsJsonObject("description");
         if (description.has("texture_width")) {
            textureWidth = description.get("texture_width").getAsFloat();
         }

         if (description.has("texture_height")) {
            textureHeight = description.get("texture_height").getAsFloat();
         }
      }

      JsonArray boneArray = geometry.getAsJsonArray("bones");
      if (boneArray == null) {
         return null;
      }

      BedrockModel model = new BedrockModel();
      Map<String, BedrockModel.Bone> bones = new HashMap<>();

      for (JsonElement element : boneArray) {
         JsonObject object = element.getAsJsonObject();
         BedrockModel.Bone bone = new BedrockModel.Bone();
         bone.name = object.has("name") ? object.get("name").getAsString() : "";
         float[] pivot = readArray(object, "pivot", new float[]{0.0F, 0.0F, 0.0F});
         float[] rotation = readArray(object, "rotation", new float[]{0.0F, 0.0F, 0.0F});
         bone.pivotX = -pivot[0];
         bone.pivotY = pivot[1];
         bone.pivotZ = pivot[2];
         bone.rotationX = (float)Math.toRadians(-rotation[0]);
         bone.rotationY = (float)Math.toRadians(-rotation[1]);
         bone.rotationZ = (float)Math.toRadians(rotation[2]);
         if (object.has("cubes")) {
            for (JsonElement cubeElement : object.getAsJsonArray("cubes")) {
               BedrockModel.Cube cube = parseCube(cubeElement.getAsJsonObject(), textureWidth, textureHeight);
               if (cube != null) {
                  bone.cubes.add(cube);
               }
            }
         }

         bones.put(bone.name, bone);
      }

      for (JsonElement element : boneArray) {
         JsonObject object = element.getAsJsonObject();
         String name = object.has("name") ? object.get("name").getAsString() : "";
         BedrockModel.Bone bone = bones.get(name);
         if (bone == null) {
            continue;
         }

         if (object.has("parent") && bones.containsKey(object.get("parent").getAsString())) {
            bones.get(object.get("parent").getAsString()).children.add(bone);
         } else {
            model.roots.add(bone);
         }
      }

      return model;
   }

   private static BedrockModel.Cube parseCube(JsonObject object, float textureWidth, float textureHeight) {
      float[] origin = readArray(object, "origin", new float[]{0.0F, 0.0F, 0.0F});
      float[] size = readArray(object, "size", new float[]{1.0F, 1.0F, 1.0F});
      float[] pivot = readArray(object, "pivot", origin);
      float[] rotation = readArray(object, "rotation", new float[]{0.0F, 0.0F, 0.0F});
      float inflate = object.has("inflate") ? object.get("inflate").getAsFloat() : 0.0F;

      BedrockModel.Cube cube = new BedrockModel.Cube();
      cube.x0 = -(origin[0] - inflate + size[0] + inflate * 2.0F) / 16.0F;
      cube.x1 = -(origin[0] - inflate) / 16.0F;
      cube.y0 = (origin[1] - inflate) / 16.0F;
      cube.y1 = (origin[1] - inflate + size[1] + inflate * 2.0F) / 16.0F;
      cube.z0 = (origin[2] - inflate) / 16.0F;
      cube.z1 = (origin[2] - inflate + size[2] + inflate * 2.0F) / 16.0F;
      cube.pivotX = -pivot[0];
      cube.pivotY = pivot[1];
      cube.pivotZ = pivot[2];
      cube.rotationX = (float)Math.toRadians(-rotation[0]);
      cube.rotationY = (float)Math.toRadians(-rotation[1]);
      cube.rotationZ = (float)Math.toRadians(rotation[2]);

      if (!object.has("uv")) {
         return cube;
      }

      JsonElement uvElement = object.get("uv");
      boolean mirror = object.has("mirror") && object.get("mirror").getAsBoolean();
      if (uvElement.isJsonObject()) {
         JsonObject uvObject = uvElement.getAsJsonObject();

         for (int face = 0; face < FACES.length; face++) {
            if (!uvObject.has(FACES[face])) {
               continue;
            }

            JsonObject faceObject = uvObject.getAsJsonObject(FACES[face]);
            float[] uv = readArray(faceObject, "uv", new float[]{0.0F, 0.0F});
            float[] uvSize = readArray(faceObject, "uv_size", new float[]{0.0F, 0.0F});
            float u0 = uv[0] / textureWidth;
            float v0 = uv[1] / textureHeight;
            float u1 = (uv[0] + uvSize[0]) / textureWidth;
            float v1 = (uv[1] + uvSize[1]) / textureHeight;
            if (mirror) {
               float swap = u0;
               u0 = u1;
               u1 = swap;
            }

            cube.quads[face] = buildQuad(face, cube, u0, v0, u1, v1);
         }
      } else if (uvElement.isJsonArray()) {
         float[] uv = new float[]{uvElement.getAsJsonArray().get(0).getAsFloat(), uvElement.getAsJsonArray().get(1).getAsFloat()};
         float sizeX = (cube.x1 - cube.x0) * 16.0F;
         float sizeY = (cube.y1 - cube.y0) * 16.0F;
         float sizeZ = (cube.z1 - cube.z0) * 16.0F;

         for (int face = 0; face < FACES.length; face++) {
            float u;
            float v;
            float width;
            float height;
            switch (FACES[face]) {
               case "north" -> {
                  u = uv[0] + sizeZ + sizeX;
                  v = uv[1] + sizeZ;
                  width = sizeX;
                  height = sizeY;
               }
               case "south" -> {
                  u = uv[0] + sizeZ + sizeX * 2.0F;
                  v = uv[1] + sizeZ;
                  width = sizeX;
                  height = sizeY;
               }
               case "east" -> {
                  u = uv[0];
                  v = uv[1] + sizeZ;
                  width = sizeZ;
                  height = sizeY;
               }
               case "west" -> {
                  u = uv[0] + sizeZ + sizeX;
                  v = uv[1] + sizeZ;
                  width = sizeZ;
                  height = sizeY;
               }
               case "up" -> {
                  u = uv[0] + sizeZ;
                  v = uv[1];
                  width = sizeX;
                  height = sizeZ;
               }
               default -> {
                  u = uv[0] + sizeZ + sizeX;
                  v = uv[1];
                  width = sizeX;
                  height = sizeZ;
               }
            }

            float u0 = u / textureWidth;
            float v0 = v / textureHeight;
            float u1 = (u + width) / textureWidth;
            float v1 = (v + height) / textureHeight;
            if (mirror) {
               float swap = u0;
               u0 = u1;
               u1 = swap;
            }

            cube.quads[face] = buildQuad(face, cube, u0, v0, u1, v1);
         }
      }

      return cube;
   }

   private static BedrockModel.Quad buildQuad(int face, BedrockModel.Cube cube, float u0, float v0, float u1, float v1) {
      float x0 = cube.x0;
      float x1 = cube.x1;
      float y0 = cube.y0;
      float y1 = cube.y1;
      float z0 = cube.z0;
      float z1 = cube.z1;
      float[][] corners = switch (face) {
         case 0 -> new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}};
         case 1 -> new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}};
         case 2 -> new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}};
         case 3 -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}};
         case 4 -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}};
         default -> new float[][]{{x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y0, z0}};
      };
      float[] order = FACE_UV_ORDER[face];
      BedrockModel.Quad quad = new BedrockModel.Quad();
      for (int i = 0; i < 4; i++) {
         float u = u0 + (u1 - u0) * order[i * 2];
         float v = v0 + (v1 - v0) * order[i * 2 + 1];
         quad.vertices[i] = new BedrockModel.Vertex(corners[i][0], corners[i][1], corners[i][2], u, v);
      }

      quad.nx = FACE_NORMALS[face][0];
      quad.ny = FACE_NORMALS[face][1];
      quad.nz = FACE_NORMALS[face][2];
      return quad;
   }

   private static float[] readArray(JsonObject object, String key, float[] fallback) {
      if (object.has(key) && object.get(key).isJsonArray()) {
         JsonArray array = object.getAsJsonArray(key);
         float[] result = new float[array.size()];
         for (int i = 0; i < array.size(); i++) {
            result[i] = array.get(i).getAsFloat();
         }

         return result;
      }

      return fallback;
   }
}
