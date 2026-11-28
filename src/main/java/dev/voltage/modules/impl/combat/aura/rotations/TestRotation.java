package dev.voltage.modules.impl.combat.aura.rotations;

import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.aura.rotations.RotateModel;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.rotate.Rotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class TestRotation
extends RotateModel {
    private static final float ASSIST_FOV = 360.0f;
    private static final float YAW_RESPONSE = 0.35f;
    private static final float PITCH_RESPONSE = 0.3f;
    private static final float MAX_YAW_CORRECTION_STEP = 13.0f;
    private static final float MAX_PITCH_CORRECTION_STEP = 8.5f;
    private static final float RELEASE_RESPONSE = 0.38f;
    private LivingEntity lastTarget;
    private float yawCorrection;
    private float pitchCorrection;

    public TestRotation() {
    }

    @Override
    public Rotation update(Rotation current, LivingEntity target) {
        float pitchError;
        Rotation targetRotation;
        float yawError;
        float angularDistance;
        if (this.mc.player == null || target == null) {
            return current != null ? current : new Rotation();
        }
        float cd = Aura.getNormalizedAttackCooldown();
        float yawResponse = cd >= 0.85f ? 1.0f : 0.65f;
        float pitchResponse = cd >= 0.85f ? 1.0f : 0.6f;
        float maxYawStep = cd >= 0.85f ? 180.0f : 50.0f;
        float maxPitchStep = cd >= 0.85f ? 90.0f : 35.0f;
        float cameraYaw = this.mc.player.getYRot();
        float cameraPitch = this.mc.player.getXRot();
        if (target != this.lastTarget) {
            this.lastTarget = target;
            this.yawCorrection = 0.0f;
            this.pitchCorrection = 0.0f;
        }
        if ((angularDistance = (float)Math.sqrt((yawError = Mth.wrapDegrees((float)((targetRotation = this.calcAim(this.selectAimPoint(target))).getYaw() - cameraYaw))) * yawError + (pitchError = targetRotation.getPitch() - cameraPitch) * pitchError * 1.35f)) <= 360.0f) {
            this.yawCorrection = this.approachYawCorrection(this.yawCorrection, yawError, yawResponse, maxYawStep);
            this.pitchCorrection = this.approachCorrection(this.pitchCorrection, pitchError, pitchResponse, maxPitchStep);
        } else {
            this.yawCorrection = this.lerp(this.yawCorrection, 0.0f, 0.38f);
            this.pitchCorrection = this.lerp(this.pitchCorrection, 0.0f, 0.38f);
        }
        float assistedYaw = cameraYaw + this.yawCorrection;
        float assistedPitch = Mth.clamp((float)(cameraPitch + this.pitchCorrection), (float)-90.0f, (float)90.0f);
        if (current != null) {
            float yawDelta = Mth.wrapDegrees((float)(assistedYaw - current.getYaw()));
            float pitchDelta = assistedPitch - current.getPitch();
            assistedYaw = current.getYaw() + this.quantize(yawDelta);
            assistedPitch = Mth.clamp((float)(current.getPitch() + this.quantize(pitchDelta)), (float)-90.0f, (float)90.0f);
        }
        return new Rotation(assistedYaw, assistedPitch);
    }

    private Vec3 selectAimPoint(LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 eyes = this.mc.player.getEyePosition();
        double minY = box.minY + box.getYsize() * 0.28;
        double maxY = box.minY + box.getYsize() * 0.78;
        double y = Mth.clamp((double)eyes.y, (double)minY, (double)maxY);
        return new Vec3((box.minX + box.maxX) * 0.5, y, (box.minZ + box.maxZ) * 0.5);
    }

    private float approachYawCorrection(float current, float target, float response, float maxStep) {
        float delta = Mth.wrapDegrees((float)(target - current)) * response;
        return Mth.wrapDegrees((float)(current + Mth.clamp((float)delta, (float)(-maxStep), (float)maxStep)));
    }

    private float approachCorrection(float current, float target, float response, float maxStep) {
        float delta = (target - current) * response;
        return current + Mth.clamp((float)delta, (float)(-maxStep), (float)maxStep);
    }

    private float quantize(float delta) {
        float gcd = GCDUtil.getGCDValue();
        if (!Float.isFinite(delta) || !Float.isFinite(gcd) || gcd <= 0.0f) {
            return delta;
        }
        return (float)Math.round(delta / gcd) * gcd;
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

    private void reset() {
        this.lastTarget = null;
        this.yawCorrection = 0.0f;
        this.pitchCorrection = 0.0f;
    }
}
