package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class HitColor extends Module {
   public static HitColor INSTANCE;
   private static final Identifier WHITE_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderType FLAT_MODEL_TYPE = RenderTypes.entityTranslucentCullItemTarget(WHITE_TEXTURE);
   private static final int WHITE = ColorUtil.rgb(255, 255, 255);
   private final SliderSetting durationMs = this.setting(new SliderSetting("Длительность", "Эффект", 500.0, 150.0, 2000.0, 50.0));
   private final Map<Integer, Long> hitTimes = new ConcurrentHashMap<>();
   private final Map<LivingEntityRenderState, Long> stateHitTimes = Collections.synchronizedMap(new WeakHashMap<>());

   public HitColor() {
      super("HitColor", "При ударе на короткое время полностью окрашивает модель цели в белый цвет.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.hitTimes.clear();
      this.stateHitTimes.clear();
   }

   @Override
   protected void onDisable() {
      this.hitTimes.clear();
      this.stateHitTimes.clear();
   }

   @Override
   public void onAttack(Entity target) {
      if (this.isEnabled() && target instanceof LivingEntity living && living.isAlive()) {
         this.hitTimes.put(living.getId(), System.currentTimeMillis());
      }
   }

   @Override
   public void onClientTick() {
      if (!this.isEnabled()) {
         this.hitTimes.clear();
         this.stateHitTimes.clear();
      } else {
         long now = System.currentTimeMillis();
         long duration = this.durationMs.get().longValue();
         this.hitTimes.entrySet().removeIf(entry -> now - entry.getValue() >= duration);
      }
   }

   public void capture(LivingEntity entity, LivingEntityRenderState state) {
      if (!this.isEnabled()) {
         this.stateHitTimes.remove(state);
      } else {
         Long hitAt = this.hitTimes.get(entity.getId());
         if (hitAt != null && System.currentTimeMillis() - hitAt < this.durationMs.get().longValue()) {
            this.stateHitTimes.put(state, hitAt);
         } else {
            this.stateHitTimes.remove(state);
         }
      }
   }

   public int colorFor(LivingEntityRenderState state) {
      if (!this.isEnabled()) {
         return 0;
      }

      Long hitAt = this.stateHitTimes.get(state);
      if (hitAt == null) {
         return 0;
      }

      long duration = this.durationMs.get().longValue();
      long age = System.currentTimeMillis() - hitAt;
      if (age >= 0L && age < duration) {
         return WHITE;
      }

      this.stateHitTimes.remove(state);
      return 0;
   }

   public static RenderType flatModelType() {
      return FLAT_MODEL_TYPE;
   }
}
