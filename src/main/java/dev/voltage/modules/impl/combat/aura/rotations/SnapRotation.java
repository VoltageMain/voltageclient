package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SnapRotation
extends RotateModel {
    public static float snapRandomizationStrengthBeforeHit = 10.0f;
    public static float snapRandomizationStrengthOnHit = 10.0f;
    public static float snapLerpBeforeHit = 1.0f;
    public static float snapLerpOnHit = 1.0f;
    public static float snapFovSetting = 40.0f;
    public static float snapHitTiming = 0.7f;
    public static int snapFovAlpha = 180;
    public static boolean snapBypassEnabled = false;
    public static long snapBypassUntil = 0L;
    public static boolean snapIdle = false;
    private static final float EXACT_ATTACK_COOLDOWN = 0.999f;

    public SnapRotation() {
    }

    public static boolean isExactAttackTiming() {
        return snapHitTiming >= 0.999f;
    }

    @Override
    public Rotation update(Rotation current, LivingEntity target) {
        float gcd;
        float pitch;
        float yaw;
        boolean shouldSnap;
        boolean exactAttackSnap;
        this.target = target;
        if (this.mc.player == null || target == null) {
            return current;
        }
        long currentTime = System.currentTimeMillis();
        float attackCooldown = Aura.getNormalizedAttackCooldown();
        boolean bl = exactAttackSnap = SnapRotation.isExactAttackTiming() && attackCooldown >= 0.999f;
        if (snapBypassEnabled && currentTime < snapBypassUntil) {
            snapIdle = false;
            return current;
        }
        Vec3 hvec = this.getAimPoint(target);
        float targetYaw = (float)Math.toDegrees(Math.atan2(hvec.z - this.mc.player.getZ(), hvec.x - this.mc.player.getX())) - 90.0f;
        float targetPitch = (float)(-Math.toDegrees(Math.atan2(hvec.y - this.mc.player.getEyeY(), Math.sqrt(Math.pow(hvec.x - this.mc.player.getX(), 2.0) + Math.pow(hvec.z - this.mc.player.getZ(), 2.0)))));
        boolean instantSnap = exactAttackSnap || !SnapRotation.isExactAttackTiming() && attackCooldown > snapHitTiming;
        boolean rayTracePassed = this.getMouseOver(target, this.mc.player.getYRot(), this.mc.player.getXRot(), (double)this.mc.player.distanceTo((Entity)target) + 1.0, 0.94f);
        boolean check2 = this.mc.player.isUsingItem();
        boolean check3 = this.lookTarget(target);
        boolean check4 = false;
        if (!this.mc.player.onGround() && this.mc.player.fallDistance > 0.0) {
            check4 = true;
        } else if (this.mc.player.onGround() && !(this.mc.player.fallDistance > 0.0)) {
            check4 = true;
        }
        boolean bl2 = shouldSnap = exactAttackSnap || instantSnap && !rayTracePassed && !check2 && !check3 && check4;
        if (exactAttackSnap) {
            yaw = targetYaw;
            pitch = targetPitch;
        } else if (shouldSnap) {
            yaw = this.lerpAngle(current.getYaw(), targetYaw, snapLerpOnHit);
            pitch = this.lerpAngle(current.getPitch(), targetPitch, snapLerpOnHit);
        } else {
            yaw = this.lerpAngle(current.getYaw(), this.mc.player.getYRot(), snapLerpBeforeHit);
            pitch = this.lerpAngle(current.getPitch(), this.mc.player.getXRot(), snapLerpBeforeHit);
        }
        if (!shouldSnap) {
            double time = 120.0;
            float minRnd = Mth.clamp((float)(snapRandomizationStrengthBeforeHit - 6.0f), (float)0.0f, (float)16.0f) * 0.15f;
            float maxRnd = snapRandomizationStrengthBeforeHit * 0.15f;
            yaw += (float)((double)Mth.lerp((float)ThreadLocalRandom.current().nextFloat(), (float)minRnd, (float)maxRnd) * Math.cos((double)currentTime / time));
            pitch += (float)((double)Mth.lerp((float)ThreadLocalRandom.current().nextFloat(), (float)(minRnd * 0.6f), (float)(maxRnd * 0.6f)) * Math.sin((double)currentTime / time));
        }
        if (Float.isFinite(gcd = GCDUtil.getGCDValue()) && gcd > 0.0f) {
            yaw -= (yaw - current.getYaw()) % gcd;
            pitch -= (pitch - current.getPitch()) % gcd;
        }
        pitch = Mth.clamp((float)pitch, (float)-90.0f, (float)90.0f);
        snapIdle = false;
        return new Rotation(yaw, pitch);
    }

    private Vec3 getAimPoint(LivingEntity target) {
        return target.getBoundingBox().getCenter();
    }

    private boolean lookTarget(LivingEntity target) {
        Vec3 targetDirection;
        if (target == null || this.mc.player == null) {
            return false;
        }
        Vec3 playerDirection = this.mc.player.getViewVector(1.0f);
        double angle = Math.toDegrees(Math.acos(playerDirection.dot(targetDirection = new Vec3(target.getX(), target.getY(), target.getZ()).subtract(this.mc.player.getEyePosition()).normalize())));
        return angle >= (double)snapFovSetting;
    }

    private boolean getMouseOver(LivingEntity target, float yaw, float pitch, double distance, float hitboxScale) {
        if (this.mc.player == null || target == null) {
            return false;
        }
        Vec3 startVec = this.mc.player.getEyePosition();
        Vec3 directionVec = new Rotation(yaw, pitch).toVector();
        Vec3 endVec = startVec.add(directionVec.scale(distance));
        AABB originalBox = target.getBoundingBox();
        double xShrink = originalBox.getXsize() * (double)(1.0f - hitboxScale) / 2.0;
        double zShrink = originalBox.getZsize() * (double)(1.0f - hitboxScale) / 2.0;
        AABB scaledBox = originalBox.inflate(-xShrink, 0.0, -zShrink);
        return scaledBox.clip(startVec, endVec).isPresent();
    }
}
