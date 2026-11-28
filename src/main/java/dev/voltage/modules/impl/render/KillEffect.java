package dev.voltage.modules.impl.render;

import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.kill.KillEffectRenderer;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * KillEffect — при убийстве в точке смерти вспыхивает шейдерная звезда,
 * которая затем распадается на осколки и растворяется. Цвет — из темы.
 */
public final class KillEffect extends Module {
   private final BooleanSetting theme = this.setting(new BooleanSetting("Цвет от темы", "Цвет", true));
   private final ColorSetting colorA = this.setting(new ColorSetting("Цвет 1", "Цвет", ColorUtil.rgb(255, 132, 122)).visibleWhen(() -> !this.theme.get()));
   private final ColorSetting colorB = this.setting(new ColorSetting("Цвет 2", "Цвет", ColorUtil.rgb(255, 190, 150)).visibleWhen(() -> !this.theme.get()));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 1.1, 0.3, 3.0, 0.05));
   private final SliderSetting lifetime = this.setting(new SliderSetting("Длительность (мс)", "Основное", 1400.0, 500.0, 4000.0, 50.0));
   private final SliderSetting spread = this.setting(new SliderSetting("Разлёт", "Основное", 1.0, 0.2, 2.5, 0.05));
   private final SliderSetting spin = this.setting(new SliderSetting("Вращение", "Основное", 0.6, -3.0, 3.0, 0.05));
   private final SliderSetting shatterStart = this.setting(new SliderSetting("Начало распада", "Основное", 0.3, 0.0, 0.9, 0.05));
   private final BooleanSetting onlyPlayers = this.setting(new BooleanSetting("Только игроки", "Цели", false));
   private final BooleanSetting nearbyPlayerKills = this.setting(new BooleanSetting("Смерти игроков рядом", "Цели", true));

   private final Map<Integer, Tracked> tracked = new ConcurrentHashMap<>();
   private final Map<Integer, Tracked> nearbyPlayers = new ConcurrentHashMap<>();
   private final CopyOnWriteArrayList<Star> stars = new CopyOnWriteArrayList<>();
   private final KillEffectRenderer renderer = new KillEffectRenderer();

   public KillEffect() {
      super("KillEffect", "При убийстве появляется шейдерная звезда и распадается на осколки.", Category.VISUALS, "Эффекты");
   }

   @Override
   protected void onEnable() {
      this.tracked.clear();
      this.nearbyPlayers.clear();
      this.stars.clear();
   }

   @Override
   protected void onDisable() {
      this.tracked.clear();
      this.nearbyPlayers.clear();
      this.stars.clear();
      this.renderer.close();
   }

   @Override
   public void onAttack(Entity entity) {
      if (entity instanceof LivingEntity living && living.isAlive() && this.accepts(living)) {
         this.tracked.put(living.getId(), new Tracked(living));
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.tracked.isEmpty() && packet instanceof ClientboundEntityEventPacket event && event.getEventId() == 3) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            Entity entity = event.getEntity(mc.level);
            if (entity != null) {
               Tracked tracked = this.tracked.remove(entity.getId());
               if (tracked != null) {
                  this.nearbyPlayers.remove(entity.getId());
                  this.spawn(tracked, System.currentTimeMillis());
               }
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         this.tracked.clear();
         this.nearbyPlayers.clear();
         this.stars.clear();
         return;
      }

      long now = System.currentTimeMillis();
      Iterator<Tracked> iterator = this.tracked.values().iterator();

      while (iterator.hasNext()) {
         Tracked tracked = iterator.next();
         if (!tracked.entity.isRemoved()) {
            tracked.snapshot();
         }

         if (tracked.entity.isDeadOrDying() || tracked.entity.getHealth() <= 0.0F || tracked.entity.isRemoved()) {
            this.nearbyPlayers.remove(tracked.entity.getId());
            this.spawn(tracked, now);
            iterator.remove();
         } else if (now - tracked.attackedAt > 5000L) {
            iterator.remove();
         }
      }

      if (this.nearbyPlayerKills.get()) {
         this.tickNearbyPlayers(mc, now);
      }

      this.stars.removeIf(star -> now > star.dieAt);
   }

   /**
    * Ловит смерти игроков рядом — так эффект срабатывает и на килл кристаллом,
    * когда прямого удара по жертве не было.
    */
   private void tickNearbyPlayers(Minecraft mc, long now) {
      if (mc.player == null) {
         return;
      }

      java.util.Set<Integer> seen = new java.util.HashSet<>();
      double rangeSq = 32.0 * 32.0;

      for (Player player : mc.level.players()) {
         if (player == mc.player) continue;
         if (mc.player.distanceToSqr(player) > rangeSq) continue;

         int id = player.getId();
         seen.add(id);
         Tracked tracked = this.nearbyPlayers.computeIfAbsent(id, key -> new Tracked(player));
         if (!player.isRemoved()) {
            tracked.snapshot();
         }

         if (player.isDeadOrDying() || player.getHealth() <= 0.0F || player.isRemoved()) {
            this.nearbyPlayers.remove(id);
            this.tracked.remove(id);
            this.spawn(tracked, now);
         }
      }

      for (Map.Entry<Integer, Tracked> entry : this.nearbyPlayers.entrySet()) {
         if (seen.contains(entry.getKey())) continue;
         Tracked tracked = entry.getValue();
         if (tracked.entity.isDeadOrDying() || tracked.entity.getHealth() <= 0.0F || tracked.entity.isRemoved()) {
            this.spawn(tracked, now);
         }
         this.nearbyPlayers.remove(entry.getKey());
      }
   }

   private void spawn(Tracked tracked, long now) {
      long life = this.lifetime.get().longValue();
      int c1 = this.colorA();
      int c2 = this.colorB();
      this.stars.add(
         new Star(
            tracked.center,
            now,
            now + life + 100L,
            this.size.get().floatValue(),
            this.spread.get().floatValue(),
            this.spin.get().floatValue(),
            this.shatterStart.get().floatValue(),
            (float)(Math.random() * 100.0),
            c1,
            c2
         )
      );

      while (this.stars.size() > 6) {
         this.stars.remove(0);
      }
   }

   public void renderShader() {
      if (!this.isEnabled() || this.stars.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      this.stars.removeIf(star -> now > star.dieAt);

      for (Star star : this.stars) {
         float progress = clamp((float)(now - star.born) / Math.max(1.0F, star.lifeMs()), 0.0F, 1.0F);
         float shatter = smoothstep(star.shatterStart, 1.0F, progress);
         float alpha = 1.0F - smoothstep(0.82F, 1.0F, progress);
         float rotation = star.spin * (now - star.born) * 0.001F;
         this.renderer.render(
            star.center,
            star.size,
            progress,
            alpha,
            shatter,
            rotation,
            star.colorA,
            star.colorB,
            star.spread,
            star.seed
         );
      }
   }

   private boolean accepts(LivingEntity entity) {
      if (entity == Minecraft.getInstance().player) {
         return false;
      }

      return !this.onlyPlayers.get() || entity instanceof Player;
   }

   private int colorA() {
      int color = this.theme.get() ? Theme.ACCENT : this.colorA.get();
      return 0xFF000000 | color & 16777215;
   }

   private int colorB() {
      int color = this.theme.get() ? ColorUtil.lerp(Theme.ACCENT, 0xFFFFFFFF, 0.45F) : this.colorB.get();
      return 0xFF000000 | color & 16777215;
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private static float smoothstep(float edge0, float edge1, float value) {
      if (edge1 <= edge0) {
         return value >= edge1 ? 1.0F : 0.0F;
      }

      float t = clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Tracked {
      private final LivingEntity entity;
      private final long attackedAt = System.currentTimeMillis();
      private Vec3 center;

      private Tracked(LivingEntity entity) {
         this.entity = entity;
         this.snapshot();
      }

      private void snapshot() {
         this.center = this.entity.position().add(0.0, this.entity.getBbHeight() * 0.5, 0.0);
      }
   }

   private record Star(
      Vec3 center,
      long born,
      long dieAt,
      float size,
      float spread,
      float spin,
      float shatterStart,
      float seed,
      int colorA,
      int colorB
   ) {
      private long lifeMs() {
         return Math.max(1L, this.dieAt - this.born - 100L);
      }
   }
}
