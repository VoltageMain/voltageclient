package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public abstract class RotateModel {
    protected final Minecraft mc = Minecraft.getInstance();
    protected final Random random = new Random();
    protected LivingEntity target;
    protected final Map<String, SimpleLinearAnimation> animations = new HashMap<String, SimpleLinearAnimation>();
    private final Map<String, Vec3> randomOffsets = new HashMap<String, Vec3>();
    private final Map<String, Long> randomOffsetUpdateAt = new HashMap<String, Long>();

    public RotateModel() {
    }

    public abstract Rotation update(Rotation var1, LivingEntity var2);

    public void onEnable() {
        this.animations.clear();
        this.randomOffsets.clear();
        this.randomOffsetUpdateAt.clear();
    }

    public void onDisable() {
        this.animations.clear();
        this.randomOffsets.clear();
        this.randomOffsetUpdateAt.clear();
    }

    protected SimpleLinearAnimation animation(String name, long duration) {
        return this.animations.computeIfAbsent(name, k -> new SimpleLinearAnimation(duration, t -> Float.valueOf(t.floatValue() * t.floatValue() * (3.0f - 2.0f * t.floatValue()))));
    }

    protected SimpleLinearAnimation animation(String name, Function<Float, Float> easing, long duration) {
        return this.animations.computeIfAbsent(name, k -> new SimpleLinearAnimation(duration, easing));
    }

    protected Rotation calcAim(Vec3 targetPoint) {
        if (this.mc.player == null) {
            return new Rotation(0.0f, 0.0f);
        }
        Vec3 eyePos = this.mc.player.getEyePosition();
        double dx = targetPoint.x - eyePos.x;
        double dy = targetPoint.y - eyePos.y;
        double dz = targetPoint.z - eyePos.z;
        double xz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, xz)));
        pitch = Mth.clamp((float)pitch, (float)-90.0f, (float)90.0f);
        return new Rotation(yaw, pitch);
    }

    protected Vec3 baseTargetPoint(LivingEntity target, double heightFactor) {
        return new Vec3(target.getX(), target.getY() + (double)target.getBbHeight() * heightFactor, target.getZ());
    }

    protected Vec3 offsetTargetPoint(Vec3 point, double offsetX, double offsetY, double offsetZ) {
        return point.add(offsetX, offsetY, offsetZ);
    }

    protected Vec3 randomOffset(String key, long intervalMs, double maxOffsetX, double maxOffsetY, double maxOffsetZ) {
        long lastUpdate;
        long now = System.currentTimeMillis();
        if (now - (lastUpdate = this.randomOffsetUpdateAt.getOrDefault(key, 0L).longValue()) >= intervalMs || !this.randomOffsets.containsKey(key)) {
            double x = ThreadLocalRandom.current().nextDouble(-maxOffsetX, maxOffsetX);
            double y = ThreadLocalRandom.current().nextDouble(-maxOffsetY, maxOffsetY);
            double z = ThreadLocalRandom.current().nextDouble(-maxOffsetZ, maxOffsetZ);
            this.randomOffsets.put(key, new Vec3(x, y, z));
            this.randomOffsetUpdateAt.put(key, now);
        }
        return this.randomOffsets.get(key);
    }

    protected Vec3 withRandomOffset(Vec3 point, String key, long intervalMs, double maxOffsetX, double maxOffsetY, double maxOffsetZ) {
        return point.add(this.randomOffset(key, intervalMs, maxOffsetX, maxOffsetY, maxOffsetZ));
    }

    protected AimData aimTo(Rotation headVector, Vec3 targetPoint, float maxYawSpeed, float maxPitchSpeed) {
        Vec3 playerPos = this.mc.player.getEyePosition();
        Vec3 diff = targetPoint.subtract(playerPos);
        float yawToTarget = (float)Mth.wrapDegrees((double)(Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0));
        float pitchToTarget = (float)(-Math.toDegrees(Math.atan2(diff.y, Math.sqrt(diff.x * diff.x + diff.z * diff.z))));
        float yawDelta = Mth.wrapDegrees((float)(yawToTarget - headVector.getYaw()));
        float pitchDelta = Mth.wrapDegrees((float)(pitchToTarget - headVector.getPitch()));
        float finalYawSpeed = Math.min(Math.abs(yawDelta), maxYawSpeed);
        float finalPitchSpeed = Math.min(Math.abs(pitchDelta), maxPitchSpeed);
        return new AimData(yawToTarget, pitchToTarget, yawDelta, pitchDelta, finalYawSpeed, finalPitchSpeed);
    }

    protected AimData calcAim(Rotation headVector, Vec3 targetPoint, float maxYawSpeed, float maxPitchSpeed) {
        return this.aimTo(headVector, targetPoint, maxYawSpeed, maxPitchSpeed);
    }

    protected AimData calcAimAtTargetRandom(Rotation headVector, LivingEntity target, double heightFactor, String randomKey, long randomIntervalMs, double maxOffsetX, double maxOffsetY, double maxOffsetZ, float maxYawSpeed, float maxPitchSpeed) {
        Vec3 point = this.baseTargetPoint(target, heightFactor);
        point = this.withRandomOffset(point, randomKey, randomIntervalMs, maxOffsetX, maxOffsetY, maxOffsetZ);
        return this.aimTo(headVector, point, maxYawSpeed, maxPitchSpeed);
    }

    protected Vec3 targetPoint(LivingEntity target, double heightPercent) {
        if (target == null) {
            return Vec3.ZERO;
        }
        double x = target.getX();
        double y = target.getY() + (double)target.getBbHeight() * heightPercent;
        double z = target.getZ();
        return new Vec3(x, y, z);
    }

    protected Vec3 randomTargetPoint(LivingEntity target) {
        if (target == null) {
            return Vec3.ZERO;
        }
        double widthOffset = (this.random.nextDouble() - 0.5) * (double)target.getBbWidth() * 0.8;
        double heightPercent = 0.3 + this.random.nextDouble() * 0.5;
        double x = target.getX() + widthOffset;
        double y = target.getY() + (double)target.getBbHeight() * heightPercent;
        double z = target.getZ() + widthOffset;
        return new Vec3(x, y, z);
    }

    protected Rotation randomOffset(Rotation rotation, float maxYawOffset, float maxPitchOffset) {
        float yawOffset = (this.random.nextFloat() - 0.5f) * maxYawOffset;
        float pitchOffset = (this.random.nextFloat() - 0.5f) * maxPitchOffset;
        float newYaw = rotation.getYaw() + yawOffset;
        float newPitch = Mth.clamp((float)(rotation.getPitch() + pitchOffset), (float)-90.0f, (float)90.0f);
        return new Rotation(newYaw, newPitch);
    }

    protected float lerp(float start, float end, float progress) {
        return start + (end - start) * progress;
    }

    protected float lerpAngle(float from, float to, float factor) {
        float diff = Mth.wrapDegrees((float)(to - from));
        return from + diff * factor;
    }

    protected float normalizeYaw(float yaw) {
        if ((yaw %= 360.0f) >= 180.0f) {
            yaw -= 360.0f;
        }
        if (yaw < -180.0f) {
            yaw += 360.0f;
        }
        return yaw;
    }

    protected float getYawDelta(float from, float to) {
        return this.normalizeYaw(to - from);
    }

    protected float applyGCD(float angle) {
        return GCDUtil.getFixedRotation((float)angle);
    }

    protected Vec3 predictTargetPosition(LivingEntity target, float ticks) {
        if (target == null) {
            return Vec3.ZERO;
        }
        Vec3 velocity = target.getDeltaMovement();
        Vec3 currentPos = target.position();
        return currentPos.add(velocity.scale((double)ticks));
    }

    public static class SimpleLinearAnimation {
        private final long duration;
        private final Function<Float, Float> easing;
        private float targetVal = 0.0f;
        private float startVal = 0.0f;
        private float currentVal = 0.0f;
        private long startTime = 0L;

        public SimpleLinearAnimation(long duration, Function<Float, Float> easing) {
            this.duration = duration;
            this.easing = easing;
        }

        public void show() {
            if (this.targetVal == 255.0f) {
                return;
            }
            this.updateCurrentValue();
            this.startVal = this.currentVal;
            this.targetVal = 255.0f;
            this.startTime = System.currentTimeMillis();
        }

        public void hide() {
            if (this.targetVal == 0.0f) {
                return;
            }
            this.updateCurrentValue();
            this.startVal = this.currentVal;
            this.targetVal = 0.0f;
            this.startTime = System.currentTimeMillis();
        }

        public float getProgress() {
            this.updateCurrentValue();
            return this.currentVal / 255.0f;
        }

        private void updateCurrentValue() {
            long now = System.currentTimeMillis();
            long elapsed = now - this.startTime;
            if (elapsed <= 0L) {
                this.currentVal = this.startVal;
                return;
            }
            if (elapsed >= this.duration) {
                this.currentVal = this.startVal + (this.targetVal - this.startVal) * this.easing.apply(Float.valueOf(1.0f)).floatValue();
                return;
            }
            float t = (float)elapsed / (float)this.duration;
            float eased = this.easing.apply(Float.valueOf(t)).floatValue();
            this.currentVal = this.startVal + (this.targetVal - this.startVal) * eased;
        }
    }

    public static final class AimData {
        public final float yawToTarget;
        public final float pitchToTarget;
        public final float yawDelta;
        public final float pitchDelta;
        public final float finalYawSpeed;
        public final float finalPitchSpeed;

        public AimData(float yawToTarget, float pitchToTarget, float yawDelta, float pitchDelta, float finalYawSpeed, float finalPitchSpeed) {
            this.yawToTarget = yawToTarget;
            this.pitchToTarget = pitchToTarget;
            this.yawDelta = yawDelta;
            this.pitchDelta = pitchDelta;
            this.finalYawSpeed = finalYawSpeed;
            this.finalPitchSpeed = finalPitchSpeed;
        }
    }
}
