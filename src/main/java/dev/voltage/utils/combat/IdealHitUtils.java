package dev.voltage.utils.combat;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class IdealHitUtils {
   private static final int WATER_CRIT_INTENT_TICKS = 8;
   private static final int WATER_CRIT_CONTACT_TICKS = 10;
   private static final double WATER_CRIT_MIN_UPWARD_VELOCITY = 0.05;
   private static int lastWaterContactAge = Integer.MIN_VALUE;
   private static int lastWaterCritIntentAge = Integer.MIN_VALUE;

   private static boolean isModuleEnabled(String name) {
      Module module = ClientCore.INSTANCE.modules().modules().stream().filter(m -> m.name().equalsIgnoreCase(name)).findFirst().orElse(null);
      return module != null && module.isEnabled();
   }

   public static float getAICooldown() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player.getMainHandItem().isEmpty()) {
         return 0.9F;
      } else {
         return !(mc.player.getMainHandItem().getItem() instanceof AxeItem) && !(mc.player.getMainHandItem().getItem() instanceof ShovelItem) ? 0.93F : 0.95F;
      }
   }

   public static boolean canAIFall() {
      Minecraft mc = Minecraft.getInstance();
      BlockPos posWater = BlockPos.containing(mc.player.position().add(0.0, -0.4F, 0.0));
      return mc.level.getBlockState(posWater).is(Blocks.WATER)
         ? true
         : getBlock(0.0, 3.0, 0.0) == Blocks.AIR && getBlock(0.0, 2.0, 0.0) == Blocks.AIR && getBlock(0.0, 1.0, 0.0) == Blocks.AIR
            || mc.player.fallDistance < (getBlock(0.0, 2.0, 0.0) != Blocks.AIR ? 0.08F : 0.6F)
            || mc.player.fallDistance > 1.2F;
   }

   public static boolean canCritical(LivingEntity target) {
      Minecraft mc = Minecraft.getInstance();
      updateWaterCritState();
      boolean packetCrits = isModuleEnabled("PacketCriticals");
      boolean hasSlowFalling = mc.player.hasEffect(MobEffects.SLOW_FALLING);
      boolean inCobweb = isInCobweb();
      if (packetCrits && inCobweb) {
         return true;
      } else if (packetCrits && hasSlowFalling) {
         return mc.player.getDeltaMovement().y < 0.0 && mc.player.fallDistance > 0.0;
      } else if (isTryingWaterCrit()) {
         return isWaterCritWindow();
      } else if (cannotPerformCrit()) {
         return true;
      } else if (mc.player.onGround()) {
         return mc.options == null || !mc.options.keyJump.isDown();
      } else {
         boolean isCritPossible = mc.player.getDeltaMovement().y < 0.0 && mc.player.fallDistance > 0.0;
         if (isNoJumpDelayCeilingCritIntent()) {
            return isNoJumpDelayCeilingCritWindow();
         } else {
            return isNoJumpDelayJumpCritIntent() ? isNoJumpDelayJumpCritWindow() : isCritPossible;
         }
      }
   }

   private static boolean isNoJumpDelayCeilingCritIntent() {
      Minecraft mc = Minecraft.getInstance();
      return isModuleEnabled("NoJumpDelay") && mc.options != null && mc.options.keyJump.isDown() && hasLowCeilingForJumpCrit();
   }

   private static boolean isNoJumpDelayJumpCritIntent() {
      Minecraft mc = Minecraft.getInstance();
      return isModuleEnabled("NoJumpDelay") && mc.options != null && mc.options.keyJump.isDown();
   }

   private static boolean isNoJumpDelayCeilingCritWindow() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null
         && !mc.player.onGround()
         && mc.player.getDeltaMovement().y <= 0.01
         && !mc.player.isInWater()
         && !mc.player.isInLava()
         && !mc.player.onClimbable()
         && !mc.player.isPassenger()
         && !mc.player.getAbilities().flying;
   }

   public static boolean isNoJumpDelayJumpCritWindow() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null
         && mc.level != null
         && isModuleEnabled("NoJumpDelay")
         && mc.options != null
         && mc.options.keyJump.isDown()
         && !mc.player.onGround()
         && mc.player.getDeltaMovement().y < 0.0
         && !mc.player.isInWater()
         && !mc.player.isInLava()
         && !mc.player.onClimbable()
         && !mc.player.isPassenger()
         && !mc.player.getAbilities().flying
         && !mc.player.hasEffect(MobEffects.LEVITATION)
         && !mc.player.hasEffect(MobEffects.SLOW_FALLING)
         && !mc.player.hasEffect(MobEffects.BLINDNESS)
         && !mc.player.isFallFlying()
         && !isInCobweb();
   }

   private static boolean hasLowCeilingForJumpCrit() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         AABB box = mc.player.getBoundingBox().deflate(0.03);
         AABB headBox = new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + 0.32, box.maxZ);

         for (BlockPos pos : BlockPos.betweenClosed(
            Mth.floor(headBox.minX),
            Mth.floor(headBox.minY),
            Mth.floor(headBox.minZ),
            Mth.floor(headBox.maxX),
            Mth.floor(headBox.maxY),
            Mth.floor(headBox.maxZ)
         )) {
            BlockState state = mc.level.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(mc.level, pos).isEmpty()) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean canPacketCrit() {
      Minecraft mc = Minecraft.getInstance();
      return isInCobweb() || mc.player.hasEffect(MobEffects.SLOW_FALLING);
   }

   private static void updateWaterCritState() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         boolean nearWaterSurface = isNearWaterSurface();
         if (nearWaterSurface) {
            lastWaterContactAge = mc.player.tickCount;
            if (isWaterCritIntentState()) {
               lastWaterCritIntentAge = mc.player.tickCount;
            }
         }
      } else {
         lastWaterContactAge = Integer.MIN_VALUE;
         lastWaterCritIntentAge = Integer.MIN_VALUE;
      }
   }

   private static boolean isWaterCritIntentState() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && mc.options != null
         ? mc.options.keyJump.isDown() && !mc.player.onGround() && !mc.player.isInWater() && mc.player.getDeltaMovement().y > 0.05
         : false;
   }

   private static boolean isTryingWaterCrit() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && mc.options != null && mc.options.keyJump.isDown()
         ? mc.player.tickCount - lastWaterCritIntentAge <= 8 && mc.player.tickCount - lastWaterContactAge <= 10
         : false;
   }

   private static boolean isWaterCritWindow() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && !mc.player.onGround() && !mc.player.isInWater() && mc.player.fallDistance > 0.0 && mc.player.getDeltaMovement().y < 0.0;
   }

   private static boolean isNearWaterSurface() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         BlockPos below = BlockPos.containing(mc.player.position().add(0.0, -0.4F, 0.0));
         return mc.player.isInWater() || mc.level.getBlockState(below).is(Blocks.WATER);
      } else {
         return false;
      }
   }

   private static boolean cannotPerformCrit() {
      Minecraft mc = Minecraft.getInstance();
      boolean cobweb = isInCobweb();
      BlockPos posWater = BlockPos.containing(mc.player.position().add(0.0, mc.player.getBbHeight() / 2.0F, 0.0));
      boolean headBlocked = false;
      if (mc.player.onGround()) {
         BlockPos headPos = mc.player.blockPosition().above(2);
         headBlocked = !mc.level.getBlockState(headPos).isAir();
      }

      return mc.player.isInLava()
         || mc.player.onClimbable()
         || mc.level.getBlockState(posWater).is(Blocks.WATER)
         || mc.player.hasEffect(MobEffects.LEVITATION)
         || mc.player.hasEffect(MobEffects.SLOW_FALLING)
         || mc.player.hasEffect(MobEffects.BLINDNESS)
         || cobweb
         || mc.player.isFallFlying()
         || mc.player.isPassenger()
         || mc.player.getAbilities().flying
         || mc.player.isInWater()
         || headBlocked;
   }

   public static boolean isInCobweb() {
      Minecraft mc = Minecraft.getInstance();
      AABB box = mc.player.getBoundingBox();

      for (BlockPos pos : BlockPos.betweenClosed(
         Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)
      )) {
         if (mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
            return true;
         }
      }

      return false;
   }

   public static Block getBlock(double x, double y, double z) {
      Minecraft mc = Minecraft.getInstance();
      return mc.level.getBlockState(mc.player.blockPosition().offset((int)x, (int)y, (int)z)).getBlock();
   }

   public static boolean findFall(float fallDistance) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 rotationVec = mc.player.getLookAngle();
      double tempVelocityX = mc.player.getDeltaMovement().x;
      double tempVelocityY = mc.player.getDeltaMovement().y;
      double tempVelocityZ = mc.player.getDeltaMovement().z;
      float n = Mth.cos(mc.player.getXRot() * (float) (Math.PI / 180.0));
      n = (float)(n * n * Math.min(rotationVec.length() / 0.4, 1.0));
      Vec3 vec3d = new Vec3(tempVelocityX, tempVelocityY, tempVelocityZ).add(0.0, 0.08 * (-1.0 + n * 0.75), 0.0);
      tempVelocityY = vec3d.y * 0.98F;
      return tempVelocityY < fallDistance;
   }
}
