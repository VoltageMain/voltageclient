package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.voltage.gui.ClientSettings;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.WorldGlow;
import dev.voltage.render.color.ColorUtil;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class HitPop extends Module {
   public static HitPop INSTANCE;
   public static CameraRenderState lastCameraRenderState;
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PARTICLE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/hitpop_particles"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier TEX_STAR = Identifier.fromNamespaceAndPath("voltage", "textures/particles/star.png");
   private static final RenderType TYPE_GLOW = WorldGlow.type("hitpop_glow");
   private static final RenderType TYPE_STAR = RenderType.create(
      "hitpop_star",
      RenderSetup.builder(PARTICLE_PIPELINE).withTexture("Sampler0", TEX_STAR).withTexture("Sampler2", TEX_STAR).sortOnUpload().createRenderSetup()
   );
   private static final RandomSource RANDOM = RandomSource.create();
   private final BooleanSetting aboveHead = this.setting(new BooleanSetting("Над головой", "Основное", true));
   private final ModeSetting modelColorMode = this.setting(new ModeSetting("Цвет модельки", "Основное", "Белый", "Белый", "Цвет темы", "Скин"));
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы глоу", "Основное", true));
   private final ColorSetting color1 = this.setting(new ColorSetting("Цвет 1", "Основное", ColorUtil.rgb(255, 120, 220)).visibleWhen(() -> !this.theme.get()));
   private final ColorSetting color2 = this.setting(new ColorSetting("Цвет 2", "Основное", ColorUtil.rgb(120, 220, 255)).visibleWhen(() -> !this.theme.get()));
   private final ModeSetting glowMode = this.setting(new ModeSetting("Свечение", "Основное", "Тема + Белый", "Тема + Белый", "Только Тема", "Только Белый"));
   private final SliderSetting glowSize = this.setting(new SliderSetting("Размер глоу", "Основное", 2.2, 0.8, 5.0, 0.1));
   private final BooleanSetting hitPop = this.setting(new BooleanSetting("При ударе", "Основное", true));
   private final BooleanSetting killPop = this.setting(new BooleanSetting("При убийстве", "Основное", true));
   private final SliderSetting riseHeight = this.setting(new SliderSetting("Высота взлета", "Основное", 2.5, 0.5, 6.0, 0.1));
   private final SliderSetting lifetimeMs = this.setting(new SliderSetting("Время жизни (мс)", "Основное", 1200.0, 500.0, 3000.0, 100.0));
   private final SliderSetting scale = this.setting(new SliderSetting("Размер", "Основное", 1.0, 0.5, 2.0, 0.05));
   private final SliderSetting ghostAlpha = this.setting(new SliderSetting("Прозрачность", "Основное", 0.85, 0.1, 1.0, 0.05));
   private final BooleanSetting wingParticles = this.setting(new BooleanSetting("Частицы-крылья", "Основное", true));
   private final BooleanSetting explosionOnKill = this.setting(new BooleanSetting("Взрыв при убийстве", "Основное", true));
   private final SliderSetting particleCount = this.setting(
      new SliderSetting("Кол-во частиц взрыва", "Основное", 40.0, 10.0, 100.0, 5.0).visibleWhen(this.explosionOnKill::get)
   );
   private final List<HitPop.PopSnapshot> activePops = new CopyOnWriteArrayList<>();
   private LivingEntity lastAttackedTarget = null;
   private long lastAttackTime = 0L;

   public HitPop() {
      super("HitPop", "Создает 1в1 белую ангельскую модельку прямо над головой цели с глоу в цвет темы.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.activePops.clear();
      this.lastAttackedTarget = null;
   }

   @Override
   public void onAttack(Entity target) {
      if (this.isEnabled() && this.hitPop.get() && target instanceof LivingEntity living) {
         this.lastAttackedTarget = living;
         this.lastAttackTime = System.currentTimeMillis();
         this.spawnPop(living, false);
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.isEnabled() && this.killPop.get()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            if (packet instanceof ClientboundEntityEventPacket entityPacket) {
               byte eventId = entityPacket.getEventId();
               if (eventId == 3 && entityPacket.getEntity(mc.level) instanceof LivingEntity living && this.isTargetRecentlyAttacked(living)) {
                  this.spawnPop(living, true);
               }
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (this.isEnabled() && mc.level != null) {
         if (this.lastAttackedTarget != null) {
            if (this.lastAttackedTarget.isRemoved() || System.currentTimeMillis() - this.lastAttackTime >= 2500L) {
               this.lastAttackedTarget = null;
            } else if (this.killPop.get() && (this.lastAttackedTarget.isDeadOrDying() || this.lastAttackedTarget.getHealth() <= 0.0F)) {
               this.spawnPop(this.lastAttackedTarget, true);
               this.lastAttackedTarget = null;
            }
         }
      } else {
         this.activePops.clear();
         this.lastAttackedTarget = null;
      }
   }

   private boolean isTargetRecentlyAttacked(LivingEntity living) {
      return living == this.lastAttackedTarget && System.currentTimeMillis() - this.lastAttackTime < 2500L;
   }

   private void spawnPop(LivingEntity entity, boolean isKill) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
         EntityRenderState state = null;

         try {
            state = dispatcher.extractEntity(entity, partialTick);
         } catch (Throwable var11) {
         }

         Vec3 pos = new Vec3(
            Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()), Mth.lerp(partialTick, entity.zo, entity.getZ())
         );
         HitPop.PopSnapshot pop = new HitPop.PopSnapshot(state, pos, System.currentTimeMillis(), entity.getBbHeight(), entity.getBbWidth(), isKill);
         if (this.wingParticles.get()) {
            int count = isKill ? 26 : 14;

            for (int i = 0; i < count; i++) {
               pop.particles.add(this.createWingParticle(pos, entity.getBbHeight(), entity.getBbWidth(), isKill));
            }
         }

         this.activePops.add(pop);
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null && !this.activePops.isEmpty()) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 camPos = camera.position();
         float yaw = camera.yRot();
         float pitch = camera.xRot();
         long now = System.currentTimeMillis();
         int baseThemeColor = this.getPopColor();

         for (HitPop.PopSnapshot pop : this.activePops) {
            long elapsed = now - pop.spawnTime;
            float duration = pop.isKill ? this.lifetimeMs.get().floatValue() * 1.4F : this.lifetimeMs.get().floatValue();
            float progress = (float)elapsed / duration;
            if (progress >= 1.0F) {
               this.activePops.remove(pop);
            } else {
               float easeUp = (float)Math.sin(progress * Math.PI * 0.5);
               double startOffset = this.aboveHead.get() ? pop.height * 0.65 : 0.0;
               double totalRise = pop.isKill ? this.riseHeight.get() * 1.6 : this.riseHeight.get();
               double curY = pop.spawnPos.y + startOffset + easeUp * totalRise;
               double relX = pop.spawnPos.x - camPos.x;
               double relY = curY - camPos.y;
               double relZ = pop.spawnPos.z - camPos.z;
               float alphaFade = (1.0F - progress) * this.ghostAlpha.get().floatValue();
               float baseGlowS = (pop.isKill ? this.glowSize.get().floatValue() * 1.3F : this.glowSize.get().floatValue()) * (1.0F + progress * 0.25F);
               double centerY = relY + pop.height * 0.5;
               if (!ClientSettings.fpsBoost() && !this.glowMode.is("Только Белый")) {
                  int outerColor = ColorUtil.withAlpha(baseThemeColor, (int)(alphaFade * 255.0F));
                  poseStack.pushPose();
                  poseStack.translate(relX, centerY, relZ);
                  poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                  poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                  collector.submitCustomGeometry(poseStack, TYPE_GLOW, (pose, consumer) -> this.emitQuad(pose.pose(), consumer, baseGlowS * 0.9F, outerColor));
                  poseStack.popPose();
               }

               if (!ClientSettings.fpsBoost() && !this.glowMode.is("Только Тема")) {
                  int whiteColor = ColorUtil.withAlpha(ColorUtil.rgb(255, 255, 255), (int)(alphaFade * 255.0F));
                  poseStack.pushPose();
                  poseStack.translate(relX, centerY, relZ);
                  poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                  poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                  collector.submitCustomGeometry(poseStack, TYPE_GLOW, (pose, consumer) -> this.emitQuad(pose.pose(), consumer, baseGlowS * 0.55F, whiteColor));
                  poseStack.popPose();
               }

               if (mc.level != null && !ClientSettings.fpsBoost()) {
                  Vec3 lightWorldPos = new Vec3(pop.spawnPos.x, curY + pop.height * 0.5, pop.spawnPos.z);
                  poseStack.pushPose();
                  poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                  collector.submitCustomGeometry(
                     poseStack,
                     WorldGlow.SURFACE_TYPE,
                     (pose, consumer) -> WorldGlow.emitSurfaceGlow(
                        pose.pose(), consumer, mc.level, lightWorldPos, baseGlowS * 1.5F, baseThemeColor, alphaFade * 0.85F
                     )
                  );
                  poseStack.popPose();
               }

               if (pop.renderState != null) {
                  poseStack.pushPose();
                  poseStack.translate(relX, relY, relZ);
                  float scaleVal = this.scale.get().floatValue() * (1.0F + progress * 0.12F);
                  if (pop.isKill) {
                     scaleVal *= 1.15F;
                  }

                  poseStack.scale(scaleVal, scaleVal, scaleVal);
                  int mColor = this.resolveModelColor(baseThemeColor);
                  pop.renderState.outlineColor = mColor;

                  try {
                     CameraRenderState cameraState = lastCameraRenderState;
                     if (cameraState != null) {
                        mc.getEntityRenderDispatcher().submit(pop.renderState, cameraState, relX, relY, relZ, poseStack, collector);
                     }
                  } catch (Throwable var37) {
                  }

                  poseStack.popPose();
               }

               if (pop.isKill && this.explosionOnKill.get() && !pop.exploded && progress >= 0.35F) {
                  pop.exploded = true;
                  int count = Math.max(10, Math.round(this.particleCount.get().floatValue()));

                  for (int i = 0; i < count; i++) {
                     pop.particles
                        .add(this.createExplosionParticle(pop.spawnPos.add(0.0, startOffset + totalRise * 0.35 + pop.height * 0.5, 0.0), baseThemeColor));
                  }
               }

               this.renderPopParticles(poseStack, collector, pop, camPos, now, baseThemeColor, alphaFade);
            }
         }
      }
   }

   private int resolveModelColor(int baseThemeColor) {
      return switch (this.modelColorMode.get()) {
         case "Белый" -> ColorUtil.rgba(255, 255, 255, 255);
         case "Цвет темы" -> baseThemeColor;
         default -> 0;
      };
   }

   private void renderPopParticles(
      PoseStack poseStack, SubmitNodeCollector collector, HitPop.PopSnapshot pop, Vec3 camPos, long now, int themeColor, float globalAlpha
   ) {
      Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
      float yaw = camera.yRot();
      float pitch = camera.xRot();

      for (HitPop.PopParticle p : pop.particles) {
         long pElapsed = now - p.spawnTime;
         float pProgress = (float)pElapsed / p.maxAgeMs;
         if (pProgress >= 1.0F) {
            pop.particles.remove(p);
         } else {
            double px = p.worldPos.x + p.velocity.x * (pElapsed / 1000.0) - camPos.x;
            double py = p.worldPos.y + p.velocity.y * (pElapsed / 1000.0) - camPos.y;
            double pz = p.worldPos.z + p.velocity.z * (pElapsed / 1000.0) - camPos.z;
            float fade = (1.0F - pProgress) * globalAlpha;
            int particleColor = ColorUtil.withAlpha(p.color != 0 ? p.color : themeColor, (int)(fade * 255.0F));
            float halfSize = p.size * (1.0F + pProgress * 0.3F) * 0.5F;
            RenderType renderType = p.isStar ? TYPE_STAR : TYPE_GLOW;
            poseStack.pushPose();
            poseStack.translate(px, py, pz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            if (p.rotation != 0.0F) {
               poseStack.mulPose(Axis.ZP.rotationDegrees(p.rotation + pProgress * p.rotSpeed));
            }

            collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> this.emitQuad(pose.pose(), consumer, halfSize, particleColor));
            poseStack.popPose();
         }
      }
   }

   private void emitQuad(Matrix4f matrix, VertexConsumer consumer, float halfSize, int color) {
      float r = (color >> 16 & 0xFF) / 255.0F;
      float g = (color >> 8 & 0xFF) / 255.0F;
      float b = (color & 0xFF) / 255.0F;
      float a = ColorUtil.clamp01((color >> 24 & 0xFF) / 255.0F);
      float rP = r * a;
      float gP = g * a;
      float bP = b * a;
      consumer.addVertex(matrix, -halfSize, -halfSize, 0.0F)
         .setColor(rP, gP, bP, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, halfSize, -halfSize, 0.0F)
         .setColor(rP, gP, bP, a)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, halfSize, halfSize, 0.0F)
         .setColor(rP, gP, bP, a)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, -halfSize, halfSize, 0.0F)
         .setColor(rP, gP, bP, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(15728880)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private HitPop.PopParticle createWingParticle(Vec3 origin, float height, float width, boolean isKill) {
      double rx = (RANDOM.nextDouble() - 0.5) * width * 1.2;
      double ry = height * 0.5 + RANDOM.nextDouble() * height * 0.7;
      double rz = (RANDOM.nextDouble() - 0.5) * width * 1.2;
      Vec3 pos = origin.add(rx, ry, rz);
      Vec3 vel = new Vec3((RANDOM.nextDouble() - 0.5) * 0.35, 0.9 + RANDOM.nextDouble() * 0.9, (RANDOM.nextDouble() - 0.5) * 0.35);
      boolean isWhite = RANDOM.nextBoolean();
      int pColor = isWhite ? ColorUtil.rgb(255, 255, 255) : 0;
      return new HitPop.PopParticle(
         pos,
         vel,
         System.currentTimeMillis(),
         800 + RANDOM.nextInt(600),
         0.18F + RANDOM.nextFloat() * 0.3F,
         RANDOM.nextFloat() * 360.0F,
         (RANDOM.nextFloat() - 0.5F) * 120.0F,
         pColor,
         RANDOM.nextBoolean()
      );
   }

   private HitPop.PopParticle createExplosionParticle(Vec3 origin, int baseColor) {
      double theta = RANDOM.nextDouble() * Math.PI * 2.0;
      double phi = RANDOM.nextDouble() * Math.PI;
      double speed = 1.5 + RANDOM.nextDouble() * 2.5;
      double vx = Math.sin(phi) * Math.cos(theta) * speed;
      double vy = Math.cos(phi) * speed + 0.6;
      double vz = Math.sin(phi) * Math.sin(theta) * speed;
      boolean isWhite = RANDOM.nextBoolean();
      int pColor = isWhite ? ColorUtil.rgb(255, 255, 255) : baseColor;
      return new HitPop.PopParticle(
         origin,
         new Vec3(vx, vy, vz),
         System.currentTimeMillis(),
         900 + RANDOM.nextInt(700),
         0.25F + RANDOM.nextFloat() * 0.35F,
         RANDOM.nextFloat() * 360.0F,
         (RANDOM.nextFloat() - 0.5F) * 240.0F,
         pColor,
         RANDOM.nextBoolean()
      );
   }

   private int getPopColor() {
      if (this.theme.get()) {
         int accent = Theme.ACCENT;
         if ((accent >>> 24 & 0xFF) == 0) {
            accent = ColorUtil.withAlpha(accent, 255);
         }

         return accent;
      } else {
         return ColorUtil.lerp(this.color1.get(), this.color2.get(), (float)(Math.sin(System.currentTimeMillis() * 0.003) * 0.5 + 0.5));
      }
   }

   private static class PopParticle {
      final Vec3 worldPos;
      final Vec3 velocity;
      final long spawnTime;
      final int maxAgeMs;
      final float size;
      final float rotation;
      final float rotSpeed;
      final int color;
      final boolean isStar;

      PopParticle(Vec3 worldPos, Vec3 velocity, long spawnTime, int maxAgeMs, float size, float rotation, float rotSpeed, int color, boolean isStar) {
         this.worldPos = worldPos;
         this.velocity = velocity;
         this.spawnTime = spawnTime;
         this.maxAgeMs = maxAgeMs;
         this.size = size;
         this.rotation = rotation;
         this.rotSpeed = rotSpeed;
         this.color = color;
         this.isStar = isStar;
      }
   }

   private static class PopSnapshot {
      final EntityRenderState renderState;
      final Vec3 spawnPos;
      final long spawnTime;
      final float height;
      final float width;
      final boolean isKill;
      boolean exploded = false;
      final List<HitPop.PopParticle> particles = new CopyOnWriteArrayList<>();

      PopSnapshot(EntityRenderState renderState, Vec3 spawnPos, long spawnTime, float height, float width, boolean isKill) {
         this.renderState = renderState;
         this.spawnPos = spawnPos;
         this.spawnTime = spawnTime;
         this.height = height;
         this.width = width;
         this.isKill = isKill;
      }
   }
}
