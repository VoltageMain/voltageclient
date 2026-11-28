package dev.voltage.mixin;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.render.SwingAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.Entity;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
   protected LivingEntityMixin() {
      super(null, null);
   }
   @Inject(method = "getCurrentSwingDuration", at = @At("HEAD"), cancellable = true)
   private void onGetCurrentSwingDuration(CallbackInfoReturnable<Integer> cir) {
      LivingEntity entity = (LivingEntity)(Object)this;
      Minecraft mc = Minecraft.getInstance();
      if (entity == mc.player && SwingAnimations.INSTANCE != null && SwingAnimations.INSTANCE.isEnabled()) {
         if (SwingAnimations.INSTANCE.onlyAura.get() && !Aura.canAttack) {
            return;
         }

         cir.setReturnValue(SwingAnimations.INSTANCE.swingSpeed.get().intValue());
      }
   }
}
