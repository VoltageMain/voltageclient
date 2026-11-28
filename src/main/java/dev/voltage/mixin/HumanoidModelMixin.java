package dev.voltage.mixin;

import dev.voltage.modules.impl.render.NarutoRun;
import dev.voltage.modules.impl.render.emotes.CigarEmote;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.EntityModel;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin extends EntityModel {
   protected HumanoidModelMixin() {
      super(null);
   }
   @Shadow
   @Final
   public ModelPart head;
   @Shadow
   @Final
   public ModelPart hat;
   @Shadow
   @Final
   public ModelPart body;
   @Shadow
   @Final
   public ModelPart rightArm;
   @Shadow
   @Final
   public ModelPart leftArm;
   @Shadow
   @Final
   public ModelPart rightLeg;
   @Shadow
   @Final
   public ModelPart leftLeg;

   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
   private void narutoRun$applyAnimations(HumanoidRenderState state, CallbackInfo ci) {
      if (NarutoRun.INSTANCE != null && NarutoRun.INSTANCE.isEnabled()) {
         NarutoRun.INSTANCE.applyAnimations(this.head, this.hat, this.body, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg, state);
      }

      if (CigarEmote.isActive() && CigarEmote.isLocalAvatar(state)) {
         float delta = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
         boolean right = state.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT;
         ModelPart main = right ? this.rightArm : this.leftArm;
         ModelPart off = right ? this.leftArm : this.rightArm;
         float raise = CigarEmote.raise(delta);
         float light = CigarEmote.lightValue(delta);
         int sign = right ? 1 : -1;
         main.xRot = -0.25F + (-1.7F + this.head.xRot * 0.4F) * raise;
         main.yRot = -sign * 0.25F * raise;
         main.zRot = sign * 0.16F * raise;
         if (light > 0.01F) {
            off.xRot = -1.55F * light;
            off.yRot = sign * 0.35F * light;
            off.zRot = -sign * 0.25F * light;
         }
      }
   }
}
