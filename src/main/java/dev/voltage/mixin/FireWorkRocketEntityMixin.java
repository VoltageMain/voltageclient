package dev.voltage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.voltage.modules.impl.movement.ElytraBoost;
import dev.voltage.utils.player.BoostUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FireworkRocketEntity.class)
public abstract class FireWorkRocketEntityMixin extends Projectile {
   @Unique
   private Vec3 rotation;
   @Shadow
   private LivingEntity attachedToEntity;

   public FireWorkRocketEntityMixin(EntityType<? extends Projectile> entityType, Level level) {
      super(entityType, level);
   }

   @ModifyExpressionValue(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;")
   )
   public Vec3 captureRotation(Vec3 original) {
      this.rotation = original;
      return this.rotation;
   }

   @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
   public Vec3 modifyBoost(Vec3 velocity, double x, double y, double z) {
      Minecraft mc = Minecraft.getInstance();
      ElytraBoost elytraBoost = ElytraBoost.INSTANCE;
      if (mc.player == null || !mc.player.isFallFlying()) {
         return this.defaultBoost(velocity);
      } else {
         return elytraBoost != null && elytraBoost.isEnabled() ? this.handleElytraBoost(mc, elytraBoost, velocity) : this.defaultBoost(velocity);
      }
   }

   @Unique
   private Vec3 handleElytraBoost(Minecraft mc, ElytraBoost elytraBoost, Vec3 velocity) {
      String modeName = elytraBoost.mode.get();

      Vec3 boost = switch (modeName) {
         case "LonyGrief" -> BoostUtils.getBoost(mc.player);
         case "SlimeWorld" -> BoostUtils.getBoostslime(mc.player);
         case "BravoHVH" -> BoostUtils.getBoostbravo(mc.player);
         case "ReallyWorld" -> BoostUtils.getBoostrw(mc.player);
         default -> {
            Vec2 customBoost = elytraBoost.getBoostV2();
            yield new Vec3(customBoost.x, customBoost.y, customBoost.x);
         }
      };
      return velocity.add(
         this.rotation.x * 0.1 + (this.rotation.x * boost.x - velocity.x) * 0.5,
         this.rotation.y * 0.1 + (this.rotation.y * boost.y - velocity.y) * 0.5,
         this.rotation.z * 0.1 + (this.rotation.z * boost.z - velocity.z) * 0.5
      );
   }

   @Unique
   private Vec3 defaultBoost(Vec3 velocity) {
      return this.rotation == null
         ? velocity
         : velocity.add(
            this.rotation.x * 0.1 + (this.rotation.x * 1.5 - velocity.x) * 0.5,
            this.rotation.y * 0.1 + (this.rotation.y * 1.5 - velocity.y) * 0.5,
            this.rotation.z * 0.1 + (this.rotation.z * 1.5 - velocity.z) * 0.5
         );
   }
}
