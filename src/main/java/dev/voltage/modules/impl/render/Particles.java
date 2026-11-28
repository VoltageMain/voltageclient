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
import dev.voltage.utils.player.MoveUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class Particles extends Module {
   public static Particles INSTANCE;
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   public static final RenderPipeline PARTICLE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/particles"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier TEX_STAR = Identifier.fromNamespaceAndPath("voltage", "textures/particles/star.png");
   private static final Identifier TEX_DOLLAR = Identifier.fromNamespaceAndPath("voltage", "textures/particles/dollar.png");
   private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("voltage", "textures/particles/snow.png");
   private static final Identifier TEX_HEART = Identifier.fromNamespaceAndPath("voltage", "textures/particles/heart.png");
   private static final Identifier TEX_CROWN = Identifier.fromNamespaceAndPath("voltage", "textures/particles/crown.png");
   private static final Identifier TEX_LIGHTNING = Identifier.fromNamespaceAndPath("voltage", "textures/particles/lightning.png");
   private static final RenderType TYPE_GLOW = WorldGlow.type("particles_glow");
   private static final RenderType TYPE_STAR = createType("particles_star", TEX_STAR);
   private static final RenderType TYPE_DOLLAR = createType("particles_dollar", TEX_DOLLAR);
   private static final RenderType TYPE_SNOW = createType("particles_snow", TEX_SNOW);
   private static final RenderType TYPE_HEART = createType("particles_heart", TEX_HEART);
   private static final RenderType TYPE_CROWN = createType("particles_crown", TEX_CROWN);
   private static final RenderType TYPE_LIGHTNING = createType("particles_lightning", TEX_LIGHTNING);
   private static final RenderType TYPE_GLOW_ALT = WorldGlow.type("particles_glow_alt");
   private static final RandomSource RANDOM = RandomSource.create();
   private static final int[] RANDOM_PALETTE = new int[]{
      ColorUtil.rgb(20, 115, 255),
      ColorUtil.rgb(35, 230, 70),
      ColorUtil.rgb(255, 200, 0),
      ColorUtil.rgb(255, 120, 20),
      ColorUtil.rgb(255, 45, 45),
      ColorUtil.rgb(255, 35, 150),
      ColorUtil.rgb(160, 60, 255)
   };
   private static final long PARTICLE_INTERVAL = 100L;
   private static final int DEFAULT_LIFETIME_MS = 950;
   private static final int TOTEM_LIFETIME_MS = 3000;
   private static final byte TOTEM_STATUS = 35;
   private static final int MAX_RENDER = 220;
   private static final float MAX_DIST = 64.0F;
   private final SliderSetting countPerTrigger = this.setting(new SliderSetting("Кол-во за триггер", "Основное", 3.0, 1.0, 10.0, 1.0));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 0.5, 0.3, 0.7, 0.1));
   private final BooleanSetting onTotem = this.setting(new BooleanSetting("При тотеме", "Основное", true));
   private final SliderSetting totemCount = this.setting(
      new SliderSetting("Кол-во при тотеме", "Основное", 35.0, 1.0, 60.0, 1.0).visibleWhen(this.onTotem::get)
   );
   private final SliderSetting totemSize = this.setting(new SliderSetting("Размер при тотеме", "Основное", 0.3, 0.1, 0.9, 0.1).visibleWhen(this.onTotem::get));
   private final ModeSetting texture = this.setting(
      new ModeSetting("Текстура", "Основное", "Глоу", "Глоу", "Звезда", "Доллар", "Снежинка", "Сердце", "Корона", "Молния")
   );
   private final ModeSetting colorMode = this.setting(new ModeSetting("Цвет", "Основное", "Клиент", "Клиент", "Свой", "Гирлянда", "Рандомный"));
   private final ColorSetting customColor = this.setting(
      new ColorSetting("Свой цвет", "Основное", ColorUtil.rgb(255, 255, 150)).visibleWhen(() -> this.colorMode.is("Свой"))
   );
   private final BooleanSetting surfaceGlow = this.setting(new BooleanSetting("Отсвет на стены и пол", "Основное", true));
   private final BooleanSetting onAttack = this.setting(new BooleanSetting("При ударе", "Триггеры", true));
   private final BooleanSetting onMove = this.setting(new BooleanSetting("При движении", "Триггеры", true));
   private final BooleanSetting onDrop = this.setting(new BooleanSetting("При выбросе", "Триггеры", true));
   private final BooleanSetting onJump = this.setting(new BooleanSetting("При прыжке", "Триггеры", true));
   private final BooleanSetting onUse = this.setting(new BooleanSetting("При использовании", "Триггеры", true));
   private final BooleanSetting onBreak = this.setting(new BooleanSetting("При ломке блока", "Триггеры", true));
   private final List<Particles.Particle> particles = new ArrayList<>();
   private final Object particleLock = new Object();
   private long lastMoveParticleTime = 0L;
   private long lastUseParticleTime = 0L;
   private long lastAttackTime = 0L;
   private long lastDropTime = 0L;
   private boolean wasOnGround = true;

   private static RenderType createType(String name, Identifier texture) {
      return RenderType.create(
         name, RenderSetup.builder(PARTICLE_PIPELINE).withTexture("Sampler0", texture).withTexture("Sampler2", texture).sortOnUpload().createRenderSetup()
      );
   }

   public Particles() {
      super("Particles", "Кастомные партиклы при тотеме, ударе, прыжке и других действиях.", Category.VISUALS, "Эффекты");
   }

   public static Particles get() {
      return INSTANCE;
   }

   public void spawnAroundRing(Vec3 center, float radius, int count) {
      if (center != null && count > 0) {
         long now = System.currentTimeMillis();
         synchronized (this.particleLock) {
            for (int i = 0; i < count && this.particles.size() < 220; i++) {
               double angle = RANDOM.nextDouble() * Math.PI * 2.0;
               float ringRadius = radius * (0.92F + RANDOM.nextFloat() * 0.16F);
               float outward = 0.015F + RANDOM.nextFloat() * 0.035F;
               this.particles
                  .add(
                     new Particles.Particle(
                        (float)(center.x + Math.cos(angle) * ringRadius),
                        (float)(center.y + (RANDOM.nextFloat() - 0.5F) * 0.14F),
                        (float)(center.z + Math.sin(angle) * ringRadius),
                        (float)Math.cos(angle) * outward,
                        (RANDOM.nextBoolean() ? 1.0F : -1.0F) * (0.035F + RANDOM.nextFloat() * 0.045F),
                        (float)Math.sin(angle) * outward,
                        now,
                        950,
                        false,
                        this.size.get().floatValue(),
                        false,
                        this.pickColor(false)
                     )
                  );
            }
         }
      }
   }

   public void tickExternal() {
      long now = System.currentTimeMillis();
      synchronized (this.particleLock) {
         this.particles.removeIf(p -> now - p.spawnTime >= p.lifetimeMs);

         for (Particles.Particle particle : this.particles) {
            particle.tick();
         }
      }
   }

   public void renderExternal(PoseStack poseStack, SubmitNodeCollector collector) {
      this.onWorldRender(poseStack, collector);
   }

   @Override
   protected void onEnable() {
      synchronized (this.particleLock) {
         this.particles.clear();
      }

      this.resetStates();
      Minecraft mc = Minecraft.getInstance();
      this.wasOnGround = mc.player == null || mc.player.onGround();
   }

   @Override
   protected void onDisable() {
      synchronized (this.particleLock) {
         this.particles.clear();
      }
   }

   private void resetStates() {
      this.lastMoveParticleTime = 0L;
      this.lastUseParticleTime = 0L;
      this.lastAttackTime = 0L;
      this.lastDropTime = 0L;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         long now = System.currentTimeMillis();
         synchronized (this.particleLock) {
            this.particles.removeIf(p -> now - p.spawnTime >= p.lifetimeMs);
         }

         boolean onGround = mc.player.onGround();
         if (this.onJump.get() && this.wasOnGround && !onGround) {
            this.spawnAroundPos(new Vec3(mc.player.getX(), mc.player.getY() + 0.1, mc.player.getZ()), (int)(this.countPerTrigger.get() * 1.75), false, false);
         }

         this.wasOnGround = onGround;
         if (this.onMove.get()) {
            if (MoveUtils.isMoving()) {
               if (now - this.lastMoveParticleTime >= 100L) {
                  this.spawnAroundPos(new Vec3(mc.player.getX(), mc.player.getY(), mc.player.getZ()), (int)(this.countPerTrigger.get() * 0.75), false, false);
                  this.lastMoveParticleTime = now;
               }
            } else {
               this.lastMoveParticleTime = 0L;
            }
         }

         if (this.onUse.get()) {
            if (mc.player.isUsingItem()) {
               if (now - this.lastUseParticleTime >= 100L) {
                  this.spawnAroundPos(new Vec3(mc.player.getX(), mc.player.getY(), mc.player.getZ()), (int)(this.countPerTrigger.get() * 0.75), false, false);
                  this.lastUseParticleTime = now;
               }
            } else {
               this.lastUseParticleTime = 0L;
            }
         }

         if (this.onBreak.get() && mc.hitResult instanceof BlockHitResult hit && mc.options.keyAttack.isDown()) {
            this.spawnAroundPos(hit.getLocation(), (int)(this.countPerTrigger.get() * 0.2), false, true);
         }

         synchronized (this.particleLock) {
            for (Particles.Particle particle : this.particles) {
               particle.tick();
            }
         }
      }
   }

   @Override
   public void onAttack(Entity target) {
      if (this.onAttack.get() && target != null) {
         long now = System.currentTimeMillis();
         if (now - this.lastAttackTime > 200L) {
            this.lastAttackTime = now;
            this.spawnAroundEntity(target, (int)(this.countPerTrigger.get() * 1.75));
         }
      }
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (this.onDrop.get()
            && packet instanceof ServerboundPlayerActionPacket action
            && (action.getAction() == Action.DROP_ITEM || action.getAction() == Action.DROP_ALL_ITEMS)) {
            long now = System.currentTimeMillis();
            if (now - this.lastDropTime > 300L) {
               this.lastDropTime = now;
               this.spawnAroundPos(mc.player.getEyePosition(), (int)(this.countPerTrigger.get() * 1.75), false, false);
            }
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         if (packet instanceof ClientboundEntityEventPacket entityEvent) {
            mc.execute(
               () -> {
                  if (mc.level != null && this.onTotem.get()) {
                     if (entityEvent.getEventId() == 35) {
                        Entity entity = entityEvent.getEntity(mc.level);
                        if (entity != null) {
                           this.spawnAroundPos(
                              new Vec3(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ()), this.totemCount.get().intValue(), true, false
                           );
                        }
                     }
                  }
               }
            );
         }

         if (packet instanceof ClientboundLevelParticlesPacket particlesPacket && this.onAttack.get()) {
            ParticleType<?> type = particlesPacket.getParticle().getType();
            if (type == ParticleTypes.DAMAGE_INDICATOR || type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT) {
               ci.cancel();
            }
         }
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      List<Particles.Particle> snapshot;
      synchronized (this.particleLock) {
         if (this.particles.isEmpty()) {
            return;
         }

         snapshot = new ArrayList<>(this.particles);
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 cameraPos = camera.position();
         float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         float yaw = camera.yRot();
         float pitch = camera.xRot();
         RenderType renderType = this.resolveRenderType();
         float maxDistSq = 4096.0F;
         int rendered = 0;

         for (Particles.Particle p : snapshot) {
            float x = p.prevPosX + (p.posX - p.prevPosX) * tickDelta;
            float y = p.prevPosY + (p.posY - p.prevPosY) * tickDelta;
            float z = p.prevPosZ + (p.posZ - p.prevPosZ) * tickDelta;
            if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z) && (p.allowInBlock || mc.level.getBlockState(BlockPos.containing(x, y, z)).isAir())
               )
             {
               double dx = x - cameraPos.x;
               double dy = y - cameraPos.y;
               double dz = z - cameraPos.z;
               if (!(dx * dx + dy * dy + dz * dz > maxDistSq)) {
                  float lifetime = (float)(System.currentTimeMillis() - p.spawnTime) / 1000.0F;
                  float rotation = lifetime * p.rotationSpeed;
                  float age = Math.min((float)(System.currentTimeMillis() - p.spawnTime) / p.lifetimeMs, 1.0F);
                  float alpha = age < 0.3F ? age / 0.3F : (age > 0.7F ? 1.0F - (age - 0.7F) / 0.3F : 1.0F);
                  int finalColor = this.resolveParticleColor(p, alpha);
                  float half = p.size * 0.55F;
                  poseStack.pushPose();
                  poseStack.translate(dx, dy, dz);
                  poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                  poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                  poseStack.mulPose(Axis.ZP.rotationDegrees(rotation));
                  collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> emitQuad(pose.pose(), consumer, half, finalColor));
                  poseStack.popPose();
                  if (++rendered >= 220) {
                     break;
                  }
               }
            }
         }

         if (this.surfaceGlow.get() && !ClientSettings.fpsBoost() && mc.level != null) {
            poseStack.pushPose();
            poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            collector.submitCustomGeometry(poseStack, WorldGlow.SURFACE_TYPE, (pose, consumer) -> {
               int lightCount = 0;

               for (Particles.Particle px : snapshot) {
                  float xx = px.prevPosX + (px.posX - px.prevPosX) * tickDelta;
                  float yx = px.prevPosY + (px.posY - px.prevPosY) * tickDelta;
                  float zx = px.prevPosZ + (px.posZ - px.prevPosZ) * tickDelta;
                  float agex = Math.min((float)(System.currentTimeMillis() - px.spawnTime) / px.lifetimeMs, 1.0F);
                  float alphax = agex < 0.3F ? agex / 0.3F : (agex > 0.7F ? 1.0F - (agex - 0.7F) / 0.3F : 1.0F);
                  int color = this.resolveParticleColor(px, alphax);
                  WorldGlow.emitSurfaceGlow(pose.pose(), consumer, mc.level, new Vec3(xx, yx, zx), px.size * 2.2F, color, alphax * 0.75F);
                  if (++lightCount >= 30) {
                     break;
                  }
               }
            });
            poseStack.popPose();
         }
      }
   }

   private int resolveParticleColor(Particles.Particle p, float alpha) {
      int base;
      if (!p.totemColors && !this.colorMode.is("Клиент") && !this.colorMode.is("Гирлянда") && !this.colorMode.is("Рандомный")) {
         base = this.customColor.get();
      } else {
         base = p.color;
      }

      int r = base >> 16 & 0xFF;
      int g = base >> 8 & 0xFF;
      int b = base & 0xFF;
      float a = ColorUtil.clamp01(alpha);
      return ColorUtil.rgba(Math.round(r * a), Math.round(g * a), Math.round(b * a), 255);
   }

   private RenderType resolveRenderType() {
      return switch (this.texture.get()) {
         case "Звезда" -> TYPE_STAR;
         case "Доллар" -> TYPE_DOLLAR;
         case "Снежинка" -> TYPE_SNOW;
         case "Сердце" -> TYPE_HEART;
         case "Корона" -> TYPE_CROWN;
         case "Молния" -> TYPE_LIGHTNING;
         case "Глоу" -> TYPE_GLOW;
         default -> TYPE_GLOW_ALT;
      };
   }

   private void spawnAroundEntity(Entity entity, int count) {
      this.spawnAroundPos(new Vec3(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ()), count, false, false);
   }

   private void spawnAroundPos(Vec3 center, int count, boolean totemColors, boolean allowInBlock) {
      if (count > 0) {
         float particleSize = totemColors ? this.totemSize.get().floatValue() : this.size.get().floatValue();
         int lifeMs = totemColors ? 3000 : 950;
         synchronized (this.particleLock) {
            for (int i = 0; i < count; i++) {
               double offsetX = RANDOM.nextGaussian() * 0.1;
               double offsetY = RANDOM.nextGaussian() * 0.1;
               double offsetZ = RANDOM.nextGaussian() * 0.1;
               float x = (float)(center.x + offsetX);
               float y = (float)(center.y + 0.2F + offsetY);
               float z = (float)(center.z + offsetZ);
               float motionX = RANDOM.nextFloat() * 0.3F - 0.15F;
               float motionY = RANDOM.nextFloat() * 0.2F;
               float motionZ = RANDOM.nextFloat() * 0.3F - 0.15F;
               this.particles
                  .add(
                     new Particles.Particle(
                        x,
                        y,
                        z,
                        motionX,
                        motionY,
                        motionZ,
                        System.currentTimeMillis(),
                        lifeMs,
                        totemColors,
                        particleSize,
                        allowInBlock,
                        this.pickColor(totemColors)
                     )
                  );
            }
         }
      }
   }

   private int pickColor(boolean totemColors) {
      if (totemColors) {
         return RANDOM.nextBoolean() ? ColorUtil.rgb(90, 255, 90) : ColorUtil.rgb(255, 255, 90);
      }

      if (this.colorMode.is("Гирлянда")) {
         int choice = RANDOM.nextInt(3);
         if (choice == 0) {
            return ColorUtil.rgb(255, 30, 30);
         } else {
            return choice == 1 ? ColorUtil.rgb(30, 255, 30) : ColorUtil.rgb(30, 120, 255);
         }
      } else if (this.colorMode.is("Рандомный")) {
         return RANDOM_PALETTE[RANDOM.nextInt(RANDOM_PALETTE.length)];
      } else {
         return this.colorMode.is("Свой") ? this.customColor.get() : Theme.ACCENT;
      }
   }

   private static void emitQuad(Matrix4f matrix, VertexConsumer consumer, float half, int color) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      vertex(matrix, consumer, -half, half, 0.0F, 0.0F, r, g, b, a);
      vertex(matrix, consumer, half, half, 1.0F, 0.0F, r, g, b, a);
      vertex(matrix, consumer, half, -half, 1.0F, 1.0F, r, g, b, a);
      vertex(matrix, consumer, -half, -half, 0.0F, 1.0F, r, g, b, a);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer consumer, float x, float y, float u, float v, int r, int g, int b, int a) {
      consumer.addVertex(matrix, x, y, 0.0F)
         .setColor(r, g, b, a)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static final class Particle {
      private float posX;
      private float posY;
      private float posZ;
      private float prevPosX;
      private float prevPosY;
      private float prevPosZ;
      private float motionX;
      private float motionY;
      private float motionZ;
      private final long spawnTime;
      private final int lifetimeMs;
      private final float rotationSpeed;
      private final int color;
      private final boolean totemColors;
      private final float size;
      private final boolean allowInBlock;

      private Particle(
         float x,
         float y,
         float z,
         float mx,
         float my,
         float mz,
         long spawnTime,
         int lifetimeMs,
         boolean totemColors,
         float size,
         boolean allowInBlock,
         int color
      ) {
         this.posX = this.prevPosX = x;
         this.posY = this.prevPosY = y;
         this.posZ = this.prevPosZ = z;
         this.motionX = mx;
         this.motionY = my;
         this.motionZ = mz;
         this.spawnTime = spawnTime;
         this.lifetimeMs = Math.max(1, lifetimeMs);
         this.totemColors = totemColors;
         this.size = size;
         this.allowInBlock = allowInBlock;
         this.color = color;
         float baseSpeed = 40.0F + Particles.RANDOM.nextFloat() * 50.0F;
         this.rotationSpeed = Particles.RANDOM.nextBoolean() ? baseSpeed : -baseSpeed;
      }

      private void tick() {
         this.prevPosX = this.posX;
         this.prevPosY = this.posY;
         this.prevPosZ = this.posZ;
         this.posX = this.posX + this.motionX;
         this.posY = this.posY + this.motionY;
         this.posZ = this.posZ + this.motionZ;
         this.motionX *= 0.85F;
         this.motionY *= 0.85F;
         this.motionZ *= 0.85F;
         this.motionY -= 0.002F;
      }
   }
}
