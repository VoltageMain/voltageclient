package dev.voltage.mixin;

import dev.voltage.modules.impl.movement.FreeCam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin extends Object {
   @Inject(method = "extractVisibleEntities", at = @At("TAIL"))
   private void voltage$extractFreeCamBody(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
      FreeCam freeCam = FreeCam.INSTANCE;
      if (freeCam != null && freeCam.isEnabled()) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         ClientLevel level = mc.level;
         if (player != null && level != null && !player.isRemoved()) {
            Vec3 cameraPos = camera.position();
            LevelExtractor self = (LevelExtractor)(Object)this;
            if (self.isEntityVisible(player, frustum, cameraPos.x(), cameraPos.y(), cameraPos.z())) {
               float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
               EntityRenderState state = mc.getEntityRenderDispatcher().extractEntity(player, partialTick);
               if (state != null) {
                  state.nameTag = null;
                  state.scoreText = null;
               }

               output.entityRenderStates.add(state);
            }
         }
      }
   }
}
