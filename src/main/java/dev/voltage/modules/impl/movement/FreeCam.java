package dev.voltage.modules.impl.movement;

import com.mojang.authlib.GameProfile;
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.phys.Vec3;

public class FreeCam extends Module {
   public static FreeCam INSTANCE;
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Основное", 1.0, 0.2, 5.0, 0.1));
   private final SliderSetting vSpeed = this.setting(new SliderSetting("Верт. скорость", "Основное", 0.8, 0.2, 4.0, 0.1));
   private final SliderSetting returnAnimation = this.setting(new SliderSetting("Анимация возврата", "Анимация", 300.0, 0.0, 1500.0, 25.0));
   private final BooleanSetting showCoords = this.setting(new BooleanSetting("Координаты", "Основное", true));
   private FreeCam.FreeCamCameraEntity cameraPlayer;
   private Entity previousCameraEntity;
   private Vec3 anchor;
   private boolean returning;
   private long returnStartedAt;
   private long returnDuration;
   private Vec3 returnFrom;
   private float returnYaw;
   private float returnPitch;

   public FreeCam() {
      super("FreeCam", "Свободная камера без фантомов и дубликатов", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level instanceof ClientLevel level) {
         LocalPlayer var4 = mc.player;
         this.anchor = var4.position();
         this.previousCameraEntity = mc.getCameraEntity();
         this.cameraPlayer = new FreeCam.FreeCamCameraEntity(level);
         this.returning = false;
         this.cameraPlayer.snapTo(this.anchor.x, this.anchor.y, this.anchor.z, var4.getYRot(), var4.getXRot());
         this.cameraPlayer.setYHeadRot(var4.getYRot());
         this.cameraPlayer.setYBodyRot(var4.getYRot());
         this.cameraPlayer.setOldPosAndRot();
         this.cameraPlayer.xo = this.anchor.x;
         this.cameraPlayer.yo = this.anchor.y;
         this.cameraPlayer.zo = this.anchor.z;
         this.cameraPlayer.yRotO = var4.getYRot();
         this.cameraPlayer.xRotO = var4.getXRot();
         this.cameraPlayer.yHeadRotO = var4.getYRot();
         this.cameraPlayer.yBodyRotO = var4.getYRot();
         mc.setCameraEntity(this.cameraPlayer);
      } else {
         this.setEnabled(false);
      }
   }

   @Override
   public void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.setCameraEntity(mc.player);
      } else if (this.previousCameraEntity != null) {
         mc.setCameraEntity(this.previousCameraEntity);
      }

      if (this.cameraPlayer != null) {
         this.cameraPlayer.setRemoved(RemovalReason.DISCARDED);
         if (mc.level instanceof ClientLevel level) {
            try {
               level.removeEntity(this.cameraPlayer.getId(), RemovalReason.DISCARDED);
            } catch (Throwable var4) {
            }
         }
      }

      this.cameraPlayer = null;
      this.previousCameraEntity = null;
      this.anchor = null;
      this.returning = false;
      this.returnFrom = null;
      super.onDisable();
   }

   @Override
   public void setEnabled(boolean enabled) {
      if (!enabled && this.isEnabled() && !this.returning && this.cameraPlayer != null && mcPlayer() != null) {
         long duration = Math.round(this.returnAnimation.get());
         if (duration > 0L) {
            this.returning = true;
            this.returnStartedAt = System.nanoTime();
            this.returnDuration = duration * 1000000L;
            this.returnFrom = this.cameraPlayer.position();
            this.returnYaw = this.cameraPlayer.getYRot();
            this.returnPitch = this.cameraPlayer.getXRot();
            return;
         }
      }

      super.setEnabled(enabled);
   }

   public boolean isCameraPlayer(Entity entity) {
      return entity != null && this.cameraPlayer != null && entity == this.cameraPlayer;
   }

   public Entity getCameraEntity() {
      return this.cameraPlayer;
   }

   public boolean controlsLocalPlayer() {
      return this.isEnabled() && this.cameraPlayer != null;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && this.cameraPlayer != null && !this.cameraPlayer.isRemoved()) {
         if (this.anchor != null) {
            player.setPos(this.anchor.x, this.anchor.y, this.anchor.z);
         }

         player.setDeltaMovement(Vec3.ZERO);
         if (this.returning) {
            this.updateReturnAnimation(player);
         } else {
            this.cameraPlayer.xo = this.cameraPlayer.getX();
            this.cameraPlayer.yo = this.cameraPlayer.getY();
            this.cameraPlayer.zo = this.cameraPlayer.getZ();
            this.cameraPlayer.yRotO = this.cameraPlayer.getYRot();
            this.cameraPlayer.xRotO = this.cameraPlayer.getXRot();
            this.cameraPlayer.yHeadRotO = this.cameraPlayer.getYHeadRot();
            this.cameraPlayer.yBodyRotO = this.cameraPlayer.yBodyRot;
            this.cameraPlayer.setYRot(player.getYRot());
            this.cameraPlayer.setXRot(player.getXRot());
            this.cameraPlayer.setYHeadRot(player.getYRot());
            this.cameraPlayer.yBodyRot = player.getYRot();
            if (mc.gui.screen() == null) {
               double hSpeed = this.speed.get();
               double vertSpeed = this.vSpeed.get();
               if (mc.options.keySprint.isDown()) {
                  hSpeed *= 2.0;
                  vertSpeed *= 2.0;
               }

               double forward = player.input.getMoveVector().y;
               double strafe = player.input.getMoveVector().x;
               double yaw = Math.toRadians(player.getYRot());
               double motionX = 0.0;
               double motionZ = 0.0;
               if (forward != 0.0 || strafe != 0.0) {
                  double angle = yaw + Math.atan2(-strafe, forward);
                  motionX = -Math.sin(angle) * hSpeed;
                  motionZ = Math.cos(angle) * hSpeed;
               }

               double motionY = mc.options.keyJump.isDown() ? vertSpeed : (mc.options.keyShift.isDown() ? -vertSpeed : 0.0);
               Vec3 next = this.cameraPlayer.position().add(motionX, motionY, motionZ);
               this.cameraPlayer.setPos(next.x, next.y, next.z);
               this.cameraPlayer.setDeltaMovement(Vec3.ZERO);
            }
         }
      } else {
         if (this.returning) {
            super.setEnabled(false);
         }
      }
   }

   private void updateReturnAnimation(LocalPlayer player) {
      if (this.returnFrom != null && this.returnDuration > 0L) {
         float progress = Easing.clamp01((float)((double)(System.nanoTime() - this.returnStartedAt) / this.returnDuration));
         float eased = Easing.inOutCubic(progress);
         Vec3 target = player.position();
         double x = MthLerp(this.returnFrom.x, target.x, eased);
         double y = MthLerp(this.returnFrom.y, target.y, eased);
         double z = MthLerp(this.returnFrom.z, target.z, eased);
         this.cameraPlayer.xo = this.cameraPlayer.getX();
         this.cameraPlayer.yo = this.cameraPlayer.getY();
         this.cameraPlayer.zo = this.cameraPlayer.getZ();
         this.cameraPlayer.yRotO = this.cameraPlayer.getYRot();
         this.cameraPlayer.xRotO = this.cameraPlayer.getXRot();
         this.cameraPlayer.yHeadRotO = this.cameraPlayer.getYHeadRot();
         this.cameraPlayer.yBodyRotO = this.cameraPlayer.yBodyRot;
         this.cameraPlayer.setPos(x, y, z);
         this.cameraPlayer.setYRot(this.returnYaw + wrapDegrees(player.getYRot() - this.returnYaw) * eased);
         this.cameraPlayer.setXRot(this.returnPitch + (player.getXRot() - this.returnPitch) * eased);
         this.cameraPlayer.setYHeadRot(this.cameraPlayer.getYRot());
         this.cameraPlayer.yBodyRot = this.cameraPlayer.getYRot();
         this.cameraPlayer.setDeltaMovement(Vec3.ZERO);
         if (progress >= 1.0F) {
            super.setEnabled(false);
         }
      } else {
         super.setEnabled(false);
      }
   }

   private static double MthLerp(double from, double to, float progress) {
      return from + (to - from) * progress;
   }

   private static float wrapDegrees(float degrees) {
      float wrapped = degrees % 360.0F;
      if (wrapped >= 180.0F) {
         wrapped -= 360.0F;
      }

      if (wrapped < -180.0F) {
         wrapped += 360.0F;
      }

      return wrapped;
   }

   private static LocalPlayer mcPlayer() {
      return Minecraft.getInstance().player;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (this.cameraPlayer != null && mc.getWindow() != null && this.showCoords.get()) {
         float screenCenterX = mc.getWindow().getGuiScaledWidth() * 0.5F;
         float screenCenterY = mc.getWindow().getGuiScaledHeight() * 0.5F;
         String coordsText = String.format(Locale.US, "XYZ: %.1f, %.1f, %.1f", this.cameraPlayer.getX(), this.cameraPlayer.getY(), this.cameraPlayer.getZ());
         FontRenderer textFont = Fonts.SF_SEMIBOLD;
         float fontSize = 8.5F;
         float drawX = screenCenterX - textFont.width(coordsText, fontSize) * 0.5F;
         float drawY = screenCenterY + 12.0F;
         if (!ClickGuiScreen.isOccludedByWindow(drawX, drawY, textFont.width(coordsText, fontSize), fontSize)) {
            FontAlign.drawAtMid(textFont, renderer, coordsText, drawX, drawY, fontSize, Theme.TEXT_PRIMARY, 0.36F);
         }
      }
   }

   public static class FreeCamCameraEntity extends RemotePlayer {
      public FreeCamCameraEntity(ClientLevel level) {
         super(level, new GameProfile(UUID.randomUUID(), "[FreeCam]"));
         this.noPhysics = true;
         this.setNoGravity(true);
         this.setInvisible(true);
      }

      public boolean isSpectator() {
         return true;
      }

      public boolean isPushable() {
         return false;
      }

      public boolean canCollideWith(Entity entity) {
         return false;
      }

      public boolean isPickable() {
         return false;
      }

      public void push(Entity entity) {
      }

      public void push(double x, double y, double z) {
      }

      public boolean isPushedByFluid() {
         return false;
      }

      public void doWaterSplashEffect() {
      }

      public void tick() {
      }
   }
}
