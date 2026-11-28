package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

public class ElytraBoost extends Module {
   private static final String[] RANGE_LABELS = new String[]{"0 - 5", "5 - 10", "10 - 15", "15 - 20", "20 - 25", "25 - 30", "30 - 35", "35 - 40", "40 - 45"};
   private static final long DEBUG_MESSAGE_INTERVAL_MS = 800L;
   public static ElytraBoost INSTANCE;
   private final Setting<Double>[] yawSpeeds = new Setting[9];
   private final Setting<Double>[] pitchSpeeds = new Setting[9];
   public final ModeSetting mode = this.setting(new ModeSetting("Сервер", "Основное", "Custom", "Custom", "LonyGrief", "BravoHVH", "ReallyWorld", "SlimeWorld"));
   private final Setting<Boolean> debug = this.setting(new BooleanSetting("Дебаг", "Основное", false).visibleWhen(this::isCustomMode));
   private long lastDebugMessageAt;

   public ElytraBoost() {
      super("ElytraBoost", "Ускоряет на элитрах", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;

      for (int i = 0; i < this.yawSpeeds.length; i++) {
         this.yawSpeeds[i] = this.setting(new SliderSetting("yaw " + RANGE_LABELS[i], "Основное", 1.5, 1.5, 2.5, 0.01).visibleWhen(this::isCustomMode));
      }

      for (int i = 0; i < this.pitchSpeeds.length; i++) {
         this.pitchSpeeds[i] = this.setting(new SliderSetting("pitch " + RANGE_LABELS[i], "Основное", 1.5, 1.5, 2.5, 0.01).visibleWhen(this::isCustomMode));
      }
   }

   public boolean isCustomMode() {
      return this.mode.get().equals("Custom");
   }

   public Vec2 getBoostV2() {
      Minecraft mc = Minecraft.getInstance();
      float yaw = mc.player != null ? mc.player.getYRot() : 0.0F;
      float pitch = mc.player != null ? mc.player.getXRot() : 0.0F;
      float normalizedYaw = this.convertValToRange(Mth.wrapDegrees(yaw));
      float normalizedPitch = this.convertValToRange(Math.abs(pitch));
      int yawIndex = this.getRangeIndex(normalizedYaw, this.yawSpeeds.length);
      int pitchIndex = this.getRangeIndex(normalizedPitch, this.pitchSpeeds.length);
      float yawSpeed = this.yawSpeeds[yawIndex].get().floatValue();
      float pitchSpeed = this.pitchSpeeds[pitchIndex].get().floatValue();
      if (pitchSpeed > yawSpeed) {
         yawSpeed = pitchSpeed;
      }

      this.logDebug(yawIndex, yawSpeed, pitchIndex, pitchSpeed);
      return new Vec2(yawSpeed, pitchSpeed);
   }

   private void logDebug(int yawIndex, float yawSpeed, int pitchIndex, float pitchSpeed) {
      if (this.debug.get()) {
         long now = System.currentTimeMillis();
         if (now - this.lastDebugMessageAt >= 800L) {
            this.lastDebugMessageAt = now;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               mc.player
                  .sendSystemMessage(
                     Component.literal("yaw " + RANGE_LABELS[yawIndex] + ": " + yawSpeed + " | pitch " + RANGE_LABELS[pitchIndex] + ": " + pitchSpeed)
                  );
            }
         }
      }
   }

   private int getRangeIndex(float value, int length) {
      return Math.min((int)(value / 5.0F), length - 1);
   }

   private float convertValToRange(float value) {
      float result = Math.abs(value);
      if (result > 90.0F) {
         result = 180.0F - result;
      }

      if (result > 45.0F) {
         result = 90.0F - result;
      }

      return result;
   }
}
