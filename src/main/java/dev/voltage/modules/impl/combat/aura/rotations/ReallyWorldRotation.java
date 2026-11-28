package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class ReallyWorldRotation
extends RotateModel {
    public ReallyWorldRotation() {
    }

    @Override
    public Rotation update(Rotation currentRotation, LivingEntity target) {
        float pitch;
        float yaw;
        if (this.mc.player == null || target == null) {
            return currentRotation;
        }
        this.target = target;
        Vec3 targetPos = target.position();
        Vec3 vel = target.getDeltaMovement();
        Vec3 predPos = targetPos.add(vel.x * 1.25, vel.y * 1.0, vel.z * 1.25);
        Vec3 hvec = target.isFallFlying() ? predPos.add(0.0, 0.5, 0.0) : predPos.add(0.0, (double)1.2f, 0.0);
        Rotation targetRotation = this.calcAim(hvec);
        if (!this.mc.player.isFallFlying()) {
            float cd = Aura.getNormalizedAttackCooldown();
            Aura aura = Aura.INSTANCE;
            boolean isFirstAttack = aura != null && aura.isFirstAttack();
            float speed = cd >= 0.7f || isFirstAttack ? 0.85f + cd * 0.15f : 0.5f + cd * 0.25f;
            float targetYaw = targetRotation.getYaw();
            float targetPitch = targetRotation.getPitch();
            yaw = this.lerpAngle(currentRotation.getYaw(), targetYaw, speed);
            pitch = this.lerpAngle(currentRotation.getPitch(), targetPitch, speed);
            if (cd < 0.75f && !isFirstAttack) {
                long time = System.currentTimeMillis();
                float swayYaw = (float)Math.sin((double)time * 0.006) * 0.14f;
                float swayPitch = (float)Math.cos((double)time * 0.008) * 0.08f;
                yaw += swayYaw;
                pitch += swayPitch;
            }
        } else {
            yaw = this.lerpAngle(currentRotation.getYaw(), targetRotation.getYaw(), 0.7f);
            pitch = this.lerpAngle(currentRotation.getPitch(), targetRotation.getPitch(), 0.7f);
        }
        float gcd = GCDUtil.getGCDValue();
        if (gcd > 0.0f) {
            yaw = currentRotation.getYaw() + (float)Math.round((yaw - currentRotation.getYaw()) / gcd) * gcd;
            pitch = currentRotation.getPitch() + (float)Math.round((pitch - currentRotation.getPitch()) / gcd) * gcd;
        }
        pitch = Mth.clamp((float)pitch, (float)-89.0f, (float)89.0f);
        return new Rotation(yaw, pitch);
    }
}
