package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EntityEsp extends Module {
   public static EntityEsp INSTANCE;
   private final BooleanSetting players = this.setting(new BooleanSetting("Игроки", "Фильтры", true));
   private final BooleanSetting ignoreNaked = this.setting(new BooleanSetting("Только в броне", "Фильтры", false).visibleWhen(this.players::get));
   private final BooleanSetting mobs = this.setting(new BooleanSetting("Мобы", "Фильтры", true));
   private final BooleanSetting items = this.setting(new BooleanSetting("Предметы", "Фильтры", true));

   public EntityEsp() {
      super("EntityEsp", "Показывает 2D-боксы игроков, мобов и предметов.", Category.VISUALS, "ESP");
      INSTANCE = this;
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(true);

         for (Entity entity : this.collectEntities(mc)) {
            float[] bounds = projectBounds(mc, interpolatedBounds(entity, tickDelta), tickDelta);
            if (bounds != null) {
               float left = bounds[0];
               float top = bounds[1];
               float right = bounds[2];
               float bottom = bounds[3];
               float width = right - left;
               float height = bottom - top;
               if (!(width < 2.0F) && !(height < 2.0F)) {
                  int color = entity instanceof Player player && ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())
                     ? ColorUtil.rgb(85, 255, 120)
                     : Theme.ACCENT;
                  float armX = Math.max(2.0F, width / 3.0F);
                  float armY = Math.max(2.0F, height / 3.0F);
                  float thickness = 1.25F;
                  renderer.rect(left, top, armX, thickness, color);
                  renderer.rect(left, top, thickness, armY, color);
                  renderer.rect(right - armX, top, armX, thickness, color);
                  renderer.rect(right - thickness, top, thickness, armY, color);
                  renderer.rect(left, bottom - thickness, armX, thickness, color);
                  renderer.rect(left, bottom - armY, thickness, armY, color);
                  renderer.rect(right - armX, bottom - thickness, armX, thickness, color);
                  renderer.rect(right - thickness, bottom - armY, thickness, armY, color);
               }
            }
         }
      }
   }

   private List<Entity> collectEntities(Minecraft mc) {
      List<Entity> result = new ArrayList<>();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if ((entity != mc.player || !mc.options.getCameraType().isFirstPerson()) && !entity.isRemoved() && entity.isAlive()) {
            if (entity instanceof Player player) {
               if (this.players.get()
                  && !player.isSpectator()
                  && (!this.ignoreNaked.get() || hasArmor(player))
                  && (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.isEnabled() || !FreeCam.INSTANCE.isCameraPlayer(player))) {
                  result.add(player);
               }
            } else if (entity instanceof LivingEntity) {
               if (this.mobs.get()) {
                  result.add(entity);
               }
            } else if (entity instanceof ItemEntity && this.items.get()) {
               result.add(entity);
            }
         }
      }

      return result;
   }

   private static boolean hasArmor(Player player) {
      return !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
         || !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
         || !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
         || !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
   }

   private static AABB interpolatedBounds(Entity entity, float tickDelta) {
      double x = Mth.lerp(tickDelta, entity.xo, entity.getX()) - entity.getX();
      double y = Mth.lerp(tickDelta, entity.yo, entity.getY()) - entity.getY();
      double z = Mth.lerp(tickDelta, entity.zo, entity.getZ()) - entity.getZ();
      return entity.getBoundingBox().move(x, y, z);
   }

   private static float[] projectBounds(Minecraft mc, AABB box, float tickDelta) {
      float left = Float.POSITIVE_INFINITY;
      float top = Float.POSITIVE_INFINITY;
      float right = Float.NEGATIVE_INFINITY;
      float bottom = Float.NEGATIVE_INFINITY;
      int visibleCorners = 0;

      for (int i = 0; i < 8; i++) {
         double x = (i & 1) == 0 ? box.minX : box.maxX;
         double y = (i & 2) == 0 ? box.minY : box.maxY;
         double z = (i & 4) == 0 ? box.minZ : box.maxZ;
         Vec2 point = worldToScreen(mc, x, y, z, tickDelta);
         if (point != null) {
            visibleCorners++;
            left = Math.min(left, point.x);
            top = Math.min(top, point.y);
            right = Math.max(right, point.x);
            bottom = Math.max(bottom, point.y);
         }
      }

      if (visibleCorners >= 2 && Float.isFinite(left) && Float.isFinite(top)) {
         float screenWidth = mc.getWindow().getGuiScaledWidth();
         float screenHeight = mc.getWindow().getGuiScaledHeight();
         return !(right < 0.0F) && !(bottom < 0.0F) && !(left > screenWidth) && !(top > screenHeight)
            ? new float[]{
               Mth.clamp(left, 0.0F, screenWidth),
               Mth.clamp(top, 0.0F, screenHeight),
               Mth.clamp(right, 0.0F, screenWidth),
               Mth.clamp(bottom, 0.0F, screenHeight)
            }
            : null;
      } else {
         return null;
      }
   }

   private static Vec2 worldToScreen(Minecraft mc, double worldX, double worldY, double worldZ, float tickDelta) {
      if (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 cameraPos = camera.position();
         Vector3f relative = new Vector3f((float)(worldX - cameraPos.x), (float)(worldY - cameraPos.y), (float)(worldZ - cameraPos.z));
         relative.rotate(new Quaternionf(camera.rotation()).conjugate());
         if (mc.getCameraEntity() instanceof LivingEntity living) {
            float hurt = living.hurtTime - tickDelta;
            if (hurt > 0.0F && living.hurtDuration > 0) {
               hurt /= living.hurtDuration;
               hurt = Mth.sin(hurt * hurt * hurt * hurt * (float) Math.PI);
               float hurtDir = living.getHurtDir();
               float tilt = ((Double)mc.options.damageTiltStrength().get()).floatValue();
               relative.rotateY((float)Math.toRadians(-hurtDir));
               relative.rotateZ((float)Math.toRadians(-hurt * 14.0F * tilt));
               relative.rotateY((float)Math.toRadians(hurtDir));
            }
         }

         float depth = -relative.z;
         if (depth <= 0.05F) {
            return null;
         }

         float fov = camera.getFov();
         if (Zoom.INSTANCE != null) {
            fov = Zoom.INSTANCE.getEffectiveFov(fov);
         }

         double halfFov = Math.tan(Math.toRadians(fov * 0.5));
         double width = mc.getWindow().getGuiScaledWidth();
         double height = mc.getWindow().getGuiScaledHeight();
         float aspect = (float)(width / height);
         if (AspectRatio.INSTANCE != null && AspectRatio.INSTANCE.isActive()) {
            aspect = AspectRatio.INSTANCE.getRatio();
         }

         double sx = width * 0.5 + relative.x / (depth * halfFov * aspect) * (width * 0.5);
         double sy = height * 0.5 - relative.y / (depth * halfFov) * (height * 0.5);
         return Double.isFinite(sx) && Double.isFinite(sy) && !(sx < -200.0) && !(sx > width + 200.0) && !(sy < -200.0) && !(sy > height + 200.0)
            ? new Vec2((float)sx, (float)sy)
            : null;
      } else {
         return null;
      }
   }
}
