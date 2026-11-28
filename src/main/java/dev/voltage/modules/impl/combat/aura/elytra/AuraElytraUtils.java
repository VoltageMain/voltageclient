package dev.voltage.modules.impl.combat.aura.elytra;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class AuraElytraUtils {
    private AuraElytraUtils() {
    }

    public static boolean shouldMovePredict(LivingEntity entity) {
        return entity != null && AuraElytraUtils.targetBPS(entity) >= 26.0f && !AuraElytraUtils.isStanding(entity) && AuraElytraUtils.isLeaving(entity) && entity.isFallFlying();
    }

    public static boolean isLeaving(LivingEntity entity) {
        return entity != null && entity.isFallFlying();
    }

    public static boolean isLeaving(LivingEntity entity, int time) {
        return AuraElytraUtils.isLeaving(entity);
    }

    public static float targetBPS(LivingEntity entity) {
        if (entity == null) {
            return 1.47f;
        }
        double dx = entity.getX() - entity.xo;
        double dy = entity.getY() - entity.yo;
        double dz = entity.getZ() - entity.zo;
        return (float)Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz) * 200.0) / 10.2f;
    }

    public static Vec3 getEntityVelocity(LivingEntity entity) {
        return entity == null ? Vec3.ZERO : (AuraElytraUtils.shouldMovePredict(entity) ? AuraElytraUtils.calcGlidingVelocity(entity, entity.getDeltaMovement()) : entity.getDeltaMovement());
    }

    public static Vec3 calcGlidingVelocity(LivingEntity entity, Vec3 velocity) {
        return AuraElytraUtils.simulateGliding(entity, velocity, 1.56, false);
    }

    public static Vec3 calcGlidingVelocityPredicted(LivingEntity entity, Vec3 velocity, float predict) {
        return AuraElytraUtils.simulateGliding(entity, velocity, predict, true);
    }

    private static Vec3 simulateGliding(LivingEntity entity, Vec3 velocity, double boost, boolean includeVertical) {
        Vec3 direction;
        if (entity == null) {
            return velocity == null ? Vec3.ZERO : velocity;
        }
        Vec3 look = entity.getLookAngle();
        float pitch = entity.getXRot() * ((float)Math.PI / 180);
        double horizontalLook = Math.sqrt(look.x * look.x + look.z * look.z);
        double horizontalSpeed = velocity.horizontalDistance();
        double lift = Mth.square((double)Math.cos(pitch));
        velocity = velocity.add(0.0, entity.getGravity() * (-1.0 + lift * 0.75), 0.0);
        if (velocity.y < 0.0 && horizontalLook > 0.0) {
            double pull = velocity.y * -0.1 * lift;
            velocity = velocity.add(look.x * pull / horizontalLook, pull, look.z * pull / horizontalLook);
        }
        if (pitch < 0.0f && horizontalLook > 0.0) {
            double climb = horizontalSpeed * -Math.sin(pitch) * 0.04;
            velocity = velocity.add(-look.x * climb / horizontalLook, climb * 3.2, -look.z * climb / horizontalLook);
        }
        if (horizontalLook > 0.0) {
            velocity = velocity.add((look.x / horizontalLook * horizontalSpeed - velocity.x) * 0.1, 0.0, (look.z / horizontalLook * horizontalSpeed - velocity.z) * 0.1);
        }
        Vec3 vec3 = direction = includeVertical ? look.normalize() : new Vec3(look.x, 0.0, look.z).normalize();
        if (direction.lengthSqr() > 1.0E-7) {
            velocity = includeVertical ? velocity.add(direction.x * boost, direction.y * 0.5, direction.z * boost) : velocity.add(direction.scale(boost));
        }
        return velocity.multiply(0.99, 0.98, 0.99);
    }

    private static boolean isStanding(LivingEntity entity) {
        double dz;
        double dx = entity.getX() - entity.xo;
        return dx * dx + (dz = entity.getZ() - entity.zo) * dz < 1.0E-6;
    }
}
