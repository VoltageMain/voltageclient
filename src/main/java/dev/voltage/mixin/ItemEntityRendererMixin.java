package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.modules.impl.render.ItemPhysics;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.entity.EntityRenderer;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin extends EntityRenderer {
   protected ItemEntityRendererMixin() {
      super(null);
   }
   @Unique
   private final Map<Integer, ItemEntityRendererMixin.ItemMotion> voltage$itemMotion = new HashMap<>();
   @Unique
   private final Map<ItemEntityRenderState, ItemEntityRendererMixin.ItemMotion> voltage$renderMotion = new WeakHashMap<>();
   @Unique
   private ItemEntityRendererMixin.ItemMotion voltage$currentMotion;

   @Inject(
      method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
      at = @At("TAIL")
   )
   private void voltage$updateItemPhysics(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
      ItemPhysics module = ItemPhysics.INSTANCE;
      if (module != null && module.isEnabled()) {
         ItemEntityRendererMixin.ItemMotion motion = this.voltage$itemMotion
            .computeIfAbsent(entity.getId(), id -> new ItemEntityRendererMixin.ItemMotion(id));
         float age = state.ageInTicks;
         float frameDelta = motion.lastAge < 0.0F ? 0.0F : Mth.clamp(age - motion.lastAge, 0.0F, 1.5F);
         motion.lastAge = age;
         boolean grounded = entity.onGround();
         if (!grounded) {
            motion.groundBlend = Math.max(0.0F, motion.groundBlend - frameDelta * 0.28F);
            if (module.airRotation()) {
               double horizontal = entity.getDeltaMovement().horizontalDistance();
               float speed = module.rotationSpeed();
               motion.pitch += frameDelta * speed * (8.0F + (float)horizontal * 55.0F);
               motion.roll = motion.roll + frameDelta * speed * (4.0F + (float)Math.abs(entity.getDeltaMovement().y) * 38.0F) * motion.rollDirection;
               motion.yaw = motion.yaw + frameDelta * speed * 2.2F * motion.yawDirection;
            }
         } else {
            float smoothing = 1.0F - (float)Math.pow(1.0F - module.landingSmoothness(), Math.max(frameDelta, 0.05F));
            motion.groundBlend = Mth.lerp(smoothing, motion.groundBlend, 1.0F);
            motion.pitch = approachAngle(motion.pitch, 90.0F, smoothing);
            motion.roll = approachAngle(motion.roll, 0.0F, smoothing);
            if (!module.randomYaw()) {
               motion.yaw = approachAngle(motion.yaw, 0.0F, smoothing);
            }
         }

         this.voltage$renderMotion.put(state, motion);
         if (!module.vanillaBob()) {
            state.bobOffset = -state.ageInTicks / 10.0F;
         }

         long nowMs = System.currentTimeMillis();
         motion.lastSeenMs = nowMs;
         if (this.voltage$itemMotion.size() > 128) {
            this.voltage$itemMotion.entrySet().removeIf(entry -> entry.getKey() != entity.getId() && nowMs - entry.getValue().lastSeenMs > 8000L);
         }
      } else {
         this.voltage$renderMotion.remove(state);
      }
   }

   @Inject(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At("HEAD")
   )
   private void voltage$selectItemMotion(
      ItemEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState, CallbackInfo ci
   ) {
      this.voltage$currentMotion = this.voltage$renderMotion.get(state);
   }

   @Redirect(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V")
   )
   private void voltage$replaceVanillaSpin(PoseStack poseStack, Quaternionfc vanillaRotation) {
      ItemPhysics module = ItemPhysics.INSTANCE;
      if (module == null || !module.isEnabled() || this.voltage$currentMotion == null) {
         poseStack.mulPose(vanillaRotation);
      }
   }

   @Inject(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V"
      )
   )
   private void voltage$applyItemOrientation(
      ItemEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState, CallbackInfo ci
   ) {
      ItemPhysics module = ItemPhysics.INSTANCE;
      ItemEntityRendererMixin.ItemMotion motion = this.voltage$currentMotion;
      if (module != null && module.isEnabled() && motion != null) {
         if (motion.groundBlend > 0.0F) {
            AABB box = state.item.getModelBoundingBox();
            float vanillaLift = (float)(-box.minY + 0.1625);
            float restingLift = (float)(Math.max(0.025, box.getZsize() * 0.5) + 0.0125);
            poseStack.translate(0.0F, (restingLift - vanillaLift) * motion.groundBlend, 0.0F);
         }

         poseStack.mulPose(Axis.YP.rotationDegrees(motion.yaw));
         poseStack.mulPose(Axis.XP.rotationDegrees(motion.pitch));
         poseStack.mulPose(Axis.ZP.rotationDegrees(motion.roll));
      }
   }

   @Unique
   private static float approachAngle(float current, float target, float factor) {
      return current + Mth.wrapDegrees(target - current) * Mth.clamp(factor, 0.0F, 1.0F);
   }

   @Unique
   private static final class ItemMotion {
      private float pitch;
      private float yaw;
      private float roll;
      private float groundBlend;
      private float lastAge = -1.0F;
      private long lastSeenMs = System.currentTimeMillis();
      private final float rollDirection;
      private final float yawDirection;

      private ItemMotion(int seed) {
         int hash = seed * 1103515245 + 12345;
         this.yaw = Math.floorMod(hash, 360);
         this.pitch = Math.floorMod(hash >>> 8, 360);
         this.roll = Math.floorMod(hash >>> 16, 360);
         this.rollDirection = (hash & 1) == 0 ? 1.0F : -1.0F;
         this.yawDirection = (hash & 2) == 0 ? 1.0F : -1.0F;
      }
   }
}
