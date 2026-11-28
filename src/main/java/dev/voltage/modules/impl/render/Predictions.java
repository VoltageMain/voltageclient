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
import dev.voltage.gui.ClickGuiScreen;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.player.InventoryUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Predictions extends Module {
   public static Predictions INSTANCE;
   public final SliderSetting rounding = this.setting(new SliderSetting("Rounding", "Main", 5.0, 0.0, 30.0, 0.5));
   private static final DepthStencilState DEPTH_TEST = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final Identifier TEX_BLOOM = Identifier.fromNamespaceAndPath("voltage", "textures/predictions/bloom.png");
   private static final Identifier TEX_HIT = Identifier.fromNamespaceAndPath("voltage", "textures/predictions/hit.png");
   private static final RenderPipeline BLOOM_DEPTH_PIPE = texturedPipeline("predictions_bloom_d", DEPTH_TEST);
   private static final RenderPipeline BLOOM_WALL_PIPE = texturedPipeline("predictions_bloom_w", NO_DEPTH);
   private static final RenderPipeline GLOW_DEPTH_PIPE = glowPipeline("predictions_glow_d", DEPTH_TEST);
   private static final RenderPipeline GLOW_WALL_PIPE = glowPipeline("predictions_glow_w", NO_DEPTH);
   private static final RenderType TYPE_BLOOM_D = texturedType("pred_bloom_d", BLOOM_DEPTH_PIPE, TEX_BLOOM);
   private static final RenderType TYPE_BLOOM_W = texturedType("pred_bloom_w", BLOOM_WALL_PIPE, TEX_BLOOM);
   private static final RenderType TYPE_HIT_D = texturedType("pred_hit_d", BLOOM_DEPTH_PIPE, TEX_HIT);
   private static final RenderType TYPE_HIT_W = texturedType("pred_hit_w", BLOOM_WALL_PIPE, TEX_HIT);
   private static final RenderType TYPE_GLOW_D = dummyType("pred_glow_d", GLOW_DEPTH_PIPE);
   private static final RenderType TYPE_GLOW_W = dummyType("pred_glow_w", GLOW_WALL_PIPE);
   private static final int MAX_SIMULATION_TICKS = 150;
   private static final int MAX_RENDERED_SEGMENTS = 96;
   // Свечение ленты гаснет к её краям, поэтому видимое ядро заметно уже номинальной толщины.
   private static final float RIBBON_WIDTH_SCALE = 2.5F;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Искры", "Искры", "Огонь", "Мороз"));
   public final BooleanSetting liquid = this.setting(new BooleanSetting("Liquid", "Main", false));
   private final BooleanSetting chargePredict = this.setting(new BooleanSetting("Линия до выстрела", "Основное", true));
   private final MultiSetting entities = this.setting(
      new MultiSetting(
         "Снаряды", "Основное", List.of("Перлы", "Трезубцы", "Снежки", "Стрелы", "Зелья", "Предметы"), "Перлы", "Трезубцы", "Снежки", "Стрелы", "Зелья", "Предметы"
      )
   );
   private final SliderSetting lineWidth = this.setting(new SliderSetting("Толщина линии", "Основное", 0.015, 0.005, 0.05, 0.002));
   private final BooleanSetting walls = this.setting(new BooleanSetting("Через стены", "Основное", true));
   private final BooleanSetting hudWarning = this.setting(new BooleanSetting("Вас предупредить", "Основное", true));
   private final BooleanSetting landingMarker = this.setting(new BooleanSetting("Метка приземления", "Метка", true));
   private final BooleanSetting landingTag = this.setting(new BooleanSetting("Табличка времени", "Метка", true));
   private final SliderSetting tagScale = this.setting(new SliderSetting("Размер таблички", "Метка", 1.0, 0.5, 2.0, 0.05));
   private final List<Predictions.Predicted> predicted = new ArrayList<>();
   private final List<Predictions.ChargePredict> charges = new ArrayList<>();
   private final Map<Entity, List<Vec3>> previousTrails = new HashMap<>();

   private static RenderPipeline texturedPipeline(String name, DepthStencilState depth) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/" + name))
            .withShaderDefine("NO_OVERLAY")
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(depth)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .build()
      );
   }

   private static RenderPipeline glowPipeline(String name, DepthStencilState depth) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
            .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/" + name))
            .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
            .withShaderDefine("NO_OVERLAY")
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(depth)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .build()
      );
   }

   private static RenderType texturedType(String name, RenderPipeline pipe, Identifier tex) {
      return RenderType.create(name, RenderSetup.builder(pipe).withTexture("Sampler0", tex).withTexture("Sampler2", tex).sortOnUpload().createRenderSetup());
   }

   private static RenderType dummyType(String name, RenderPipeline pipe) {
      return RenderType.create(
         name, RenderSetup.builder(pipe).withTexture("Sampler0", DUMMY_TEXTURE).withTexture("Sampler2", DUMMY_TEXTURE).sortOnUpload().createRenderSetup()
      );
   }

   public Predictions() {
      super("Predictions", "Показывает траектории перлов и других снарядов с точкой приземления.", Category.VISUALS, "Геймплей");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.predicted.clear();
      this.previousTrails.clear();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      this.previousTrails.clear();

      for (Predictions.Predicted pred : this.predicted) {
         this.previousTrails.put(pred.entity, pred.vectors);
      }

      this.predicted.clear();
      if (mc.level != null && mc.player != null) {
         for (Entity entity : mc.level.entitiesForRendering()) {
            this.predict(mc, entity);
         }

         this.predictCharges(mc);
      } else {
         this.charges.clear();
      }
   }

   /**
    * Предикт траектории ещё до выстрела: натянутый лук, заряжающийся арбалет,
    * замах трезубцем — виртуальный снаряд с ванильными скоростью/гравитацией.
    */
   private void predictCharges(Minecraft mc) {
      this.charges.clear();
      if (!this.chargePredict.get()) {
         return;
      }

      for (Player player : mc.level.players()) {
         if (!player.isUsingItem()) {
            continue;
         }

         ItemStack useStack = player.getUseItem();
         ItemUseAnimation anim = useStack.getUseAnimation();
         float velocity;
         if (anim == ItemUseAnimation.BOW && this.entities.isSelected("Стрелы")) {
            int chargeTicks = Math.max(0, useStack.getUseDuration(player) - player.getUseItemRemainingTicks());
            float f = (float)chargeTicks / 20.0F;
            f = (f * f + f * 2.0F) / 3.0F;
            if (f > 1.0F) {
               f = 1.0F;
            }

            if (f < 0.05F) {
               continue;
            }

            velocity = f * 3.0F;
         } else if (anim == ItemUseAnimation.CROSSBOW && this.entities.isSelected("Стрелы")) {
            velocity = 3.15F;
         } else if (anim == ItemUseAnimation.TRIDENT && this.entities.isSelected("Трезубцы")) {
            if (InventoryUtils.getEnchantmentLevel(useStack, Enchantments.RIPTIDE) > 0) {
               continue;
            }

            velocity = 2.5F;
         } else {
            continue;
         }

         Vec3 lastPos = player.getEyePosition();
         Vec3 lastMotion = player.getViewVector(1.0F).scale(velocity);
         List<Vec3> pts = new ArrayList<>();

         for (int i = 0; i < 150; i++) {
            Vec3 motion = lastMotion.scale(0.99).subtract(0.0, 0.05, 0.0);
            Vec3 pos = lastPos.add(motion);
            BlockHitResult hit = mc.level.clip(new ClipContext(lastPos, pos, Block.COLLIDER, Fluid.NONE, player));
            if (hit.getType() != Type.MISS) {
               pts.add(hit.getLocation());
               break;
            }

            pts.add(pos);
            lastPos = pos;
            lastMotion = motion;
         }

         if (!pts.isEmpty()) {
            this.charges.add(new Predictions.ChargePredict(player, pts));
         }
      }
   }

   private void predict(Minecraft mc, Entity entity) {
      if (this.isValid(entity)) {
         if (entity instanceof Projectile projectile && projectile.getOwner() == null) {
            Player nearest = null;
            double bestDist = Double.MAX_VALUE;

            for (Player player : mc.level.players()) {
               double d = player.distanceToSqr(projectile);
               if (d < bestDist) {
                  bestDist = d;
                  nearest = player;
               }
            }

            if (nearest != null) {
               projectile.setOwner(nearest);
            }
         }

         List<Vec3> positions = new ArrayList<>();
         Vec3 lastPos = entity.position();
         Vec3 lastMotion = entity.getDeltaMovement();
         Entity collidedEntity = null;
         int ticks = 0;
         BlockHitResult blockHitResult = null;

         for (int i = 0; i < 150; i++) {
            Vec3 motion = this.predictMotion(entity, lastMotion);
            Vec3 pos = lastPos.add(motion);
            ticks = i;
            blockHitResult = mc.level.clip(new ClipContext(lastPos, pos, Block.COLLIDER, Fluid.NONE, entity));
            Entity collided = this.checkEntityCollision(mc, entity, pos);
            if (collided != null) {
               positions.add(pos);
               collidedEntity = collided;
               break;
            }

            if (blockHitResult.getType() != Type.MISS) {
               positions.add(blockHitResult.getLocation());
               break;
            }

            positions.add(pos);
            lastPos = pos;
            lastMotion = motion;
         }

         if (!positions.isEmpty()) {
            this.predicted.add(new Predictions.Predicted(entity, positions, ticks, collidedEntity, blockHitResult, this.previousTrails.get(entity)));
         }
      }
   }

   private boolean isValid(Entity entity) {
      boolean valid;
      if (this.matchesCategory(entity, "Перлы")) {
         valid = true;
      } else if (this.matchesCategory(entity, "Трезубцы")) {
         valid = true;
      } else if (this.matchesCategory(entity, "Снежки")) {
         valid = true;
      } else if (this.matchesCategory(entity, "Стрелы")) {
         valid = true;
      } else if (this.matchesCategory(entity, "Зелья")) {
         valid = true;
      } else if (this.matchesCategory(entity, "Предметы")) {
         valid = true;
      } else {
         valid = false;
      }

      if (!valid) {
         return false;
      } else if (entity instanceof ThrownTrident trident && this.isReturning(trident)) {
         return false;
      } else {
         Vec3 vel = entity.getDeltaMovement();
         return Math.abs(vel.x + vel.z) > 0.01 || Math.abs(vel.y) > 0.2;
      }
   }

   private boolean matchesCategory(Entity entity, String category) {
      if (!this.entities.isSelected(category)) {
         return false;
      }

      return switch (category) {
         case "Перлы" -> entity instanceof ThrownEnderpearl;
         case "Трезубцы" -> entity instanceof ThrownTrident;
         case "Снежки" -> entity instanceof Snowball;
         case "Стрелы" -> entity instanceof AbstractArrow && !(entity instanceof ThrownTrident);
         case "Зелья" -> entity instanceof AbstractThrownPotion;
         case "Предметы" -> entity instanceof ItemEntity;
         default -> false;
      };
   }

   private boolean isReturning(ThrownTrident trident) {
      return trident.clientSideReturnTridentTickCount > 0;
   }

   private Entity checkEntityCollision(Minecraft mc, Entity movingEntity, Vec3 predictedPos) {
      Vec3 currentPos = movingEntity.position();
      Vec3 direction = predictedPos.subtract(currentPos);
      if (direction.lengthSqr() == 0.0) {
         return null;
      }

      EntityHitResult hitResult = ProjectileUtil.getEntityHitResult(
         movingEntity,
         currentPos,
         predictedPos,
         movingEntity.getBoundingBox().expandTowards(direction).inflate(0.5),
         entity -> entity.isAlive() && !(entity instanceof ItemEntity) && !(entity instanceof ExperienceOrb) && entity != movingEntity,
         direction.lengthSqr()
      );
      return hitResult != null ? hitResult.getEntity() : null;
   }

   private Vec3 predictMotion(Entity entity, Vec3 motion) {
      return motion.scale(0.99).subtract(0.0, entity.getGravity(), 0.0);
   }

   private int trailColor() {
      return switch (this.mode.get()) {
         case "Огонь" -> 0xFFFF7A2A;
         case "Мороз" -> 0xFF6FE7FF;
         default -> 0xFFE8E8FF;
      };
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null && !this.predicted.isEmpty()) {
         float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 cam = camera.position();
         Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
         Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());
         RenderType glowType = this.walls.get() ? TYPE_GLOW_W : TYPE_GLOW_D;
         RenderType hitType = this.walls.get() ? TYPE_HIT_W : TYPE_HIT_D;
         collector.submitCustomGeometry(poseStack, glowType, (pose, consumer) -> this.emitLineTrail(pose.pose(), consumer, tickDelta, cam, right));
         collector.submitCustomGeometry(poseStack, glowType, (pose, consumer) -> this.emitChargeTrail(pose.pose(), consumer, cam, right));
         if (this.landingMarker.get()) {
            collector.submitCustomGeometry(poseStack, hitType, (pose, consumer) -> this.emitHitMarkers(pose.pose(), consumer, cam, 1.0F));
            collector.submitCustomGeometry(poseStack, glowType, (pose, consumer) -> this.emitCollisionBoxesFill(pose.pose(), consumer, cam));
            collector.submitCustomGeometry(poseStack, glowType, (pose, consumer) -> this.emitCollisionBoxesEdges(pose.pose(), consumer, cam, right, up));
         }
      }
   }

   private void emitLineTrail(Matrix4f matrix, VertexConsumer consumer, float tickDelta, Vec3 cam, Vector3f right) {
      int accent = this.trailColor();
      if ((accent >>> 24 & 0xFF) == 0) {
         accent |= -16777216;
      }

      int r = accent >> 16 & 0xFF;
      int g = accent >> 8 & 0xFF;
      int b = accent & 0xFF;
      int a = 240;
      float half = this.lineWidth.get().floatValue() * 0.5F;

      for (Predictions.Predicted pred : this.predicted) {
         List<Vec3> pts = pred.vectors;
         if (!pts.isEmpty()) {
            Vec3 prevPos = pred.entity != null ? lerped(pred.entity, tickDelta) : pts.get(0);

            for (Vec3 pos : pts) {
               addRibbon(consumer, matrix, prevPos.subtract(cam), pos.subtract(cam), right, half, r, g, b, a);
               prevPos = pos;
            }
         }
      }
   }

   private void emitChargeTrail(Matrix4f matrix, VertexConsumer consumer, Vec3 cam, Vector3f right) {
      if (this.charges.isEmpty()) {
         return;
      }

      int accent = this.trailColor();
      if ((accent >>> 24 & 0xFF) == 0) {
         accent |= -16777216;
      }

      int r = accent >> 16 & 0xFF;
      int g = accent >> 8 & 0xFF;
      int b = accent & 0xFF;
      float half = this.lineWidth.get().floatValue() * 0.35F;

      for (Predictions.ChargePredict charge : this.charges) {
         List<Vec3> pts = charge.pts();
         if (pts.isEmpty()) {
            continue;
         }

         Vec3 prevPos = charge.shooter().getEyePosition();
         for (Vec3 pos : pts) {
            addRibbon(consumer, matrix, prevPos.subtract(cam), pos.subtract(cam), right, half, r, g, b, 200);
            prevPos = pos;
         }
      }
   }

   private void emitHitMarkers(Matrix4f matrix, VertexConsumer consumer, Vec3 cam, float size) {
      int accent = this.trailColor();
      if ((accent >>> 24 & 0xFF) == 0) {
         accent |= -16777216;
      }

      int r = accent >> 16 & 0xFF;
      int g = accent >> 8 & 0xFF;
      int b = accent & 0xFF;

      for (Predictions.Predicted pred : this.predicted) {
         if (pred.hitResult != null && pred.collidedEntity == null) {
            Vec3 center = pred.hitResult.getLocation().subtract(cam);
            Vec3[] basis = faceBasis(pred.hitResult.getDirection());
            float hx = (float)basis[0].x * size / 2.0F;
            float hy = (float)basis[0].y * size / 2.0F;
            float hz = (float)basis[0].z * size / 2.0F;
            float ux = (float)basis[1].x * size / 2.0F;
            float uy = (float)basis[1].y * size / 2.0F;
            float uz = (float)basis[1].z * size / 2.0F;
            float cx = (float)center.x;
            float cy = (float)center.y;
            float cz = (float)center.z;
            consumer.addVertex(matrix, cx - hx - ux, cy - hy - uy, cz - hz - uz)
               .setColor(r, g, b, 255)
               .setUv(0.0F, 0.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(matrix, cx + hx - ux, cy + hy - uy, cz + hz - uz)
               .setColor(r, g, b, 255)
               .setUv(1.0F, 0.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(matrix, cx + hx + ux, cy + hy + uy, cz + hz + uz)
               .setColor(r, g, b, 255)
               .setUv(1.0F, 1.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
            consumer.addVertex(matrix, cx - hx + ux, cy - hy + uy, cz - hz + uz)
               .setColor(r, g, b, 255)
               .setUv(0.0F, 1.0F)
               .setOverlay(OverlayTexture.NO_OVERLAY)
               .setUv2(240, 240)
               .setNormal(0.0F, 1.0F, 0.0F);
         }
      }
   }

   private void emitCollisionBoxesFill(Matrix4f matrix, VertexConsumer consumer, Vec3 cam) {
      int accent = ColorUtil.multiplyAlpha(this.trailColor(), 0.35F);
      int r = accent >> 16 & 0xFF;
      int g = accent >> 8 & 0xFF;
      int b = accent & 0xFF;
      int a = accent >>> 24 & 0xFF;

      for (Predictions.Predicted pred : this.predicted) {
         if (pred.collidedEntity != null && pred.collidedEntity != Minecraft.getInstance().player) {
            AABB box = pred.collidedEntity.getBoundingBox().move(cam.scale(-1.0));
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 0, r, g, b, a);
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 1, r, g, b, a);
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 2, r, g, b, a);
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 3, r, g, b, a);
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 4, r, g, b, a);
            addFace(consumer, matrix, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 5, r, g, b, a);
         }
      }
   }

   private void emitCollisionBoxesEdges(Matrix4f matrix, VertexConsumer consumer, Vec3 cam, Vector3f right, Vector3f up) {
      int accent = this.trailColor();
      if ((accent >>> 24 & 0xFF) == 0) {
         accent |= -16777216;
      }

      int r = accent >> 16 & 0xFF;
      int g = accent >> 8 & 0xFF;
      int b = accent & 0xFF;

      for (Predictions.Predicted pred : this.predicted) {
         if (pred.collidedEntity != null && pred.collidedEntity != Minecraft.getInstance().player) {
            AABB box = pred.collidedEntity.getBoundingBox();
            Vec3[] corners = new Vec3[]{
               new Vec3(box.minX, box.minY, box.minZ),
               new Vec3(box.maxX, box.minY, box.minZ),
               new Vec3(box.maxX, box.minY, box.maxZ),
               new Vec3(box.minX, box.minY, box.maxZ),
               new Vec3(box.minX, box.maxY, box.minZ),
               new Vec3(box.maxX, box.maxY, box.minZ),
               new Vec3(box.maxX, box.maxY, box.maxZ),
               new Vec3(box.minX, box.maxY, box.maxZ)
            };
            int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

            for (int[] edge : edges) {
               Vec3 p1 = corners[edge[0]].subtract(cam);
               Vec3 p2 = corners[edge[1]].subtract(cam);
               addRibbon(consumer, matrix, p1, p2, right, 0.015F, r, g, b, 255);
            }
         }
      }
   }

   private static Vec3 lerped(Entity entity, float tickDelta) {
      return new Vec3(
         Mth.lerp(tickDelta, entity.xo, entity.getX()), Mth.lerp(tickDelta, entity.yo, entity.getY()), Mth.lerp(tickDelta, entity.zo, entity.getZ())
      );
   }

   private static void addBillboard(VertexConsumer consumer, Matrix4f matrix, Vec3 rel, Vector3f right, Vector3f up, float half, int r, int g, int b, int a) {
      float rx = right.x() * half;
      float ry = right.y() * half;
      float rz = right.z() * half;
      float ux = up.x() * half;
      float uy = up.y() * half;
      float uz = up.z() * half;
      float cx = (float)rel.x;
      float cy = (float)rel.y;
      float cz = (float)rel.z;
      consumer.addVertex(matrix, cx - rx + ux, cy - ry + uy, cz - rz + uz)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, cx + rx + ux, cy + ry + uy, cz + rz + uz)
         .setColor(r, g, b, a)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, cx + rx - ux, cy + ry - uy, cz + rz - uz)
         .setColor(r, g, b, a)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
      consumer.addVertex(matrix, cx - rx - ux, cy - ry - uy, cz - rz - uz)
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static void addRibbon(VertexConsumer consumer, Matrix4f matrix, Vec3 p1, Vec3 p2, Vector3f right, float half, int r, int g, int b, int a) {
      float width = half * RIBBON_WIDTH_SCALE;
      float rx = right.x() * width;
      float ry = right.y() * width;
      float rz = right.z() * width;
      consumer.addVertex(matrix, (float)(p1.x - rx), (float)(p1.y - ry), (float)(p1.z - rz))
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(p2.x - rx), (float)(p2.y - ry), (float)(p2.z - rz))
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(p2.x + rx), (float)(p2.y + ry), (float)(p2.z + rz))
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, (float)(p1.x + rx), (float)(p1.y + ry), (float)(p1.z + rz))
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static void addFlatQuad(VertexConsumer consumer, Matrix4f matrix, Vec3 center, float size, int r, int g, int b, int a) {
      float h = size / 2.0F;
      float cx = (float)center.x;
      float cy = (float)center.y + 0.05F;
      float cz = (float)center.z;
      consumer.addVertex(matrix, cx - h, cy, cz - h)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, cx + h, cy, cz - h)
         .setColor(r, g, b, a)
         .setUv(1.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, cx + h, cy, cz + h)
         .setColor(r, g, b, a)
         .setUv(1.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
      consumer.addVertex(matrix, cx - h, cy, cz + h)
         .setColor(r, g, b, a)
         .setUv(0.0F, 1.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static Vec3[] faceBasis(Direction direction) {
      return switch (direction) {
         case UP -> new Vec3[]{new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, -1.0)};
         case DOWN -> new Vec3[]{new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0)};
         case NORTH -> new Vec3[]{new Vec3(-1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0)};
         case SOUTH -> new Vec3[]{new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0)};
         case WEST -> new Vec3[]{new Vec3(0.0, 0.0, 1.0), new Vec3(0.0, 1.0, 0.0)};
         case EAST -> new Vec3[]{new Vec3(0.0, 0.0, -1.0), new Vec3(0.0, 1.0, 0.0)};
         default -> throw new MatchException(null, null);
      };
   }

   private static void addFace(
      VertexConsumer consumer,
      Matrix4f matrix,
      double minX,
      double minY,
      double minZ,
      double maxX,
      double maxY,
      double maxZ,
      int face,
      int r,
      int g,
      int b,
      int a
   ) {
      Vec3[] v = new Vec3[4];
      switch (face) {
         case 0:
            v = new Vec3[]{new Vec3(minX, minY, minZ), new Vec3(maxX, minY, minZ), new Vec3(maxX, minY, maxZ), new Vec3(minX, minY, maxZ)};
            break;
         case 1:
            v = new Vec3[]{new Vec3(minX, maxY, minZ), new Vec3(minX, maxY, maxZ), new Vec3(maxX, maxY, maxZ), new Vec3(maxX, maxY, minZ)};
            break;
         case 2:
            v = new Vec3[]{new Vec3(maxX, minY, minZ), new Vec3(maxX, maxY, minZ), new Vec3(minX, maxY, minZ), new Vec3(minX, minY, minZ)};
            break;
         case 3:
            v = new Vec3[]{new Vec3(minX, minY, maxZ), new Vec3(minX, maxY, maxZ), new Vec3(maxX, maxY, maxZ), new Vec3(maxX, minY, maxZ)};
            break;
         case 4:
            v = new Vec3[]{new Vec3(minX, minY, minZ), new Vec3(minX, maxY, minZ), new Vec3(minX, maxY, maxZ), new Vec3(minX, minY, maxZ)};
            break;
         case 5:
            v = new Vec3[]{new Vec3(maxX, minY, maxZ), new Vec3(maxX, maxY, maxZ), new Vec3(maxX, maxY, minZ), new Vec3(maxX, minY, minZ)};
      }

      for (Vec3 p : v) {
         consumer.addVertex(matrix, (float)p.x, (float)p.y, (float)p.z)
            .setColor(r, g, b, a)
            .setUv(0.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setUv2(240, 240)
            .setNormal(0.0F, 1.0F, 0.0F);
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         if (this.hudWarning.get()) {
            float yOff = 0.0F;

            for (Predictions.Predicted pred : this.predicted) {
               if (pred.collidedEntity == mc.player && !(pred.entity instanceof ThrownEnderpearl)) {
                  String name = cleanName(pred.entity) + String.format(Locale.ROOT, " (%.1f сек)", pred.ticks / 20.0F);
                  float fontSize = 9.0F;
                  float textWidth = Fonts.SF_SEMIBOLD.width(name, fontSize);
                  float x = mc.getWindow().getGuiScaledWidth() / 2.0F - textWidth / 2.0F;
                  float y = mc.getWindow().getGuiScaledHeight() / 2.0F + 20.0F + yOff;
                  Fonts.SF_SEMIBOLD.draw(renderer, name, x, y, fontSize, ColorUtil.rgba(255, 255, 255, 255));
                  yOff += Fonts.SF_SEMIBOLD.lineHeight(fontSize) + 3.0F;
               }
            }
         }

         if (this.landingTag.get()) {
            for (Predictions.Predicted pred : this.predicted) {
               if (!pred.vectors.isEmpty()) {
                  this.renderLandingTag(renderer, mc, pred.vectors.getLast(), pred.entity, pred.ticks);
               }
            }
         }
      }
   }

   private void renderLandingTag(Renderer2D renderer, Minecraft mc, Vec3 landPos, Entity entity, int ticks) {
      Vec2 screenPos = this.worldToScreen(mc, landPos.x, landPos.y + 0.35, landPos.z);
      if (screenPos != null) {
         if (!ClickGuiScreen.isOccludedByWindow(screenPos.x, screenPos.y)) {
            float dist = (float)mc.player.position().distanceTo(landPos);
            float scale = Mth.clamp(1.0F - dist / 35.0F, 0.6F, 1.15F) * this.tagScale.get().floatValue();
            String timeText = String.format(Locale.ROOT, "%.1fs", ticks / 20.0F);
            String nameText = resolveOwnerName(mc, entity);
            ItemStack icon = displayStack(entity);
            float fontSize = 8.5F * scale;
            float nameW = Fonts.SF_SEMIBOLD.width(nameText, fontSize);
            float timeW = Fonts.SF_SEMIBOLD.width(timeText, fontSize);
            float textH = Fonts.SF_SEMIBOLD.lineHeight(fontSize);
            float itemSize = 11.0F * scale;
            float itemScale = itemSize / 16.0F;
            float padX = 4.5F * scale;
            float padY = 3.0F * scale;
            float gap = 4.0F * scale;
            float dividerW = 0.5F;
            float dividerH = 7.0F * scale;
            float w = padX * 2.0F + itemSize + gap * 4.0F + dividerW * 2.0F + nameW + timeW;
            float h = Math.max(itemSize, textH) + padY * 2.0F;
            float radius = Math.min(this.rounding.get().floatValue() * scale, h * 0.5F);
            float x = screenPos.x - w / 2.0F;
            float y = screenPos.y - h / 2.0F;
            renderer.shadow(x, y, w, h, radius, 4.0F, ColorUtil.rgba(0, 0, 0, 70));
            renderer.blurRect(this.liquid.get(), x, y, w, h, radius, ColorUtil.rgba(10, 12, 16, 216));
            float curX = x + padX;
            float iconY = y + (h - itemSize) / 2.0F;
            renderer.itemOnly(icon, curX, iconY, itemScale);
            curX += itemSize + gap;
            float divY = y + (h - dividerH) / 2.0F;
            renderer.rect(curX, divY, dividerW, dividerH, ColorUtil.rgba(255, 255, 255, 35));
            curX += dividerW + gap;
            float textY = y + (h - textH) / 2.0F;
            Fonts.SF_SEMIBOLD.draw(renderer, nameText, curX, textY, fontSize, ColorUtil.rgba(255, 255, 255, 255));
            curX += nameW + gap;
            renderer.rect(curX, divY, dividerW, dividerH, ColorUtil.rgba(255, 255, 255, 35));
            curX += dividerW + gap;
            Fonts.SF_SEMIBOLD.draw(renderer, timeText, curX, textY, fontSize, Theme.ACCENT);
         }
      }
   }

   private static String resolveOwnerName(Minecraft mc, Entity entity) {
      if (entity instanceof Projectile projectile) {
         Entity owner = projectile.getOwner();
         if (owner instanceof Player player) {
            return player.getName().getString();
         }

         if (owner != null) {
            return owner.getName().getString();
         }
      }

      return cleanName(entity);
   }

   private static String cleanName(Entity entity) {
      return entity.getName().getString().replace("Брошенный эндер-жемчуг", "Эндер-жемчуг").replace("] ", "").replace("[", "");
   }

   private static ItemStack displayStack(Entity entity) {
      if (entity instanceof ThrowableItemProjectile thrown) {
         return thrown.getItem();
      } else {
         return entity instanceof ItemEntity item ? item.getItem() : new ItemStack(Items.ARROW);
      }
   }

   private String formatDuration(int ticks) {
      int seconds = ticks / 20;
      int minutes = seconds / 60;
      int remainingSeconds = seconds % 60;
      return minutes > 0 ? String.format("%d:%02d", minutes, remainingSeconds) : String.format("0:%02d", remainingSeconds);
   }

   private Vec2 worldToScreen(Minecraft mc, double worldX, double worldY, double worldZ) {
      if (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null) {
         Vec3 camPos = mc.gameRenderer.mainCamera().position();
         double dx = worldX - camPos.x;
         double dy = worldY - camPos.y;
         double dz = worldZ - camPos.z;
         Quaternionf rotation = mc.gameRenderer.mainCamera().rotation();
         Vector3f relativePos = new Vector3f((float)dx, (float)dy, (float)dz);
         Quaternionf conjugate = new Quaternionf(rotation).conjugate();
         relativePos.rotate(conjugate);
         if (mc.getCameraEntity() instanceof LivingEntity living) {
            float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            float f = living.hurtTime - tickDelta;
            if (f > 0.0F) {
               f /= living.hurtDuration;
               f = Mth.sin(f * f * f * f * (float) Math.PI);
               float g = living.getHurtDir();
               float tiltScale = ((Double)mc.options.damageTiltStrength().get()).floatValue();
               relativePos.rotateY((float)Math.toRadians(-g));
               relativePos.rotateZ((float)Math.toRadians(-f * 14.0F * tiltScale));
               relativePos.rotateY((float)Math.toRadians(g));
            }
         }

         float depth = -relativePos.z;
         if (depth <= 0.05F) {
            return null;
         }

         float fov = mc.gameRenderer.mainCamera().getFov();
         if (Zoom.INSTANCE != null) {
            fov = Zoom.INSTANCE.getEffectiveFov(fov);
         }

         double halfFovRad = Math.toRadians(fov * 0.5);
         double h = depth * Math.tan(halfFovRad);
         double screenWidth = mc.getWindow().getGuiScaledWidth();
         double screenHeight = mc.getWindow().getGuiScaledHeight();
         float aspect = (float)(screenWidth / screenHeight);
         if (AspectRatio.INSTANCE != null && AspectRatio.INSTANCE.isActive()) {
            aspect = AspectRatio.INSTANCE.getRatio();
         }

         double sx = screenWidth / 2.0 + relativePos.x / (h * aspect) * (screenWidth / 2.0);
         double sy = screenHeight / 2.0 - relativePos.y / h * (screenHeight / 2.0);
         return !(sx < -200.0) && !(sx > screenWidth + 200.0) && !(sy < -200.0) && !(sy > screenHeight + 200.0) ? new Vec2((float)sx, (float)sy) : null;
      } else {
         return null;
      }
   }

   record Predicted(
      Entity entity,
      List<Vec3> vectors,
      int ticks,
      Entity collidedEntity,
      BlockHitResult hitResult,
      List<Vec3> prevVectors
   ) {
      Predicted {
      }
   }

   record ChargePredict(Player shooter, List<Vec3> pts) {
      ChargePredict {
      }
   }
}
