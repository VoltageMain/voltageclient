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
import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.FreeCam;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.TextureCache;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.state.TransformedImageElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class Arrows extends Module {
   public static Arrows INSTANCE;
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/arrows_tracer_line"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier WHITE_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderType TYPE_LINE = RenderType.create(
      "arrows_tracer_line",
      RenderSetup.builder(LINE_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   public static final String TEXTURE_PATH = "textures/arrows/arrow.png";
   public final BooleanSetting navArrows = this.setting(new BooleanSetting("Навигационная стрелка", "Основное", true));
   private final SliderSetting radius = this.setting(new SliderSetting("Расстояние", "Основное", 70.0, 20.0, 200.0, 5.0).visibleWhen(this.navArrows::get));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 24.0, 6.0, 60.0, 1.0).visibleWhen(this.navArrows::get));
   private final BooleanSetting offscreenOnly = this.setting(new BooleanSetting("Только за экраном", "Основное", false).visibleWhen(this.navArrows::get));
   private final BooleanSetting tracers = this.setting(new BooleanSetting("Трассировка до игрока", "Трассировка", false));
   private final BooleanSetting tracerCurve = this.setting(new BooleanSetting("Изогнутые лучи", "Трассировка", true).visibleWhen(this.tracers::get));
   private final SliderSetting tracerWidth = this.setting(new SliderSetting("Ширина луча", "Трассировка", 1.5, 0.5, 5.0, 0.25).visibleWhen(this.tracers::get));
   private final BooleanSetting friendsOnly = this.setting(new BooleanSetting("Фильтр по друзьям", "Фильтры", false));
   private final BooleanSetting mobs = this.setting(new BooleanSetting("Мобы", "Фильтры", false));
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы", "Цвета", true));
   private final ColorSetting enemyColor = this.setting(
      new ColorSetting("Цвет врагов", "Цвета", ColorUtil.rgb(255, 255, 255)).visibleWhen(() -> !this.theme.get())
   );
   private final ColorSetting friendColor = this.setting(new ColorSetting("Цвет друзей", "Цвета", ColorUtil.rgb(85, 255, 85)));
   private final Map<UUID, Arrows.ArrowState> states = new HashMap<>();
   private final Set<UUID> seenPlayers = new HashSet<>();
   private long lastFrameNanos = System.nanoTime();
   private static final float APPEAR_RATE = 4.0F;

   public Arrows() {
      super("Arrows", "Отображает стрелки вокруг прицела и трассировочные лучи, указывающие на игроков (Pointers).", Category.VISUALS, "Интерфейс");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.states.clear();
      this.seenPlayers.clear();
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (this.tracers.get()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            Camera camera = mc.gameRenderer.mainCamera();
            Vec3 camPos = camera.position();
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3 look = mc.player.getViewVector(tickDelta);
            Vec3 start = camPos.add(look.scale(2.0));
            float width = this.tracerWidth.get().floatValue() * 0.035F;
            boolean curved = this.tracerCurve.get();
            collector.submitCustomGeometry(
               poseStack,
               TYPE_LINE,
               (pose, consumer) -> {
                  Matrix4f matrix = pose.pose();

                  for (Player other : mc.level.players()) {
                     if (other != mc.player
                        && other.isAlive()
                        && !other.isSpectator()
                        && (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.isEnabled() || !FreeCam.INSTANCE.isCameraPlayer(other))) {
                        boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(other.getName().getString());
                        if (!this.friendsOnly.get() || isFriend) {
                           int baseColor = isFriend ? this.friendColor.get() : this.getEnemyColor();
                           int r = baseColor >> 16 & 0xFF;
                           int g = baseColor >> 8 & 0xFF;
                           int b = baseColor & 0xFF;
                           int a = 230;
                           Vec3 targetPos = new Vec3(
                              Mth.lerp(tickDelta, other.xo, other.getX()),
                              Mth.lerp(tickDelta, other.yo, other.getY()) + other.getBbHeight() * 0.5,
                              Mth.lerp(tickDelta, other.zo, other.getZ())
                           );
                           if (curved) {
                              Vec3 control = start.add(targetPos).scale(0.5);
                              Vec3 prev = start;
                              int segments = 24;

                              for (int i = 1; i <= segments; i++) {
                                 float t = (float)i / segments;
                                 float oneMinusT = 1.0F - t;
                                 Vec3 point = new Vec3(
                                    oneMinusT * oneMinusT * start.x + 2.0F * oneMinusT * t * control.x + t * t * targetPos.x,
                                    oneMinusT * oneMinusT * start.y + 2.0F * oneMinusT * t * control.y + t * t * targetPos.y,
                                    oneMinusT * oneMinusT * start.z + 2.0F * oneMinusT * t * control.z + t * t * targetPos.z
                                 );
                                 renderLineSegment(consumer, matrix, camPos, prev, point, width, r, g, b, a);
                                 prev = point;
                              }
                           } else {
                              renderLineSegment(consumer, matrix, camPos, start, targetPos, width, r, g, b, a);
                           }
                        }
                     }
                  }
               }
            );
         }
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      if (!this.navArrows.get()) {
         this.states.clear();
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            float cx = mc.getWindow().getGuiScaledWidth() * 0.5F;
            float cy = mc.getWindow().getGuiScaledHeight() * 0.5F;
            float tickDelta = deltaTracker.getGameTimeDeltaPartialTick(true);
            float cameraYaw = mc.gameRenderer.mainCamera().yRot();
            double playerX = Mth.lerp(tickDelta, mc.player.xo, mc.player.getX());
            double playerZ = Mth.lerp(tickDelta, mc.player.zo, mc.player.getZ());
            long now = System.nanoTime();
            float dt = Mth.clamp((float)(now - this.lastFrameNanos) / 1.0E9F, 1.0E-4F, 0.1F);
            this.lastFrameNanos = now;
            this.seenPlayers.clear();
            List<Arrows.TargetInfo> targets = new ArrayList<>();
            if (!this.mobs.get()) {
               for (Player other : mc.level.players()) {
                  if (other != mc.player
                     && other.isAlive()
                     && !other.isSpectator()
                     && (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.isEnabled() || !FreeCam.INSTANCE.isCameraPlayer(other))) {
                     boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(other.getName().getString());
                     if (!this.friendsOnly.get() || isFriend) {
                        double targetX = Mth.lerp(tickDelta, other.xo, other.getX());
                        double targetZ = Mth.lerp(tickDelta, other.zo, other.getZ());
                        int baseColor = isFriend ? this.friendColor.get() : this.getEnemyColor();
                        targets.add(new Arrows.TargetInfo(other.getUUID(), targetX, targetZ, baseColor));
                     }
                  }
               }
            } else {
               for (Entity entity : mc.level.entitiesForRendering()) {
                  if (entity != mc.player && entity instanceof LivingEntity living && living.isAlive()) {
                     double targetX = Mth.lerp(tickDelta, living.xo, living.getX());
                     double targetZ = Mth.lerp(tickDelta, living.zo, living.getZ());
                     if (living instanceof Player other) {
                        if (!other.isSpectator() && (FreeCam.INSTANCE == null || !FreeCam.INSTANCE.isEnabled() || !FreeCam.INSTANCE.isCameraPlayer(other))) {
                           boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(other.getName().getString());
                           if (!this.friendsOnly.get() || isFriend) {
                              int baseColor = isFriend ? this.friendColor.get() : this.getEnemyColor();
                              targets.add(new Arrows.TargetInfo(other.getUUID(), targetX, targetZ, baseColor));
                           }
                        }
                     } else {
                        int baseColor = this.getEnemyColor();
                        targets.add(new Arrows.TargetInfo(living.getUUID(), targetX, targetZ, baseColor));
                     }
                  }
               }
            }

            for (Arrows.TargetInfo target : targets) {
               double deltaX = target.x - playerX;
               double deltaZ = target.z - playerZ;
               double distSq = deltaX * deltaX + deltaZ * deltaZ;
               if (!(distSq < 0.05)) {
                  float targetYaw = (float)(-Math.toDegrees(Math.atan2(deltaX, deltaZ)));
                  float relativeYaw = Mth.wrapDegrees(targetYaw - cameraYaw);
                  boolean isOffscreen = Math.abs(relativeYaw) > 45.0F;
                  float targetAlpha = this.offscreenOnly.get() && !isOffscreen ? 0.0F : 1.0F;
                  UUID uuid = target.uuid;
                  this.seenPlayers.add(uuid);
                  Arrows.ArrowState state = this.states.computeIfAbsent(uuid, id -> new Arrows.ArrowState());
                  if (!state.rotInit) {
                     state.rotation = relativeYaw;
                     state.rotInit = true;
                  }

                  state.color = target.color;
                  state.rotation = this.interpolateAngle(state.rotation, relativeYaw, 13.0F, dt);
                  float dir = targetAlpha > 0.5F ? 1.0F : -1.0F;
                  state.appear = Mth.clamp(state.appear + dir * 4.0F * dt, 0.0F, 1.0F);
                  float p = state.appear;
                  if (!(p <= 0.002F)) {
                     boolean isLeaving = targetAlpha <= 0.5F;
                     double rad = Math.toRadians(state.rotation);
                     float dirX = (float)Math.sin(rad);
                     float dirY = -((float)Math.cos(rad));
                     float flyOffset = isLeaving ? (1.0F - p) * 16.0F : (1.0F - Easing.outBack(p)) * -26.0F;
                     float baseRad = this.radius.get().floatValue();
                     float currentRadius = Math.max(10.0F, baseRad + flyOffset);
                     float arrowX = cx + dirX * currentRadius;
                     float arrowY = cy + dirY * currentRadius;
                     float scalePop = Math.max(0.0F, isLeaving ? p : Easing.outBack(p));
                     float currentAlpha = Easing.outCubic(p);
                     float arrowSize = this.size.get().floatValue() * scalePop;
                     this.drawRotatedImage(
                        renderer, "textures/arrows/arrow.png", arrowX, arrowY, arrowSize, arrowSize, state.rotation, target.color, currentAlpha
                     );
                  }
               }
            }

            this.states
               .entrySet()
               .removeIf(
                  entry -> {
                     if (this.seenPlayers.contains(entry.getKey())) {
                        return false;
                     }

                     Arrows.ArrowState statex = entry.getValue();
                     statex.appear = Math.max(0.0F, statex.appear - 4.0F * dt);
                     if (statex.appear <= 0.002F) {
                        return true;
                     }

                     float px = statex.appear;
                     double radx = Math.toRadians(statex.rotation);
                     float dirXx = (float)Math.sin(radx);
                     float dirYx = -((float)Math.cos(radx));
                     float flyOffsetx = (1.0F - px) * 16.0F;
                     float baseRadx = this.radius.get().floatValue();
                     float currentRadiusx = Math.max(10.0F, baseRadx + flyOffsetx);
                     float arrowXx = cx + dirXx * currentRadiusx;
                     float arrowYx = cy + dirYx * currentRadiusx;
                     float arrowSizex = this.size.get().floatValue() * px;
                     float currentAlphax = Easing.outCubic(px);
                     this.drawRotatedImage(
                        renderer, "textures/arrows/arrow.png", arrowXx, arrowYx, arrowSizex, arrowSizex, statex.rotation, statex.color, currentAlphax
                     );
                     return false;
                  }
               );
         } else {
            this.states.clear();
         }
      }
   }

   private int getEnemyColor() {
      return this.theme.get() ? Theme.ACCENT : this.enemyColor.get();
   }

   private void drawRotatedImage(Renderer2D renderer, String assetPath, float cx, float cy, float w, float h, float angleDegrees, int baseColor, float alpha) {
      int rawR = baseColor >> 16 & 0xFF;
      int rawG = baseColor >> 8 & 0xFF;
      int rawB = baseColor & 0xFF;
      int baseA = baseColor >>> 24 & 0xFF;
      int max = Math.max(rawR, Math.max(rawG, rawB));
      int r;
      int g;
      int b;
      if (max <= 0) {
         b = 255;
         g = 255;
         r = 255;
      } else {
         float scale = 240.0F / max;
         int brR = Math.min(255, Math.round(rawR * scale));
         int brG = Math.min(255, Math.round(rawG * scale));
         int brB = Math.min(255, Math.round(rawB * scale));
         r = Math.round(brR * 0.8F + 51.0F);
         g = Math.round(brG * 0.8F + 51.0F);
         b = Math.round(brB * 0.8F + 51.0F);
      }

      int a = Math.round(baseA / 255.0F * alpha * 255.0F);
      if (a > 0) {
         int tint = ColorUtil.rgba(r, g, b, a);
         TextureCache.TextureHandle handle = TextureCache.get(assetPath);
         if (handle != null && handle.view() != null) {
            float hw = w * 0.5F;
            float hh = h * 0.5F;
            float rad = (float)Math.toRadians(angleDegrees);
            float cos = (float)Math.cos(rad);
            float sin = (float)Math.sin(rad);
            float x0 = cx - hw * cos + hh * sin;
            float y0 = cy - hw * sin - hh * cos;
            float x1 = cx - hw * cos - hh * sin;
            float y1 = cy - hw * sin + hh * cos;
            float x2 = cx + hw * cos - hh * sin;
            float y2 = cy + hw * sin + hh * cos;
            float x3 = cx + hw * cos + hh * sin;
            float y3 = cy + hw * sin - hh * cos;
            renderer.submit(
               new TransformedImageElement(
                  renderer.pose(), handle.view(), handle.sampler(), x0, y0, x1, y1, x2, y2, x3, y3, 0.0F, 0.0F, 1.0F, 1.0F, tint, renderer.scissor()
               )
            );
         }
      }
   }

   private static void renderLineSegment(VertexConsumer consumer, Matrix4f matrix, Vec3 camPos, Vec3 p1, Vec3 p2, float width, int r, int g, int b, int a) {
      float dx1 = (float)(p1.x - camPos.x);
      float dy1 = (float)(p1.y - camPos.y);
      float dz1 = (float)(p1.z - camPos.z);
      float dx2 = (float)(p2.x - camPos.x);
      float dy2 = (float)(p2.y - camPos.y);
      float dz2 = (float)(p2.z - camPos.z);
      float segX = dx2 - dx1;
      float segY = dy2 - dy1;
      float segZ = dz2 - dz1;
      float toCamX = -dx1;
      float toCamY = -dy1;
      float toCamZ = -dz1;
      float crossX = segY * toCamZ - segZ * toCamY;
      float crossY = segZ * toCamX - segX * toCamZ;
      float crossZ = segX * toCamY - segY * toCamX;
      float len = (float)Math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ);
      if (len < 1.0E-6F) {
         crossX = 0.0F;
         crossY = width;
         crossZ = 0.0F;
      } else {
         float inv = width / len;
         crossX *= inv;
         crossY *= inv;
         crossZ *= inv;
      }

      consumer.addVertex(matrix, dx1 - crossX, dy1 - crossY, dz1 - crossZ)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, dx2 - crossX, dy2 - crossY, dz2 - crossZ)
         .setColor(r, g, b, a)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, dx2 + crossX, dy2 + crossY, dz2 + crossZ)
         .setColor(r, g, b, a)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, dx1 + crossX, dy1 + crossY, dz1 + crossZ)
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private float interpolateAngle(float current, float target, float speed, float dt) {
      float delta = Mth.wrapDegrees(target - current);
      float factor = 1.0F - (float)Math.exp(-speed * Animation.motionScale() * dt);
      return current + delta * factor;
   }

   private static final class ArrowState {
      private float appear;
      private float rotation;
      private int color;
      private boolean rotInit;
   }

   private record TargetInfo(UUID uuid, double x, double z, int color) {
      private TargetInfo {
      }
   }
}
