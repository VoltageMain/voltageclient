package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class FreeLook extends Module {
   public static FreeLook INSTANCE;
   private final BindSetting key = this.setting(new BindSetting("Клавиша", "Основное", 342));
   private final BooleanSetting smoothZoom = this.setting(new BooleanSetting("Плавный зум", "Анимация", true));
   private boolean active = false;
   private boolean closing = false;
   private float cameraYaw;
   private float cameraPitch;
   private final Animation zoom = new Animation(0.0F);

   public FreeLook() {
      super("FreeLook", "Вращай камерой, не меняя направление персонажа.", Category.VISUALS, "Камера");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      this.forceFirstPerson(mc);
      this.active = false;
      this.closing = false;
      this.zoom.set(0.0F);
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.getWindow() == null || mc.options == null) {
         this.forceFirstPerson(mc);
         this.active = false;
         this.closing = false;
         this.zoom.set(0.0F);
      } else if (mc.gui.screen() != null) {
         if (this.active || this.closing || this.zoom.value() > 0.001F) {
            this.forceFirstPerson(mc);
            this.active = false;
            this.closing = false;
            this.zoom.set(0.0F);
         }
      } else {
         boolean pressed = GLFW.glfwGetKey(mc.getWindow().handle(), this.key.get()) == 1;
         boolean useSmooth = this.smoothZoom.get();
         if (pressed && !this.active && !this.closing) {
            this.active = true;
            this.closing = false;
            this.cameraYaw = mc.player.getYRot();
            this.cameraPitch = mc.player.getXRot();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (!useSmooth) {
               this.zoom.set(1.0F);
            }
         } else if (!pressed && this.active) {
            this.active = false;
            if (useSmooth && this.zoom.value() > 0.02F) {
               this.closing = true;
            } else {
               this.forceFirstPerson(mc);
               this.zoom.set(0.0F);
               this.closing = false;
            }
         }

         if (!useSmooth && this.active) {
            this.zoom.set(1.0F);
         } else if (!useSmooth) {
            this.zoom.set(0.0F);
         }
      }
   }

   private void forceFirstPerson(Minecraft mc) {
      if (mc != null && mc.options != null) {
         mc.options.setCameraType(CameraType.FIRST_PERSON);
      }
   }

   public boolean isActive() {
      return this.isEnabled() && (this.active || this.closing);
   }

   public void updateRenderZoom() {
      if (this.isEnabled()) {
         if (!this.smoothZoom.get()) {
            this.zoom.set(this.active && !this.closing ? 1.0F : 0.0F);
         } else {
            float target = this.active && !this.closing ? 1.0F : 0.0F;
            float rate = target > this.zoom.value() ? 7.5F : 6.0F;
            this.zoom.approach(target, rate);
            if (this.closing && this.zoom.value() <= 0.02F) {
               this.forceFirstPerson(Minecraft.getInstance());
               this.zoom.set(0.0F);
               this.closing = false;
            }
         }
      }
   }

   public float getZoomProgress() {
      if (!this.isEnabled()) {
         return 0.0F;
      } else {
         float raw = Easing.clamp01(this.zoom.value());
         if (!this.smoothZoom.get()) {
            return raw;
         } else {
            return !this.closing && this.active ? Easing.outCubic(raw) : Easing.inCubic(raw);
         }
      }
   }

   public float getCameraYaw() {
      return this.cameraYaw;
   }

   public float getCameraPitch() {
      return this.cameraPitch;
   }

   public void addRotation(float yawDelta, float pitchDelta) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         double sensitivity = (Double)mc.options.sensitivity().get() * 0.6 + 0.2;
         double gcd = sensitivity * sensitivity * sensitivity * 8.0 * 0.15;
         this.cameraYaw += (float)(yawDelta * gcd);
         this.cameraPitch = Math.max(-90.0F, Math.min(90.0F, this.cameraPitch + (float)(pitchDelta * gcd)));
      }
   }
}
