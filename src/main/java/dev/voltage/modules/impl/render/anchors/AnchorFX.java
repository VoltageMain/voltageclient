package dev.voltage.modules.impl.render.anchors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.render.environment.EnvFXEngine;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Гарантированные изменения заряда якоря и подтверждённые взрывы; геймплей не меняется.
 * Заменённая ванильная анимация взрыва не портируется (ExplosionFX не входит в заказ).
 * Порт AnchorEffects / AnchorMotion из Visual Client Community (Alatic, MIT).
 */
public final class AnchorFX extends Module {
   private record Change(int charge, long tick) {
   }

   private static final Map<BlockPos, Change> CHANGES = new LinkedHashMap<>();
   private static final Map<BlockPos, Long> REMOVED = new LinkedHashMap<>();
   private static final List<Effect> ACTIVE = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static Object world;
   private static AnchorFX INSTANCE;

   private final BooleanSetting charge = this.setting(new BooleanSetting("Анимация заряда", "Основное", true));
   private final ModeSetting chargeStyle = this.setting(new ModeSetting("Стиль заряда", "Основное", "Спираль душ", "Радиальные кольца", "Спираль душ", "Корона рун").visibleWhen(this.charge::get));
   private final BooleanSetting explosion = this.setting(new BooleanSetting("Анимация взрыва", "Основное", true));
   private final ModeSetting explosionStyle = this.setting(new ModeSetting("Стиль взрыва", "Основное", "Кромертный расцвет", "Кромертный расцвет", "Ударная волна", "Нова душ", "Сжатие разлома").visibleWhen(this.explosion::get));
   private final ColorSetting color = this.setting(new ColorSetting("Основной цвет", "Основное", ColorUtil.rgb(187, 133, 255)));
   private final ColorSetting secondary = this.setting(new ColorSetting("Акцентный цвет", "Основное", ColorUtil.rgb(115, 239, 255)));
   private final SliderSetting size = this.setting(new SliderSetting("Размер эффекта", "Основное", 1.0, 0.5, 2.0, 0.1));
   private final SliderSetting intensity = this.setting(new SliderSetting("Плотность частиц", "Основное", 1.0, 0.3, 2.0, 0.1));
   private final SliderSetting distance = this.setting(new SliderSetting("Дистанция видимости", "Основное", 64.0, 16.0, 128.0, 8.0));

   private static final class Effect {
      final Vec3 pos;
      final String style;
      final int life;
      final int color;
      final int accent;
      final double size;
      int age;

      Effect(Vec3 position, boolean isCharge) {
         this.pos = position;
         this.style = isCharge ? instanceChargeStyle() : instanceExplosionStyle();
         this.life = isCharge ? 18 : 26;
         this.color = INSTANCE.color.get();
         this.accent = INSTANCE.secondary.get();
         this.size = INSTANCE.size.get();
      }
   }

   private static String instanceChargeStyle() {
      return INSTANCE != null ? INSTANCE.chargeStyle.get() : "Спираль душ";
   }

   private static String instanceExplosionStyle() {
      return INSTANCE != null ? INSTANCE.explosionStyle.get() : "Кромертный расцвет";
   }

   private static RenderType type;

   public AnchorFX() {
      super("AnchorFX", "Три анимации заряда и четыре эффекта детонации для якорей возрождения. По изменениям заряда и подтверждённым взрывам.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
      type = EnvFXEngine.translucentType("anchorfx", "pipeline/envfx");
      AfterTerrainTypes.register(type);
   }

   private boolean ready(Minecraft mc) {
      if (mc.level != world) {
         ACTIVE.clear();
         CHANGES.clear();
         REMOVED.clear();
         world = mc.level;
      }
      return mc.level != null && mc.player != null && this.isEnabled();
   }

   /** Хук из ClientPacketListenerMixin: обычное блочное обновление. */
   public static void hookBlock(BlockPos pos, BlockState oldState, BlockState nextState) {
      Minecraft mc = Minecraft.getInstance();
      if (INSTANCE == null || !INSTANCE.ready(mc)) {
         return;
      }
      long tick = mc.level.getGameTime();
      if (oldState.is(Blocks.RESPAWN_ANCHOR) && chargeOf(oldState) > 0 && !nextState.is(Blocks.RESPAWN_ANCHOR)) {
         REMOVED.put(pos.immutable(), tick);
         trim(REMOVED);
      }
      // Загрузка или установка уже заряженного якоря — не анимация заряда.
      if (!oldState.is(Blocks.RESPAWN_ANCHOR) || !nextState.is(Blocks.RESPAWN_ANCHOR)) {
         return;
      }
      int charge = chargeOf(nextState);
      int previousCharge = chargeOf(oldState);
      if (charge <= previousCharge) {
         return;
      }
      Change previous = CHANGES.get(pos);
      if (previous != null && previous.charge() == charge && previous.tick() == tick) {
         return;
      }
      CHANGES.put(pos.immutable(), new Change(charge, tick));
      trim(CHANGES);
      INSTANCE.spawn(Vec3.atCenterOf(pos), true);
   }

   private static int chargeOf(BlockState state) {
      try {
         return state.getValue(RespawnAnchorBlock.CHARGE);
      } catch (Throwable ignore) {
         return 0;
      }
   }

   /** Хук взрыва: центр подтверждённого игродателя взрыва. */
   public static void hookExplosion(Vec3 center) {
      Minecraft mc = Minecraft.getInstance();
      if (INSTANCE == null || !INSTANCE.ready(mc)) {
         return;
      }
      long tick = mc.level.getGameTime();
      BlockPos source = null;
      for (Map.Entry<BlockPos, Long> entry : REMOVED.entrySet()) {
         if (tick - entry.getValue() <= 13 && Vec3.atCenterOf(entry.getKey()).distanceToSqr(center) < 1.0) {
            source = entry.getKey();
            break;
         }
      }
      if (source == null) {
         BlockPos p = BlockPos.containing(center.x, center.y, center.z);
         BlockState state = mc.level.getBlockState(p);
         if (state.is(Blocks.RESPAWN_ANCHOR) && chargeOf(state) > 0) {
            source = p;
         }
      }
      if (source == null) {
         return;
      }
      REMOVED.remove(source);
      INSTANCE.spawn(center, false);
   }

   private void spawn(Vec3 p, boolean isCharge) {
      Minecraft mc = Minecraft.getInstance();
      double reach = this.distance.get();
      boolean flagForKind = isCharge ? this.charge.get() : this.explosion.get();
      if (!flagForKind || mc.player.position().distanceToSqr(p) > reach * reach) {
         return;
      }
      if (ACTIVE.size() >= 12) {
         ACTIVE.removeFirst();
      }
      ACTIVE.add(new Effect(p, isCharge));
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (!this.ready(mc)) {
         ACTIVE.clear();
         CHANGES.clear();
         REMOVED.clear();
         return;
      }
      if (mc.isPaused()) {
         return;
      }
      long tick = mc.level.getGameTime();
      REMOVED.entrySet().removeIf(entry -> tick - entry.getValue() > 13);
      CHANGES.entrySet().removeIf(entry -> tick - entry.getValue().tick() > 20);
      int budget = 192;
      List<Mote> motes = new ArrayList<>();
      Iterator<Effect> iterator = ACTIVE.iterator();
      while (iterator.hasNext()) {
         Effect effect = iterator.next();
         double progress = effect.age / (double)effect.life;
         int count = Math.max(6, (int)(20.0 * this.intensity.get()));
         for (int i = 0; i < count && budget > 0; i++, budget--) {
            AnchorMotion.Point q = AnchorMotion.sample(effect.style, progress, i, count);
            int color = mix(effect.color, effect.accent, (i % 3) / 2.0);
            float mote = (float)(0.55 * (1.0 - progress * 0.65) * Math.min(1.5, effect.size));
            motes.add(new Mote(
               effect.pos.add(new Vec3(q.x() * effect.size, q.y() * effect.size, q.z() * effect.size)),
               color, mote * 0.17, progress));
         }
         if (++effect.age > effect.life) {
            iterator.remove();
         }
      }
      this.pendingMotes = motes;
   }

   private List<Mote> pendingMotes = List.of();

   private record Mote(Vec3 pos, int color, double radius, double progress) {
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      List<Mote> motes = this.pendingMotes;
      if (motes.isEmpty()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) {
         return;
      }
      Vec3 camera = mc.gameRenderer.mainCamera().position();
      collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
         Matrix4f matrix = pose.pose();
         for (Mote mote : motes) {
            Vec3 rel = mote.pos.subtract(camera);
            if (rel.lengthSqr() > 96.0 * 96.0) {
               continue;
            }
            double fade = 1.0 - mote.progress * 0.65;
            double a = Math.clamp(0.9 * fade, 0.0, 1.0);
            if (a < 0.01) {
               continue;
            }
            billboard(consumer, matrix, rel, mote.radius, mote.color, a, camera);
         }
      });
   }

   /** Квадрат-«искра», всегда смотрящая в камеру, с мягким гало. */
   private static void billboard(VertexConsumer consumer, Matrix4f matrix, Vec3 p, double radius, int color, double alpha, Vec3 camera) {
      Vec3 view = camera.subtract(p);
      Vec3 right;
      Vec3 up;
      if (view.lengthSqr() < 1.0E-7) {
         right = new Vec3(1.0, 0.0, 0.0);
         up = new Vec3(0.0, 0.0, 1.0);
      } else {
         right = view.cross(new Vec3(0.0, 1.0, 0.0));
         if (right.lengthSqr() < 1.0E-7) {
            right = new Vec3(1.0, 0.0, 0.0);
         }
         right = right.normalize();
         up = right.cross(view.normalize());
      }
      Vec3 rx = right.scale(radius);
      Vec3 uy = up.scale(radius);
      int a = (int)(alpha * 255.0);
      vertex(consumer, matrix, p.subtract(rx).subtract(uy).subtract(camera), 0, 0, color, a);
      vertex(consumer, matrix, p.add(rx).subtract(uy).subtract(camera), 1, 0, color, a);
      vertex(consumer, matrix, p.add(rx).add(uy).subtract(camera), 1, 1, color, a);
      vertex(consumer, matrix, p.subtract(rx).add(uy).subtract(camera), 0, 1, color, a);
   }

   private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3 p, float u, float v, int color, int alpha) {
      consumer.addVertex(matrix, (float)p.x, (float)p.y, (float)p.z)
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, alpha)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static int mix(int a, int b, double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return 0xFF000000
         | ((int)(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t) << 16)
         | ((int)(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t) << 8)
         | (int)(((a & 255) * (1.0 - t)) + ((b & 255) * t));
   }

   private static void trim(Map<?, ?> map) {
      if (map.size() > 128) {
         map.remove(map.keySet().iterator().next());
      }
   }
}
