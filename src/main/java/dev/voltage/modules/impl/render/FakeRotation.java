package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.util.Mth;

/**
 * Визуальная ротация: крутит тело/голову своего игрока на рендере (видно в третьем лице),
 * пакеты ротации не трогает — сервер видит настоящие углы.
 */
public final class FakeRotation extends Module {
   public static FakeRotation INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Назад", "Назад", "Спин", "Свободный"));
   private final SliderSetting freeYaw = this.setting(
      new SliderSetting("Поворот", "Свободный", 180.0, -180.0, 180.0, 1.0).visibleWhen(() -> this.mode.is("Свободный"))
   );
   private final SliderSetting freePitch = this.setting(
      new SliderSetting("Наклон", "Свободный", 0.0, -90.0, 90.0, 1.0).visibleWhen(() -> this.mode.is("Свободный"))
   );
   private final SliderSetting spinSpeed = this.setting(
      new SliderSetting("Скорость спина", "Спин", 180.0, 30.0, 720.0, 10.0).visibleWhen(() -> this.mode.is("Спин"))
   );
   private final SliderSetting smoothness = this.setting(
      new SliderSetting("Плавность", "Основное", 12.0, 2.0, 40.0, 1.0)
   );
   private float fakeYaw;
   private long lastFrameMs;

   public FakeRotation() {
      super("FakeRotation", "Визуально вращает тело игрока (только рендер, пакеты не трогает)", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.fakeYaw = Float.NaN;
      this.lastFrameMs = 0L;
      super.onEnable();
   }

   /**
    * Вызывается из рендера. Возвращает {bodyRot, headPitch} для render state.
    */
   public float[] compute(float realYaw, float realPitch) {
      long now = System.currentTimeMillis();
      float dt = this.lastFrameMs == 0L ? 0.05F : Mth.clamp((float)(now - this.lastFrameMs) / 1000.0F, 0.001F, 0.1F);
      this.lastFrameMs = now;
      if (Float.isNaN(this.fakeYaw)) {
         this.fakeYaw = realYaw;
      }

      float targetYaw = switch (this.mode.get()) {
         case "Назад" -> realYaw + 180.0F;
         case "Спин" -> this.fakeYaw + this.spinSpeed.get().floatValue() * dt;
         case "Свободный" -> this.freeYaw.get().floatValue();
         default -> realYaw;
      };
      float targetPitch = this.mode.is("Свободный") ? this.freePitch.get().floatValue() : realPitch;
      if (this.mode.is("Спин")) {
         this.fakeYaw = targetYaw;
      } else {
         float diff = Mth.wrapDegrees(targetYaw - this.fakeYaw);
         float step = Math.min(Math.abs(diff), Math.max(60.0F, this.smoothness.get().floatValue() * 30.0F) * dt);
         this.fakeYaw = Mth.wrapDegrees(this.fakeYaw + Math.signum(diff) * step);
      }

      return new float[]{this.fakeYaw, targetPitch};
   }
}
