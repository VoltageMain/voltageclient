package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;

public final class NarutoRun extends Module {
   public static NarutoRun INSTANCE;
   public final ModeSetting target = this.setting(new ModeSetting("Применять на", "Основное", "Игроки", "Я", "Друзья", "Игроки"));
   public final BooleanSetting narutoRun = this.setting(new BooleanSetting("Наруто бег", "Основное", true));
   public final BooleanSetting eatingAnim = this.setting(new BooleanSetting("Анимация еды", "Основное", true));
   public final BooleanSetting fallingAnim = this.setting(new BooleanSetting("Анимация падения", "Основное", true));
   public final BooleanSetting smoothTransition = this.setting(new BooleanSetting("Плавный переход", "Основное", true));
   public final SliderSetting transitionSpeed = this.setting(
      new SliderSetting("Скорость перехода", "Основное", 7.0, 2.0, 15.0, 0.5).visibleWhen(this.smoothTransition::get)
   );
   public final SliderSetting bodyTilt = this.setting(new SliderSetting("Наклон тела", "Наруто", 22.0, 5.0, 45.0, 1.0).visibleWhen(this.narutoRun::get));
   public final SliderSetting legTilt = this.setting(new SliderSetting("Наклон ног", "Наруто", 16.0, 0.0, 35.0, 1.0).visibleWhen(this.narutoRun::get));
   public final SliderSetting armPitch = this.setting(new SliderSetting("Угол рук", "Наруто", 65.0, 20.0, 110.0, 1.0).visibleWhen(this.narutoRun::get));
   public final SliderSetting armSpread = this.setting(new SliderSetting("Развод рук", "Наруто", 15.0, 0.0, 45.0, 1.0).visibleWhen(this.narutoRun::get));
   public final BooleanSetting flutter = this.setting(new BooleanSetting("Покачивание рук", "Наруто", true).visibleWhen(this.narutoRun::get));
   public final SliderSetting eatArmAngle = this.setting(
      new SliderSetting("Угол руки при еде", "Анимация еды", 70.0, 30.0, 110.0, 1.0).visibleWhen(this.eatingAnim::get)
   );
   public final BooleanSetting chewMotion = this.setting(new BooleanSetting("Движение при еде", "Анимация еды", true).visibleWhen(this.eatingAnim::get));
   public final SliderSetting fallArmAngle = this.setting(
      new SliderSetting("Угол рук при падении", "Падение", 160.0, 90.0, 180.0, 1.0).visibleWhen(this.fallingAnim::get)
   );
   public final BooleanSetting fallFlutter = this.setting(new BooleanSetting("Ветер при падении", "Падение", true).visibleWhen(this.fallingAnim::get));
   private static final Map<HumanoidRenderState, NarutoRun.PlayerStateData> STATE_DATA = Collections.synchronizedMap(new WeakHashMap<>());
   private static final Map<Integer, NarutoRun.EntityAnimState> ANIM_STATES = new ConcurrentHashMap<>();
   private static long lastCleanupTime = 0L;

   public NarutoRun() {
      super("NarutoRun", "Визуальный бег в стиле Наруто, анимация падения и поедания от 3-го лица.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public static void capturePlayerState(Avatar entity, AvatarRenderState state) {
      if (entity != null && state != null) {
         Minecraft mc = Minecraft.getInstance();
         boolean isLocal = mc.player != null && (entity == mc.player || entity.getId() == mc.player.getId());
         String name = entity.getName().getString();
         String scoreboardName = entity.getScoreboardName();
         boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(name) || ClientCore.INSTANCE.friendStorage().isFriend(scoreboardName);
         boolean isSprinting = entity.isSprinting();
         ItemStack useItem = entity.getUseItem();
         boolean isEating = entity.isUsingItem() && isFoodOrDrink(useItem);
         InteractionHand eatingHand = entity.getUsedItemHand();
         boolean isFalling = !entity.onGround()
            && !entity.isFallFlying()
            && !entity.isInWater()
            && !entity.onClimbable()
            && !entity.isPassenger()
            && entity.getDeltaMovement().y < -0.15;
         STATE_DATA.put(state, new NarutoRun.PlayerStateData(isLocal, isFriend, isSprinting, isEating, eatingHand, isFalling));
      }
   }

   public static boolean isFoodOrDrink(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         ItemUseAnimation anim = stack.getUseAnimation();
         return anim == ItemUseAnimation.EAT || anim == ItemUseAnimation.DRINK;
      } else {
         return false;
      }
   }

   public boolean shouldApply(HumanoidRenderState state) {
      if (!this.isEnabled()) {
         return false;
      }

      NarutoRun.PlayerStateData data = STATE_DATA.get(state);
      boolean isLocal;
      boolean isFriend;
      if (data != null) {
         isLocal = data.isLocalPlayer();
         isFriend = data.isFriend();
      } else {
         if (!(state instanceof AvatarRenderState avatarState)) {
            return false;
         }

         Minecraft mc = Minecraft.getInstance();
         isLocal = mc.player != null && avatarState.id == mc.player.getId();
         isFriend = false;
      }
      return switch (this.target.get()) {
         case "Я" -> isLocal;
         case "Друзья" -> isLocal || isFriend;
         case "Игроки" -> true;
         default -> true;
      };
   }

   public void applyAnimations(
      ModelPart head, ModelPart hat, ModelPart body, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg, HumanoidRenderState state
   ) {
      int entityId = getEntityId(state);
      NarutoRun.EntityAnimState animState = ANIM_STATES.computeIfAbsent(entityId, k -> new NarutoRun.EntityAnimState());
      long now = System.nanoTime();
      long nowMillis = System.currentTimeMillis();
      animState.lastSeenTime = nowMillis;
      float dt = animState.lastUpdateTime > 0L ? (float)((now - animState.lastUpdateTime) / 1.0E9) : 0.016F;
      dt = Mth.clamp(dt, 0.001F, 0.1F);
      animState.lastUpdateTime = now;
      periodicCleanup(nowMillis);
      if (!this.shouldApply(state)) {
         animState.sprintProgress = 0.0F;
         animState.eatProgress = 0.0F;
         animState.fallProgress = 0.0F;
      } else {
         NarutoRun.PlayerStateData data = STATE_DATA.get(state);
         boolean isSprinting = data != null ? data.isSprinting() : state.walkAnimationSpeed > 0.35F;
         boolean isFallingState = data != null ? data.isFalling() : false;
         boolean canNaruto = this.narutoRun.get()
            && !state.isCrouching
            && isSprinting
            && !isFallingState
            && state.walkAnimationSpeed > 0.05F
            && !state.isFallFlying
            && !state.isVisuallySwimming
            && !state.isPassenger
            && !state.isAutoSpinAttack;
         boolean canFall = this.fallingAnim.get()
            && !state.isCrouching
            && isFallingState
            && !state.isFallFlying
            && !state.isVisuallySwimming
            && !state.isPassenger
            && !state.isAutoSpinAttack;
         boolean isEating = this.eatingAnim.get() && (data != null && data.isEating() || isStateEating(state));
         if (this.smoothTransition.get()) {
            float speed = this.transitionSpeed.get().floatValue();
            float targetSprint = canNaruto ? 1.0F : 0.0F;
            float sprintFactor = 1.0F - (float)Math.exp(-speed * dt);
            animState.sprintProgress = Mth.lerp(sprintFactor, animState.sprintProgress, targetSprint);
            float targetEat = isEating ? 1.0F : 0.0F;
            float eatFactor = 1.0F - (float)Math.exp(-(speed * 1.2F) * dt);
            animState.eatProgress = Mth.lerp(eatFactor, animState.eatProgress, targetEat);
            float targetFall = canFall ? 1.0F : 0.0F;
            float fallFactor = 1.0F - (float)Math.exp(-(speed * 0.9F) * dt);
            animState.fallProgress = Mth.lerp(fallFactor, animState.fallProgress, targetFall);
         } else {
            animState.sprintProgress = canNaruto ? 1.0F : 0.0F;
            animState.eatProgress = isEating ? 1.0F : 0.0F;
            animState.fallProgress = canFall ? 1.0F : 0.0F;
         }

         float p = animState.sprintProgress;
         float ep = animState.eatProgress;
         float fp = animState.fallProgress;
         if (!(p < 0.001F) || !(ep < 0.001F) || !(fp < 0.001F)) {
            float ease = p * p * (3.0F - 2.0F * p);
            float eatEase = ep * ep * (3.0F - 2.0F * ep);
            float fallEase = fp * fp * (3.0F - 2.0F * fp);
            HumanoidArm eatingArm = null;
            if (ep > 0.001F) {
               InteractionHand hand = data != null && data.eatingHand() != null
                  ? data.eatingHand()
                  : (state.useItemHand != null ? state.useItemHand : InteractionHand.MAIN_HAND);
               eatingArm = hand == InteractionHand.MAIN_HAND ? state.mainArm : (state.mainArm == HumanoidArm.RIGHT ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
            }

            if (ease > 0.001F) {
               float targetTilt = (float)Math.toRadians(this.bodyTilt.get().floatValue());
               float tilt = targetTilt * ease;
               float dropY = (1.0F - Mth.cos(tilt)) * 2.0F;
               float vanillaBodyX = body.xRot;
               body.xRot = Mth.lerp(ease, vanillaBodyX, targetTilt);
               body.setPos(0.0F, dropY, 0.0F);
               float vanillaHeadX = head.xRot;
               float targetHeadX = state.xRot * (float) (Math.PI / 180.0) - targetTilt * 0.45F;
               head.xRot = Mth.lerp(ease, vanillaHeadX, targetHeadX);
               head.setPos(0.0F, dropY, 0.0F);
               float targetLegAngle = (float)Math.toRadians(this.legTilt.get().floatValue());
               float legBackward = targetLegAngle * ease;
               rightLeg.xRot += legBackward;
               leftLeg.xRot += legBackward;
               float hipZ = Mth.sin(tilt) * 8.5F;
               float hipY = 12.0F - (1.0F - Mth.cos(tilt)) * 2.0F;
               rightLeg.setPos(-1.9F, hipY, hipZ);
               leftLeg.setPos(1.9F, hipY, hipZ);
            } else if (fallEase > 0.001F) {
               body.xRot = Mth.lerp(fallEase, body.xRot, -0.08F);
               float fallLegSwing = this.fallFlutter.get() ? Mth.sin(state.ageInTicks * 0.45F) * 0.08F : 0.0F;
               rightLeg.xRot = Mth.lerp(fallEase, rightLeg.xRot, 0.22F + fallLegSwing);
               leftLeg.xRot = Mth.lerp(fallEase, leftLeg.xRot, -0.15F - fallLegSwing);
               rightLeg.zRot = Mth.lerp(fallEase, rightLeg.zRot, 0.08F);
               leftLeg.zRot = Mth.lerp(fallEase, leftLeg.zRot, -0.08F);
            }

            float pitch = (float)Math.toRadians(this.armPitch.get().floatValue());
            float spread = (float)Math.toRadians(this.armSpread.get().floatValue());
            float flut = this.flutter.get()
               ? Mth.sin(state.ageInTicks * 0.5F) * 0.04F + Mth.cos(state.walkAnimationPos * 0.6662F) * 0.05F * state.walkAnimationSpeed
               : 0.0F;
            float sweepFlare = Mth.sin(ease * (float) Math.PI) * 0.22F;
            float eatAngle = -((float)Math.toRadians(this.eatArmAngle.get().floatValue()));
            float chewX = this.chewMotion.get() ? Mth.sin(state.ageInTicks * 0.85F) * 0.07F : 0.0F;
            float chewY = this.chewMotion.get() ? Mth.cos(state.ageInTicks * 0.85F) * 0.04F : 0.0F;
            float chewZ = this.chewMotion.get() ? Mth.sin(state.ageInTicks * 0.85F) * 0.035F : 0.0F;
            float fallPitch = -((float)Math.toRadians(this.fallArmAngle.get().floatValue()));
            float fallSpread = 0.4F;
            float fallFlut = this.fallFlutter.get() ? Mth.sin(state.ageInTicks * 0.75F) * 0.08F : 0.0F;
            float fallFlutZ = this.fallFlutter.get() ? Mth.cos(state.ageInTicks * 0.75F) * 0.05F : 0.0F;
            float vanillaRightX = rightArm.xRot;
            float vanillaRightY = rightArm.yRot;
            float vanillaRightZ = rightArm.zRot;
            if (eatingArm == HumanoidArm.RIGHT && eatEase > 0.001F) {
               float eatX = eatAngle + chewX;
               float eatY = -0.44F + chewY;
               float eatZ = 0.21F + chewZ;
               float baseRx = ease > 0.001F ? Mth.lerp(ease, vanillaRightX, pitch + flut) : vanillaRightX;
               float baseRy = ease > 0.001F ? Mth.lerp(ease, vanillaRightY, 0.08F) : vanillaRightY;
               float baseRz = ease > 0.001F ? Mth.lerp(ease, vanillaRightZ, spread + flut * 0.5F) : vanillaRightZ;
               rightArm.xRot = Mth.lerp(eatEase, baseRx, eatX);
               rightArm.yRot = Mth.lerp(eatEase, baseRy, eatY);
               rightArm.zRot = Mth.lerp(eatEase, baseRz, eatZ);
            } else if ((!(state.attackTime > 0.0F) || state.attackArm != HumanoidArm.RIGHT) && !isSpecialArmPose(state.rightArmPose)) {
               if (ease > 0.001F) {
                  float targetRightX = pitch + flut;
                  float targetRightY = 0.08F;
                  float targetRightZ = spread + flut * 0.5F + sweepFlare;
                  rightArm.xRot = Mth.lerp(ease, vanillaRightX, targetRightX);
                  rightArm.yRot = Mth.lerp(ease, vanillaRightY, targetRightY);
                  rightArm.zRot = Mth.lerp(ease, vanillaRightZ, targetRightZ);
               }

               if (fallEase > 0.001F) {
                  float targetFallX = fallPitch + fallFlut;
                  float targetFallZ = fallSpread + fallFlutZ;
                  rightArm.xRot = Mth.lerp(fallEase, rightArm.xRot, targetFallX);
                  rightArm.zRot = Mth.lerp(fallEase, rightArm.zRot, targetFallZ);
               }
            }

            float vanillaLeftX = leftArm.xRot;
            float vanillaLeftY = leftArm.yRot;
            float vanillaLeftZ = leftArm.zRot;
            if (eatingArm == HumanoidArm.LEFT && eatEase > 0.001F) {
               float eatX = eatAngle + chewX;
               float eatY = 0.44F - chewY;
               float eatZ = -0.21F - chewZ;
               float baseLx = ease > 0.001F ? Mth.lerp(ease, vanillaLeftX, pitch - flut) : vanillaLeftX;
               float baseLy = ease > 0.001F ? Mth.lerp(ease, vanillaLeftY, -0.08F) : vanillaLeftY;
               float baseLz = ease > 0.001F ? Mth.lerp(ease, vanillaLeftZ, -spread - flut * 0.5F) : vanillaLeftZ;
               leftArm.xRot = Mth.lerp(eatEase, baseLx, eatX);
               leftArm.yRot = Mth.lerp(eatEase, baseLy, eatY);
               leftArm.zRot = Mth.lerp(eatEase, baseLz, eatZ);
            } else if ((!(state.attackTime > 0.0F) || state.attackArm != HumanoidArm.LEFT) && !isSpecialArmPose(state.leftArmPose)) {
               if (ease > 0.001F) {
                  float targetLeftX = pitch - flut;
                  float targetLeftY = -0.08F;
                  float targetLeftZ = -spread - flut * 0.5F - sweepFlare;
                  leftArm.xRot = Mth.lerp(ease, vanillaLeftX, targetLeftX);
                  leftArm.yRot = Mth.lerp(ease, vanillaLeftY, targetLeftY);
                  leftArm.zRot = Mth.lerp(ease, vanillaLeftZ, targetLeftZ);
               }

               if (fallEase > 0.001F) {
                  float targetFallX = fallPitch + fallFlut;
                  float targetFallZ = -fallSpread - fallFlutZ;
                  leftArm.xRot = Mth.lerp(fallEase, leftArm.xRot, targetFallX);
                  leftArm.zRot = Mth.lerp(fallEase, leftArm.zRot, targetFallZ);
               }
            }
         }
      }
   }

   private static int getEntityId(HumanoidRenderState state) {
      return state instanceof AvatarRenderState avatarState ? avatarState.id : System.identityHashCode(state);
   }

   private static void periodicCleanup(long nowMillis) {
      if (nowMillis - lastCleanupTime >= 5000L) {
         lastCleanupTime = nowMillis;
         Iterator<Entry<Integer, NarutoRun.EntityAnimState>> it = ANIM_STATES.entrySet().iterator();

         while (it.hasNext()) {
            Entry<Integer, NarutoRun.EntityAnimState> entry = it.next();
            if (nowMillis - entry.getValue().lastSeenTime > 8000L) {
               it.remove();
            }
         }
      }
   }

   private static boolean isStateEating(HumanoidRenderState state) {
      if (state.isUsingItem && state.useItemHand != null) {
         HumanoidArm arm = state.useItemHand == InteractionHand.MAIN_HAND
            ? state.mainArm
            : (state.mainArm == HumanoidArm.RIGHT ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
         ItemStack stack = arm == HumanoidArm.RIGHT ? state.rightHandItemStack : state.leftHandItemStack;
         return isFoodOrDrink(stack);
      } else {
         return false;
      }
   }

   private static boolean isSpecialArmPose(ArmPose pose) {
      return pose == null
         ? false
         : pose == ArmPose.BOW_AND_ARROW
            || pose == ArmPose.CROSSBOW_HOLD
            || pose == ArmPose.CROSSBOW_CHARGE
            || pose == ArmPose.SPYGLASS
            || pose == ArmPose.TOOT_HORN
            || pose == ArmPose.SPEAR;
   }

   public static final class EntityAnimState {
      public float sprintProgress = 0.0F;
      public float eatProgress = 0.0F;
      public float fallProgress = 0.0F;
      public long lastUpdateTime = 0L;
      public long lastSeenTime = 0L;
   }

   public record PlayerStateData(
      boolean isLocalPlayer,
      boolean isFriend,
      boolean isSprinting,
      boolean isEating,
      InteractionHand eatingHand,
      boolean isFalling
   ) {
      public PlayerStateData {
      }
   }
}
