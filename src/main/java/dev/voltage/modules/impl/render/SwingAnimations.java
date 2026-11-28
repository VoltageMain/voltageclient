package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public class SwingAnimations extends Module {
   public static SwingAnimations INSTANCE;
   public final ModeSetting mode = this.setting(
      new ModeSetting("Анимация", "Основное", "Обычная (Первая)", "Обычная (Первая)", "Обычная (Вторая)", "Обычная (Третья)", "К себе", "Перед собой", "Тап")
   );
   public final SliderSetting swingPower = this.setting(new SliderSetting("Сила", "Основное", 4.0, 4.0, 30.0, 0.1));
   public final SliderSetting swingSpeed = this.setting(new SliderSetting("Скорость", "Основное", 5.0, 1.0, 15.0, 0.1));
   public final SliderSetting rotationX = this.setting(new SliderSetting("Поворот X", "Основное", 0.0, -180.0, 180.0, 0.1));
   public final SliderSetting rotationZ = this.setting(new SliderSetting("Поворот Z", "Основное", 0.0, -180.0, 180.0, 0.1));
   public final BooleanSetting onlyAura = this.setting(new BooleanSetting("Только с аурой", "Основное", false));
   public final BooleanSetting smooth = this.setting(new BooleanSetting("Плавная анимация", "Основное", false));
   public final BooleanSetting invert = this.setting(new BooleanSetting("Инверсия", "Основное", false));

   public SwingAnimations() {
      super("SwingAnimations", "Позволяет вам менять анимацию и скорость взмаха рук.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public boolean noEquipReset() {
      return this.isEnabled() && (!this.onlyAura.get() || Aura.canAttack);
   }

   public void applyCustomSwing(PoseStack poseStack, HumanoidArm arm, float swingProgress) {
      int side = arm == HumanoidArm.RIGHT ? 1 : -1;
      float smoothProgress = this.smooth.get() ? (swingProgress > 0.0F ? swingProgress * swingProgress : swingProgress) : swingProgress;
      float p = this.swingPower.get().floatValue();
      float rx = this.rotationX.get().floatValue();
      float rz = this.rotationZ.get().floatValue();
      switch (this.mode.get()) {
         case "Обычная (Первая)":
            float g1 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g1 = -g1;
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(-g1 * (p * 2.6F)));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -g1 * (p * 0.18F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * g1 * (p * 2.8F)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            break;
         case "Обычная (Вторая)":
            float g2 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g2 = -g2;
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(-g2 * (p * 2.6F)));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -g2 * (p * 0.18F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * g2 * (p * 1.6F)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            break;
         case "Обычная (Третья)":
            float g3 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g3 = -g3;
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(-g3 * (p * 2.6F)));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -g3 * (p * 0.18F)));
            float zProgress = Mth.clamp((smoothProgress - 0.1F) / 1.0F, 0.0F, 1.0F);
            zProgress = zProgress * zProgress * (3.0F - 2.0F * zProgress);
            float gZ = Mth.sin(Mth.sqrt(zProgress) * (float) Math.PI);
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * gZ * (p * 1.2F)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            break;
         case "К себе":
            float g4 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g4 = -g4;
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(50.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (-35.0F * (1.0F - g4 * (p * 0.06F)) - 30.0F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 110.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            break;
         case "Тап":
            float g5 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g5 = -g5;
            }

            float forward = g5 * 0.2F;
            poseStack.translate(0.0F, 0.0F, -forward);
            float downTilt = g5 * -p * 0.5F;
            poseStack.mulPose(Axis.XP.rotationDegrees(50.0F + downTilt));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -60.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * (110.0F + p * 2.2F * g5)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            break;
         case "Перед собой":
            float g6 = Mth.sin(Mth.sqrt(smoothProgress) * (float) Math.PI);
            if (this.invert.get()) {
               g6 = -g6;
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(68.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (-30.0F + g6 * p * 2.5F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 110.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(rx));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
      }
   }
}
