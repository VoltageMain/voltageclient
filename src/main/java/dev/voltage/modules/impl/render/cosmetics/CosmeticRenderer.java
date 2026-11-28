package dev.voltage.modules.impl.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class CosmeticRenderer {
   private CosmeticRenderer() {
   }

   public static void submit(PoseStack poses, SubmitNodeCollector collector, int light, HumanoidModel<?> model) {
      CosmeticCatalog catalog = CosmeticCatalog.INSTANCE;
      submitEntry(catalog.equipped(CosmeticCategory.BACK), poses, collector, light, model);
      submitEntry(catalog.equipped(CosmeticCategory.WINGS), poses, collector, light, model);
      submitEntry(catalog.equipped(CosmeticCategory.HATS), poses, collector, light, model);
      submitEntry(catalog.equipped(CosmeticCategory.PETS), poses, collector, light, model);
   }

   private static void submitEntry(
      CosmeticEntry entry, PoseStack poses, SubmitNodeCollector collector, int light, HumanoidModel<?> model
   ) {
      if (entry == null) {
         return;
      }

      BedrockModel mesh = entry.model();
      Identifier texture = entry.textureId();
      if (mesh == null || mesh.roots.isEmpty() || texture == null) {
         return;
      }

      poses.pushPose();
      float offset = applySlot(entry.slot(), model, poses);
      poses.mulPose(Axis.ZP.rotationDegrees(180.0F));
      poses.translate(entry.x(), entry.y() + offset, entry.z());
      if (entry.yaw() != 0.0F) {
         poses.mulPose(Axis.YP.rotationDegrees(entry.yaw()));
      }

      if (entry.pitch() != 0.0F) {
         poses.mulPose(Axis.XP.rotationDegrees(entry.pitch()));
      }

      if (entry.roll() != 0.0F) {
         poses.mulPose(Axis.ZP.rotationDegrees(entry.roll()));
      }

      poses.scale(entry.scaleX(), entry.scaleY(), entry.scaleZ());
      CosmeticAnimation animation = entry.animation();
      float animationTime = entry.animationTime();
      collector.submitCustomGeometry(
         poses,
         RenderTypes.entityTranslucent(texture),
         (pose, consumer) -> renderMesh(mesh, pose, consumer, light, animation, animationTime)
      );
      poses.popPose();
   }

   private static float applySlot(CosmeticSlot slot, HumanoidModel<?> model, PoseStack poses) {
      if (model == null) {
         return 0.0F;
      }

      ModelPart part = switch (slot) {
         case HEAD -> model.head;
         case BODY -> model.body;
         case RIGHT_ARM -> model.rightArm;
         case LEFT_ARM -> model.leftArm;
         case RIGHT_LEG -> model.rightLeg;
         case LEFT_LEG -> model.leftLeg;
         default -> null;
      };
      if (part != null) {
         part.translateAndRotate(poses);
      }

      return switch (slot) {
         case BODY -> -0.3F;
         case RIGHT_ARM, LEFT_ARM -> -0.25F;
         case RIGHT_LEG, LEFT_LEG -> -0.35F;
         case ABOVE_HEAD -> 0.75F;
         default -> 0.0F;
      };
   }

   private static void renderMesh(
      BedrockModel mesh, PoseStack.Pose base, VertexConsumer consumer, int light, CosmeticAnimation animation, float animationTime
   ) {
      PoseStack local = new PoseStack();
      local.last().set(base);

      for (BedrockModel.Bone bone : mesh.roots) {
         renderBone(bone, local, consumer, light, animation, animationTime);
      }
   }

   private static void renderBone(
      BedrockModel.Bone bone, PoseStack poses, VertexConsumer consumer, int light, CosmeticAnimation animation, float animationTime
   ) {
      float poseX = 0.0F;
      float poseY = 0.0F;
      float poseZ = 0.0F;
      float rotationX = bone.rotationX;
      float rotationY = bone.rotationY;
      float rotationZ = bone.rotationZ;
      float scaleX = 1.0F;
      float scaleY = 1.0F;
      float scaleZ = 1.0F;
      if (animation != null) {
         CosmeticAnimation.BoneTrack track = animation.track(bone.name);
         if (track != null) {
            float[] value = new float[3];
            if (!track.rotation.isEmpty()) {
               CosmeticAnimation.sample(track.rotation, animationTime, value);
               rotationX += (float)Math.toRadians(-value[0]);
               rotationY += (float)Math.toRadians(-value[1]);
               rotationZ += (float)Math.toRadians(value[2]);
            }

            if (!track.position.isEmpty()) {
               CosmeticAnimation.sample(track.position, animationTime, value);
               poseX += value[0];
               poseY += value[1];
               poseZ += value[2];
            }

            if (!track.scale.isEmpty()) {
               CosmeticAnimation.sample(track.scale, animationTime, value);
               scaleX *= value[0];
               scaleY *= value[1];
               scaleZ *= value[2];
            }
         }
      }

      poses.pushPose();
      poses.translate(-poseX / 16.0F, poseY / 16.0F, poseZ / 16.0F);
      poses.translate(bone.pivotX / 16.0F, bone.pivotY / 16.0F, bone.pivotZ / 16.0F);
      if (rotationZ != 0.0F) {
         poses.mulPose(Axis.ZP.rotation(rotationZ));
      }

      if (rotationY != 0.0F) {
         poses.mulPose(Axis.YP.rotation(rotationY));
      }

      if (rotationX != 0.0F) {
         poses.mulPose(Axis.XP.rotation(rotationX));
      }

      poses.scale(scaleX, scaleY, scaleZ);
      poses.translate(-bone.pivotX / 16.0F, -bone.pivotY / 16.0F, -bone.pivotZ / 16.0F);

      for (BedrockModel.Cube cube : bone.cubes) {
         renderCube(cube, poses, consumer, light);
      }

      for (BedrockModel.Bone child : bone.children) {
         renderBone(child, poses, consumer, light, animation, animationTime);
      }

      poses.popPose();
   }

   private static void renderCube(BedrockModel.Cube cube, PoseStack poses, VertexConsumer consumer, int light) {
      poses.pushPose();
      poses.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
      if (cube.rotationZ != 0.0F) {
         poses.mulPose(Axis.ZP.rotation(cube.rotationZ));
      }

      if (cube.rotationY != 0.0F) {
         poses.mulPose(Axis.YP.rotation(cube.rotationY));
      }

      if (cube.rotationX != 0.0F) {
         poses.mulPose(Axis.XP.rotation(cube.rotationX));
      }

      poses.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
      PoseStack.Pose pose = poses.last();

      for (BedrockModel.Quad quad : cube.quads) {
         if (quad == null) {
            continue;
         }

         for (BedrockModel.Vertex vertex : quad.vertices) {
            consumer.addVertex(pose, vertex.x, vertex.y, vertex.z)
               .setColor(-1)
               .setUv(vertex.u, vertex.v)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setLight(light)
               .setNormal(pose, quad.nx, quad.ny, quad.nz);
         }
      }

      poses.popPose();
   }
}
