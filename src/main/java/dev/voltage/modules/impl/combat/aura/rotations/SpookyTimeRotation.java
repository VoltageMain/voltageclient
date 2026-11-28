package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.utils.combat.RayTraceUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class SpookyTimeRotation
extends RotateModel {
    private static final float AIM_STRENGTH = 100.0f;
    private static final float AIM_STRENGTH_MAX = 100.0f;
    private static final boolean RANDOMIZATION = true;
    private static final float RANDOMIZATION_STRENGTH = 1.5f;
    private static final float RANDOMIZATION_INTERPOLATION = 0.45f;
    private static final int PATTERN_HISTORY_LIMIT = 8;
    private static final int PATTERN_CANDIDATE_ATTEMPTS = 18;
    private LivingEntity lastTarget;
    private float frozenTargetPitch = 0.0f;
    private RandomPattern currentPattern = RandomPattern.defaultPattern();
    private long currentPatternId = 0L;
    private final List<RandomPattern> recentPatterns = new ArrayList<RandomPattern>();
    private long lastRandomRetargetTime = 0L;
    private int nextRandomRetargetDelayMs = SpookyTimeRotation.randomRetargetDelayMs(this.currentPattern);
    private float randomCurveYaw = 0.0f;
    private float randomCurvePitch = 0.0f;
    private float randomCurveTargetYaw = 0.0f;
    private float randomCurveTargetPitch = 0.0f;
    private float randomOffsetYaw = 0.0f;
    private float randomOffsetPitch = 0.0f;
    private float appliedPitchNoise = 0.0f;

    public SpookyTimeRotation() {
    }

    @Override
    public Rotation update(Rotation currentRotation, LivingEntity target) {
        float pitch;
        float yaw;
        if (this.mc.player == null || target == null) {
            this.lastTarget = null;
            return currentRotation;
        }
        if (this.lastTarget != target) {
            this.resetRandomState();
            this.lastTarget = target;
        }
        this.target = target;
        double deltaSeconds = this.getDeltaSeconds();
        float tickDelta = this.getTickDelta();
        Vec3 aimPointYaw = this.calculateTargetPoint(target, currentRotation);
        Vec3 aimPointPitch = this.interpolatedTargetCenter(target, tickDelta);
        float targetYaw = this.calcRotationTo(aimPointYaw, tickDelta).getYaw();
        float targetPitch = this.calcRotationTo(aimPointPitch, tickDelta).getPitch();
        float cd = Aura.getNormalizedAttackCooldown();
        boolean isFirstAttack = Aura.INSTANCE != null && Aura.INSTANCE.isFirstAttack();
        boolean aboutToAttack = cd >= 0.7f || isFirstAttack;
        float pitchLerpFactor = aboutToAttack ? 0.85f : 0.45f;
        this.frozenTargetPitch = this.lerpAngle(this.frozenTargetPitch, targetPitch, pitchLerpFactor);
        Rotation targetRotation = new Rotation(targetYaw, this.frozenTargetPitch);
        Rotation randomized = this.applyRandomization(targetRotation, deltaSeconds);
        if (isFirstAttack) {
            yaw = randomized.getYaw();
            pitch = randomized.getPitch();
        } else {
            float yawDiff = Mth.wrapDegrees((float)(randomized.getYaw() - currentRotation.getYaw()));
            float maxYawStep = this.getMaxAssistStep(deltaSeconds, false, Math.abs(yawDiff));
            yawDiff = Mth.clamp((float)yawDiff, (float)(-maxYawStep), (float)maxYawStep);
            yaw = currentRotation.getYaw() + yawDiff;
            pitch = this.frozenTargetPitch;
            if (!aboutToAttack) {
                float targetPitchNoise = this.getRandomPitchNoise();
                float maxNoiseStep = Math.max(0.02f, (float)deltaSeconds * 12.0f);
                float randomPitchAssist = Mth.clamp((float)(targetPitchNoise - this.appliedPitchNoise), (float)(-maxNoiseStep), (float)maxNoiseStep);
                this.appliedPitchNoise += randomPitchAssist;
                pitch += this.appliedPitchNoise;
            }
            float finalLerpFactor = aboutToAttack ? 0.85f + cd * 0.15f : 0.45f;
            yaw = this.lerpAngle(currentRotation.getYaw(), yaw, finalLerpFactor);
            pitch = this.lerpAngle(currentRotation.getPitch(), pitch, finalLerpFactor);
        }
        pitch = Mth.clamp((float)pitch, (float)-90.0f, (float)90.0f);
        yaw = this.applyGCD(yaw);
        pitch = this.applyGCD(pitch);
        return new Rotation(yaw, pitch);
    }

    private Vec3 calculateTargetPoint(LivingEntity target, Rotation baseRotation) {
        float distance = this.mc.player.distanceTo((Entity)target);
        boolean rayTracePassed = RayTraceUtil.rayTraceSingleEntity((float)baseRotation.getYaw(), (float)baseRotation.getPitch(), (double)((double)distance + 1.0), (Entity)target);
        double heightPercent = rayTracePassed ? 1.0 : 0.78;
        return this.targetPoint(target, heightPercent);
    }

    private Rotation calcRotationTo(Vec3 aimPoint, float tickDelta) {
        if (this.mc.player == null) {
            return new Rotation(0.0f, 0.0f);
        }
        Vec3 eyePos = this.mc.player.getEyePosition(tickDelta);
        double dx = aimPoint.x - eyePos.x;
        double dy = aimPoint.y - eyePos.y;
        double dz = aimPoint.z - eyePos.z;
        double xz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = Mth.clamp((float)((float)(-Math.toDegrees(Math.atan2(dy, xz)))), (float)-90.0f, (float)90.0f);
        return new Rotation(yaw, pitch);
    }

    private float getMaxAssistStep(double deltaSeconds, boolean pitch, float difference) {
        float speedFactor = Mth.clamp((float)0.65f, (float)0.01f, (float)18.0f);
        float baseSpeed = pitch ? 180.0f + speedFactor * 600.0f : speedFactor * 1200.0f;
        float closeFactor = Mth.clamp((float)(difference / (pitch ? 8.0f : 10.0f)), (float)0.45f, (float)1.0f);
        return Math.max(0.1f, (float)deltaSeconds * baseSpeed * closeFactor);
    }

    private Rotation applyRandomization(Rotation rotation, double deltaSeconds) {
        float strength = 1.5f;
        if (strength <= 1.0E-4f) {
            this.randomCurveYaw = 0.0f;
            this.randomCurvePitch = 0.0f;
            this.randomCurveTargetYaw = 0.0f;
            this.randomCurveTargetPitch = 0.0f;
            this.randomOffsetYaw = 0.0f;
            this.randomOffsetPitch = 0.0f;
            return rotation;
        }
        float interpolationFactor = 0.45f;
        float interpolationDamp = 1.0f - interpolationFactor * 0.85f;
        float dt = (float)Mth.clamp((double)deltaSeconds, (double)0.001, (double)0.2);
        long now = System.currentTimeMillis();
        if (now - this.lastRandomRetargetTime > (long)this.nextRandomRetargetDelayMs) {
            this.randomCurveTargetYaw = ThreadLocalRandom.current().nextFloat(-this.currentPattern.maxCurveYaw(), this.currentPattern.maxCurveYaw()) * strength;
            this.randomCurveTargetPitch = ThreadLocalRandom.current().nextFloat(-this.currentPattern.maxCurvePitch(), this.currentPattern.maxCurvePitch()) * strength;
            this.lastRandomRetargetTime = now;
            this.nextRandomRetargetDelayMs = SpookyTimeRotation.randomRetargetDelayMs(this.currentPattern);
        }
        float curveLerp = Mth.clamp((float)(dt * (3.2f + interpolationFactor * 10.8f)), (float)0.0f, (float)1.0f);
        this.randomCurveYaw += (this.randomCurveTargetYaw - this.randomCurveYaw) * curveLerp;
        this.randomCurvePitch += (this.randomCurveTargetPitch - this.randomCurvePitch) * curveLerp;
        float sineYaw = (float)Math.sin((float)now / this.currentPattern.sinePeriodYawMs()) * this.currentPattern.sineAmplitudeYaw() * strength * interpolationDamp;
        float sinePitch = (float)Math.sin((float)now / this.currentPattern.sinePeriodPitchMs()) * this.currentPattern.sineAmplitudePitch() * strength * interpolationDamp;
        float targetOffsetYaw = this.randomCurveYaw + sineYaw;
        float targetOffsetPitch = this.randomCurvePitch + sinePitch;
        float maxYawOffsetStep = this.currentPattern.yawStepPerSecond() * dt * strength * (0.45f + interpolationFactor * 0.55f);
        float maxPitchOffsetStep = this.currentPattern.pitchStepPerSecond() * dt * strength * (0.45f + interpolationFactor * 0.55f);
        this.randomOffsetYaw += Mth.clamp((float)(targetOffsetYaw - this.randomOffsetYaw), (float)(-maxYawOffsetStep), (float)maxYawOffsetStep);
        this.randomOffsetPitch += Mth.clamp((float)(targetOffsetPitch - this.randomOffsetPitch), (float)(-maxPitchOffsetStep), (float)maxPitchOffsetStep);
        float randomizedYaw = Mth.wrapDegrees((float)(rotation.getYaw() + this.randomOffsetYaw));
        float randomizedPitch = Mth.clamp((float)(rotation.getPitch() + this.randomOffsetPitch), (float)-90.0f, (float)90.0f);
        return new Rotation(randomizedYaw, randomizedPitch);
    }

    private float getRandomPitchNoise() {
        long now = System.currentTimeMillis();
        float strength = 1.5f;
        if (strength <= 1.0E-4f) {
            return 0.0f;
        }
        float interpolationDamp = 0.685f;
        float pitchNoise = this.randomCurvePitch * this.currentPattern.pitchNoiseCurveFactor() + (float)Math.sin((float)now / this.currentPattern.pitchNoiseSinePeriodMs()) * this.currentPattern.pitchNoiseSineAmplitude() * strength * interpolationDamp;
        return Mth.clamp((float)pitchNoise, (float)(-this.currentPattern.pitchNoiseClamp()), (float)this.currentPattern.pitchNoiseClamp());
    }

    public long generateRandomPattern() {
        RandomPattern nextPattern = this.createMostDistinctPattern();
        this.applyPattern(nextPattern);
        this.rememberPattern(nextPattern);
        ++this.currentPatternId;
        return this.currentPatternId;
    }

    public long getCurrentPatternId() {
        return this.currentPatternId;
    }

    private double getDeltaSeconds() {
        return 0.05;
    }

    private float getTickDelta() {
        if (this.mc == null || this.mc.getDeltaTracker() == null) {
            return 1.0f;
        }
        return Mth.clamp((float)this.mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), (float)0.0f, (float)1.0f);
    }

    private Vec3 interpolatedTargetCenter(LivingEntity target, float tickDelta) {
        Vec3 vel = target.getDeltaMovement();
        double x = Mth.lerp((double)tickDelta, (double)target.xo, (double)target.getX()) + vel.x * 1.25;
        double y = Mth.lerp((double)tickDelta, (double)target.yo, (double)target.getY()) + (double)target.getBbHeight() * 0.6 + vel.y * 0.8;
        double z = Mth.lerp((double)tickDelta, (double)target.zo, (double)target.getZ()) + vel.z * 1.25;
        return new Vec3(x, y, z);
    }

    private RandomPattern createMostDistinctPattern() {
        RandomPattern bestPattern = RandomPattern.randomPattern();
        double bestScore = this.scorePattern(bestPattern);
        for (int i = 1; i < 18; ++i) {
            RandomPattern candidate = RandomPattern.randomPattern();
            double score = this.scorePattern(candidate);
            if (!(score > bestScore)) continue;
            bestScore = score;
            bestPattern = candidate;
        }
        return bestPattern;
    }

    private double scorePattern(RandomPattern candidate) {
        double minDistance = this.patternDistance(candidate, this.currentPattern);
        for (RandomPattern previous : this.recentPatterns) {
            minDistance = Math.min(minDistance, this.patternDistance(candidate, previous));
        }
        return minDistance + ThreadLocalRandom.current().nextDouble(0.0, 0.02);
    }

    private double patternDistance(RandomPattern a, RandomPattern b) {
        double distance = 0.0;
        distance += (double)Math.abs(a.maxCurveYaw() - b.maxCurveYaw()) / 3.5;
        distance += (double)Math.abs(a.maxCurvePitch() - b.maxCurvePitch()) / 2.6;
        distance += (double)Math.abs(a.sineAmplitudeYaw() - b.sineAmplitudeYaw()) / 0.45;
        distance += (double)Math.abs(a.sineAmplitudePitch() - b.sineAmplitudePitch()) / 0.4;
        distance += (double)Math.abs(a.sinePeriodYawMs() - b.sinePeriodYawMs()) / 220.0;
        distance += (double)Math.abs(a.sinePeriodPitchMs() - b.sinePeriodPitchMs()) / 220.0;
        distance += (double)Math.abs(a.yawStepPerSecond() - b.yawStepPerSecond()) / 12.0;
        distance += (double)Math.abs(a.pitchStepPerSecond() - b.pitchStepPerSecond()) / 6.0;
        distance += (double)Math.abs(a.minRetargetDelayMs() - b.minRetargetDelayMs()) / 280.0;
        distance += (double)Math.abs(a.maxRetargetDelayMs() - b.maxRetargetDelayMs()) / 420.0;
        distance += (double)Math.abs(a.pitchNoiseCurveFactor() - b.pitchNoiseCurveFactor()) / 1.0;
        distance += (double)Math.abs(a.pitchNoiseSineAmplitude() - b.pitchNoiseSineAmplitude()) / 0.8;
        distance += (double)Math.abs(a.pitchNoiseSinePeriodMs() - b.pitchNoiseSinePeriodMs()) / 220.0;
        return distance += (double)Math.abs(a.pitchNoiseClamp() - b.pitchNoiseClamp()) / 2.2;
    }

    private void applyPattern(RandomPattern pattern) {
        this.currentPattern = pattern;
        this.nextRandomRetargetDelayMs = SpookyTimeRotation.randomRetargetDelayMs(pattern);
        this.lastRandomRetargetTime = 0L;
        this.randomCurveYaw = 0.0f;
        this.randomCurvePitch = 0.0f;
        this.randomCurveTargetYaw = 0.0f;
        this.randomCurveTargetPitch = 0.0f;
        this.randomOffsetYaw = 0.0f;
        this.randomOffsetPitch = 0.0f;
        this.appliedPitchNoise = 0.0f;
    }

    private void rememberPattern(RandomPattern pattern) {
        this.recentPatterns.add(0, pattern);
        while (this.recentPatterns.size() > 8) {
            this.recentPatterns.remove(this.recentPatterns.size() - 1);
        }
    }

    private void resetRandomState() {
        this.randomOffsetYaw = 0.0f;
        this.randomOffsetPitch = 0.0f;
        this.randomCurveTargetYaw = 0.0f;
        this.randomCurveTargetPitch = 0.0f;
        this.appliedPitchNoise = 0.0f;
        this.lastRandomRetargetTime = 0L;
    }

    private static int randomRetargetDelayMs(RandomPattern pattern) {
        int minDelay = Math.max(30, pattern.minRetargetDelayMs());
        int maxDelay = Math.max(minDelay + 1, pattern.maxRetargetDelayMs());
        return ThreadLocalRandom.current().nextInt(minDelay, maxDelay + 1);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastTarget = null;
        if (this.currentPatternId == 0L) {
            this.generateRandomPattern();
        } else {
            this.applyPattern(this.currentPattern);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.lastTarget = null;
        this.resetRandomState();
    }

    private static class RandomPattern {
        private final float maxCurveYaw;
        private final float maxCurvePitch;
        private final float sineAmplitudeYaw;
        private final float sineAmplitudePitch;
        private final float sinePeriodYawMs;
        private final float sinePeriodPitchMs;
        private final float yawStepPerSecond;
        private final float pitchStepPerSecond;
        private final int minRetargetDelayMs;
        private final int maxRetargetDelayMs;
        private final float pitchNoiseCurveFactor;
        private final float pitchNoiseSineAmplitude;
        private final float pitchNoiseSinePeriodMs;
        private final float pitchNoiseClamp;

        public RandomPattern(float maxCurveYaw, float maxCurvePitch, float sineAmplitudeYaw, float sineAmplitudePitch, float sinePeriodYawMs, float sinePeriodPitchMs, float yawStepPerSecond, float pitchStepPerSecond, int minRetargetDelayMs, int maxRetargetDelayMs, float pitchNoiseCurveFactor, float pitchNoiseSineAmplitude, float pitchNoiseSinePeriodMs, float pitchNoiseClamp) {
            this.maxCurveYaw = maxCurveYaw;
            this.maxCurvePitch = maxCurvePitch;
            this.sineAmplitudeYaw = sineAmplitudeYaw;
            this.sineAmplitudePitch = sineAmplitudePitch;
            this.sinePeriodYawMs = sinePeriodYawMs;
            this.sinePeriodPitchMs = sinePeriodPitchMs;
            this.yawStepPerSecond = yawStepPerSecond;
            this.pitchStepPerSecond = pitchStepPerSecond;
            this.minRetargetDelayMs = minRetargetDelayMs;
            this.maxRetargetDelayMs = maxRetargetDelayMs;
            this.pitchNoiseCurveFactor = pitchNoiseCurveFactor;
            this.pitchNoiseSineAmplitude = pitchNoiseSineAmplitude;
            this.pitchNoiseSinePeriodMs = pitchNoiseSinePeriodMs;
            this.pitchNoiseClamp = pitchNoiseClamp;
        }

        public float maxCurveYaw() {
            return this.maxCurveYaw;
        }

        public float maxCurvePitch() {
            return this.maxCurvePitch;
        }

        public float sineAmplitudeYaw() {
            return this.sineAmplitudeYaw;
        }

        public float sineAmplitudePitch() {
            return this.sineAmplitudePitch;
        }

        public float sinePeriodYawMs() {
            return this.sinePeriodYawMs;
        }

        public float sinePeriodPitchMs() {
            return this.sinePeriodPitchMs;
        }

        public float yawStepPerSecond() {
            return this.yawStepPerSecond;
        }

        public float pitchStepPerSecond() {
            return this.pitchStepPerSecond;
        }

        public int minRetargetDelayMs() {
            return this.minRetargetDelayMs;
        }

        public int maxRetargetDelayMs() {
            return this.maxRetargetDelayMs;
        }

        public float pitchNoiseCurveFactor() {
            return this.pitchNoiseCurveFactor;
        }

        public float pitchNoiseSineAmplitude() {
            return this.pitchNoiseSineAmplitude;
        }

        public float pitchNoiseSinePeriodMs() {
            return this.pitchNoiseSinePeriodMs;
        }

        public float pitchNoiseClamp() {
            return this.pitchNoiseClamp;
        }

        private static RandomPattern defaultPattern() {
            return new RandomPattern(2.0f, 1.6f, 0.22f, 0.2f, 125.0f, 95.0f, 7.5f, 2.8f, 150, 300, 0.55f, 0.32f, 95.0f, 1.4f);
        }

        private static RandomPattern randomPattern() {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            int minDelay = random.nextInt(90, 280);
            int maxDelay = random.nextInt(minDelay + 55, 430);
            return new RandomPattern(random.nextFloat(1.05f, 3.35f), random.nextFloat(0.75f, 2.35f), random.nextFloat(0.09f, 0.4f), random.nextFloat(0.08f, 0.36f), random.nextFloat(80.0f, 310.0f), random.nextFloat(72.0f, 285.0f), random.nextFloat(4.3f, 15.5f), random.nextFloat(1.7f, 8.2f), minDelay, maxDelay, random.nextFloat(0.22f, 1.14f), random.nextFloat(0.13f, 0.83f), random.nextFloat(66.0f, 280.0f), random.nextFloat(0.75f, 2.35f));
        }
    }
}
