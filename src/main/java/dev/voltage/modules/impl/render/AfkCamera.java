package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

public final class AfkCamera extends Module {
   public static AfkCamera INSTANCE;
   private final SliderSetting idleSeconds = this.setting(new SliderSetting("Задержка AFK", "Основное", 12.0, 3.0, 300.0, 1.0));
   private final SliderSetting distance = this.setting(new SliderSetting("Дистанция", "Основное", 6.5, 4.0, 12.0, 0.5));
   private final SliderSetting orbitSeconds = this.setting(new SliderSetting("Секунд на 360°", "Основное", 36.0, 12.0, 120.0, 1.0));
   private final BooleanSetting verticalDrift = this.setting(new BooleanSetting("Плавная высота", "Основное", true));
   private final Animation transition = new Animation(0.0F);
   private long lastActivityNanos;
   private long lastTickNanos;
   private float cameraYaw;
   private float cameraPitch;
   private float orbitPhase;
   private double lastX;
   private double lastY;
   private double lastZ;
   private float lastPlayerYaw;
   private float lastPlayerPitch;
   private boolean hasSnapshot;
   private boolean active;
   private boolean closing;

   public AfkCamera() {
      super("AFK Camera", "Плавный кинематографичный облёт игрока после бездействия.", Category.VISUALS, "Камера");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.resetIdle();
   }

   @Override
   protected void onDisable() {
      this.stop(true);
      this.transition.set(0.0F);
      this.hasSnapshot = false;
   }

   public void markActivity() {
      if (this.isEnabled()) {
         this.lastActivityNanos = System.nanoTime();
         if (this.active || this.closing) {
            this.stop(false);
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.options != null && mc.gui.screen() == null) {
         long now = System.nanoTime();
         if (!this.hasSnapshot) {
            this.snapshotPlayer(mc);
            this.lastActivityNanos = now;
            this.lastTickNanos = now;
         } else {
            if (this.hasPlayerChanged(mc)) {
               this.markActivity();
            }

            this.snapshotPlayer(mc);
            float dt = Math.min(0.1F, Math.max(0.0F, (float)(now - this.lastTickNanos) / 1.0E9F));
            this.lastTickNanos = now;
            if (!this.active && !this.closing && now - this.lastActivityNanos >= (long)(this.idleSeconds.get() * 1.0E9)) {
               this.start(mc);
            }

            float target = this.active ? 1.0F : 0.0F;
            this.transition.approach(target, this.active ? 0.42F : 0.85F, dt);
            if (this.active) {
               this.orbitPhase = wrapDegrees(this.orbitPhase + 360.0F * dt / this.orbitSeconds.get().floatValue());
               this.cameraYaw = wrapDegrees(this.cameraYaw + 360.0F * dt / this.orbitSeconds.get().floatValue());
               this.cameraPitch = this.verticalDrift.get() ? 11.0F + (float)Math.sin(Math.toRadians(this.orbitPhase * 0.72F)) * 3.0F : 11.0F;
            }

            if (this.closing) {
               float rotationBlend = 1.0F - (float)Math.exp(-4.0F * dt);
               this.cameraYaw = lerpAngle(this.cameraYaw, mc.player.getYRot(), rotationBlend);
               this.cameraPitch = this.cameraPitch + (mc.player.getXRot() - this.cameraPitch) * rotationBlend;
               if (this.transition.value() <= 0.002F) {
                  this.closing = false;
                  this.transition.set(0.0F);
                  mc.options.setCameraType(CameraType.FIRST_PERSON);
               }
            }
         }
      } else {
         this.resetIdle();
         this.stop(false);
      }
   }

   private void start(Minecraft mc) {
      this.cameraYaw = mc.player.getYRot() + 180.0F;
      this.cameraPitch = 11.0F;
      this.orbitPhase = 0.0F;
      this.active = true;
      this.closing = false;
      mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
   }

   private void stop(boolean immediate) {
      Minecraft mc = Minecraft.getInstance();
      if (this.active || this.closing) {
         this.active = false;
         this.closing = !immediate && this.transition.value() > 0.002F;
         if (immediate && mc.options != null) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
         }
      }

      if (immediate) {
         this.closing = false;
      }
   }

   private void resetIdle() {
      this.lastActivityNanos = System.nanoTime();
      this.lastTickNanos = this.lastActivityNanos;
   }

   private boolean hasPlayerChanged(Minecraft mc) {
      return Math.abs(mc.player.getX() - this.lastX) > 0.002
         || Math.abs(mc.player.getY() - this.lastY) > 0.002
         || Math.abs(mc.player.getZ() - this.lastZ) > 0.002
         || Math.abs(wrapDegrees(mc.player.getYRot() - this.lastPlayerYaw)) > 0.01F
         || Math.abs(mc.player.getXRot() - this.lastPlayerPitch) > 0.01F;
   }

   private void snapshotPlayer(Minecraft mc) {
      this.lastX = mc.player.getX();
      this.lastY = mc.player.getY();
      this.lastZ = mc.player.getZ();
      this.lastPlayerYaw = mc.player.getYRot();
      this.lastPlayerPitch = mc.player.getXRot();
      this.hasSnapshot = true;
   }

   private static float lerpAngle(float from, float to, float amount) {
      return wrapDegrees(from + wrapDegrees(to - from) * amount);
   }

   private static float wrapDegrees(float degrees) {
      degrees %= 360.0F;
      return degrees >= 180.0F ? degrees - 360.0F : (degrees < -180.0F ? degrees + 360.0F : degrees);
   }

   public boolean isActive() {
      return this.isEnabled() && (this.active || this.closing) && this.transition.value() > 0.002F;
   }

   public float getYaw() {
      return this.cameraYaw;
   }

   public float getPitch() {
      return this.cameraPitch;
   }

   public float getDistance() {
      float eased = Easing.outCubic(Easing.clamp01(this.transition.value()));
      return 0.35F + this.distance.get().floatValue() * eased;
   }
}
