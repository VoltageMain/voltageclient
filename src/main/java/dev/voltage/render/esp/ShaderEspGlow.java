package dev.voltage.render.esp;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import dev.voltage.Voltage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.impl.render.ShaderESP;
import java.awt.Color;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Подсветка сущностей через буфер обводки движка.
 *
 * <p>Модуль не рисует силуэты сам: он заставляет нужные сущности попасть в штатный проход
 * свечения и подменяет цвет их обводки, а пост-обработка {@code voltage:esp_glow} размывает
 * готовую маску и собирает из неё контур, ореол и заливку. Благодаря этому подсветка повторяет
 * модель, а не приблизительный короб вокруг неё, и одинаково работает на игроках, мобах,
 * предметах и кристаллах.
 */
public final class ShaderEspGlow {
   private static final Identifier CHAIN_ID = Identifier.fromNamespaceAndPath("voltage", "esp_glow");
   private static final Map<PostPass, MappableRingBuffer> BUFFERS = new IdentityHashMap<>();

   private static Field passesField;
   private static Field uniformsField;
   private static boolean resolving;

   private ShaderEspGlow() {
   }

   private static ShaderESP module() {
      ShaderESP module = ShaderESP.INSTANCE;
      return module != null && module.isEnabled() ? module : null;
   }

   public static boolean active() {
      return module() != null;
   }

   /**
    * Нужно ли подсвечивать сущность в этом кадре.
    */
   public static boolean shouldGlow(Entity entity) {
      ShaderESP module = module();
      if (module == null || entity == null) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null || entity.isRemoved()) {
         return false;
      }

      if (entity == mc.player && module.ignoreSelf()) {
         return false;
      }

      double max = module.maxDistance();
      if (mc.player.distanceToSqr(entity) > max * max) {
         return false;
      }

      if (!targets(module, entity)) {
         return false;
      }

      return module.throughWalls() || visible(mc, entity);
   }

   /**
    * Цвет обводки сущности в формате ARGB.
    */
   public static int colorFor(Entity entity) {
      ShaderESP module = module();
      if (module == null || entity == null) {
         return 0xFFFFFFFF;
      }

      String mode = module.colorMode();
      if ("Свой".equalsIgnoreCase(mode)) {
         return module.customColor();
      }

      if ("По здоровью".equalsIgnoreCase(mode) && entity instanceof LivingEntity living) {
         float ratio = Math.max(0.0F, Math.min(1.0F, living.getHealth() / Math.max(1.0F, living.getMaxHealth())));
         return lerp(0xFFFF3C3C, 0xFF50FF78, ratio);
      }

      if ("Радуга".equalsIgnoreCase(mode)) {
         float hue = (float)((System.currentTimeMillis() * 0.00025 + entity.getId() * 0.07) % 1.0);
         return 0xFF000000 | Color.HSBtoRGB(hue, 0.7F, 1.0F) & 0xFFFFFF;
      }

      return Theme.ACCENT;
   }

   /**
    * Возвращает цепочку свечения модуля или {@code null}, если её не удалось загрузить.
    */
   public static PostChain resolve(ShaderManager manager) {
      if (module() == null || resolving) {
         return null;
      }

      resolving = true;
      try {
         return manager.getPostChain(CHAIN_ID, LevelTargetBundle.OUTLINE_TARGETS);
      } catch (Throwable t) {
         Voltage.LOGGER.error("ShaderESP chain failed", t);
         return null;
      } finally {
         resolving = false;
      }
   }

   /**
    * Переписывает параметры свечения в буферы проходов цепочки.
    */
   public static void pushUniforms(PostChain chain) {
      ShaderESP module = module();
      if (chain == null || module == null) {
         return;
      }

      try {
         if (passesField == null) {
            passesField = PostChain.class.getDeclaredField("passes");
            passesField.setAccessible(true);
            uniformsField = PostPass.class.getDeclaredField("customUniforms");
            uniformsField.setAccessible(true);
         }

         List<PostPass> passes = (List<PostPass>)passesField.get(chain);
         float radius = Math.max(module.glowRadius(), module.outlineWidth() + 1.0F);
         int blurPass = 0;

         for (PostPass pass : passes) {
            Map<String, GpuBuffer> uniforms = (Map<String, GpuBuffer>)uniformsField.get(pass);
            if (uniforms == null || uniforms.isEmpty()) {
               continue;
            }

            GpuBuffer blur = uniforms.get("EspBlur");
            if (blur != null) {
               float dirX = blurPass == 0 ? 1.0F : 0.0F;
               float dirY = blurPass == 0 ? 0.0F : 1.0F;
               blurPass++;
               float blurRadius = radius;
               write(pass, uniforms, "EspBlur", blur, builder -> {
                  builder.putVec2(dirX, dirY);
                  builder.putFloat(blurRadius);
               });
               continue;
            }

            GpuBuffer glow = uniforms.get("EspGlow");
            if (glow != null) {
               write(pass, uniforms, "EspGlow", glow, builder -> {
                  builder.putFloat(module.outlineWidth());
                  builder.putFloat(module.glowStrength());
                  builder.putFloat(module.fillOpacity());
                  builder.putFloat(module.pulseFactor());
               });
            }
         }
      } catch (Throwable t) {
         Voltage.LOGGER.error("ShaderESP uniforms failed", t);
      }
   }

   public static void reset() {
      for (MappableRingBuffer buffer : BUFFERS.values()) {
         buffer.close();
      }

      BUFFERS.clear();
   }

   private static void write(PostPass pass, Map<String, GpuBuffer> uniforms, String name, GpuBuffer original, UniformWriter writer) {
      int size = (int)original.size();
      MappableRingBuffer ring = BUFFERS.get(pass);

      if (ring == null || ring.size() != size) {
         if (ring != null) {
            ring.close();
         }

         ring = new MappableRingBuffer(() -> "voltage esp uniforms", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, size);
         BUFFERS.put(pass, ring);
         original.close();
      } else {
         ring.rotate();
      }

      try (GpuBufferSlice.MappedView view = ring.currentBuffer().map(false, true)) {
         writer.write(Std140Builder.intoBuffer(view.data()));
      }

      uniforms.put(name, ring.currentBuffer());
   }

   private static boolean targets(ShaderESP module, Entity entity) {
      if (entity instanceof Player player) {
         boolean naked = player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            && player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            && player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
         return module.targets("Игроки") || naked && module.targets("Голые");
      }

      if (entity instanceof EndCrystal) {
         return module.targets("Кристаллы");
      }

      if (entity instanceof ItemEntity) {
         return module.targets("Предметы");
      }

      if (entity instanceof Enemy) {
         return module.targets("Враждебные");
      }

      if (entity instanceof Animal) {
         return module.targets("Мирные");
      }

      return entity instanceof Mob && module.targets("Враждебные");
   }

   private static boolean visible(Minecraft mc, Entity entity) {
      if (mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null || mc.level == null) {
         return true;
      }

      Vec3 cameraPos = mc.gameRenderer.mainCamera().position();
      AABB box = entity.getBoundingBox();
      Vec3 center = box.getCenter();
      Vec3[] points = new Vec3[]{
         center,
         new Vec3(center.x, Math.min(box.maxY - 0.05, entity.getEyeY()), center.z),
         new Vec3(center.x, box.minY + 0.1, center.z)
      };

      for (Vec3 point : points) {
         HitResult hit = mc.level.clip(new ClipContext(cameraPos, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
         if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(cameraPos) + 1.0E-4 >= point.distanceToSqr(cameraPos)) {
            return true;
         }
      }

      return false;
   }

   private static int lerp(int from, int to, float t) {
      int a = Math.round((from >>> 24 & 0xFF) + ((to >>> 24 & 0xFF) - (from >>> 24 & 0xFF)) * t);
      int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
      int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
      int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
      return a << 24 | r << 16 | g << 8 | b;
   }

   @FunctionalInterface
   private interface UniformWriter {
      void write(Std140Builder builder);
   }
}
