package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.utils.combat.RayTraceUtil;
import dev.voltage.utils.rotate.Rotation;
import dev.voltage.utils.rotate.RotationUtils;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * AimBot для cherry.pizza — оружие сервера (как арбалет, но без задержки).
 * Целимся в голову в пределах FOV-круга и стреляем, как только серверная ротация
 * наведена и голова видна. Круг рисуется на экране.
 */
public final class AimBot extends Module {
   public static AimBot INSTANCE;
   private final SliderSetting fov = this.setting(new SliderSetting("FOV", "Основное", 30.0, 5.0, 180.0, 1.0));
   private final BooleanSetting showCircle = this.setting(new BooleanSetting("Показывать круг", "Основное", true));
   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Основное", 64.0, 8.0, 128.0, 1.0));
   private final BooleanSetting autoShoot = this.setting(new BooleanSetting("Стрелять автоматически", "Основное", true));
   private final SliderSetting shootDelay = this.setting(new SliderSetting("Задержка выстрела (тиков)", "Основное", 2.0, 0.0, 20.0, 1.0));
   private final MultiSetting targets = this.setting(new MultiSetting("Цели", "Основное", List.of("Игроки", "Мобы"), "Игроки"));
   private final TextSetting weaponFilter = this.setting(new TextSetting("Название оружия", "Основное", ""));
   private LivingEntity target;
   private int shootCooldown;
   private boolean aimed;

   public AimBot() {
      super("AimBot", "Автонаведение в голову и стрельба для cherry.pizza", Category.COMBAT, "Функции");
      INSTANCE = this;
      this.setDeveloperOnly();
   }

   @Override
   protected void onDisable() {
      this.target = null;
      this.aimed = false;
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.target = null;
         return;
      }

      if (this.shootCooldown > 0) {
         this.shootCooldown--;
      }

      if (!this.weaponOk(mc)) {
         this.target = null;
         this.aimed = false;
         return;
      }

      this.target = this.findTarget(mc);
      if (this.target == null) {
         this.aimed = false;
         return;
      }

      Vec3 head = this.headPos(this.target);
      Rotation rot = RotationUtils.fromVec3d(head);
      RotationStorage.update(rot, 180.0F, 180.0F, 35.0F, 30.0F, 20, 5, false);
      this.aimed = RotationStorage.instance.isTargetRotationReached()
         && RayTraceUtil.rayTraceSingleEntity(
            RotationStorage.instance.serverYaw(),
            RotationStorage.instance.serverPitch(),
            mc.player.getEyePosition().distanceTo(head) + 1.0,
            this.target
         );

      if (this.aimed && this.autoShoot.get() && this.shootCooldown == 0) {
         this.shoot(mc);
      }
   }

   private void shoot(Minecraft mc) {
      mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
      mc.player.swing(InteractionHand.MAIN_HAND);
      this.shootCooldown = (int)Math.round(this.shootDelay.get());
   }

   private boolean weaponOk(Minecraft mc) {
      String filter = this.weaponFilter.get();
      if (filter == null || filter.isBlank()) {
         return true;
      }

      return mc.player.getMainHandItem().getHoverName().getString().toLowerCase(java.util.Locale.ROOT)
         .contains(filter.toLowerCase(java.util.Locale.ROOT));
   }

   private LivingEntity findTarget(Minecraft mc) {
      double range = this.range.get();
      LivingEntity best = null;
      double bestAngle = this.fov.get();

      for (var entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isSpectator() || living == mc.player) {
            continue;
         }

         if (living instanceof Player player) {
            if (!this.targets.isSelected("Игроки")
               || player.isSpectator()
               || ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) {
               continue;
            }
         } else if (living instanceof Mob) {
            if (!this.targets.isSelected("Мобы")) {
               continue;
            }
         } else {
            continue;
         }

         Vec3 head = this.headPos(living);
         if (mc.player.getEyePosition().distanceTo(head) > range) {
            continue;
         }

         Rotation rot = RotationUtils.fromVec3d(head);
         float yawDiff = Math.abs(net.minecraft.util.Mth.wrapDegrees(rot.getYaw() - mc.player.getYRot()));
         float pitchDiff = Math.abs(rot.getPitch() - mc.player.getXRot());
         float angle = (float)Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);
         if (angle <= bestAngle) {
            bestAngle = angle;
            best = living;
         }
      }

      return best;
   }

   private Vec3 headPos(LivingEntity living) {
      return new Vec3(living.getX(), living.getY() + living.getBbHeight() * 0.92, living.getZ());
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      if (!this.showCircle.get()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      float screenH = mc.getWindow().getGuiScaledHeight();
      float screenW = mc.getWindow().getGuiScaledWidth();
      float gameFov = mc.gameRenderer.mainCamera().getFov();
      double aimFovRad = Math.toRadians(this.fov.get());
      double gameFovRad = Math.toRadians(gameFov);
      float radius = (float)(Math.tan(aimFovRad / 2.0) / Math.tan(gameFovRad / 2.0) * screenH / 2.0);
      int color = this.target != null ? ColorUtil.rgba(255, 255, 255, 230) : ColorUtil.rgba(255, 255, 255, 110);
      renderer.circleOutline(screenW / 2.0F, screenH / 2.0F, radius, 1.0F, color);
   }
}
