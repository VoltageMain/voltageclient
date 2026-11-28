package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.anim.Animation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public final class Zoom extends Module {
   public static Zoom INSTANCE;
   private final BindSetting key = this.setting(new BindSetting("Клавиша", "Основное", 67));
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Зажатие", "Зажатие", "Переключение"));
   private final SliderSetting zoomLevel = this.setting(new SliderSetting("Приближение", "Основное", 4.0, 1.5, 20.0, 0.5));
   private final SliderSetting maximumZoom = this.setting(new SliderSetting("Максимальный зум", "Основное", 10.0, 2.0, 30.0, 0.5));
   private final SliderSetting smoothness = this.setting(new SliderSetting("Плавность", "Анимация", 9.0, 1.0, 30.0, 0.5));
   private final BooleanSetting mouseScroll = this.setting(new BooleanSetting("Колесико мыши", "Основное", true));
   private final BooleanSetting smoothSensitivity = this.setting(new BooleanSetting("Замедление мыши", "Основное", true));
   private final Animation zoomFactor = new Animation(1.0F);
   private float targetFactor = 1.0F;
   private float scrollMultiplier = 1.0F;
   private boolean toggled = false;

   public Zoom() {
      super("Zoom", "Плавно приближает мир по зажатию клавиши.", Category.VISUALS, "Камера");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.toggled = false;
      this.scrollMultiplier = 1.0F;
      this.targetFactor = 1.0F;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.toggled = false;
         this.scrollMultiplier = 1.0F;
         this.targetFactor = 1.0F;
      }
   }

   @Override
   public void onKeyPress(int keyPressed) {
      if (this.isEnabled()) {
         if (keyPressed == this.key.get() && this.mode.get().equals("Переключение")) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui != null && mc.gui.screen() != null) {
               return;
            }

            this.toggled = !this.toggled;
         }
      }
   }

   public static boolean isKeyDown(int key) {
      if (key == -1) {
         return false;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() == null) {
            return false;
         } else {
            long handle = mc.getWindow().handle();
            if (key >= 0 && key <= 7) {
               return GLFW.glfwGetMouseButton(handle, key) == 1;
            } else {
               return key > 7 ? GLFW.glfwGetKey(handle, key) == 1 : false;
            }
         }
      }
   }

   public boolean isZoomActive() {
      if (!this.isEnabled()) {
         return false;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null || mc.level == null || mc.getWindow() == null) {
            return false;
         } else if (mc.gui != null && mc.gui.screen() != null) {
            return false;
         } else {
            int boundKey = this.key.get();
            if (boundKey == -1) {
               return false;
            } else {
               return this.mode.get().equals("Зажатие") ? isKeyDown(boundKey) : this.toggled;
            }
         }
      }
   }

   public boolean shouldConsumeScroll() {
      return this.isEnabled() && this.mouseScroll.get() ? this.isZoomActive() || this.zoomFactor.value() < 0.99F : false;
   }

   public void onScroll(double amountY) {
      if (this.isEnabled() && this.mouseScroll.get() && !(Math.abs(amountY) < 0.001)) {
         float minimum = this.minimumFactor();
         float baseTarget = 1.0F / Math.max(1.0F, this.zoomLevel.get().floatValue());
         float multiplier = (float)Math.pow(0.85, amountY);
         float currentFactor = (this.isZoomActive() ? baseTarget : this.targetFactor) * this.scrollMultiplier * multiplier;
         float clampedFactor = Mth.clamp(currentFactor, minimum, 1.0F);
         if (this.isZoomActive()) {
            this.scrollMultiplier = clampedFactor / baseTarget;
         } else {
            this.targetFactor = clampedFactor;
         }
      }
   }

   public boolean shouldScaleSensitivity() {
      return this.isEnabled() && this.smoothSensitivity.get() && this.zoomFactor.value() < 0.999F;
   }

   public float getSensitivityMultiplier() {
      return this.isEnabled() && this.smoothSensitivity.get() ? Mth.clamp(this.zoomFactor.value(), 0.05F, 1.0F) : 1.0F;
   }

   public void applyToRenderState(Camera camera, CameraRenderState state) {
      if (camera != null && state != null && state.projectionMatrix != null) {
         boolean active = this.isZoomActive();
         if (!active && this.mode.get().equals("Зажатие")) {
            this.scrollMultiplier = 1.0F;
         }

         float target;
         if (active) {
            float baseTarget = 1.0F / Math.max(1.0F, this.zoomLevel.get().floatValue());
            target = Mth.clamp(baseTarget * this.scrollMultiplier, this.minimumFactor(), 1.0F);
         } else {
            target = 1.0F;
         }

         float current = this.zoomFactor.update(target, this.smoothness.get().floatValue());
         if (current >= 0.9999F) {
            this.zoomFactor.set(1.0F);
         } else if (state.initialized && !camera.isPanoramicMode()) {
            float baseFov = camera.getFov();
            if (!(baseFov <= 0.001F)) {
               float zoomedFov = getEffectiveFov(baseFov, current);
               double baseTangent = Math.tan(Math.toRadians(baseFov * 0.5F));
               double zoomedTangent = Math.tan(Math.toRadians(zoomedFov * 0.5F));
               if (!(zoomedTangent <= 1.0E-6)) {
                  float projectionScale = (float)(baseTangent / zoomedTangent);
                  state.projectionMatrix.scale(projectionScale, projectionScale, 1.0F);
               }
            }
         }
      }
   }

   public float getEffectiveFov(float baseFov) {
      return getEffectiveFov(baseFov, this.zoomFactor.value());
   }

   private static float getEffectiveFov(float baseFov, float factor) {
      return Math.max(1.0F, baseFov * Mth.clamp(factor, 0.05F, 1.0F));
   }

   private float minimumFactor() {
      return 1.0F / Math.max(2.0F, this.maximumZoom.get().floatValue());
   }
}
