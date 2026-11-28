package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FunTimeRotation
extends RotateModel {
    private LivingEntity trackedTarget;
    private Vec3 currentAimPoint;
    private Vec3 targetAimPoint;
    private long nextAimPointChangeMs;
    private long lastUpdateMs;
    private float yawCarry;
    private float pitchCarry;
    private float jitterYawState;
    private float jitterPitchState;
    private float lastGcd;
    private float approachYaw;
    private float approachPitch;
    private float approachYawTarget;
    private float approachPitchTarget;
    private long nextApproachRetargetMs;

    public FunTimeRotation() {
    }

    public void reset() {
        this.trackedTarget = null;
        this.currentAimPoint = null;
        this.targetAimPoint = null;
        this.nextAimPointChangeMs = 0L;
        this.lastUpdateMs = 0L;
        this.yawCarry = 0.0f;
        this.pitchCarry = 0.0f;
        this.jitterYawState = 0.0f;
        this.jitterPitchState = 0.0f;
        this.lastGcd = 0.0f;
        this.approachYaw = 0.0f;
        this.approachPitch = 0.0f;
        this.approachYawTarget = 0.0f;
        this.approachPitchTarget = 0.0f;
        this.nextApproachRetargetMs = 0L;
    }

    @Override
    public Rotation update(Rotation currentRotation, LivingEntity target) {
        if (this.mc.player == null || target == null || !target.isAlive()) {
            this.reset();
            return currentRotation;
        }
        Aura aura = Aura.INSTANCE;
        if (aura == null || !aura.isEnabled()) {
            this.reset();
            return currentRotation;
        }
        long now = System.currentTimeMillis();
        float dtMs = this.lastUpdateMs == 0L ? 50.0f : (float)Math.min(150L, Math.max(1L, now - this.lastUpdateMs));
        this.lastUpdateMs = now;
        if (this.trackedTarget != target) {
            this.trackedTarget = target;
            this.targetAimPoint = this.currentAimPoint = this.selectPointInHitbox(target);
            this.nextAimPointChangeMs = now;
        }
        this.target = target;
        double distance = this.mc.player.getEyePosition().distanceTo(target.getBoundingBox().getCenter());
        boolean readyToAttack = aura.isFirstAttack() || aura.canAttackNow();
        boolean focus = distance <= aura.getEffectiveAttackRange() && readyToAttack;
        this.updateApproachOffset(now, dtMs, focus);
        if (now >= this.nextAimPointChangeMs) {
            this.targetAimPoint = this.selectPointInHitbox(target);
            this.nextAimPointChangeMs = now + (focus ? ThreadLocalRandom.current().nextLong(180L, 280L) : ThreadLocalRandom.current().nextLong(300L, 480L));
        }
        float aimBlend = 1.0f - (float)Math.exp(-dtMs / (focus ? 85.0f : 150.0f));
        this.currentAimPoint = this.currentAimPoint.lerp(this.targetAimPoint, (double)aimBlend);
        Vec3 velocity = target.getDeltaMovement();
        float leadTicks = focus ? 0.45f : 0.75f;
        Vec3 lead = new Vec3(Mth.clamp((double)(velocity.x * (double)leadTicks), (double)-0.18, (double)0.18), Mth.clamp((double)(velocity.y * (double)leadTicks * 0.4), (double)-0.08, (double)0.08), Mth.clamp((double)(velocity.z * (double)leadTicks), (double)-0.18, (double)0.18));
        Rotation rawDesired = this.calcAim(this.currentAimPoint.add(lead));
        Rotation desired = new Rotation(rawDesired.getYaw() + this.approachYaw, Mth.clamp((float)(rawDesired.getPitch() + this.approachPitch), (float)-89.0f, (float)89.0f));
        float yawDelta = Mth.wrapDegrees((float)(desired.getYaw() - currentRotation.getYaw()));
        float pitchDelta = desired.getPitch() - currentRotation.getPitch();
        float response = 1.0f - (float)Math.exp(-dtMs / (focus ? 70.0f : 125.0f));
        float maxYawStep = (focus ? 18.0f : 11.0f) * dtMs / 50.0f;
        float maxPitchStep = (focus ? 10.0f : 7.0f) * dtMs / 50.0f;
        float yawStep = Mth.clamp((float)(yawDelta * response), (float)(-maxYawStep), (float)maxYawStep);
        float pitchStep = Mth.clamp((float)(pitchDelta * response), (float)(-maxPitchStep), (float)maxPitchStep);
        float gcd = GCDUtil.getGCDValue();
        this.updateJitter(dtMs, focus, yawDelta, pitchDelta, gcd);
        yawStep = this.applyJitter(yawStep, yawDelta, this.jitterYawState);
        pitchStep = this.applyJitter(pitchStep, pitchDelta, this.jitterPitchState);
        Rotation snapped = this.snapFromCurrent(currentRotation, yawStep, pitchStep, gcd);
        return snapped;
    }

    private Vec3 selectPointInHitbox(LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double x = box.getCenter().x + box.getXsize() * random.nextDouble(-0.22, 0.22);
        double y = box.minY + box.getYsize() * random.nextDouble(0.46, 0.64);
        double z = box.getCenter().z + box.getZsize() * random.nextDouble(-0.22, 0.22);
        return new Vec3(x, y, z);
    }

    private Rotation snapFromCurrent(Rotation current, float yawStep, float pitchStep, float gcd) {
        if (gcd > 0.0f && Float.isFinite(gcd)) {
            if (this.lastGcd > 0.0f && Math.abs(this.lastGcd - gcd) > 1.0E-5f) {
                this.yawCarry = 0.0f;
                this.pitchCarry = 0.0f;
            }
            this.lastGcd = gcd;
            float rawYaw = yawStep + this.yawCarry;
            float rawPitch = pitchStep + this.pitchCarry;
            yawStep = (float)Math.round(rawYaw / gcd) * gcd;
            pitchStep = (float)Math.round(rawPitch / gcd) * gcd;
            this.yawCarry = Mth.clamp((float)(rawYaw - yawStep), (float)(-gcd * 0.49f), (float)(gcd * 0.49f));
            this.pitchCarry = Mth.clamp((float)(rawPitch - pitchStep), (float)(-gcd * 0.49f), (float)(gcd * 0.49f));
        } else {
            this.yawCarry = 0.0f;
            this.pitchCarry = 0.0f;
            this.lastGcd = 0.0f;
        }
        return new Rotation(current.getYaw() + yawStep, Mth.clamp((float)(current.getPitch() + pitchStep), (float)-89.0f, (float)89.0f));
    }

    private void updateJitter(float dtMs, boolean focus, float yawDelta, float pitchDelta, float gcd) {
        float decay = (float)Math.pow(0.72f, dtMs / 50.0f);
        float innovation = (float)Math.sqrt(Math.max(0.0f, 1.0f - decay * decay));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        this.jitterYawState = Mth.clamp((float)(this.jitterYawState * decay + (float)random.nextGaussian() * 0.16f * innovation), (float)-0.42f, (float)0.42f);
        this.jitterPitchState = Mth.clamp((float)(this.jitterPitchState * decay + (float)random.nextGaussian() * 0.09f * innovation), (float)-0.24f, (float)0.24f);
        float minimum = Math.max(gcd * 1.5f, 0.1f);
        if (!focus || Math.abs(yawDelta) < minimum || Math.abs(yawDelta) > 6.5f) {
            this.jitterYawState *= 0.45f;
        }
        if (!focus || Math.abs(pitchDelta) < minimum || Math.abs(pitchDelta) > 4.5f) {
            this.jitterPitchState *= 0.45f;
        }
    }

    private float applyJitter(float step, float remaining, float jitter) {
        if (jitter == 0.0f || remaining == 0.0f) {
            return step;
        }
        float result = step + jitter;
        float remainingMagnitude = Math.abs(remaining);
        return Math.signum(result = Mth.clamp((float)result, (float)(-remainingMagnitude), (float)remainingMagnitude)) == Math.signum(remaining) ? result : 0.0f;
    }

    private void updateApproachOffset(long now, float dtMs, boolean focus) {
        if (!focus && now >= this.nextApproachRetargetMs) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            this.approachYawTarget = (random.nextBoolean() ? 1.0f : -1.0f) * random.nextFloat(2.8f, 6.2f);
            this.approachPitchTarget = random.nextFloat(-3.2f, 2.4f);
            this.nextApproachRetargetMs = now + random.nextLong(180L, 340L);
        }
        float response = focus ? 1.0f - (float)Math.exp(-dtMs / 28.0f) : 1.0f - (float)Math.exp(-dtMs / 145.0f);
        float yawTarget = focus ? 0.0f : this.approachYawTarget;
        float pitchTarget = focus ? 0.0f : this.approachPitchTarget;
        this.approachYaw += (yawTarget - this.approachYaw) * response;
        this.approachPitch += (pitchTarget - this.approachPitch) * response;
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.reset();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }
}
