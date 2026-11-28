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
import dev.voltage.modules.impl.combat.Aura;
import dev.voltage.modules.impl.combat.TriggerBot;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.WorldGlow;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class TargetESP extends Module {
   public static TargetESP INSTANCE;
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final RenderPipeline IMAGE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/targetesp_images"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderPipeline QUAD_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/targetesp_quads"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderPipeline TRIANGLE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/targetesp_tris"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .build()
   );
   private static final RenderPipeline GHOST_BLOOM_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/targetesp_ghost_bloom"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderPipeline LIGHTNING_GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/targetesp_lightning_glow"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/targetesp_lightning_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final float GHOST_ALPHA_MULT = 0.75F;
   private static final float CELKA_SPEED_MULT = 1.2F;
   private static final Identifier TARGET2_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/target1.png");
   private static final Identifier TARGET3_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/target2.png");
   private static final Identifier WHITE_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final Identifier GLOWING_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/glowing.png");
   private static final RenderType TARGET2_TYPE = RenderType.create(
      "targetesp_t2",
      RenderSetup.builder(IMAGE_PIPELINE).withTexture("Sampler0", TARGET2_TEX).withTexture("Sampler2", TARGET2_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType TARGET3_TYPE = RenderType.create(
      "targetesp_t3",
      RenderSetup.builder(IMAGE_PIPELINE).withTexture("Sampler0", TARGET3_TEX).withTexture("Sampler2", TARGET3_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType GHOST_BLOOM_TYPE = RenderType.create(
      "targetesp_ghost_bloom",
      RenderSetup.builder(GHOST_BLOOM_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType LIGHTNING_GLOW_TYPE = RenderType.create(
      "targetesp_lightning_glow",
      RenderSetup.builder(LIGHTNING_GLOW_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType GLOWING_TYPE = RenderType.create(
      "targetesp_glowing",
      RenderSetup.builder(IMAGE_PIPELINE).withTexture("Sampler0", GLOWING_TEX).withTexture("Sampler2", GLOWING_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType RING_STRIP_TYPE = RenderType.create(
      "targetesp_ring_strip",
      RenderSetup.builder(QUAD_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType CRYSTAL_TYPE = RenderType.create(
      "targetesp_crystals", RenderSetup.builder(TRIANGLE_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).createRenderSetup()
   );
   private static final RenderType GHOST_STRIP_TYPE = RenderType.create(
      "targetesp_ghost_strip",
      RenderSetup.builder(IMAGE_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType FLOOR_GLOW_TYPE = WorldGlow.type("targetesp_floor_glow");
   private final ModeSetting mode = this.setting(
      new ModeSetting("Режим", "Основное", "Призраки", "Картинка 1", "Картинка 2", "Кольцо", "Кольцо 2", "Молнии", "Призраки", "Кристаллы")
   );
   private final SliderSetting size = this.setting(
      new SliderSetting("Размер", "Основное", 1.15, 0.6, 2.5, 0.05)
         .visibleWhen(() -> this.mode.get().equals("Картинка 1") || this.mode.get().equals("Картинка 2"))
   );
   private final SliderSetting ringRadius = this.setting(
      new SliderSetting("Радиус кольца", "Основное", 0.5, 0.3, 1.5, 0.05)
         .visibleWhen(() -> this.mode.get().equals("Кольцо") || this.mode.get().equals("Кольцо 2"))
   );
   private final SliderSetting ringSpeed = this.setting(
      new SliderSetting("Скорость кольца", "Основное", 1.0, 0.3, 3.0, 0.1)
         .visibleWhen(() -> this.mode.get().equals("Кольцо") || this.mode.get().equals("Кольцо 2"))
   );
   private final SliderSetting lightningCount = this.setting(
      new SliderSetting("Кол-во молний", "Основное", 3.0, 1.0, 6.0, 1.0).visibleWhen(() -> this.mode.get().equals("Молнии"))
   );
   private final SliderSetting lightningWidth = this.setting(
      new SliderSetting("Толщина молний", "Основное", 1.0, 0.5, 2.5, 0.1).visibleWhen(() -> this.mode.get().equals("Молнии"))
   );
   private final SliderSetting lightningSpeed = this.setting(
      new SliderSetting("Скорость анимации", "Основное", 1.0, 0.35, 2.5, 0.05).visibleWhen(() -> this.mode.get().equals("Молнии"))
   );
   private final SliderSetting crystalFlightSpeed = this.setting(
      new SliderSetting("Скорость кристаллов", "Основное", 1.0, 0.2, 4.0, 0.1).visibleWhen(() -> this.mode.get().equals("Кристаллы"))
   );
   private final SliderSetting rotateSpeed = this.setting(
      new SliderSetting("Скорость вращения", "Основное", 1.2, 0.2, 4.0, 0.05)
         .visibleWhen(() -> this.mode.get().equals("Картинка 1") || this.mode.get().equals("Картинка 2"))
   );
   private final BooleanSetting hurtColor = this.setting(new BooleanSetting("Окрашивание при ударе", "Основное", true));
   private final SliderSetting ghostCount = this.setting(
      new SliderSetting("Кол-во призраков", "Основное", 3.0, 2.0, 6.0, 1.0).visibleWhen(() -> this.mode.get().equals("Призраки"))
   );
   private final SliderSetting ghostSpeed = this.setting(
      new SliderSetting("Скорость", "Основное", 1.2, 0.4, 3.0, 0.1).visibleWhen(() -> this.mode.get().equals("Призраки"))
   );
   private final SliderSetting ghostRadius = this.setting(
      new SliderSetting("Радиус", "Основное", 0.65, 0.3, 1.5, 0.05).visibleWhen(() -> this.mode.get().equals("Призраки"))
   );
   private final SliderSetting ghostSize = this.setting(
      new SliderSetting("Толщина", "Основное", 0.18, 0.08, 0.4, 0.02).visibleWhen(() -> this.mode.get().equals("Призраки"))
   );
   private final SliderSetting ghostLife = this.setting(
      new SliderSetting("Длина хвоста", "Основное", 380.0, 150.0, 800.0, 25.0).visibleWhen(() -> this.mode.get().equals("Призраки"))
   );
   private final BooleanSetting floorGlow = this.setting(new BooleanSetting("Подсветка пола", "Основное", true));
   private final BooleanSetting wallGlow = this.setting(new BooleanSetting("Отсвет на стены", "Основное", true));
   private final SliderSetting wallGlowRadius = this.setting(
      new SliderSetting("Радиус отсвета", "Основное", 2.0, 1.0, 4.0, 0.25).visibleWhen(() -> this.wallGlow.get())
   );
   private final SliderSetting wallGlowStrength = this.setting(
      new SliderSetting("Сила отсвета", "Основное", 0.7, 0.2, 1.5, 0.05).visibleWhen(() -> this.wallGlow.get())
   );
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы", "Цвета", true));
   private final ColorSetting color1 = this.setting(new ColorSetting("Цвет 1", "Цвета", ColorUtil.rgb(180, 100, 255)).visibleWhen(() -> !this.theme.get()));
   private final ColorSetting color2 = this.setting(new ColorSetting("Цвет 2", "Цвета", ColorUtil.rgb(80, 140, 255)).visibleWhen(() -> !this.theme.get()));
   private float appearValue = 0.0F;
   private float scaleValue = 0.0F;
   private float rotProgress = 0.0F;
   private float rotFrom = -280.0F;
   private float rotTo = 280.0F;
   private long lastRotateUpdate = System.currentTimeMillis();
   private LivingEntity lastTarget = null;
   private LivingEntity lastHandledTarget = null;
   private Vec3 lastTargetPos = null;
   private float lastTargetHeight = 1.8F;
   private float lastTargetWidth = 0.6F;
   private float crystalRotationAngle = 0.0F;
   private float crystalAnimation = 0.0F;
   private long lastRingParticleTime = 0L;
   private final ArrayList<TargetESP.LightningBolt> lightningBolts = new ArrayList<>();
   private long lastLightningSpawn = 0L;
   private final Matrix4f crystalLocal = new Matrix4f();
   private final Matrix4f crystalTransform = new Matrix4f();
   private final Quaternionf crystalRotQuat = new Quaternionf();
   private final Vector3f crystalInitial = new Vector3f(0.0F, 1.0F, 0.0F);
   private final Vector3f crystalDir = new Vector3f();
   private final Vector3f crystalAxis = new Vector3f();
   private final Vector3f camRight = new Vector3f();
   private final Vector3f camUp = new Vector3f();

   public TargetESP() {
      super("TargetESP", "Отображает эффект у текущей цели.", Category.VISUALS, "ESP");
      INSTANCE = this;
   }

   public static TargetESP get() {
      return INSTANCE;
   }

   @Override
   protected void onDisable() {
      this.appearValue = 0.0F;
      this.scaleValue = 0.0F;
      this.lastTarget = null;
      this.lastHandledTarget = null;
      this.lastTargetPos = null;
      this.crystalRotationAngle = 0.0F;
      this.crystalAnimation = 0.0F;
      this.lastRingParticleTime = 0L;
      this.lightningBolts.clear();
      this.lastLightningSpawn = 0L;
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         Aura aura = Aura.INSTANCE;
         boolean auraEnabled = aura != null && aura.isEnabled();
         LivingEntity auraTarget = auraEnabled ? Aura.target : null;
         LivingEntity triggerTarget = TriggerBot.shouldShowTargetESP() && TriggerBot.INSTANCE != null ? TriggerBot.INSTANCE.getTarget() : null;
         LivingEntity target = auraTarget != null ? auraTarget : triggerTarget;
         boolean hasTarget = target != null && target.isAlive();
         boolean crystalsMode = this.mode.is("Кристаллы");
         float speed = 0.036F;
         this.appearValue = this.animateTo(this.appearValue, hasTarget ? 1.0F : 0.0F, speed);
         this.scaleValue = this.animateTo(this.scaleValue, hasTarget ? 1.0F : 0.5F, speed);
         if (hasTarget) {
            if (target != this.lastHandledTarget) {
               this.lightningBolts.clear();
               this.lastLightningSpawn = 0L;
            }

            this.lastTarget = target;
            this.lastHandledTarget = target;
         }

         if (crystalsMode) {
            float crystalSpeed = hasTarget ? 0.07F : 0.045F;
            this.crystalAnimation = this.animateTo(this.crystalAnimation, hasTarget ? 1.0F : 0.0F, crystalSpeed);
            if (hasTarget) {
               this.crystalRotationAngle = this.crystalRotationAngle + 0.8F * this.crystalFlightSpeed.get().floatValue();
            }
         }

         if (!(this.appearValue <= 0.001F) || hasTarget || crystalsMode && !(this.crystalAnimation <= 0.001F)) {
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            if (hasTarget && target != null) {
               this.lastTargetPos = new Vec3(
                  Mth.lerp(tickDelta, target.xo, target.getX()), Mth.lerp(tickDelta, target.yo, target.getY()), Mth.lerp(tickDelta, target.zo, target.getZ())
               );
               this.lastTargetHeight = target.getBbHeight();
               this.lastTargetWidth = target.getBbWidth();
            }

            if (this.lastTargetPos != null) {
               if (this.floorGlow.get() && !ClientSettings.fpsBoost()) {
                  this.drawFloorGlow(poseStack, collector, tickDelta);
               }

               if (this.wallGlow.get() && !ClientSettings.fpsBoost()) {
                  this.drawSurfaceGlow(poseStack, collector, tickDelta);
               }

               switch (this.mode.get()) {
                  case "Картинка 1":
                  case "Картинка 2":
                     this.renderMarker3D(poseStack, collector, tickDelta);
                     break;
                  case "Кольцо":
                     Particles particles = Particles.get();
                     long now = System.currentTimeMillis();
                     if (particles != null && now - this.lastRingParticleTime >= 90L) {
                        Vec3 particleCenter = this.lastTargetPos.add(0.0, this.lastTargetHeight * 0.5, 0.0);
                        particles.spawnAroundRing(particleCenter, this.ringRadius.get().floatValue(), 3);
                        this.lastRingParticleTime = now;
                     }

                     this.drawRing3D(poseStack, collector, tickDelta);
                     if (particles != null && !particles.isEnabled()) {
                        particles.tickExternal();
                        particles.renderExternal(poseStack, collector);
                     }
                     break;
                  case "Кольцо 2":
                     this.drawRing2_3D(poseStack, collector, tickDelta);
                     break;
                  case "Молнии":
                     this.drawLightning3D(poseStack, collector, tickDelta);
                     break;
                  case "Призраки":
                     this.drawGhosts3D(poseStack, collector, tickDelta);
                     break;
                  case "Кристаллы":
                     if (this.crystalAnimation > 0.01F) {
                        this.renderCrystals3D(poseStack, collector, hasTarget ? target : this.lastTarget, tickDelta);
                     }
               }
            }
         } else {
            this.lastTarget = null;
            this.lastTargetPos = null;
         }
      }
   }

   private float animateTo(float current, float target, float delta) {
      if (current < target) {
         current = Math.min(current + delta, target);
      } else if (current > target) {
         current = Math.max(current - delta, target);
      }

      return current;
   }

   private int getESPColor() {
      if (this.theme.get()) {
         int accent = Theme.ACCENT;
         if ((accent >>> 24 & 0xFF) == 0) {
            accent = ColorUtil.withAlpha(accent, 255);
         }

         return accent;
      } else {
         return ColorUtil.lerp(this.color1.get(), this.color2.get(), (float)(Math.sin(System.currentTimeMillis() * 0.002) * 0.5 + 0.5));
      }
   }

   private float getHurtPC(LivingEntity target) {
      if (this.hurtColor.get() && target != null) {
         Minecraft mc = Minecraft.getInstance();
         float partialTicks = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         float hurtTicks = Mth.clamp(target.hurtTime - partialTicks, 0.0F, 10.0F);
         float progress = hurtTicks / 10.0F;
         return progress * progress * (3.0F - 2.0F * progress);
      } else {
         return 0.0F;
      }
   }

   private int overCol(int color1, int color2, float factor) {
      factor = Math.max(0.0F, Math.min(1.0F, factor));
      int r1 = color1 >> 16 & 0xFF;
      int g1 = color1 >> 8 & 0xFF;
      int b1 = color1 & 0xFF;
      int a1 = color1 >> 24 & 0xFF;
      int r2 = color2 >> 16 & 0xFF;
      int g2 = color2 >> 8 & 0xFF;
      int b2 = color2 & 0xFF;
      int a2 = color2 >> 24 & 0xFF;
      int r = (int)(r1 + (r2 - r1) * factor);
      int g = (int)(g1 + (g2 - g1) * factor);
      int b = (int)(b1 + (b2 - b1) * factor);
      int a = (int)(a1 + (a2 - a1) * factor);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private Vec3 getInterpolatedPos(LivingEntity entity, float tickDelta) {
      double x = Mth.lerp(tickDelta, entity.xo, entity.getX());
      double y = Mth.lerp(tickDelta, entity.yo, entity.getY());
      double z = Mth.lerp(tickDelta, entity.zo, entity.getZ());
      return new Vec3(x, y, z);
   }

   private void renderMarker3D(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      Minecraft mc = Minecraft.getInstance();
      Vec3 cam = mc.gameRenderer.mainCamera().position();
      double worldX = this.lastTargetPos.x;
      double worldY = this.lastTargetPos.y + (this.lastTargetHeight + 0.4F) * 0.5F;
      double worldZ = this.lastTargetPos.z;
      float baseSizeVal = this.size.get().floatValue() * 0.85F;
      float renderSize = baseSizeVal * this.scaleValue;
      long now = System.currentTimeMillis();
      float dt = Math.max(0.001F, (float)(now - this.lastRotateUpdate) / 1000.0F);
      this.lastRotateUpdate = now;
      float cycleDuration = Math.max(0.35F, 2.2F / this.rotateSpeed.get().floatValue());

      for (this.rotProgress += dt / cycleDuration; this.rotProgress >= 1.0F; this.rotTo = this.rotTo > 0.0F ? -280.0F : 280.0F) {
         this.rotProgress--;
         this.rotFrom = this.rotTo;
      }

      float accel = (float)(0.5 - 0.5 * Math.cos(this.rotProgress * Math.PI));
      float rotation = Mth.lerp(accel, this.rotFrom, this.rotTo);
      float hurtPC = this.getHurtPC(this.lastTarget);
      int baseColor = ColorUtil.multiplyAlpha(this.getESPColor(), this.appearValue);
      int redColor = ColorUtil.multiplyAlpha(ColorUtil.rgb(255, 3, 3), this.appearValue);
      int color = this.overCol(baseColor, redColor, hurtPC);
      RenderType renderType = this.mode.get().equals("Картинка 2") ? TARGET3_TYPE : TARGET2_TYPE;
      poseStack.pushPose();
      poseStack.translate(worldX - cam.x, worldY - cam.y, worldZ - cam.z);
      poseStack.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.mainCamera().yRot()));
      poseStack.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.mainCamera().xRot()));
      poseStack.mulPose(Axis.ZP.rotationDegrees(rotation));
      poseStack.scale(renderSize, renderSize, renderSize);
      collector.submitCustomGeometry(
         poseStack,
         renderType,
         (pose, consumer) -> {
            float half = 0.5F;
            int a = color >>> 24 & 0xFF;
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int b = color & 0xFF;
            consumer.addVertex(pose.pose(), -half, -half, 0.0F)
               .setColor(r, g, b, a)
               .setUv(0.0F, 1.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose.pose(), -half, half, 0.0F)
               .setColor(r, g, b, a)
               .setUv(0.0F, 0.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose.pose(), half, half, 0.0F)
               .setColor(r, g, b, a)
               .setUv(1.0F, 0.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose.pose(), half, -half, 0.0F)
               .setColor(r, g, b, a)
               .setUv(1.0F, 1.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
         }
      );
      poseStack.popPose();
   }

   private void drawRing3D(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         LivingEntity target = this.lastTarget;
         Vec3 vec = target != null && target.isAlive() ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
         float entityHeight = target != null ? target.getBbHeight() : this.lastTargetHeight;
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         double duration = 2000.0 / this.ringSpeed.get();
         double elapsed = System.currentTimeMillis() % (long)duration;
         boolean side = elapsed > duration / 2.0;
         double progress = elapsed / (duration / 2.0);
         if (side) {
            progress--;
         } else {
            progress = 1.0 - progress;
         }

         progress = progress < 0.5 ? 2.0 * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 2.0) / 2.0;
         double eased = entityHeight / 1.2 * (progress > 0.5 ? 1.0 - progress : progress) * (side ? -1 : 1);
         int baseCol = this.getESPColor();
         float hurtPC = this.getHurtPC(target);
         int mainColor = baseCol;
         if (hurtPC > 0.001F) {
            int hurtTint = ColorUtil.darken(baseCol, 0.55F);
            mainColor = this.overCol(baseCol, hurtTint, hurtPC);
         }

         int colorWithAlpha = ColorUtil.multiplyAlpha(mainColor, 0.88235295F * this.appearValue);
         int colorTransparent = ColorUtil.multiplyAlpha(mainColor, 0.09803922F * this.appearValue);
         int colorFull = ColorUtil.multiplyAlpha(mainColor, this.appearValue);
         double radius = this.ringRadius.get();
         poseStack.pushPose();
         poseStack.translate(vec.x - cam.x, vec.y - cam.y, vec.z - cam.z);
         float finalProgress = (float)progress;
         float finalEased = (float)eased;
         collector.submitCustomGeometry(
            poseStack,
            RING_STRIP_TYPE,
            (pose, consumer) -> {
               int a1 = colorWithAlpha >>> 24 & 0xFF;
               int r1 = colorWithAlpha >> 16 & 0xFF;
               int g1 = colorWithAlpha >> 8 & 0xFF;
               int b1 = colorWithAlpha & 0xFF;
               int a2 = colorTransparent >>> 24 & 0xFF;
               int r2 = colorTransparent >> 16 & 0xFF;
               int g2 = colorTransparent >> 8 & 0xFF;
               int b2 = colorTransparent & 0xFF;
               double stepRad = Math.toRadians(5.0);

               for (int i = 0; i < 72; i++) {
                  double rad1 = i * stepRad;
                  double rad2 = (i + 1) * stepRad;
                  float px1 = (float)(Math.cos(rad1) * radius);
                  float pz1 = (float)(Math.sin(rad1) * radius);
                  float px2 = (float)(Math.cos(rad2) * radius);
                  float pz2 = (float)(Math.sin(rad2) * radius);
                  float py1 = entityHeight * finalProgress;
                  float py2 = entityHeight * finalProgress + finalEased;
                  consumer.addVertex(pose.pose(), px1, py1, pz1)
                     .setColor(r1, g1, b1, a1)
                     .setUv(0.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px2, py1, pz2)
                     .setColor(r1, g1, b1, a1)
                     .setUv(1.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px2, py2, pz2)
                     .setColor(r2, g2, b2, a2)
                     .setUv(1.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px1, py2, pz1)
                     .setColor(r2, g2, b2, a2)
                     .setUv(0.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
               }
            }
         );
         collector.submitCustomGeometry(
            poseStack,
            RING_STRIP_TYPE,
            (pose, consumer) -> {
               int a = colorFull >>> 24 & 0xFF;
               int r = colorFull >> 16 & 0xFF;
               int g = colorFull >> 8 & 0xFF;
               int b = colorFull & 0xFF;
               double stepRad = Math.toRadians(5.0);

               for (int i = 0; i < 72; i++) {
                  double rad1 = i * stepRad;
                  double rad2 = (i + 1) * stepRad;
                  float px1 = (float)(Math.cos(rad1) * radius);
                  float pz1 = (float)(Math.sin(rad1) * radius);
                  float px2 = (float)(Math.cos(rad2) * radius);
                  float pz2 = (float)(Math.sin(rad2) * radius);
                  float py = entityHeight * finalProgress;
                  float thickness = 0.015F;
                  consumer.addVertex(pose.pose(), px1, py - thickness / 2.0F, pz1)
                     .setColor(r, g, b, a)
                     .setUv(0.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px2, py - thickness / 2.0F, pz2)
                     .setColor(r, g, b, a)
                     .setUv(1.0F, 1.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px2, py + thickness / 2.0F, pz2)
                     .setColor(r, g, b, a)
                     .setUv(1.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
                  consumer.addVertex(pose.pose(), px1, py + thickness / 2.0F, pz1)
                     .setColor(r, g, b, a)
                     .setUv(0.0F, 0.0F)
                     .setOverlay(OverlayTexture.NO_OVERLAY)
                     .setUv2(240, 240)
                     .setNormal(0.0F, 1.0F, 0.0F);
               }
            }
         );
         poseStack.popPose();
      }
   }

   private void drawRing2_3D(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         LivingEntity target = this.lastTarget;
         Vec3 vec = target != null && target.isAlive() ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
         float entityHeight = target != null ? target.getBbHeight() : this.lastTargetHeight;
         float entityWidth = target != null ? target.getBbWidth() : this.lastTargetWidth;
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         float baseRadius = (float)(entityWidth * 1.5F * (this.ringRadius.get() / 0.5));
         float hurtPC = this.getHurtPC(target);
         float radiusMultiplier = Math.max(0.5F, 0.7F - 0.2F * hurtPC + 0.2F - 0.2F * this.appearValue);
         float currentRadius = baseRadius * radiusMultiplier;
         float speedMult = this.ringSpeed.get().floatValue();
         double time = System.currentTimeMillis() * 0.35 * speedMult;
         int baseCol = this.getESPColor();
         int mainColor = baseCol;
         if (hurtPC > 0.001F) {
            int hurtTint = ColorUtil.rgb(255, 30, 30);
            mainColor = this.overCol(baseCol, hurtTint, hurtPC);
         }

         int outerGlowColor = ColorUtil.multiplyAlpha(mainColor, this.appearValue * 0.03F);
         int innerCoreColor = ColorUtil.multiplyAlpha(mainColor, this.appearValue * 0.7F);
         Quaternionf camRot = mc.gameRenderer.mainCamera().rotation();
         Vector3f right = this.camRight.set(1.0F, 0.0F, 0.0F).rotate(camRot);
         Vector3f up = this.camUp.set(0.0F, 1.0F, 0.0F).rotate(camRot);
         poseStack.pushPose();
         poseStack.translate(vec.x - cam.x, vec.y - cam.y, vec.z - cam.z);
         int fOuterCol = outerGlowColor;
         int fInnerCol = innerCoreColor;
         float fRadius = currentRadius;
         float fHeight = entityHeight;
         double fTime = time;
         collector.submitCustomGeometry(poseStack, GLOWING_TYPE, (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            float py = fHeight / 1.75F + (float)(fHeight / 2.0F * Math.sin(Math.toRadians(fTime / 2.0)));

            for (int i = 0; i < 360; i += 2) {
               if (i / 45 % 2 != 0) {
                  double rad = (i + fTime) * (Math.PI / 180.0);
                  float px = (float)(Math.sin(rad) * fRadius);
                  float pz = (float)(Math.cos(rad) * fRadius);
                  if (!ClientSettings.fpsBoost()) {
                     drawBillboardQuad(matrix, consumer, px, py, pz, 0.4F, right, up, fOuterCol);
                  }

                  drawBillboardQuad(matrix, consumer, px, py, pz, 0.15F, right, up, fInnerCol);
               }
            }
         });
         poseStack.popPose();
      }
   }

   private void drawLightning3D(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         LivingEntity target = this.lastTarget;
         boolean liveTarget = target != null && target.isAlive();
         Vec3 entityPos = liveTarget ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
         float entityHeight = liveTarget ? target.getBbHeight() : this.lastTargetHeight;
         float entityWidth = liveTarget ? target.getBbWidth() : this.lastTargetWidth;
         long now = System.currentTimeMillis();
         float animationSpeed = this.lightningSpeed.get().floatValue();
         int wanted = Math.max(4, this.lightningCount.get().intValue() * 2);
         this.lightningBolts.removeIf(bolt -> (float)(now - bolt.spawn) >= (float)bolt.life / animationSpeed);
         if (liveTarget && this.lightningBolts.size() < wanted && now - this.lastLightningSpawn >= (long)(70.0F / animationSpeed)) {
            this.lightningBolts.add(spawnLightningBolt(entityHeight, entityWidth));
            this.lastLightningSpawn = now;
         }

         if (!this.lightningBolts.isEmpty()) {
            ArrayList<TargetESP.LightningPath> renderPaths = new ArrayList<>();

            for (TargetESP.LightningBolt bolt : this.lightningBolts) {
               float alpha = lightningAlpha(bolt, now, animationSpeed) * this.appearValue;
               if (!(alpha <= 0.01F)) {
                  renderPaths.add(new TargetESP.LightningPath(bolt.points, alpha, false));

                  for (List<Vec3> branch : bolt.branches) {
                     renderPaths.add(new TargetESP.LightningPath(branch, alpha * 0.82F, true));
                  }
               }
            }

            Vec3 camera = mc.gameRenderer.mainCamera().position();
            Vec3 localCamera = camera.subtract(entityPos);
            float hurtPC = this.getHurtPC(target);
            int core = ColorUtil.rgb(255, 255, 255);
            core = this.overCol(core, ColorUtil.rgb(255, 40, 40), hurtPC);
            float width = this.lightningWidth.get().floatValue();
            poseStack.pushPose();
            poseStack.translate(entityPos.x - camera.x, entityPos.y - camera.y, entityPos.z - camera.z);
            this.submitLightningLayer(poseStack, collector, LIGHTNING_GLOW_TYPE, renderPaths, localCamera, 0.045F * width, 0.03F * width, core, 0.13333334F);
            this.submitLightningLayer(poseStack, collector, LIGHTNING_GLOW_TYPE, renderPaths, localCamera, 0.018F * width, 0.012F * width, core, 0.3137255F);
            this.submitLightningLayer(poseStack, collector, RING_STRIP_TYPE, renderPaths, localCamera, 0.006F * width, 0.004F * width, core, 0.88235295F);
            Quaternionf cameraRotation = mc.gameRenderer.mainCamera().rotation();
            Vector3f right = this.camRight.set(1.0F, 0.0F, 0.0F).rotate(cameraRotation);
            Vector3f up = this.camUp.set(0.0F, 1.0F, 0.0F).rotate(cameraRotation);
            this.submitLightningBloom(poseStack, collector, renderPaths, right, up, core, width);
            poseStack.popPose();
         }
      }
   }

   private void submitLightningLayer(
      PoseStack poseStack,
      SubmitNodeCollector collector,
      RenderType renderType,
      List<TargetESP.LightningPath> paths,
      Vec3 localCamera,
      float mainWidth,
      float branchWidth,
      int color,
      float layerAlpha
   ) {
      collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
         Matrix4f matrix = pose.pose();

         for (TargetESP.LightningPath path : paths) {
            int pathColor = ColorUtil.multiplyAlpha(color, path.alpha * layerAlpha);
            appendLightningRibbon(consumer, matrix, path.points, localCamera, path.branch ? branchWidth : mainWidth, pathColor);
         }
      });
   }

   private void submitLightningBloom(
      PoseStack poseStack, SubmitNodeCollector collector, List<TargetESP.LightningPath> paths, Vector3f right, Vector3f up, int color, float widthScale
   ) {
      if (!ClientSettings.fpsBoost()) {
         collector.submitCustomGeometry(poseStack, GHOST_BLOOM_TYPE, (pose, consumer) -> {
            Matrix4f matrix = pose.pose();

            for (TargetESP.LightningPath path : paths) {
               if (!path.branch) {
                  List<Vec3> points = path.points;

                  for (int i = 0; i < points.size(); i += 2) {
                     Vec3 point = points.get(i);
                     float size = 0.1F * widthScale;
                     int bloomColor = ColorUtil.multiplyAlpha(color, path.alpha * 0.23529412F);
                     drawBillboardQuad(matrix, consumer, point.x, point.y, point.z, size, right, up, bloomColor);
                  }
               }
            }
         });
      }
   }

   private static float lightningAlpha(TargetESP.LightningBolt bolt, long now, float speed) {
      float progress = Mth.clamp((float)(now - bolt.spawn) * speed / (float)bolt.life, 0.0F, 1.0F);
      float fade = progress < 0.18F ? progress / 0.18F : 1.0F - (progress - 0.18F) / 0.82F;
      float flicker = 0.78F + 0.22F * (float)Math.sin((float)now * 0.045F + bolt.phase);
      return Mth.clamp(fade, 0.0F, 1.0F) * flicker;
   }

   private static void appendLightningRibbon(VertexConsumer consumer, Matrix4f matrix, List<Vec3> points, Vec3 localCamera, float width, int color) {
      int a = color >>> 24 & 0xFF;
      if (a > 0 && points.size() >= 2) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         float half = width * 0.5F;

         for (int i = 0; i < points.size() - 1; i++) {
            Vec3 p1 = points.get(i);
            Vec3 p2 = points.get(i + 1);
            Vec3 segment = p2.subtract(p1);
            if (!(segment.lengthSqr() < 1.0E-8)) {
               Vec3 middle = p1.add(p2).scale(0.5);
               Vec3 view = localCamera.subtract(middle);
               Vec3 side = segment.cross(view);
               if (!(side.lengthSqr() < 1.0E-8)) {
                  side = side.normalize().scale(half);
                  emitLightningVertex(consumer, matrix, p1.subtract(side), r, g, b, a, 0.0F, 1.0F);
                  emitLightningVertex(consumer, matrix, p1.add(side), r, g, b, a, 1.0F, 1.0F);
                  emitLightningVertex(consumer, matrix, p2.add(side), r, g, b, a, 1.0F, 0.0F);
                  emitLightningVertex(consumer, matrix, p2.subtract(side), r, g, b, a, 0.0F, 0.0F);
               }
            }
         }
      }
   }

   private static void emitLightningVertex(VertexConsumer consumer, Matrix4f matrix, Vec3 p, int r, int g, int b, int a, float u, float v) {
      consumer.addVertex(matrix, (float)p.x, (float)p.y, (float)p.z)
         .setColor(r, g, b, a)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static TargetESP.LightningBolt spawnLightningBolt(float height, float width) {
      ThreadLocalRandom random = ThreadLocalRandom.current();
      float radius = width * 0.5F;
      double startAngle = random.nextDouble() * Math.PI * 2.0;
      double startY = 0.15 + random.nextDouble() * Math.max(0.2, height - 0.4);
      Vec3 start = new Vec3(Math.cos(startAngle) * radius * 0.7, startY, Math.sin(startAngle) * radius * 0.7);
      double theta = random.nextDouble() * Math.PI * 2.0;
      double phi = Math.toRadians((random.nextDouble() - 0.5) * 150.0);
      Vec3 direction = new Vec3(Math.cos(phi) * Math.cos(theta), Math.sin(phi) * 0.8 + 0.25, Math.cos(phi) * Math.sin(theta)).normalize();
      double length = 0.35 + random.nextDouble() * 0.45;
      Vec3 end = start.add(direction.scale(length));
      ArrayList<Vec3> points = displaceLightningPoints(new ArrayList<>(List.of(start, end)), 0.09, 3);
      ArrayList<List<Vec3>> branches = new ArrayList<>();
      int branchCount = 1 + random.nextInt(3);

      for (int i = 0; i < branchCount; i++) {
         int anchorIndex = 1 + random.nextInt(Math.max(1, points.size() - 2));
         Vec3 anchor = points.get(Math.min(anchorIndex, points.size() - 2));
         Vec3 branchDirection = randomLightningPerpendicular(direction);
         if (random.nextBoolean()) {
            branchDirection = branchDirection.scale(-1.0);
         }

         double branchLength = 0.12 + random.nextDouble() * 0.18;
         Vec3 branchEnd = anchor.add(branchDirection.scale(branchLength));
         branches.add(displaceLightningPoints(new ArrayList<>(List.of(anchor, branchEnd)), 0.045, 2));
      }

      return new TargetESP.LightningBolt(points, branches, 140L + random.nextLong(160L), random.nextFloat() * (float) (Math.PI * 2));
   }

   private static ArrayList<Vec3> displaceLightningPoints(ArrayList<Vec3> input, double amount, int passes) {
      ArrayList<Vec3> points = new ArrayList<>(input);
      double currentAmount = amount;

      for (int pass = 0; pass < passes; pass++) {
         ArrayList<Vec3> next = new ArrayList<>(points.size() * 2);

         for (int i = 0; i < points.size() - 1; i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            next.add(a);
            Vec3 direction = b.subtract(a);
            if (direction.lengthSqr() < 1.0E-7) {
               next.add(a.add(b).scale(0.5));
            } else {
               Vec3 perpendicular = randomLightningPerpendicular(direction.normalize());
               double offset = ThreadLocalRandom.current().nextDouble(-currentAmount, currentAmount);
               next.add(a.add(b).scale(0.5).add(perpendicular.scale(offset)));
            }
         }

         next.add(points.get(points.size() - 1));
         points = next;
         currentAmount *= 0.5;
      }

      return points;
   }

   private static Vec3 randomLightningPerpendicular(Vec3 direction) {
      Vec3 arbitrary = Math.abs(direction.y) < 0.9 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
      Vec3 first = direction.cross(arbitrary).normalize();
      Vec3 second = direction.cross(first).normalize();
      double angle = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
      return first.scale(Math.cos(angle)).add(second.scale(Math.sin(angle)));
   }

   private static double findGroundY(Minecraft mc, double x, double y, double z) {
      return findGroundY(mc, null, x, y, z);
   }

   private static double findGroundY(Minecraft mc, LivingEntity target, double x, double y, double z) {
      if (target != null && target.onGround()) {
         return target.getY();
      }

      if (mc.level == null) {
         return y;
      }

      BlockPos pos = BlockPos.containing(x, y - 0.05, z);
      if (!mc.level.getBlockState(pos).isAir()) {
         return pos.getY() + 1.0;
      }

      int minY = mc.level.getMinY();

      for (int i = 1; i <= 6 && pos.getY() > minY; i++) {
         pos = pos.below();
         if (!mc.level.getBlockState(pos).isAir()) {
            return pos.getY() + 1.0;
         }
      }

      return y;
   }

   private void drawFloorGlow(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!ClientSettings.fpsBoost() && !(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         LivingEntity target = this.lastTarget;
         Vec3 vec = target != null && target.isAlive() ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
         float entityWidth = target != null ? target.getBbWidth() : this.lastTargetWidth;
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         int baseCol = this.mode.is("Молнии") ? ColorUtil.rgb(255, 255, 255) : this.getESPColor();
         float hurtPC = this.getHurtPC(target);
         int col = baseCol;
         if (hurtPC > 0.001F) {
            col = this.overCol(baseCol, ColorUtil.rgb(255, 30, 30), hurtPC);
         }

         double groundY = findGroundY(mc, target, vec.x, vec.y, vec.z);
         float heightAboveGround = (float)Math.max(0.0, vec.y - groundY);
         float heightFade = Mth.clamp(1.0F - heightAboveGround * 0.18F, 0.25F, 1.0F);
         long now = System.currentTimeMillis();
         float pulse = 0.5F + 0.5F * (float)Math.sin(now * 0.0035);
         float base = (Math.max(0.75F, entityWidth * 1.1F) + 0.25F) * (1.0F + 0.15F * Math.min(heightAboveGround, 3.0F));
         poseStack.pushPose();
         poseStack.translate(vec.x - cam.x, groundY + 0.015 - cam.y, vec.z - cam.z);
         int fCol = col;
         float fBase = base;
         float fAppear = this.appearValue * heightFade * (this.mode.is("Молнии") ? 0.42F : 1.0F);
         float fPulse = pulse;
         collector.submitCustomGeometry(poseStack, FLOOR_GLOW_TYPE, (pose, consumer) -> {
            Matrix4f m = pose.pose();
            float r = fBase * (0.94F + 0.06F * fPulse);
            emitFloorQuad(m, consumer, 0.0, 0.0, 0.0, r * 1.65F, ColorUtil.multiplyAlpha(fCol, fAppear * 0.18F * (0.75F + 0.25F * fPulse)));
            emitFloorQuad(m, consumer, 0.0, 0.0, 0.0, r * 1.0F, ColorUtil.multiplyAlpha(fCol, fAppear * 0.4F * (0.85F + 0.15F * fPulse)));
            emitFloorQuad(m, consumer, 0.0, 0.0, 0.0, r * 0.5F, ColorUtil.multiplyAlpha(fCol, fAppear * 0.55F));
         });
         poseStack.popPose();
      }
   }

   private void drawSurfaceGlow(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!ClientSettings.fpsBoost() && !(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            LivingEntity target = this.lastTarget;
            Vec3 vec = target != null && target.isAlive() ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
            if (target != null) {
               target.getBbHeight();
            }

            Vec3 cam = mc.gameRenderer.mainCamera().position();
            int baseCol = this.mode.is("Молнии") ? ColorUtil.rgb(255, 255, 255) : this.getESPColor();
            float hurtPC = this.getHurtPC(target);
            int col = baseCol;
            if (hurtPC > 0.001F) {
               col = this.overCol(baseCol, ColorUtil.rgb(255, 30, 30), hurtPC);
            }

            long now = System.currentTimeMillis();
            float pulse = 0.85F + 0.15F * (float)Math.sin(now * 0.0035);
            float radius = this.wallGlowRadius.get().floatValue();
            float strength = this.wallGlowStrength.get().floatValue();
            float intensity = this.appearValue * strength * pulse * (this.mode.is("Молнии") ? 0.18F : 0.55F);
            double groundY = findGroundY(mc, vec.x, vec.y, vec.z);
            Vec3 lightPos = new Vec3(vec.x, groundY + 0.12, vec.z);
            int fCol = col;
            float fIntensity = intensity;
            float fRadius = radius;
            poseStack.pushPose();
            poseStack.translate(-cam.x, -cam.y, -cam.z);
            collector.submitCustomGeometry(
               poseStack,
               WorldGlow.SURFACE_TYPE,
               (pose, consumer) -> WorldGlow.emitSurfaceGlow(pose.pose(), consumer, mc.level, lightPos, fRadius, fCol, fIntensity, 0.3F)
            );
            poseStack.popPose();
         }
      }
   }

   private static void emitFloorQuad(Matrix4f matrix, VertexConsumer consumer, double px, double py, double pz, float radius, int color) {
      int a = color >>> 24 & 0xFF;
      if (a > 0) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         float x0 = (float)(px - radius);
         float z0 = (float)(pz - radius);
         float x1 = (float)(px + radius);
         float z1 = (float)(pz + radius);
         float y = (float)py;
         consumer.addVertex(matrix, x0, y, z0)
            .setColor(r, g, b, a)
            .setUv(0.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x1, y, z0)
            .setColor(r, g, b, a)
            .setUv(1.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x1, y, z1)
            .setColor(r, g, b, a)
            .setUv(1.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
         consumer.addVertex(matrix, x0, y, z1)
            .setColor(r, g, b, a)
            .setUv(0.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
      }
   }

   private int getGhostColor(int ghostIndex, float trailProgress, float hurtPC) {
      int base;
      if (this.theme.get()) {
         int accent = Theme.ACCENT;
         if ((accent >>> 24 & 0xFF) == 0) {
            accent = ColorUtil.withAlpha(accent, 255);
         }

         base = accent;
      } else {
         long now = System.currentTimeMillis();
         float wave = (float)(Math.sin(now * 0.003 + ghostIndex * 1.5 + trailProgress * Math.PI) * 0.5 + 0.5);
         base = ColorUtil.lerp(this.color1.get(), this.color2.get(), wave);
      }

      if (hurtPC > 0.001F) {
         int redCol = ColorUtil.rgb(255, 30, 30);
         base = this.overCol(base, redCol, hurtPC);
      }

      return base;
   }

   private void drawGhosts3D(PoseStack poseStack, SubmitNodeCollector collector, float tickDelta) {
      if (!(this.appearValue <= 0.001F) && this.lastTargetPos != null) {
         Minecraft mc = Minecraft.getInstance();
         LivingEntity target = this.lastTarget;
         Vec3 vec = target != null && target.isAlive() ? this.getInterpolatedPos(target, tickDelta) : this.lastTargetPos;
         float height = target != null ? target.getBbHeight() : this.lastTargetHeight;
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         double bx = vec.x;
         double by = vec.y;
         double bz = vec.z;
         float speedMultiplier = this.ghostSpeed.get().floatValue();
         double t = System.currentTimeMillis() / 384.61539872299335 * 1.2F * speedMultiplier;
         double tv = System.currentTimeMillis() / 666.6666666666666 * 1.2F * speedMultiplier;
         float hurtPC = this.getHurtPC(target);
         float fixedSize = 1.6F * (this.ghostSize.get().floatValue() / 0.18F);
         float radius = this.ghostRadius.get().floatValue();
         int ghostNum = Math.max(1, (int)Math.round(this.ghostCount.get()));
         int trailPoints = Math.max(12, (int)Math.round(this.ghostLife.get() / 10.0));
         Quaternionf camRot = mc.gameRenderer.mainCamera().rotation();
         Vector3f right = this.camRight.set(1.0F, 0.0F, 0.0F).rotate(camRot);
         Vector3f up = this.camUp.set(0.0F, 1.0F, 0.0F).rotate(camRot);
         if (this.floorGlow.get()) {
            poseStack.pushPose();
            poseStack.translate(-cam.x, -cam.y, -cam.z);
            collector.submitCustomGeometry(poseStack, FLOOR_GLOW_TYPE, (pose, consumer) -> {
               Matrix4f matrix = pose.pose();
               float currentRadius = radius;

               for (int k = 0; k < ghostNum; k++) {
                  double tHead = t;
                  double tvHead = tv;
                  double cycHead = (Math.sin(tvHead) + 1.0) * 0.5;
                  double angleHead = Math.toRadians(k * (360.0 / ghostNum) + tHead * 55.0 % 360.0);
                  double offXHead = Math.cos(angleHead) * currentRadius;
                  double offZHead = Math.sin(angleHead) * currentRadius;
                  double offYHead = k % 2 == 0 ? 0.1 + (height - 0.1) * cycHead : height - (height - 0.1) * cycHead;
                  double gx = bx + offXHead;
                  double gy = by + offYHead;
                  double gz = bz + offZHead;
                  double gGroundY = findGroundY(mc, gx, gy, gz) + 0.015;
                  float ghostH = (float)Math.max(0.0, gy - gGroundY);
                  int headCol = this.getGhostColor(k, 0.0F, hurtPC);
                  float gRadius = (this.ghostSize.get().floatValue() * 2.4F + 0.35F) * (0.85F + 0.3F * Math.min(ghostH, 2.5F));
                  float gIntensity = (1.25F - 0.25F * Math.min(ghostH, 2.5F)) * this.appearValue;
                  emitFloorQuad(matrix, consumer, gx, gGroundY, gz, gRadius * 1.55F, ColorUtil.multiplyAlpha(headCol, gIntensity * 0.2F));
                  emitFloorQuad(matrix, consumer, gx, gGroundY, gz, gRadius * 0.9F, ColorUtil.multiplyAlpha(headCol, gIntensity * 0.42F));
                  emitFloorQuad(matrix, consumer, gx, gGroundY, gz, gRadius * 0.4F, ColorUtil.multiplyAlpha(headCol, gIntensity * 0.6F));
                  int wakeSteps = Math.min(8, trailPoints / 3);

                  for (int w = 1; w <= wakeSteps; w++) {
                     int j = w * 3;
                     if (j >= trailPoints) {
                        break;
                     }

                     float kf = (float)j / trailPoints;
                     double tj = t - j * 0.024;
                     double tvj = tv - j * 0.024;
                     double cycj = (Math.sin(tvj) + 1.0) * 0.5;
                     double anglej = Math.toRadians(k * (360.0 / ghostNum) + tj * 55.0 % 360.0);
                     double offXj = Math.cos(anglej) * currentRadius;
                     double offZj = Math.sin(anglej) * currentRadius;
                     double offYj = k % 2 == 0 ? 0.1 + (height - 0.1) * cycj : height - (height - 0.1) * cycj;
                     double wjx = bx + offXj;
                     double wjy = by + offYj;
                     double wjz = bz + offZj;
                     double wGroundY = findGroundY(mc, wjx, wjy, wjz) + 0.015;
                     float wakeFade = (float)Math.pow(Math.max(0.0F, 1.0F - (float)w / (wakeSteps + 1)), 1.35);
                     int wakeCol = this.getGhostColor(k, kf, hurtPC);
                     float wakeRad = gRadius * (0.85F - 0.3F * kf);
                     emitFloorQuad(matrix, consumer, wjx, wGroundY, wjz, wakeRad, ColorUtil.multiplyAlpha(wakeCol, gIntensity * 0.28F * wakeFade));
                  }

                  currentRadius *= -1.0F;
               }
            });
            poseStack.popPose();
         }

         poseStack.pushPose();
         poseStack.translate(bx - cam.x, by - cam.y, bz - cam.z);
         collector.submitCustomGeometry(poseStack, GHOST_BLOOM_TYPE, (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            float currentRadius = radius;

            for (int k = 0; k < ghostNum; k++) {
               for (int j = 0; j < trailPoints; j++) {
                  float kf = (float)j / trailPoints;
                  float sizeFactor = (float)Math.pow(Math.max(0.0F, 1.0F - kf * 0.88F), 1.35);
                  double tj = t - j * 0.024;
                  double tvj = tv - j * 0.024;
                  double cyc = (Math.sin(tvj) + 1.0) * 0.5;
                  double baseAngle = Math.toRadians(k * (360.0 / ghostNum) + tj * 55.0 % 360.0);
                  double offX = Math.cos(baseAngle) * currentRadius;
                  double offZ = Math.sin(baseAngle) * currentRadius;
                  double offY = k % 2 == 0 ? 0.1 + (height - 0.1) * cyc : height - (height - 0.1) * cyc;
                  double worldX = bx + offX;
                  double worldY = by + offY;
                  double worldZ = bz + offZ;
                  double dx = worldX - cam.x;
                  double dy = worldY - cam.y;
                  double dz = worldZ - cam.z;
                  double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  float distScale = (float)Math.max(0.1, dist * 0.007);
                  float sz = fixedSize * sizeFactor * distScale;
                  float alpha = this.appearValue * 0.75F * (float)Math.pow(Math.max(0.0F, 1.0F - kf), 0.75);
                  int color = ColorUtil.multiplyAlpha(this.getGhostColor(k, kf, hurtPC), alpha);
                  if (j == 0) {
                     int coreCol = ColorUtil.lerp(color, -1, 0.4F);
                     drawBillboardQuad(matrix, consumer, offX, offY, offZ, sz * 0.55F, right, up, coreCol);
                  }

                  drawBillboardQuad(matrix, consumer, offX, offY, offZ, sz, right, up, color);
                  int glowColor = ColorUtil.multiplyAlpha(color, 0.45F);
                  drawBillboardQuad(matrix, consumer, offX, offY, offZ, sz * 1.7F, right, up, glowColor);
               }

               currentRadius *= -1.0F;
            }
         });
         poseStack.popPose();
      }
   }

   private static void drawBillboardQuad(
      Matrix4f matrix, VertexConsumer consumer, double px, double py, double pz, float scale, Vector3f right, Vector3f up, int color
   ) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      float rx = right.x * scale;
      float ry = right.y * scale;
      float rz = right.z * scale;
      float ux = up.x * scale;
      float uy = up.y * scale;
      float uz = up.z * scale;
      float x0 = (float)(px - rx + ux);
      float y0 = (float)(py - ry + uy);
      float z0 = (float)(pz - rz + uz);
      float x1 = (float)(px + rx + ux);
      float y1 = (float)(py + ry + uy);
      float z1 = (float)(pz + rz + uz);
      float x2 = (float)(px + rx - ux);
      float y2 = (float)(py + ry - uy);
      float z2 = (float)(pz + rz - uz);
      float x3 = (float)(px - rx - ux);
      float y3 = (float)(py - ry - uy);
      float z3 = (float)(pz - rz - uz);
      consumer.addVertex(matrix, x0, y0, z0)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, x1, y1, z1)
         .setColor(r, g, b, a)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, x2, y2, z2)
         .setColor(r, g, b, a)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, x3, y3, z3)
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private void renderCrystals3D(PoseStack poseStack, SubmitNodeCollector collector, LivingEntity target, float tickDelta) {
      if (this.lastTargetPos != null && !(this.crystalAnimation <= 0.01F)) {
         Minecraft mc = Minecraft.getInstance();
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         int baseColor = this.getESPColor();
         int solidColor = ColorUtil.multiplyAlpha(baseColor, this.crystalAnimation);
         int glowColor = ColorUtil.multiplyAlpha(baseColor, this.crystalAnimation * 0.35F);
         float hurtPC = this.getHurtPC(target);
         if (hurtPC > 0.0F) {
            int hurtTint = ColorUtil.multiplyAlpha(ColorUtil.rgb(255, 60, 60), this.crystalAnimation);
            solidColor = this.overCol(solidColor, hurtTint, hurtPC);
            glowColor = this.overCol(glowColor, ColorUtil.multiplyAlpha(hurtTint, 0.4F), hurtPC);
         }

         float entityWidth = target != null ? target.getBbWidth() : this.lastTargetWidth;
         float entityHeight = target != null ? target.getBbHeight() : this.lastTargetHeight;
         float width = entityWidth * 1.5F;
         Vec3 renderPos;
         if (target != null && target.isAlive()) {
            renderPos = this.getInterpolatedPos(target, tickDelta);
         } else {
            renderPos = this.lastTargetPos;
         }

         float orbitScale = 1.2F - 0.5F * this.crystalAnimation;
         Quaternionf camRot = mc.gameRenderer.mainCamera().rotation();
         Vector3f right = this.camRight.set(1.0F, 0.0F, 0.0F).rotate(camRot);
         Vector3f up = this.camUp.set(0.0F, 1.0F, 0.0F).rotate(camRot);
         poseStack.pushPose();
         poseStack.translate(renderPos.x - cam.x, renderPos.y - cam.y, renderPos.z - cam.z);
         float anim = this.crystalAnimation;
         float rot = this.crystalRotationAngle;
         float orbit = orbitScale;
         float eH = entityHeight;
         float eW = width;
         int cColor = solidColor;
         int gColor = glowColor;
         collector.submitCustomGeometry(poseStack, CRYSTAL_TYPE, (pose, consumer) -> {
            Matrix4f parent = pose.pose();

            for (int i = 0; i < 360; i += 20) {
               float angleRad = (float)Math.toRadians(i + rot);
               float sin = (float)(Math.sin(angleRad) * eW * orbit);
               float cos = (float)(Math.cos(angleRad) * eW * orbit);
               float crystalSize = 0.1F;
               float yOffset = 0.1F + eH * Math.abs(Mth.sin(i));
               float offsetX = sin;
               float offsetY = yOffset;
               float offsetZ = cos;
               float targetCenterY = eH / 2.0F;
               float dirX = -offsetX;
               float dirY = targetCenterY - offsetY;
               float dirZ = -offsetZ;
               float length = (float)Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
               if (!(length < 0.001F)) {
                  dirX /= length;
                  dirY /= length;
                  dirZ /= length;
                  this.crystalLocal.identity().translation(offsetX, offsetY, offsetZ);
                  this.crystalInitial.set(0.0F, 1.0F, 0.0F);
                  this.crystalDir.set(dirX, dirY, dirZ);
                  this.crystalInitial.cross(this.crystalDir, this.crystalAxis);
                  float axisLen = this.crystalAxis.length();
                  if (axisLen >= 0.001F) {
                     this.crystalAxis.div(axisLen);
                     float dot = Mth.clamp(this.crystalInitial.dot(this.crystalDir), -1.0F, 1.0F);
                     float angle = (float)Math.acos(dot);
                     this.crystalLocal.rotate(this.crystalRotQuat.setAngleAxis(angle, this.crystalAxis.x, this.crystalAxis.y, this.crystalAxis.z));
                  }

                  this.crystalTransform.set(parent).mul(this.crystalLocal);
                  this.renderCrystalShape(consumer, this.crystalTransform, crystalSize, cColor);
               }
            }
         });
         collector.submitCustomGeometry(poseStack, GHOST_BLOOM_TYPE, (pose, consumer) -> {
            for (int i = 0; i < 360; i += 20) {
               float angleRad = (float)Math.toRadians(i + rot);
               float sin = (float)(Math.sin(angleRad) * eW * orbit);
               float cos = (float)(Math.cos(angleRad) * eW * orbit);
               float yOffset = 0.1F + eH * Math.abs(Mth.sin(i));
               int outerHalo = ColorUtil.multiplyAlpha(gColor, 0.35F * anim);
               drawBillboardQuad(pose.pose(), consumer, sin, yOffset, cos, 0.36F, right, up, outerHalo);
               int midBloom = ColorUtil.multiplyAlpha(gColor, 0.7F * anim);
               drawBillboardQuad(pose.pose(), consumer, sin, yOffset, cos, 0.22F, right, up, midBloom);
               drawBillboardQuad(pose.pose(), consumer, sin, yOffset, cos, 0.12F, right, up, gColor);
            }
         });
         poseStack.popPose();
      }
   }

   private void renderCrystalShape(VertexConsumer consumer, Matrix4f matrix, float size, int color) {
      int a = color >>> 24 & 0xFF;
      if (a > 0) {
         int tipColor = ColorUtil.lerp(color, -1, 0.15F);
         int baseColor = color;
         int r = baseColor >> 16 & 0xFF;
         int g = baseColor >> 8 & 0xFF;
         int b = baseColor & 0xFF;
         int side1 = baseColor;
         int side2 = ColorUtil.rgba((int)(r * 0.94F), (int)(g * 0.94F), (int)(b * 0.94F), a);
         int side3 = ColorUtil.rgba((int)(r * 0.88F), (int)(g * 0.88F), (int)(b * 0.88F), a);
         int side4 = ColorUtil.rgba((int)(r * 0.96F), (int)(g * 0.96F), (int)(b * 0.96F), a);
         float w = 0.065F;
         float h = 0.22F;
         emitTriShaded(consumer, matrix, 0.0F, h, 0.0F, tipColor, w, 0.0F, 0.0F, side1, 0.0F, 0.0F, w, side1);
         emitTriShaded(consumer, matrix, 0.0F, h, 0.0F, tipColor, 0.0F, 0.0F, w, side2, -w, 0.0F, 0.0F, side2);
         emitTriShaded(consumer, matrix, 0.0F, h, 0.0F, tipColor, -w, 0.0F, 0.0F, side3, 0.0F, 0.0F, -w, side3);
         emitTriShaded(consumer, matrix, 0.0F, h, 0.0F, tipColor, 0.0F, 0.0F, -w, side4, w, 0.0F, 0.0F, side4);
         emitTriShaded(consumer, matrix, 0.0F, -h, 0.0F, tipColor, w, 0.0F, 0.0F, side1, 0.0F, 0.0F, w, side1);
         emitTriShaded(consumer, matrix, 0.0F, -h, 0.0F, tipColor, 0.0F, 0.0F, w, side2, -w, 0.0F, 0.0F, side2);
         emitTriShaded(consumer, matrix, 0.0F, -h, 0.0F, tipColor, -w, 0.0F, 0.0F, side3, 0.0F, 0.0F, -w, side3);
         emitTriShaded(consumer, matrix, 0.0F, -h, 0.0F, tipColor, 0.0F, 0.0F, -w, side4, w, 0.0F, 0.0F, side4);
      }
   }

   private static void emitTriShaded(
      VertexConsumer consumer,
      Matrix4f matrix,
      float x1,
      float y1,
      float z1,
      int c1,
      float x2,
      float y2,
      float z2,
      int c2,
      float x3,
      float y3,
      float z3,
      int c3
   ) {
      int a1 = c1 >>> 24 & 0xFF;
      int r1 = c1 >> 16 & 0xFF;
      int g1 = c1 >> 8 & 0xFF;
      int b1 = c1 & 0xFF;
      int a2 = c2 >>> 24 & 0xFF;
      int r2 = c2 >> 16 & 0xFF;
      int g2 = c2 >> 8 & 0xFF;
      int b2 = c2 & 0xFF;
      int a3 = c3 >>> 24 & 0xFF;
      int r3 = c3 >> 16 & 0xFF;
      int g3 = c3 >> 8 & 0xFF;
      int b3 = c3 & 0xFF;
      consumer.addVertex(matrix, x1, y1, z1)
         .setColor(r1, g1, b1, a1)
         .setUv(0.5F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, x2, y2, z2)
         .setColor(r2, g2, b2, a2)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, x3, y3, z3)
         .setColor(r3, g3, b3, a3)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static final class LightningBolt {
      private final List<Vec3> points;
      private final List<List<Vec3>> branches;
      private final long spawn;
      private final long life;
      private final float phase;

      private LightningBolt(List<Vec3> points, List<List<Vec3>> branches, long life, float phase) {
         this.points = points;
         this.branches = branches;
         this.spawn = System.currentTimeMillis();
         this.life = life;
         this.phase = phase;
      }
   }

   private record LightningPath(List<Vec3> points, float alpha, boolean branch) {
      private LightningPath {
      }
   }
}
