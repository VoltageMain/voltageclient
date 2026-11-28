package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.tnt.TNTBoomRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class TNTBoom extends Module {
   private static final int MAX_SHOCKWAVES = 24;
   private static final int MAX_SCATTER_BLOCKS = 300;
   private static final RandomSource RANDOM = RandomSource.create();
   private static final String MODE_WAVE = "Волна";
   private static final String MODE_SCATTER = "Разброс";
   private static final String SHAPE_DOME = "Купол";
   private static final String SHAPE_SPHERE = "Сфера";
   private static final String SHAPE_RING_DOME = "Кольцо + Купол";
   private static final String TRIGGER_TNT = "Только TNT";
   private static final String TRIGGER_ALL = "Все взрывы";
   private static final String SOURCE_ENV = "Окружение";
   private static final String SOURCE_RANDOM = "Случайные";
   private static final String SOURCE_TNT = "Только ТНТ";
   private static final BlockState[] FALLBACK_BLOCKS = new BlockState[]{
      Blocks.TNT.defaultBlockState(),
      Blocks.DIRT.defaultBlockState(),
      Blocks.GRASS_BLOCK.defaultBlockState(),
      Blocks.STONE.defaultBlockState(),
      Blocks.COBBLESTONE.defaultBlockState(),
      Blocks.OAK_PLANKS.defaultBlockState(),
      Blocks.SANDSTONE.defaultBlockState(),
      Blocks.BRICKS.defaultBlockState()
   };
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Волна", "Волна", "Разброс"));
   private final ModeSetting trigger = this.setting(new ModeSetting("Триггеры", "Основное", "Только TNT", "Только TNT", "Все взрывы"));
   private final ModeSetting shape = this.setting(new ModeSetting("Форма", "Волна", "Купол", "Купол", "Сфера", "Кольцо + Купол").visibleWhen(this::isWaveMode));
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Волна", 10.0, 3.0, 25.0, 0.5).visibleWhen(this::isWaveMode));
   private final SliderSetting lifetime = this.setting(new SliderSetting("Время жизни", "Волна", 900.0, 300.0, 2500.0, 50.0).visibleWhen(this::isWaveMode));
   private final SliderSetting distortionStrength = this.setting(
      new SliderSetting("Сила искажения", "Волна", 140.0, 0.0, 300.0, 5.0).visibleWhen(this::isWaveMode)
   );
   private final SliderSetting waveThickness = this.setting(new SliderSetting("Толщина волны", "Волна", 22.0, 5.0, 50.0, 1.0).visibleWhen(this::isWaveMode));
   private final BooleanSetting chromatic = this.setting(new BooleanSetting("Аберрация", "Волна", true).visibleWhen(this::isWaveMode));
   private final BooleanSetting themeColor = this.setting(new BooleanSetting("В цвет темы", "Волна", false).visibleWhen(this::isWaveMode));
   private final ColorSetting color = this.setting(
      new ColorSetting("Цвет", "Волна", ColorUtil.rgb(255, 255, 255)).visibleWhen(() -> this.isWaveMode() && !this.themeColor.get())
   );
   private final ModeSetting blockSource = this.setting(
      new ModeSetting("Тип блоков", "Разброс", "Окружение", "Окружение", "Случайные", "Только ТНТ").visibleWhen(this::isScatterMode)
   );
   private final SliderSetting blockCount = this.setting(
      new SliderSetting("Количество блоков", "Разброс", 28.0, 8.0, 80.0, 2.0).visibleWhen(this::isScatterMode)
   );
   private final SliderSetting scatterForce = this.setting(new SliderSetting("Сила взрыва", "Разброс", 1.2, 0.3, 3.5, 0.1).visibleWhen(this::isScatterMode));
   private final SliderSetting verticalBoost = this.setting(new SliderSetting("Подброс вверх", "Разброс", 1.3, 0.5, 3.0, 0.1).visibleWhen(this::isScatterMode));
   private final SliderSetting blockScale = this.setting(new SliderSetting("Размер блоков", "Разброс", 0.45, 0.15, 1.2, 0.05).visibleWhen(this::isScatterMode));
   private final SliderSetting rotationSpeed = this.setting(
      new SliderSetting("Скорость вращения", "Разброс", 6.0, 0.0, 20.0, 0.5).visibleWhen(this::isScatterMode)
   );
   private final SliderSetting scatterLifetime = this.setting(
      new SliderSetting("Время жизни блоков", "Разброс", 2200.0, 600.0, 6000.0, 100.0).visibleWhen(this::isScatterMode)
   );
   private final SliderSetting gravity = this.setting(new SliderSetting("Гравитация", "Разброс", 0.04, 0.01, 0.15, 0.01).visibleWhen(this::isScatterMode));
   private final BooleanSetting bounce = this.setting(new BooleanSetting("Отскок от блоков", "Разброс", true).visibleWhen(this::isScatterMode));
   private final BooleanSetting shrinkOnEnd = this.setting(new BooleanSetting("Уменьшение в конце", "Разброс", true).visibleWhen(this::isScatterMode));
   private final List<TNTBoom.ShockwaveData> shockwaves = new ArrayList<>();
   private final List<TNTBoom.ScatterBlock> scatterBlocks = new ArrayList<>();
   private final Map<Integer, Vec3> trackedTnt = new ConcurrentHashMap<>();
   private final TNTBoomRenderer renderer = new TNTBoomRenderer();
   private long lastExplosionTime = 0L;
   private Vec3 lastExplosionPos = Vec3.ZERO;
   public static TNTBoom INSTANCE;

   public TNTBoom() {
      super("TNTBOOM", "Взрывная волна и разброс блоков при взрыве ТНТ.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   public static TNTBoom get() {
      if (INSTANCE != null) {
         return INSTANCE;
      }

      for (Module module : ClientCore.INSTANCE.modules().modules()) {
         if (module instanceof TNTBoom tb) {
            return tb;
         }
      }

      return null;
   }

   public boolean isWaveMode() {
      return this.mode.is("Волна");
   }

   public boolean isScatterMode() {
      return this.mode.is("Разброс");
   }

   @Override
   protected void onEnable() {
      synchronized (this.shockwaves) {
         this.shockwaves.clear();
         this.scatterBlocks.clear();
      }

      this.trackedTnt.clear();
   }

   @Override
   protected void onDisable() {
      synchronized (this.shockwaves) {
         this.shockwaves.clear();
         this.scatterBlocks.clear();
      }

      this.trackedTnt.clear();
      this.renderer.cleanup();
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundExplodePacket explode) {
         Vec3 center = explode.center();
         boolean isAll = this.trigger.is("Все взрывы");
         if (isAll) {
            this.onExplosion(center);
         } else {
            boolean matchedTnt = false;
            Iterator<Entry<Integer, Vec3>> it = this.trackedTnt.entrySet().iterator();

            while (it.hasNext()) {
               Entry<Integer, Vec3> entry = it.next();
               if (entry.getValue().distanceToSqr(center) <= 49.0) {
                  matchedTnt = true;
                  it.remove();
                  break;
               }
            }

            if (matchedTnt || this.trackedTnt.isEmpty()) {
               this.onExplosion(center);
            }
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         synchronized (this.shockwaves) {
            this.shockwaves.clear();
            this.scatterBlocks.clear();
         }

         this.trackedTnt.clear();
      } else {
         long now = System.currentTimeMillis();
         Map<Integer, Vec3> currentTickTnt = new HashMap<>();

         for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof PrimedTnt tnt) {
               int id = tnt.getId();
               Vec3 pos = tnt.position();
               currentTickTnt.put(id, pos);
               if (tnt.getFuse() <= 1) {
                  this.onExplosion(pos);
               }
            }
         }

         for (Entry<Integer, Vec3> prev : this.trackedTnt.entrySet()) {
            if (!currentTickTnt.containsKey(prev.getKey())) {
               this.onExplosion(prev.getValue());
            }
         }

         this.trackedTnt.clear();
         this.trackedTnt.putAll(currentTickTnt);
         float grav = this.gravity.get().floatValue();
         boolean doBounce = this.bounce.get();
         synchronized (this.shockwaves) {
            this.shockwaves.removeIf(s -> s.finished(now));
            Iterator<TNTBoom.ScatterBlock> it = this.scatterBlocks.iterator();

            while (it.hasNext()) {
               TNTBoom.ScatterBlock block = it.next();
               if (block.isExpired(now)) {
                  it.remove();
               } else {
                  block.prevPos = block.pos;
                  block.prevRotX = block.rotX;
                  block.prevRotY = block.rotY;
                  block.prevRotZ = block.rotZ;
                  if (!block.onGround) {
                     double newVy = block.velocity.y - grav;
                     double newVx = block.velocity.x * 0.985;
                     double newVz = block.velocity.z * 0.985;
                     Vec3 targetPos = block.pos.add(newVx, newVy, newVz);
                     BlockPos checkPos = BlockPos.containing(targetPos);
                     BlockState terrain = level.getBlockState(checkPos);
                     if (terrain.blocksMotion()) {
                        if (doBounce && Math.abs(newVy) > 0.08) {
                           block.velocity = new Vec3(newVx * 0.65, -newVy * 0.45, newVz * 0.65);
                           block.pos = new Vec3(targetPos.x, Math.floor(targetPos.y) + 1.0, targetPos.z);
                           block.rotSpeedX *= 0.65F;
                           block.rotSpeedY *= 0.65F;
                           block.rotSpeedZ *= 0.65F;
                        } else {
                           block.onGround = true;
                           block.pos = new Vec3(targetPos.x, Math.floor(targetPos.y) + 1.0, targetPos.z);
                           block.velocity = Vec3.ZERO;
                           block.rotSpeedX = 0.0F;
                           block.rotSpeedY = 0.0F;
                           block.rotSpeedZ = 0.0F;
                        }
                     } else {
                        block.velocity = new Vec3(newVx, newVy, newVz);
                        block.pos = targetPos;
                     }

                     block.rotX = block.rotX + block.rotSpeedX;
                     block.rotY = block.rotY + block.rotSpeedY;
                     block.rotZ = block.rotZ + block.rotSpeedZ;
                  }
               }
            }
         }
      }
   }

   private void onExplosion(Vec3 center) {
      long now = System.currentTimeMillis();
      if (now - this.lastExplosionTime >= 120L || !(this.lastExplosionPos.distanceToSqr(center) < 1.0)) {
         this.lastExplosionTime = now;
         this.lastExplosionPos = center;
         if (this.isWaveMode()) {
            this.spawnShockwave(center);
         } else {
            this.spawnScatter(center);
         }
      }
   }

   private void spawnShockwave(Vec3 center) {
      long now = System.currentTimeMillis();
      float dur = (float)this.lifetime.get().doubleValue();
      float maxR = (float)this.radius.get().doubleValue();
      synchronized (this.shockwaves) {
         this.shockwaves.add(new TNTBoom.ShockwaveData(center, now, dur, maxR));

         while (this.shockwaves.size() > 24) {
            this.shockwaves.remove(0);
         }
      }
   }

   private void spawnScatter(Vec3 center) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level != null) {
         long now = System.currentTimeMillis();
         int count = (int)Math.round(this.blockCount.get());
         float force = this.scatterForce.get().floatValue();
         float vBoost = this.verticalBoost.get().floatValue();
         float baseScaleVal = this.blockScale.get().floatValue();
         float rotSpeedVal = this.rotationSpeed.get().floatValue();
         float lifeMs = this.scatterLifetime.get().floatValue();
         List<BlockState> sampleStates = this.sampleBlocksAround(level, center);
         BlockPos originPos = BlockPos.containing(center);
         synchronized (this.shockwaves) {
            for (int i = 0; i < count; i++) {
               BlockState state = sampleStates.get(RANDOM.nextInt(sampleStates.size()));
               double angle = RANDOM.nextDouble() * Math.PI * 2.0;
               double elevationAngle = (RANDOM.nextDouble() * 0.4 + 0.15) * Math.PI;
               double speed = (0.35 + RANDOM.nextDouble() * 0.75) * force;
               double vx = Math.cos(angle) * Math.cos(elevationAngle) * speed;
               double vy = (Math.sin(elevationAngle) * speed + 0.12) * vBoost;
               double vz = Math.sin(angle) * Math.cos(elevationAngle) * speed;
               Vec3 spawnPos = new Vec3(
                  center.x + (RANDOM.nextDouble() - 0.5) * 0.6, center.y + RANDOM.nextDouble() * 0.5, center.z + (RANDOM.nextDouble() - 0.5) * 0.6
               );
               float rotX = RANDOM.nextFloat() * 360.0F;
               float rotY = RANDOM.nextFloat() * 360.0F;
               float rotZ = RANDOM.nextFloat() * 360.0F;
               float rxSpeed = (RANDOM.nextFloat() * 2.0F - 1.0F) * rotSpeedVal * 3.5F;
               float rySpeed = (RANDOM.nextFloat() * 2.0F - 1.0F) * rotSpeedVal * 3.5F;
               float rzSpeed = (RANDOM.nextFloat() * 2.0F - 1.0F) * rotSpeedVal * 3.5F;
               float blockScaleIndividual = baseScaleVal * (0.8F + RANDOM.nextFloat() * 0.4F);
               float blockLifetimeIndividual = lifeMs * (0.85F + RANDOM.nextFloat() * 0.3F);
               this.scatterBlocks
                  .add(
                     new TNTBoom.ScatterBlock(
                        spawnPos,
                        new Vec3(vx, vy, vz),
                        rotX,
                        rotY,
                        rotZ,
                        rxSpeed,
                        rySpeed,
                        rzSpeed,
                        blockScaleIndividual,
                        now,
                        blockLifetimeIndividual,
                        state,
                        originPos
                     )
                  );
            }

            while (this.scatterBlocks.size() > 300) {
               this.scatterBlocks.remove(0);
            }
         }
      }
   }

   private List<BlockState> sampleBlocksAround(ClientLevel level, Vec3 center) {
      if (this.blockSource.is("Только ТНТ")) {
         return List.of(Blocks.TNT.defaultBlockState());
      }

      if (this.blockSource.is("Случайные")) {
         return List.of(FALLBACK_BLOCKS);
      }

      List<BlockState> found = new ArrayList<>();
      int cx = Mth.floor(center.x);
      int cy = Mth.floor(center.y);
      int cz = Mth.floor(center.z);
      int sampleRadius = 4;
      MutableBlockPos mpos = new MutableBlockPos();

      for (int dx = -sampleRadius; dx <= sampleRadius; dx++) {
         for (int dy = -sampleRadius; dy <= sampleRadius; dy++) {
            for (int dz = -sampleRadius; dz <= sampleRadius; dz++) {
               if (dx * dx + dy * dy + dz * dz <= sampleRadius * sampleRadius) {
                  mpos.set(cx + dx, cy + dy, cz + dz);
                  BlockState state = level.getBlockState(mpos);
                  if (!state.isAir() && state.getRenderShape() == RenderShape.MODEL && state.blocksMotion()) {
                     found.add(state);
                     if (found.size() >= 32) {
                        break;
                     }
                  }
               }
            }

            if (found.size() >= 32) {
               break;
            }
         }

         if (found.size() >= 32) {
            break;
         }
      }

      if (found.isEmpty()) {
         for (int dy = 0; dy >= -10; dy--) {
            mpos.set(cx, cy + dy, cz);
            BlockState state = level.getBlockState(mpos);
            if (!state.isAir() && state.getRenderShape() == RenderShape.MODEL) {
               found.add(state);
               break;
            }
         }
      }

      return found.isEmpty() ? List.of(FALLBACK_BLOCKS) : found;
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (this.isEnabled() && this.isScatterMode() && !this.scatterBlocks.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         ClientLevel level = mc.level;
         if (level != null && mc.player != null) {
            Vec3 cameraPos = mc.gameRenderer.mainCamera().position();
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            long now = System.currentTimeMillis();
            boolean shrink = this.shrinkOnEnd.get();
            synchronized (this.shockwaves) {
               for (int i = 0; i < this.scatterBlocks.size(); i++) {
                  TNTBoom.ScatterBlock block = this.scatterBlocks.get(i);
                  if (!block.isExpired(now)) {
                     double rx = Mth.lerp(partialTick, block.prevPos.x, block.pos.x);
                     double ry = Mth.lerp(partialTick, block.prevPos.y, block.pos.y);
                     double rz = Mth.lerp(partialTick, block.prevPos.z, block.pos.z);
                     double dx = rx - cameraPos.x;
                     double dy = ry - cameraPos.y;
                     double dz = rz - cameraPos.z;
                     if (!(dx * dx + dy * dy + dz * dz > 65536.0)) {
                        float rotX = Mth.lerp(partialTick, block.prevRotX, block.rotX);
                        float rotY = Mth.lerp(partialTick, block.prevRotY, block.rotY);
                        float rotZ = Mth.lerp(partialTick, block.prevRotZ, block.rotZ);
                        float currentScale = block.baseScale;
                        if (shrink) {
                           float progress = block.progress(now);
                           if (progress > 0.65F) {
                              float fade = (progress - 0.65F) / 0.35F;
                              float eased = 1.0F - fade * fade;
                              currentScale *= eased;
                           }
                        }

                        if (!(currentScale <= 0.001F)) {
                           BlockPos currentBlockPos = BlockPos.containing(rx, ry, rz);
                           block.renderState.blockPos = currentBlockPos;
                           block.renderState.biome = level.getBiome(currentBlockPos);
                           block.renderState.cardinalLighting = level.cardinalLighting();
                           block.renderState.lightEngine = level.getLightEngine();
                           poseStack.pushPose();
                           poseStack.translate(rx - cameraPos.x, ry - cameraPos.y, rz - cameraPos.z);
                           poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
                           poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
                           poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
                           poseStack.scale(currentScale, currentScale, currentScale);
                           poseStack.translate(-0.5, -0.5, -0.5);
                           collector.submitMovingBlock(poseStack, block.renderState, 0);
                           poseStack.popPose();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void renderShader() {
      if (this.isEnabled() && this.isWaveMode()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && !this.shockwaves.isEmpty()) {
            long now = System.currentTimeMillis();
            float shaderTime = (float)(now % 1000000L) / 1000.0F;
            int fixedColor = this.themeColor.get() ? Theme.ACCENT : this.color.get();
            fixedColor = 0xFF000000 | fixedColor & 16777215;
            float strength = (float)this.distortionStrength.get().doubleValue() / 100.0F;
            float thickness = (float)this.waveThickness.get().doubleValue() / 100.0F;
            boolean chroma = this.chromatic.get();
            float shapeVal = 0.0F;
            if (this.shape.is("Сфера")) {
               shapeVal = 1.0F;
            } else if (this.shape.is("Кольцо + Купол")) {
               shapeVal = 2.0F;
            }

            if (this.renderer.beginDistortionFrame()) {
               synchronized (this.shockwaves) {
                  this.shockwaves.removeIf(w -> w.finished(now));

                  for (TNTBoom.ShockwaveData wave : this.shockwaves) {
                     if (!wave.finished(now)) {
                        float progress = wave.progress(now);
                        float easedRadius = wave.maxRadius * easeOutExplosion(progress);
                        float alpha = (1.0F - progress) * (1.0F - progress);
                        this.renderer
                           .renderShockwave(
                              wave.position, easedRadius, wave.maxRadius, progress, alpha, shaderTime, fixedColor, strength, thickness, shapeVal, chroma
                           );
                     }
                  }
               }
            }
         }
      }
   }

   private static float easeOutExplosion(float value) {
      float inverse = 1.0F - Math.clamp(value, 0.0F, 1.0F);
      return 1.0F - inverse * inverse * inverse * inverse * inverse;
   }

   private static final class ScatterBlock {
      Vec3 prevPos;
      Vec3 pos;
      Vec3 velocity;
      float prevRotX;
      float rotX;
      float rotSpeedX;
      float prevRotY;
      float rotY;
      float rotSpeedY;
      float prevRotZ;
      float rotZ;
      float rotSpeedZ;
      final float baseScale;
      final long createdAt;
      final float lifetimeMs;
      final BlockState blockState;
      final BlockPos originPos;
      final MovingBlockRenderState renderState = new MovingBlockRenderState();
      boolean onGround = false;

      ScatterBlock(
         Vec3 pos,
         Vec3 velocity,
         float rotX,
         float rotY,
         float rotZ,
         float rotSpeedX,
         float rotSpeedY,
         float rotSpeedZ,
         float baseScale,
         long createdAt,
         float lifetimeMs,
         BlockState blockState,
         BlockPos originPos
      ) {
         this.prevPos = pos;
         this.pos = pos;
         this.velocity = velocity;
         this.prevRotX = rotX;
         this.rotX = rotX;
         this.rotSpeedX = rotSpeedX;
         this.prevRotY = rotY;
         this.rotY = rotY;
         this.rotSpeedY = rotSpeedY;
         this.prevRotZ = rotZ;
         this.rotZ = rotZ;
         this.rotSpeedZ = rotSpeedZ;
         this.baseScale = baseScale;
         this.createdAt = createdAt;
         this.lifetimeMs = lifetimeMs;
         this.blockState = blockState;
         this.originPos = originPos;
         this.renderState.randomSeedPos = originPos;
         this.renderState.blockState = blockState;
      }

      boolean isExpired(long now) {
         return (float)(now - this.createdAt) >= this.lifetimeMs;
      }

      float progress(long now) {
         return Math.clamp((float)(now - this.createdAt) / this.lifetimeMs, 0.0F, 1.0F);
      }
   }

   private record ShockwaveData(Vec3 position, long createdAt, float lifetimeMs, float maxRadius) {
      private ShockwaveData {
      }

      float progress(long now) {
         return Math.clamp((float)(now - this.createdAt) / this.lifetimeMs, 0.0F, 1.0F);
      }

      boolean finished(long now) {
         return (float)(now - this.createdAt) >= this.lifetimeMs;
      }
   }
}
