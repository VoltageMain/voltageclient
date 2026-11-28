package dev.voltage.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.render.SwingAnimations;
import dev.voltage.modules.impl.render.ViewModel;
import dev.voltage.modules.impl.render.emotes.CigarEmote;
import dev.voltage.modules.impl.render.emotes.EmoteProps;
import dev.voltage.render.hands.HandRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin extends Object {
   @Shadow
   private void renderPlayerArm(PoseStack poseStack, SubmitNodeCollector collector, int light, float equipProgress, float swingProgress, HumanoidArm arm) {
   }

   /** Первая личность эмуации: подменяет руки на сигарету и зажигалку, не трогая инвентарь. */
   @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
   private void onSubmitEmoteHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int packedLight, CallbackInfo ci) {
      if (!CigarEmote.isActive()) {
         return;
      }

      HumanoidArm main = player.getMainArm();
      this.emoteHand(player, partialTick, true, main, poseStack, collector, packedLight);
      if (CigarEmote.lightValue(partialTick) > 0.01F) {
         this.emoteHand(player, partialTick, false, main.getOpposite(), poseStack, collector, packedLight);
      }

      ci.cancel();
   }

   private void emoteHand(LocalPlayer player, float delta, boolean cigarette, HumanoidArm arm, PoseStack matrices, SubmitNodeCollector collector, int packedLight) {
      int sign = arm == HumanoidArm.RIGHT ? 1 : -1;
      float pose = cigarette ? CigarEmote.raise(delta) : CigarEmote.lightValue(delta);
      matrices.pushPose();
      float breath = (float)Math.sin((player.tickCount + delta) * 0.09) * 0.004F;
      matrices.translate(sign * -0.24 * pose, (cigarette ? 0.18F : 0.09F) * pose + breath, (cigarette ? -0.14F : -0.2F) * pose);
      matrices.mulPose(Axis.ZP.rotationDegrees(sign * -8 * pose));
      if (!cigarette) {
         matrices.translate(0.0, -0.8 * (1.0F - pose), 0.0);
      }

      if (!player.isInvisible()) {
         matrices.pushPose();
         matrices.scale(0.83F, 0.83F, 0.83F);
         this.renderPlayerArm(matrices, collector, packedLight, 0.0F, 0.0F, arm);
         matrices.popPose();
      }

      matrices.translate(sign * (cigarette ? 0.38F : 0.34F), cigarette ? -0.27F : -0.34F, -0.68F);
      matrices.mulPose(Axis.YP.rotationDegrees(sign * (cigarette ? 55.0F : 8.0F)));
      matrices.mulPose(Axis.XP.rotationDegrees(cigarette ? -8.0F : -5.0F));
      float scale = cigarette ? 0.45F : 0.5F;
      matrices.scale(scale, scale, scale);
      this.renderItem(
         (LivingEntity)player,
         cigarette ? EmoteProps.CIGARETTE : EmoteProps.LIGHTER,
         arm == HumanoidArm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
         matrices,
         collector,
         packedLight
      );
      matrices.popPose();
   }

   @Shadow
   public abstract void renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, PoseStack poseStack, SubmitNodeCollector collector, int packedLight);

   @Inject(method = "submitArmWithItem", at = @At("HEAD"))
   private void onSubmitArmWithItemHead(
      AbstractClientPlayer player,
      float tickDelta,
      float pitch,
      InteractionHand hand,
      float swingProgress,
      ItemStack stack,
      float equipProgress,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light,
      CallbackInfo ci
   ) {
      HandRenderState.setRenderingHand(true);
   }

   @Inject(method = "submitArmWithItem", at = @At("RETURN"))
   private void onSubmitArmWithItemReturn(
      AbstractClientPlayer player,
      float tickDelta,
      float pitch,
      InteractionHand hand,
      float swingProgress,
      ItemStack stack,
      float equipProgress,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light,
      CallbackInfo ci
   ) {
      HandRenderState.setRenderingHand(false);
   }

   @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = Shift.AFTER))
   private void onSubmitArmWithItem(
      AbstractClientPlayer player,
      float tickDelta,
      float pitch,
      InteractionHand hand,
      float swingProgress,
      ItemStack stack,
      float equipProgress,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light,
      CallbackInfo ci
   ) {
      if (ViewModel.INSTANCE != null && ViewModel.INSTANCE.shouldApplyOffsets()) {
         ViewModel.INSTANCE.applyHandPosition(matrices, hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite());
      }
   }

   @Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true)
   private void onApplySwingOffset(PoseStack poseStack, HumanoidArm arm, float swingProgress, CallbackInfo ci) {
      if (SwingAnimations.INSTANCE != null && SwingAnimations.INSTANCE.isEnabled()) {
         if (SwingAnimations.INSTANCE.onlyAura.get() && !Aura.canAttack) {
            return;
         }

         SwingAnimations.INSTANCE.applyCustomSwing(poseStack, arm, swingProgress);
         ci.cancel();
      }
   }

   @Inject(method = "applyItemArmTransform", at = @At("HEAD"), cancellable = true)
   private void onApplyEquipOffset(PoseStack poseStack, HumanoidArm arm, float equipProgress, CallbackInfo ci) {
      if (SwingAnimations.INSTANCE != null && SwingAnimations.INSTANCE.isEnabled()) {
         if (SwingAnimations.INSTANCE.onlyAura.get() && !Aura.canAttack) {
            return;
         }

         int side = arm == HumanoidArm.RIGHT ? 1 : -1;
         poseStack.translate(side * 0.56F, -0.52F, -0.72F);
         ci.cancel();
      }
   }
}
