package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.world.entity.HumanoidArm;

public final class ViewModel extends Module {
   public static ViewModel INSTANCE;
   public final ModeSetting handMode = this.setting(new ModeSetting("Режим рук", "Основное", "Обе руки", "Обе руки", "Раздельно"));
   public final ModeSetting preset = this.setting(
      new ModeSetting("Пресет", "Основное", "По умолчанию", "По умолчанию", "Компактный", "CS:GO", "1.8 PVP", "Снизу", "Мини", "Кастом")
   );
   public final SliderSetting dragSensitivity = this.setting(new SliderSetting("Чувствительность", "Основное", 1.0, 0.2, 3.0, 0.1));
   public final BooleanSetting onlyAura = this.setting(new BooleanSetting("Только с аурой", "Основное", false));
   public final ActionSetting resetSetting = this.setting(new ActionSetting("Сбросить настройки", "Основное", this::resetToVanilla));
   public final SliderSetting mainHandX = this.setting(new SliderSetting("Позиция X", "Правая рука", 0.0, -2.0, 2.0, 0.01));
   public final SliderSetting mainHandY = this.setting(new SliderSetting("Позиция Y", "Правая рука", 0.0, -2.0, 2.0, 0.01));
   public final SliderSetting mainHandZ = this.setting(new SliderSetting("Позиция Z", "Правая рука", 0.0, -2.0, 2.0, 0.01));
   public final SliderSetting mainHandScale = this.setting(new SliderSetting("Размер", "Правая рука", 1.0, 0.1, 3.0, 0.02));
   public final SliderSetting mainHandRotationX = this.setting(new SliderSetting("Вращение X", "Правая рука", 0.0, -180.0, 180.0, 1.0));
   public final SliderSetting mainHandRotationY = this.setting(new SliderSetting("Вращение Y", "Правая рука", 0.0, -180.0, 180.0, 1.0));
   public final SliderSetting mainHandRotationZ = this.setting(new SliderSetting("Вращение Z", "Правая рука", 0.0, -180.0, 180.0, 1.0));
   public final SliderSetting offHandX = this.setting(
      new SliderSetting("Левая рука X", "Левая рука", 0.0, -2.0, 2.0, 0.01).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandY = this.setting(
      new SliderSetting("Левая рука Y", "Левая рука", 0.0, -2.0, 2.0, 0.01).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandZ = this.setting(
      new SliderSetting("Левая рука Z", "Левая рука", 0.0, -2.0, 2.0, 0.01).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandScale = this.setting(
      new SliderSetting("Левая рука Размер", "Левая рука", 1.0, 0.1, 3.0, 0.02).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandRotationX = this.setting(
      new SliderSetting("Левая рука Вращение X", "Левая рука", 0.0, -180.0, 180.0, 1.0).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandRotationY = this.setting(
      new SliderSetting("Левая рука Вращение Y", "Левая рука", 0.0, -180.0, 180.0, 1.0).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   public final SliderSetting offHandRotationZ = this.setting(
      new SliderSetting("Левая рука Вращение Z", "Левая рука", 0.0, -180.0, 180.0, 1.0).visibleWhen(() -> "Раздельно".equals(this.handMode.get()))
   );
   private String lastPreset = "По умолчанию";

   public ViewModel() {
      super("ViewModel", "Оффсеты и кастомизация рук от первого лица.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public void updatePresetState() {
      String currentPreset = this.preset.get();
      if (!currentPreset.equals(this.lastPreset)) {
         if (!currentPreset.equals("Кастом")) {
            this.applyPreset(currentPreset);
         }

         this.lastPreset = currentPreset;
      }
   }

   public void markCustom() {
      if (!"Кастом".equals(this.preset.get())) {
         this.preset.set("Кастом");
         this.lastPreset = "Кастом";
      }
   }

   public void applyPreset(String name) {
      switch (name) {
         case "По умолчанию":
            this.mainHandX.set(0.0);
            this.mainHandY.set(0.0);
            this.mainHandZ.set(0.0);
            this.mainHandScale.set(1.0);
            this.mainHandRotationX.set(0.0);
            this.mainHandRotationY.set(0.0);
            this.mainHandRotationZ.set(0.0);
            this.offHandX.set(0.0);
            this.offHandY.set(0.0);
            this.offHandZ.set(0.0);
            this.offHandScale.set(1.0);
            this.offHandRotationX.set(0.0);
            this.offHandRotationY.set(0.0);
            this.offHandRotationZ.set(0.0);
            break;
         case "Компактный":
            this.mainHandX.set(0.12);
            this.mainHandY.set(-0.12);
            this.mainHandZ.set(-0.2);
            this.mainHandScale.set(0.85);
            this.mainHandRotationX.set(0.0);
            this.mainHandRotationY.set(5.0);
            this.mainHandRotationZ.set(0.0);
            this.offHandX.set(-0.12);
            this.offHandY.set(-0.12);
            this.offHandZ.set(-0.2);
            this.offHandScale.set(0.85);
            this.offHandRotationX.set(0.0);
            this.offHandRotationY.set(-5.0);
            this.offHandRotationZ.set(0.0);
            break;
         case "CS:GO":
            this.mainHandX.set(0.25);
            this.mainHandY.set(-0.18);
            this.mainHandZ.set(-0.35);
            this.mainHandScale.set(0.8);
            this.mainHandRotationX.set(-2.0);
            this.mainHandRotationY.set(12.0);
            this.mainHandRotationZ.set(-2.0);
            this.offHandX.set(-0.25);
            this.offHandY.set(-0.18);
            this.offHandZ.set(-0.35);
            this.offHandScale.set(0.8);
            this.offHandRotationX.set(-2.0);
            this.offHandRotationY.set(-12.0);
            this.offHandRotationZ.set(2.0);
            break;
         case "1.8 PVP":
            this.mainHandX.set(0.05);
            this.mainHandY.set(-0.06);
            this.mainHandZ.set(-0.12);
            this.mainHandScale.set(0.92);
            this.mainHandRotationX.set(4.0);
            this.mainHandRotationY.set(-8.0);
            this.mainHandRotationZ.set(2.0);
            this.offHandX.set(-0.05);
            this.offHandY.set(-0.06);
            this.offHandZ.set(-0.12);
            this.offHandScale.set(0.92);
            this.offHandRotationX.set(4.0);
            this.offHandRotationY.set(8.0);
            this.offHandRotationZ.set(-2.0);
            break;
         case "Снизу":
            this.mainHandX.set(0.0);
            this.mainHandY.set(-0.35);
            this.mainHandZ.set(-0.05);
            this.mainHandScale.set(0.9);
            this.mainHandRotationX.set(0.0);
            this.mainHandRotationY.set(0.0);
            this.mainHandRotationZ.set(0.0);
            this.offHandX.set(0.0);
            this.offHandY.set(-0.35);
            this.offHandZ.set(-0.05);
            this.offHandScale.set(0.9);
            this.offHandRotationX.set(0.0);
            this.offHandRotationY.set(0.0);
            this.offHandRotationZ.set(0.0);
            break;
         case "Мини":
            this.mainHandX.set(0.15);
            this.mainHandY.set(-0.15);
            this.mainHandZ.set(-0.1);
            this.mainHandScale.set(0.65);
            this.mainHandRotationX.set(0.0);
            this.mainHandRotationY.set(0.0);
            this.mainHandRotationZ.set(0.0);
            this.offHandX.set(-0.15);
            this.offHandY.set(-0.15);
            this.offHandZ.set(-0.1);
            this.offHandScale.set(0.65);
            this.offHandRotationX.set(0.0);
            this.offHandRotationY.set(0.0);
            this.offHandRotationZ.set(0.0);
      }
   }

   public void resetToVanilla() {
      this.applyPreset("По умолчанию");
      this.handMode.set("Обе руки");
      this.preset.set("По умолчанию");
      this.lastPreset = "По умолчанию";
      this.onlyAura.set(false);
   }

   public void applyHandPosition(PoseStack matrices, HumanoidArm arm) {
      if (this.shouldApplyOffsets()) {
         this.updatePresetState();
         boolean isRight = arm == HumanoidArm.RIGHT;
         boolean synced = "Обе руки".equals(this.handMode.get());
         double x;
         double y;
         double z;
         double rx;
         double ry;
         double rz;
         double scale;
         if (isRight) {
            x = this.mainHandX.get();
            y = this.mainHandY.get();
            z = this.mainHandZ.get();
            rx = this.mainHandRotationX.get();
            ry = this.mainHandRotationY.get();
            rz = this.mainHandRotationZ.get();
            scale = this.mainHandScale.get();
         } else if (synced) {
            x = -this.mainHandX.get();
            y = this.mainHandY.get();
            z = this.mainHandZ.get();
            rx = this.mainHandRotationX.get();
            ry = -this.mainHandRotationY.get();
            rz = -this.mainHandRotationZ.get();
            scale = this.mainHandScale.get();
         } else {
            x = this.offHandX.get();
            y = this.offHandY.get();
            z = this.offHandZ.get();
            rx = this.offHandRotationX.get();
            ry = this.offHandRotationY.get();
            rz = this.offHandRotationZ.get();
            scale = this.offHandScale.get();
         }

         matrices.translate((float)x, (float)y, (float)z);
         if (rx != 0.0) {
            matrices.mulPose(Axis.XP.rotationDegrees((float)rx));
         }

         if (ry != 0.0) {
            matrices.mulPose(Axis.YP.rotationDegrees((float)ry));
         }

         if (rz != 0.0) {
            matrices.mulPose(Axis.ZP.rotationDegrees((float)rz));
         }

         if (scale != 1.0) {
            matrices.scale((float)scale, (float)scale, (float)scale);
         }
      }
   }

   public void editFromChatDrag(boolean shift, double dragX, double dragY) {
      boolean synced = "Обе руки".equals(this.handMode.get());
      double sens = this.dragSensitivity.get();
      double speed = 0.005 * sens;
      if (!synced && shift) {
         this.offHandX.set(this.offHandX.get() + dragX * speed);
         this.offHandY.set(this.offHandY.get() - dragY * speed);
      } else {
         this.mainHandX.set(this.mainHandX.get() + dragX * speed);
         this.mainHandY.set(this.mainHandY.get() - dragY * speed);
      }

      this.markCustom();
   }

   public void editFromChatRotate(boolean shift, double dragX, double dragY) {
      boolean synced = "Обе руки".equals(this.handMode.get());
      double sens = this.dragSensitivity.get();
      double speed = 0.5 * sens;
      if (!synced && shift) {
         this.offHandRotationY.set(this.offHandRotationY.get() + dragX * speed);
         this.offHandRotationX.set(this.offHandRotationX.get() - dragY * speed);
      } else {
         this.mainHandRotationY.set(this.mainHandRotationY.get() + dragX * speed);
         this.mainHandRotationX.set(this.mainHandRotationX.get() - dragY * speed);
      }

      this.markCustom();
   }

   public void editFromChatWheel(boolean shift, double amount) {
      boolean synced = "Обе руки".equals(this.handMode.get());
      if (shift) {
         if (synced) {
            this.mainHandZ.set(this.mainHandZ.get() + amount * 0.02);
         } else {
            this.offHandScale.set(this.offHandScale.get() + amount * 0.03);
         }
      } else {
         this.mainHandScale.set(this.mainHandScale.get() + amount * 0.03);
      }

      this.markCustom();
   }

   public boolean shouldApplyOffsets() {
      if (!this.isEnabled()) {
         return false;
      } else {
         return !this.onlyAura.get() ? true : Aura.target != null && Aura.target.isAlive();
      }
   }
}
