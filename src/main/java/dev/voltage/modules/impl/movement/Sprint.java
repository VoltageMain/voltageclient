package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.utils.combat.SprintManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec2;

public final class Sprint extends Module {
   public static Sprint INSTANCE;
   private final BooleanSetting saveSprint = this.setting(new BooleanSetting("Сохранять спринт", "Основное", false));
   private final BooleanSetting omniDirectional = this.setting(new BooleanSetting("Всенаправленный", "Основное", false));
   public static final float OMNI_FORWARD_IMPULSE = 0.002F;
   private static long time = 0L;
   private static int pauseDepth = 0;
   private LocalPlayer lastPlayer;

   public Sprint() {
      super("Sprint", "Автоматический бег.", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   public static boolean isSaveSprint() {
      return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.saveSprint.get();
   }

   public static boolean shouldForceSprintKey(ClientInput input) {
      if (INSTANCE != null && INSTANCE.isEnabled() && !INSTANCE.shouldPreventSprint()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null || !INSTANCE.canSprint(mc.player)) {
            return false;
         } else if (input == null || input.keyPresses == null) {
            return false;
         } else {
            return !INSTANCE.omniDirectional.get()
               ? input.keyPresses.forward()
               : input.keyPresses.forward() || input.keyPresses.backward() || input.keyPresses.left() || input.keyPresses.right();
         }
      } else {
         return false;
      }
   }

   public static boolean shouldForceSprintKey() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && shouldForceSprintKey(mc.player.input);
   }

   public static boolean shouldSynthesizeOmniImpulse(ClientInput input) {
      if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.omniDirectional.get()) {
         return false;
      }

      if (INSTANCE.shouldPreventSprint()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !INSTANCE.canSprint(mc.player)) {
         return false;
      }

      if (input == null) {
         return false;
      }

      Vec2 moveVector = input.getMoveVector();
      return moveVector == null ? false : moveVector.x != 0.0F && moveVector.y >= 0.0F && moveVector.y <= 0.002F;
   }

   public static boolean shouldSynthesizeOmniImpulse() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && shouldSynthesizeOmniImpulse(mc.player.input);
   }

   public static boolean isPaused() {
      return pauseDepth > 0 || time != 0L && System.currentTimeMillis() < time;
   }

   public boolean shouldPreventSprint() {
      if (isPaused()) {
         return true;
      }

      if (this.saveSprint.get()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      return SprintManager.shouldDropForwardImpulse() || mc.player != null && SprintManager.isResetPending(mc.player);
   }

   public boolean canSprint(LocalPlayer player) {
      return !player.isSpectator()
         && !player.isPassenger()
         && !player.isCrouching()
         && !player.isFallFlying()
         && !player.hasEffect(MobEffects.BLINDNESS)
         && (player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly);
   }

   @Override
   protected void onEnable() {
      resetPauseState();
   }

   @Override
   protected void onDisable() {
      resetPauseState();
      this.lastPlayer = null;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         this.lastPlayer = null;
         resetPauseState();
      } else {
         if (this.lastPlayer != mc.player) {
            this.lastPlayer = mc.player;
            resetPauseState();
         }

         if (time != 0L && System.currentTimeMillis() >= time) {
            resetPauseState();
         }

         if (this.shouldPreventSprint()) {
            if (mc.player.isSprinting()) {
               mc.player.setSprinting(false);
            }
         }
      }
   }

   public static void pushPause(long delayMs) {
      pauseDepth++;
      if (delayMs > 0L) {
         time = Math.max(time, System.currentTimeMillis() + delayMs);
      }
   }

   public static void popPause() {
      if (pauseDepth > 0) {
         pauseDepth--;
      }

      if (pauseDepth == 0) {
         time = 0L;
      }
   }

   public static void resetPauseState() {
      pauseDepth = 0;
      time = 0L;
   }
}
