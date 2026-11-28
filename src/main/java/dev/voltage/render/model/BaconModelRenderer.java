package dev.voltage.render.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.voltage.Voltage;
import dev.voltage.modules.impl.render.CustomModels;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;

public final class BaconModelRenderer {
   private static final int HEAD = 0;
   private static final int LEFT_ARM = 1;
   private static final int RIGHT_ARM = 2;
   private static final int LEFT_LEG = 3;
   private static final int RIGHT_LEG = 4;
   private static final int BODY = 5;
   private static final int BONE_COUNT = 6;
   private static final float[][] PIVOTS = new float[][]{
      {0.0F, 0.0F, 0.0F}, {0.3125F, 0.125F, 0.0F}, {-0.3125F, 0.125F, 0.0F}, {0.11875F, 0.75F, 0.0F}, {-0.11875F, 0.75F, 0.0F}, {0.0F, 0.0F, 0.0F}
   };
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/entity/bacon.png");
   private static final RenderType TYPE_CUTOUT = RenderTypes.entityCutout(TEXTURE);
   private static final RenderType TYPE_TRANSLUCENT = RenderTypes.entityTranslucentCullItemTarget(TEXTURE);
   private static final BaconModelRenderer.Part[] PARTS = loadParts();
   private static final Map<AvatarRenderState, BaconModelRenderer.Motion> MOTION = Collections.synchronizedMap(new WeakHashMap<>());

   private BaconModelRenderer() {
   }

   public static void updateMotion(Avatar entity, AvatarRenderState state) {
      MOTION.put(state, new BaconModelRenderer.Motion((float)entity.getDeltaMovement().y, entity.onGround()));
   }

   public static void submitThirdPerson(AvatarRenderState state, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, int color) {
      CustomModels module = CustomModels.INSTANCE;
      float scale = module == null ? 1.0F : module.modelScale();
      BaconModelRenderer.BonePose[] animation = createAnimation(state, module != null && module.animations());
      RenderType type = ARGB.alpha(color) < 255 ? TYPE_TRANSLUCENT : TYPE_CUTOUT;
      collector.submitCustomGeometry(poses, type, (pose, consumer) -> emitAll(pose, consumer, animation, light, overlay, color, scale));
   }

   private static BaconModelRenderer.BonePose[] createAnimation(AvatarRenderState state, boolean animate) {
      BaconModelRenderer.BonePose[] poses = new BaconModelRenderer.BonePose[6];

      for (int i = 0; i < poses.length; i++) {
         poses[i] = new BaconModelRenderer.BonePose();
      }

      poses[0].rx = state.xRot * (float) (Math.PI / 180.0);
      poses[0].ry = state.yRot * (float) (Math.PI / 180.0);
      if (!animate) {
         return poses;
      }

      float speed = Mth.clamp(state.walkAnimationSpeed, 0.0F, 1.0F);
      float phase = state.walkAnimationPos * 0.6662F;
      float stride = 1.45F * speed;
      poses[2].rx = Mth.cos(phase + (float) Math.PI) * stride;
      poses[1].rx = Mth.cos(phase) * stride;
      poses[4].rx = Mth.cos(phase) * stride;
      poses[3].rx = Mth.cos(phase + (float) Math.PI) * stride;
      float idle = Mth.sin(state.ageInTicks * 0.067F) * 0.035F;
      poses[2].rz = 0.055F + idle;
      poses[1].rz = -0.055F - idle;
      poses[2].rx = poses[2].rx + Mth.sin(state.ageInTicks * 0.09F) * 0.025F;
      poses[1].rx = poses[1].rx - Mth.sin(state.ageInTicks * 0.09F) * 0.025F;
      BaconModelRenderer.Motion motion = MOTION.get(state);
      if (motion != null && !motion.onGround && !state.isFallFlying && state.swimAmount <= 0.0F) {
         float airborne = Mth.clamp(Math.abs(motion.vertical) * 2.5F + 0.25F, 0.25F, 0.75F);
         poses[2].rx -= airborne;
         poses[1].rx -= airborne;
         poses[4].rx = 0.2F;
         poses[3].rx = -0.2F;
      }

      if (state.isCrouching) {
         poses[5].rx = 0.35F;
         poses[5].dy = 0.12F;
         poses[0].dy = 0.12F;
         poses[2].rx += 0.3F;
         poses[1].rx += 0.3F;
         poses[4].dy = 0.12F;
         poses[3].dy = 0.12F;
      }

      if (state.attackTime > 0.0F) {
         float swing = Mth.sin(Mth.sqrt(state.attackTime) * (float) (Math.PI * 2));
         float finish = Mth.sin(state.attackTime * (float) Math.PI);
         int attackBone = state.attackArm == HumanoidArm.LEFT ? 1 : 2;
         poses[attackBone].rx -= swing * 1.15F + finish * 0.55F;
         poses[attackBone].ry += (attackBone == 2 ? -1.0F : 1.0F) * finish * 0.25F;
      }

      return poses;
   }

   private static void emitAll(Pose base, VertexConsumer consumer, BaconModelRenderer.BonePose[] animation, int light, int overlay, int color, float scale) {
      for (BaconModelRenderer.Part part : PARTS) {
         emitPart(base, consumer, part, animation[part.bone], light, overlay, color, scale, false);
      }
   }

   private static void emitPart(
      Pose base,
      VertexConsumer consumer,
      BaconModelRenderer.Part part,
      BaconModelRenderer.BonePose transform,
      int light,
      int overlay,
      int color,
      float scale,
      boolean mirrorX
   ) {
      float[] pivot = PIVOTS[part.bone];
      float[] out = new float[3];
      float[] normal = new float[3];
      int vertexOffset = 0;

      for (int triangle = 0; triangle < part.triangles; triangle++) {
         rotateNormal(part.normals, triangle * 3, transform, normal);
         if (mirrorX) {
            normal[0] = -normal[0];
         }

         for (int corner = 0; corner < 4; corner++) {
            int var10000;
            if (mirrorX) {
               switch (corner) {
                  case 0:
                     var10000 = 0;
                     break;
                  case 1:
                     var10000 = 2;
                     break;
                  default:
                     var10000 = 1;
               }
            } else {
               var10000 = Math.min(corner, 2);
            }

            int sourceCorner = var10000;
            int offset = vertexOffset + sourceCorner * 5;
            transformPoint(part.vertices[offset], part.vertices[offset + 1], part.vertices[offset + 2], pivot, transform, scale, mirrorX, out);
            consumer.addVertex(base, out[0], out[1], out[2])
               .setColor(color)
               .setUv(part.vertices[offset + 3], part.vertices[offset + 4])
               .setOverlay(overlay)
               .setLight(light)
               .setNormal(base, normal[0], normal[1], normal[2]);
         }

         vertexOffset += 15;
      }
   }

   private static void transformPoint(float x, float y, float z, float[] pivot, BaconModelRenderer.BonePose pose, float scale, boolean mirrorX, float[] out) {
      x -= pivot[0];
      y -= pivot[1];
      z -= pivot[2];
      float sin = Mth.sin(pose.rx);
      float cos = Mth.cos(pose.rx);
      float nextY = y * cos - z * sin;
      z = y * sin + z * cos;
      y = nextY;
      sin = Mth.sin(pose.ry);
      cos = Mth.cos(pose.ry);
      float nextX = x * cos + z * sin;
      z = -x * sin + z * cos;
      x = nextX;
      sin = Mth.sin(pose.rz);
      cos = Mth.cos(pose.rz);
      nextX = x * cos - y * sin;
      y = x * sin + y * cos;
      x = nextX;
      x = (x + pivot[0] + pose.dx) * scale;
      float absoluteY = y + pivot[1] + pose.dy;
      y = mirrorX ? absoluteY * scale : 1.5F + (absoluteY - 1.5F) * scale;
      z = (z + pivot[2] + pose.dz) * scale;
      out[0] = mirrorX ? -x : x;
      out[1] = y;
      out[2] = z;
   }

   private static void rotateNormal(float[] values, int offset, BaconModelRenderer.BonePose pose, float[] out) {
      float x = values[offset];
      float y = values[offset + 1];
      float z = values[offset + 2];
      float sin = Mth.sin(pose.rx);
      float cos = Mth.cos(pose.rx);
      float nextY = y * cos - z * sin;
      z = y * sin + z * cos;
      y = nextY;
      sin = Mth.sin(pose.ry);
      cos = Mth.cos(pose.ry);
      float nextX = x * cos + z * sin;
      z = -x * sin + z * cos;
      x = nextX;
      sin = Mth.sin(pose.rz);
      cos = Mth.cos(pose.rz);
      out[0] = x * cos - y * sin;
      out[1] = x * sin + y * cos;
      out[2] = z;
   }

   private static BaconModelRenderer.Part[] loadParts() {
      String path = "/assets/voltage/models/entity/bacon.a26mesh";

      try (InputStream raw = BaconModelRenderer.class.getResourceAsStream(path)) {
         if (raw == null) {
            throw new IOException("Missing " + path);
         }

         try (DataInputStream input = new DataInputStream(new BufferedInputStream(raw))) {
            if (input.readInt() != 1093809730 || input.readInt() != 1) {
               throw new IOException("Unsupported Bacon mesh header");
            }

            BaconModelRenderer.Part[] result = new BaconModelRenderer.Part[input.readInt()];

            for (int index = 0; index < result.length; index++) {
               int bone = input.readUnsignedByte();
               int triangles = input.readInt();
               float[] vertices = new float[triangles * 15];
               float[] normals = new float[triangles * 3];

               for (int triangle = 0; triangle < triangles; triangle++) {
                  int vertexOffset = triangle * 15;

                  for (int value = 0; value < 15; value++) {
                     vertices[vertexOffset + value] = input.readFloat();
                  }

                  int normalOffset = triangle * 3;
                  normals[normalOffset] = input.readFloat();
                  normals[normalOffset + 1] = input.readFloat();
                  normals[normalOffset + 2] = input.readFloat();
               }

               result[index] = new BaconModelRenderer.Part(bone, triangles, vertices, normals);
            }

            return result;
         }
      } catch (IOException exception) {
         Voltage.LOGGER.error("Failed to load optimized Bacon model", exception);
         return new BaconModelRenderer.Part[0];
      }
   }

   private static final class BonePose {
      private static final BaconModelRenderer.BonePose IDENTITY = new BaconModelRenderer.BonePose();
      private float rx;
      private float ry;
      private float rz;
      private float dx;
      private float dy;
      private float dz;
   }

   private record Motion(float vertical, boolean onGround) {
      private Motion {
      }
   }

   private record Part(int bone, int triangles, float[] vertices, float[] normals) {
      private Part {
      }
   }
}
