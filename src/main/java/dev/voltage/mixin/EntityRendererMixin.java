package dev.voltage.mixin;

import dev.voltage.modules.impl.render.FullBright;
import dev.voltage.modules.impl.render.Nametags;
import dev.voltage.modules.impl.render.Removals;
import dev.voltage.render.esp.ShaderEspGlow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin extends Object {
   @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
   private void onShouldShowName(Entity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
      if (Nametags.INSTANCE != null && Nametags.INSTANCE.isEnabled()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
   private void voltage$cancelExtractShadow(CallbackInfo ci) {
      if (Removals.INSTANCE != null && Removals.INSTANCE.isEnabled("Тени")) {
         ci.cancel();
      }
   }

   @Redirect(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I")
   )
   private int voltage$espGlowColor(Entity entity) {
      if (ShaderEspGlow.shouldGlow(entity)) {
         return ShaderEspGlow.colorFor(entity);
      }

      return entity.getTeamColor();
   }

   @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
   private void voltage$boostEntityLightCoords(Entity entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
      FullBright fullBright = FullBright.get();
      if (fullBright != null && fullBright.isActiveOrTransitioning()) {
         int original = (Integer)cir.getReturnValue();
         int block = LightCoordsUtil.block(original);
         int sky = LightCoordsUtil.sky(original);
         if (fullBright.isAdaptive()) {
            Minecraft mc = Minecraft.getInstance();
            if (entity != null) {
               Vec3 camPos = mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null
                  ? mc.gameRenderer.mainCamera().position()
                  : (mc.player != null ? mc.player.position() : null);
               if (camPos != null) {
                  float dist = (float)Math.sqrt(entity.distanceToSqr(camPos));
                  float radius = fullBright.getAnimatedRadius();
                  if (dist < radius) {
                     float factor = fullBright.getAnimatedFactor();
                     float inten = fullBright.getAnimatedIntensity();
                     float ratio = dist / radius;
                     float smooth = 0.5F * (1.0F + (float)Math.cos(Math.PI * ratio));
                     int extra = Math.round(15.0F * Math.min(1.0F, inten / 15.0F) * smooth * factor);
                     block = Math.min(15, block + extra);
                     sky = Math.min(15, sky + extra);
                     cir.setReturnValue(LightCoordsUtil.pack(block, sky));
                  }
               }
            }
         } else {
            cir.setReturnValue(15728880);
         }
      }
   }
}
