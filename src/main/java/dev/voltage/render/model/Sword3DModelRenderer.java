package dev.voltage.render.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.state.TransformedImageElement;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.Mth;

public final class Sword3DModelRenderer {
   private static final Map<String, Sword3DModelRenderer.SwordMesh> CACHE = new ConcurrentHashMap<>();
   private static final Map<String, String> MODEL_MAP = new HashMap<>();

   private Sword3DModelRenderer() {
   }

   public static void render(
      Renderer2D renderer, String swordName, String fallbackTexture, float cx, float cy, float size, float bladeSpinRad, float pitchTiltRad, int baseColor
   ) {
      Sword3DModelRenderer.SwordMesh mesh = getOrLoadMesh(swordName, fallbackTexture);
      if (mesh != null && mesh.quads.length != 0) {
         TextureCache.TextureHandle texture = TextureCache.get(mesh.texturePath);
         if (texture != null && texture.view() != null) {
            int alpha = baseColor >>> 24 & 0xFF;
            if (alpha > 0) {
               float cosT = Mth.cos(bladeSpinRad);
               float sinT = Mth.sin(bladeSpinRad);
               float cosPhi = 0.7071068F;
               float sinPhi = -0.7071068F;
               float psi = pitchTiltRad;
               float cosPsi = Mth.cos(psi);
               float sinPsi = Mth.sin(psi);
               float scale = size * 0.95F;
               List<Sword3DModelRenderer.TransformedQuad> visibleQuads = new ArrayList<>(mesh.quads.length);

               for (Sword3DModelRenderer.MeshQuad q : mesh.quads) {
                  float pnx = q.nx * cosT + q.nz * sinT;
                  float pnz = -q.nx * sinT + q.nz * cosT;
                  float pny = q.ny;
                  float rnx = pnx * cosPhi - pny * sinPhi;
                  float rny = pnx * sinPhi + pny * cosPhi;
                  float rnz = pnz;
                  float ny = rny * cosPsi - rnz * sinPsi;
                  float nz = rny * sinPsi + rnz * cosPsi;
                  float nx = rnx;
                  float px0 = q.x0 * cosT + q.z0 * sinT;
                  float pz0 = -q.x0 * sinT + q.z0 * cosT;
                  float py0 = q.y0;
                  float rx0 = px0 * cosPhi - py0 * sinPhi;
                  float ry0 = px0 * sinPhi + py0 * cosPhi;
                  float rz0 = pz0;
                  float y0 = ry0 * cosPsi - rz0 * sinPsi;
                  float z0 = ry0 * sinPsi + rz0 * cosPsi;
                  float x0 = rx0;
                  float px1 = q.x1 * cosT + q.z1 * sinT;
                  float pz1 = -q.x1 * sinT + q.z1 * cosT;
                  float py1 = q.y1;
                  float rx1 = px1 * cosPhi - py1 * sinPhi;
                  float ry1 = px1 * sinPhi + py1 * cosPhi;
                  float rz1 = pz1;
                  float y1 = ry1 * cosPsi - rz1 * sinPsi;
                  float z1 = ry1 * sinPsi + rz1 * cosPsi;
                  float x1 = rx1;
                  float px2 = q.x2 * cosT + q.z2 * sinT;
                  float pz2 = -q.x2 * sinT + q.z2 * cosT;
                  float py2 = q.y2;
                  float rx2 = px2 * cosPhi - py2 * sinPhi;
                  float ry2 = px2 * sinPhi + py2 * cosPhi;
                  float rz2 = pz2;
                  float y2 = ry2 * cosPsi - rz2 * sinPsi;
                  float z2 = ry2 * sinPsi + rz2 * cosPsi;
                  float x2 = rx2;
                  float px3 = q.x3 * cosT + q.z3 * sinT;
                  float pz3 = -q.x3 * sinT + q.z3 * cosT;
                  float py3 = q.y3;
                  float rx3 = px3 * cosPhi - py3 * sinPhi;
                  float ry3 = px3 * sinPhi + py3 * cosPhi;
                  float rz3 = pz3;
                  float y3 = ry3 * cosPsi - rz3 * sinPsi;
                  float z3 = ry3 * sinPsi + rz3 * cosPsi;
                  float x3 = rx3;
                  float dot = Math.max(0.0F, nx * 0.35F + ny * 0.65F + nz * 0.68F);
                  float brightness = 0.58F + 0.42F * dot;
                  int r = Math.min(255, Math.round((baseColor >> 16 & 0xFF) * brightness));
                  int g = Math.min(255, Math.round((baseColor >> 8 & 0xFF) * brightness));
                  int b = Math.min(255, Math.round((baseColor & 0xFF) * brightness));
                  int quadColor = ColorUtil.rgba(r, g, b, alpha);
                  float avgZ = (z0 + z1 + z2 + z3) * 0.25F;
                  float sx0 = cx + x0 * scale;
                  float sy0 = cy - y0 * scale;
                  float sx1 = cx + x1 * scale;
                  float sy1 = cy - y1 * scale;
                  float sx2 = cx + x2 * scale;
                  float sy2 = cy - y2 * scale;
                  float sx3 = cx + x3 * scale;
                  float sy3 = cy - y3 * scale;
                  visibleQuads.add(new Sword3DModelRenderer.TransformedQuad(sx0, sy0, sx1, sy1, sx2, sy2, sx3, sy3, q.u0, q.v0, q.u1, q.v1, avgZ, quadColor));
               }

               visibleQuads.sort(Comparator.comparingDouble(t -> t.depth));

               for (Sword3DModelRenderer.TransformedQuad t : visibleQuads) {
                  renderer.submit(
                     new TransformedImageElement(
                        renderer.pose(),
                        texture.view(),
                        texture.sampler(),
                        t.sx0,
                        t.sy0,
                        t.sx1,
                        t.sy1,
                        t.sx2,
                        t.sy2,
                        t.sx3,
                        t.sy3,
                        t.u0,
                        t.v0,
                        t.u1,
                        t.v1,
                        t.color,
                        renderer.scissor()
                     )
                  );
               }
            }
         }
      }
   }

   private static boolean isEffectTexture(String path) {
      if (path == null) {
         return true;
      }

      String lower = path.toLowerCase(Locale.ROOT);
      return lower.contains("_layer")
         || lower.contains("_anim")
         || lower.contains("lightning")
         || lower.contains("lights")
         || lower.contains("bloody_blood")
         || lower.contains("effect")
         || lower.contains("sheet")
         || lower.contains("blue_flame")
         || lower.contains("particle_");
   }

   private static boolean isEffectElement(JsonObject elObj, JsonObject textures, String primaryTex) {
      if (!elObj.has("faces")) {
         return false;
      }

      JsonObject faces = elObj.getAsJsonObject("faces");
      String primaryName = primaryTex.substring(primaryTex.lastIndexOf(47) + 1).replace(".png", "");

      for (Entry<String, JsonElement> entry : faces.entrySet()) {
         JsonObject fObj = entry.getValue().getAsJsonObject();
         if (fObj.has("texture")) {
            String tVar = fObj.get("texture").getAsString();
            if (tVar.startsWith("#") && textures != null) {
               String varName = tVar.substring(1);
               if (textures.has(varName)) {
                  String texVal = textures.get(varName).getAsString();
                  String texName = texVal.substring(texVal.lastIndexOf(47) + 1);
                  if (!texName.equalsIgnoreCase(primaryName) || isEffectTexture(texVal)) {
                     return true;
                  }
               }
            }
         }
      }

      if (elObj.has("from") && elObj.has("to")) {
         JsonArray from = elObj.getAsJsonArray("from");
         JsonArray to = elObj.getAsJsonArray("to");
         float dx = Math.abs(to.get(0).getAsFloat() - from.get(0).getAsFloat());
         float dy = Math.abs(to.get(1).getAsFloat() - from.get(1).getAsFloat());
         float dz = Math.abs(to.get(2).getAsFloat() - from.get(2).getAsFloat());
         if ((dx <= 0.05F || dy <= 0.05F || dz <= 0.05F) && Math.max(dx, Math.max(dy, dz)) >= 4.0F && faces.size() <= 2) {
            for (Entry<String, JsonElement> entry : faces.entrySet()) {
               JsonObject fObj = entry.getValue().getAsJsonObject();
               if (fObj.has("uv")) {
                  JsonArray uv = fObj.getAsJsonArray("uv");
                  if (uv.size() == 4) {
                     float u0 = uv.get(0).getAsFloat();
                     float v0 = uv.get(1).getAsFloat();
                     float u1 = uv.get(2).getAsFloat();
                     float v1 = uv.get(3).getAsFloat();
                     if (u0 == 0.0F && v0 == 0.0F && u1 == 16.0F && v1 == 16.0F || u0 == 16.0F && v0 == 0.0F && u1 == 0.0F && v1 == 16.0F) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   public static Sword3DModelRenderer.SwordMesh getOrLoadMesh(String swordName, String fallbackTexture) {
      return CACHE.computeIfAbsent(swordName, name -> loadMesh(name, fallbackTexture));
   }

   private static Sword3DModelRenderer.SwordMesh loadMesh(String swordName, String fallbackTexture) {
      String fileName = MODEL_MAP.get(swordName);
      if (fileName == null) {
         String fromTex = fallbackTexture.substring(fallbackTexture.lastIndexOf(47) + 1).replace(".png", ".json");
         fileName = fromTex;
      }

      String resPath = "/assets/voltage/swords/models/item/" + fileName;

      try (InputStream stream = Sword3DModelRenderer.class.getResourceAsStream(resPath)) {
         if (stream == null) {
            return null;
         }

         InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);

         JsonObject root;
         try {
            root = JsonParser.parseReader(reader).getAsJsonObject();
         } catch (Throwable var30) {
            try {
               reader.close();
            } catch (Throwable var29) {
               var30.addSuppressed(var29);
            }

            throw var30;
         }

         reader.close();
         JsonObject textures = root.has("textures") ? root.getAsJsonObject("textures") : null;
         String texPath = null;
         if (textures != null) {
            if (textures.has("particle")) {
               String pVal = textures.get("particle").getAsString();
               if (!isEffectTexture(pVal)) {
                  String tName = pVal.substring(pVal.lastIndexOf(47) + 1);
                  texPath = "swords/textures/item/" + tName + ".png";
               }
            }

            if (texPath == null) {
               for (Entry<String, JsonElement> entry : textures.entrySet()) {
                  String val = entry.getValue().getAsString();
                  if (!isEffectTexture(val)) {
                     String tName = val.substring(val.lastIndexOf(47) + 1);
                     texPath = "swords/textures/item/" + tName + ".png";
                     break;
                  }
               }
            }

            if (texPath == null) {
               Iterator var37 = textures.entrySet().iterator();
               if (var37.hasNext()) {
                  Entry<String, JsonElement> entry = (Entry<String, JsonElement>)var37.next();
                  String val = entry.getValue().getAsString();
                  String tName = val.substring(val.lastIndexOf(47) + 1);
                  texPath = "swords/textures/item/" + tName + ".png";
               }
            }
         }

         if (texPath == null) {
            texPath = fallbackTexture;
         }

         if (!root.has("elements")) {
            return null;
         }

         JsonArray elements = root.getAsJsonArray("elements");
         List<Sword3DModelRenderer.MeshQuad> rawQuads = new ArrayList<>();

         for (JsonElement el : elements) {
            JsonObject elObj = el.getAsJsonObject();
            if (!isEffectElement(elObj, textures, texPath)) {
               JsonArray from = elObj.getAsJsonArray("from");
               JsonArray to = elObj.getAsJsonArray("to");
               float fx = from.get(0).getAsFloat();
               float fy = from.get(1).getAsFloat();
               float fz = from.get(2).getAsFloat();
               float tx = to.get(0).getAsFloat();
               float ty = to.get(1).getAsFloat();
               float tz = to.get(2).getAsFloat();
               float ox = 0.0F;
               float oy = 0.0F;
               float oz = 0.0F;
               String axis = "y";
               float angleDeg = 0.0F;
               if (elObj.has("rotation")) {
                  JsonObject rotObj = elObj.getAsJsonObject("rotation");
                  if (rotObj.has("origin")) {
                     JsonArray originArr = rotObj.getAsJsonArray("origin");
                     ox = originArr.get(0).getAsFloat();
                     oy = originArr.get(1).getAsFloat();
                     oz = originArr.get(2).getAsFloat();
                  }

                  axis = rotObj.has("axis") ? rotObj.get("axis").getAsString() : "y";
                  angleDeg = rotObj.has("angle") ? rotObj.get("angle").getAsFloat() : 0.0F;
               }

               JsonObject faces = elObj.getAsJsonObject("faces");
               addFaces(faces, fx, fy, fz, tx, ty, tz, ox, oy, oz, axis, angleDeg, rawQuads);
            }
         }

         float minX = Float.POSITIVE_INFINITY;
         float maxX = Float.NEGATIVE_INFINITY;
         float minY = Float.POSITIVE_INFINITY;
         float maxY = Float.NEGATIVE_INFINITY;
         float minZ = Float.POSITIVE_INFINITY;
         float maxZ = Float.NEGATIVE_INFINITY;

         for (Sword3DModelRenderer.MeshQuad q : rawQuads) {
            minX = Math.min(minX, Math.min(Math.min(q.x0, q.x1), Math.min(q.x2, q.x3)));
            maxX = Math.max(maxX, Math.max(Math.max(q.x0, q.x1), Math.max(q.x2, q.x3)));
            minY = Math.min(minY, Math.min(Math.min(q.y0, q.y1), Math.min(q.y2, q.y3)));
            maxY = Math.max(maxY, Math.max(Math.max(q.y0, q.y1), Math.max(q.y2, q.y3)));
            minZ = Math.min(minZ, Math.min(Math.min(q.z0, q.z1), Math.min(q.z2, q.z3)));
            maxZ = Math.max(maxZ, Math.max(Math.max(q.z0, q.z1), Math.max(q.z2, q.z3)));
         }

         float cx = (minX + maxX) * 0.5F;
         float cy = (minY + maxY) * 0.5F;
         float cz = (minZ + maxZ) * 0.5F;
         float span = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
         if (span <= 0.001F) {
            span = 16.0F;
         }

         float invSpan = 1.0F / span;
         Sword3DModelRenderer.MeshQuad[] normalized = new Sword3DModelRenderer.MeshQuad[rawQuads.size()];

         for (int i = 0; i < rawQuads.size(); i++) {
            Sword3DModelRenderer.MeshQuad q = rawQuads.get(i);
            normalized[i] = new Sword3DModelRenderer.MeshQuad(
               (q.x0 - cx) * invSpan,
               (q.y0 - cy) * invSpan,
               (q.z0 - cz) * invSpan,
               (q.x1 - cx) * invSpan,
               (q.y1 - cy) * invSpan,
               (q.z1 - cz) * invSpan,
               (q.x2 - cx) * invSpan,
               (q.y2 - cy) * invSpan,
               (q.z2 - cz) * invSpan,
               (q.x3 - cx) * invSpan,
               (q.y3 - cy) * invSpan,
               (q.z3 - cz) * invSpan,
               q.nx,
               q.ny,
               q.nz,
               q.u0,
               q.v0,
               q.u1,
               q.v1
            );
         }

         return new Sword3DModelRenderer.SwordMesh(texPath, normalized);
      } catch (Throwable t) {
         return null;
      }
   }

   private static void addFaces(
      JsonObject faces,
      float fx,
      float fy,
      float fz,
      float tx,
      float ty,
      float tz,
      float ox,
      float oy,
      float oz,
      String axis,
      float angleDeg,
      List<Sword3DModelRenderer.MeshQuad> list
   ) {
      float angleRad = angleDeg * (float) (Math.PI / 180.0);
      if (faces.has("north")) {
         float[] uv = getUV(faces.getAsJsonObject("north"), fx, fy, tx, ty);
         float[] p0 = rot(fx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(fx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(tx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(tx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(0.0F, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }

      if (faces.has("south")) {
         float[] uv = getUV(faces.getAsJsonObject("south"), fx, fy, tx, ty);
         float[] p0 = rot(tx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(tx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(fx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(fx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }

      if (faces.has("west")) {
         float[] uv = getUV(faces.getAsJsonObject("west"), fz, fy, tz, ty);
         float[] p0 = rot(fx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(fx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(fx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(fx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(-1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }

      if (faces.has("east")) {
         float[] uv = getUV(faces.getAsJsonObject("east"), fz, fy, tz, ty);
         float[] p0 = rot(tx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(tx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(tx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(tx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }

      if (faces.has("up")) {
         float[] uv = getUV(faces.getAsJsonObject("up"), fx, fz, tx, tz);
         float[] p0 = rot(fx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(fx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(tx, ty, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(tx, ty, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }

      if (faces.has("down")) {
         float[] uv = getUV(faces.getAsJsonObject("down"), fx, fz, tx, tz);
         float[] p0 = rot(fx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p1 = rot(fx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p2 = rot(tx, fy, fz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] p3 = rot(tx, fy, tz, ox, oy, oz, axis, angleDeg, angleRad);
         float[] n = rot(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F, axis, angleDeg, angleRad);
         list.add(
            new Sword3DModelRenderer.MeshQuad(
               p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], n[0], n[1], n[2], uv[0], uv[1], uv[2], uv[3]
            )
         );
      }
   }

   private static float[] rot(float x, float y, float z, float ox, float oy, float oz, String axis, float angleDeg, float angleRad) {
      if (angleDeg == 0.0F) {
         return new float[]{x, y, z};
      } else {
         float dx = x - ox;
         float dy = y - oy;
         float dz = z - oz;
         float cos = Mth.cos(angleRad);
         float sin = Mth.sin(angleRad);
         if ("x".equalsIgnoreCase(axis)) {
            return new float[]{ox + dx, oy + dy * cos - dz * sin, oz + dy * sin + dz * cos};
         } else {
            return "z".equalsIgnoreCase(axis)
               ? new float[]{ox + dx * cos - dy * sin, oy + dx * sin + dy * cos, oz + dz}
               : new float[]{ox + dx * cos + dz * sin, oy + dy, oz - dx * sin + dz * cos};
         }
      }
   }

   private static float[] getUV(JsonObject faceObj, float defU0, float defV0, float defU1, float defV1) {
      float u0 = defU0;
      float v0 = defV0;
      float u1 = defU1;
      float v1 = defV1;
      if (faceObj.has("uv")) {
         JsonArray uvArr = faceObj.getAsJsonArray("uv");
         u0 = uvArr.get(0).getAsFloat();
         v0 = uvArr.get(1).getAsFloat();
         u1 = uvArr.get(2).getAsFloat();
         v1 = uvArr.get(3).getAsFloat();
      }

      return new float[]{u0 / 16.0F, v0 / 16.0F, u1 / 16.0F, v1 / 16.0F};
   }

   static {
      MODEL_MAP.put("Abominable Blade", "abominableblade.json");
      MODEL_MAP.put("Abominable Great Saber", "abominablegreatsaber.json");
      MODEL_MAP.put("Abominable Scythe", "abominablescythe.json");
      MODEL_MAP.put("Acidic Cleaver", "aciddemon.json");
      MODEL_MAP.put("Amethyst Shuriken", "amethyst_shuriken.json");
      MODEL_MAP.put("Ancient Royal Great Sword", "ancient_royal_great_sword.json");
      MODEL_MAP.put("Aquatic Sacred Blade", "aquantic_sacred_blade.json");
      MODEL_MAP.put("Arcanethyst", "arcanethyst.json");
      MODEL_MAP.put("Ashura's Blade", "ashura_blade.json");
      MODEL_MAP.put("Awakened Lichblade", "awakened_lichblade.json");
      MODEL_MAP.put("Blood Edge", "bloodedge.json");
      MODEL_MAP.put("Bloody Death", "bloodydeath.json");
      MODEL_MAP.put("Bramblethorn", "bramblethorn.json");
      MODEL_MAP.put("Brimstone Claymore", "brimstone_claymore.json");
      MODEL_MAP.put("Carian Knight's Sword", "cariansword.json");
      MODEL_MAP.put("Chrono Blade", "chrono_blade.json");
      MODEL_MAP.put("Corrupted Mythic Blade", "corruptedmythicblade.json");
      MODEL_MAP.put("Creation Splitter", "creationsplitter.json");
      MODEL_MAP.put("Crescent Rose", "crescentrose.json");
      MODEL_MAP.put("Cyber Katana", "cyberkatana.json");
      MODEL_MAP.put("Cyber Mantis Blade", "cybermantisblade.json");
      MODEL_MAP.put("Cyber Sword", "cybersword.json");
      MODEL_MAP.put("Cybernetic Chainsaw Blade", "cyberneticsawblade.json");
      MODEL_MAP.put("Cybernetic Katana", "cybernetickatana.json");
      MODEL_MAP.put("Cybernetic Knife", "cyberneticknife.json");
      MODEL_MAP.put("Dainsleif", "dainsleif.json");
      MODEL_MAP.put("Dark Blade", "dark_blade.json");
      MODEL_MAP.put("Dark Cleaver", "dark_cleaver.json");
      MODEL_MAP.put("Death Knight's Dagger", "death_knight_dagger.json");
      MODEL_MAP.put("Death Knight's Sword", "death_knight_sword.json");
      MODEL_MAP.put("Demigod's Unholy Blade", "demigodsunholyblade.json");
      MODEL_MAP.put("Demigod's Unholy Halberd", "demigodsunholyhalberd.json");
      MODEL_MAP.put("Demon Lord's Great Axe", "demonlordsgreataxe.json");
      MODEL_MAP.put("Demon Lord's Sword", "demonlordsword.json");
      MODEL_MAP.put("Demonic Blade", "demonicblade.json");
      MODEL_MAP.put("Demonic Cleaver", "demoniccleaver.json");
      MODEL_MAP.put("Divine Axe Rhitta", "divineaxerhitta.json");
      MODEL_MAP.put("Divine Justice", "divine_justice.json");
      MODEL_MAP.put("Divine Punisher", "divinepunisher.json");
      MODEL_MAP.put("Divine Reaper", "divine_reaper.json");
      MODEL_MAP.put("Dragon Slaying blade", "dragonslayingblade.json");
      MODEL_MAP.put("Edge Of The Astral Plane", "edgeoftheastralplane.json");
      MODEL_MAP.put("Emberblade", "emberblade.json");
      MODEL_MAP.put("Enigma", "enigma.json");
      MODEL_MAP.put("Epic Sword", "epicsword.json");
      MODEL_MAP.put("Estoc", "estoc.json");
      MODEL_MAP.put("Fallen God's Spear", "fallengodspear.json");
      MODEL_MAP.put("Fallen God's Sword", "fallengodsword.json");
      MODEL_MAP.put("Floral Longsword", "floral_longsword.json");
      MODEL_MAP.put("Floral Sabre", "floral_sabre.json");
      MODEL_MAP.put("Forest Guardian's Glaive", "forest_guardian_glaive.json");
      MODEL_MAP.put("Frost Axe", "frostaxe.json");
      MODEL_MAP.put("Frost Blade", "frostblade.json");
      MODEL_MAP.put("Frost Scythe", "frostscythe.json");
      MODEL_MAP.put("Hearthflame", "hearthflame.json");
      MODEL_MAP.put("Hero Sword", "herosword.json");
      MODEL_MAP.put("Holy Moonlight Sword", "holymoonlightsword.json");
      MODEL_MAP.put("Hornet's Needle", "hornetsneedle.json");
      MODEL_MAP.put("Icewhisper", "icewhisper.json");
      MODEL_MAP.put("Jade Halberd", "jadehalberd.json");
      MODEL_MAP.put("Katana", "katana.json");
      MODEL_MAP.put("Legendary Sword", "legendarysword.json");
      MODEL_MAP.put("Longsword", "longsword.json");
      MODEL_MAP.put("Magi Scythe", "magiscythe.json");
      MODEL_MAP.put("Masamune", "masamune.json");
      MODEL_MAP.put("Mjolnir", "mjolnir.json");
      MODEL_MAP.put("Molten Blade", "moltenblade.json");
      MODEL_MAP.put("Molten Sword", "moltensword.json");
      MODEL_MAP.put("Muramasa", "muramasa.json");
      MODEL_MAP.put("Mystical Spellblade", "mysticalspellblade.json");
      MODEL_MAP.put("Mythic Blade", "mythicblade.json");
      MODEL_MAP.put("Ocean's Rage", "aquantictrident.json");
      MODEL_MAP.put("Partisan", "partisan.json");
      MODEL_MAP.put("Pharaoh's Treasure", "pharaohs_treasure.json");
      MODEL_MAP.put("Pheonix Grace", "pheonixgrace.json");
      MODEL_MAP.put("Plague Longsword", "toxic_longsword.json");
      MODEL_MAP.put("Power Fuse Hammer", "powerfusehammer.json");
      MODEL_MAP.put("Power Fuse Sword", "powerfusesword.json");
      MODEL_MAP.put("Requiem of the Ninth Abyss", "requiem_of_hell.json");
      MODEL_MAP.put("Ribbon Cleaver", "ribboncleaver.json");
      MODEL_MAP.put("Righteous Relic", "righteous_relic.json");
      MODEL_MAP.put("Rivers Of Blood", "riversofblood.json");
      MODEL_MAP.put("Royal Chakram", "royalchakram.json");
      MODEL_MAP.put("Royal Rapier", "royalrapier.json");
      MODEL_MAP.put("Sabre", "sabre.json");
      MODEL_MAP.put("Scissor Blade", "scissorblade.json");
      MODEL_MAP.put("Sculk Cleaver", "sculkcleaver.json");
      MODEL_MAP.put("Sculk Scythe", "sculkscythe.json");
      MODEL_MAP.put("Sculk Sword", "sculksword.json");
      MODEL_MAP.put("Sentinel's Will", "sentinels_will.json");
      MODEL_MAP.put("Silverine Blade", "silverine_blade.json");
      MODEL_MAP.put("Soul Claws", "soulclaws.json");
      MODEL_MAP.put("Soul Collector", "soul_collector.json");
      MODEL_MAP.put("Soul Devourer", "soul_devourer.json");
      MODEL_MAP.put("Soul Edge", "souledge.json");
      MODEL_MAP.put("Soul Harvester", "soulharvester.json");
      MODEL_MAP.put("Soul Stealer", "soulstealer.json");
      MODEL_MAP.put("Soulrender", "soulrender.json");
      MODEL_MAP.put("Star's Edge", "stars_edge.json");
      MODEL_MAP.put("Steel Sword", "steelsword.json");
      MODEL_MAP.put("Stop Sign", "stop_sign.json");
      MODEL_MAP.put("Storm Bringer", "stormbringer.json");
      MODEL_MAP.put("Storm's Edge", "storms_edge.json");
      MODEL_MAP.put("Sunbreak", "sunbreak.json");
      MODEL_MAP.put("Tengen's Blade", "tengensblade.json");
      MODEL_MAP.put("Terra Blade", "terrablade.json");
      MODEL_MAP.put("Thousand Demon Daggers", "thousanddemondaggers.json");
      MODEL_MAP.put("Thunder Bringer", "thunderbringer.json");
      MODEL_MAP.put("Thunderbrand", "thunderbrand.json");
      MODEL_MAP.put("True Excalibur", "excalibur.json");
      MODEL_MAP.put("Vampiric Needle", "vampiricneedle.json");
      MODEL_MAP.put("Wakizashi", "wakizashi.json");
      MODEL_MAP.put("Watcher Claymore", "watcher_claymore.json");
      MODEL_MAP.put("Watching Warglaive", "watching_warglaive.json");
      MODEL_MAP.put("Waxweaver", "waxweaver.json");
      MODEL_MAP.put("Whisperwind", "whisperwind.json");
      MODEL_MAP.put("Wickpiercer", "wickpiercer.json");
      MODEL_MAP.put("Wraith Scythe", "greenscythe.json");
      MODEL_MAP.put("Yoru", "yoru.json");
   }

   public record MeshQuad(
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      float x3,
      float y3,
      float z3,
      float nx,
      float ny,
      float nz,
      float u0,
      float v0,
      float u1,
      float v1
   ) {
      public MeshQuad {
      }
   }

   public static final class SwordMesh {
      public final String texturePath;
      public final Sword3DModelRenderer.MeshQuad[] quads;

      public SwordMesh(String texturePath, Sword3DModelRenderer.MeshQuad[] quads) {
         this.texturePath = texturePath;
         this.quads = quads;
      }
   }

   private record TransformedQuad(
      float sx0,
      float sy0,
      float sx1,
      float sy1,
      float sx2,
      float sy2,
      float sx3,
      float sy3,
      float u0,
      float v0,
      float u1,
      float v1,
      float depth,
      int color
   ) {
      private TransformedQuad {
      }
   }
}
