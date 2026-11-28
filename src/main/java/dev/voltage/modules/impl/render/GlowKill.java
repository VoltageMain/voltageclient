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
import dev.voltage.gui.ClientSettings;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.WorldGlow;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class GlowKill extends Module {
   private static final Identifier DUMMY_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/glowkill_glow"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE = RenderType.create(
      "glowkill_glow", RenderSetup.builder(PIPELINE).withTexture("Sampler0", DUMMY_TEX).withTexture("Sampler2", DUMMY_TEX).sortOnUpload().createRenderSetup()
   );
   private static final float[][] BOXES = new float[][]{
      {-0.25F, 0.25F, 1.5F, 2.0F, -0.25F, 0.25F},
      {-0.25F, 0.25F, 0.75F, 1.5F, -0.125F, 0.125F},
      {-0.5F, -0.25F, 0.75F, 1.5F, -0.125F, 0.125F},
      {0.25F, 0.5F, 0.75F, 1.5F, -0.125F, 0.125F},
      {-0.25F, 0.0F, 0.0F, 0.75F, -0.125F, 0.125F},
      {0.0F, 0.25F, 0.0F, 0.75F, -0.125F, 0.125F}
   };
   private static final float[] BOX_WEIGHT = new float[]{0.3F, 0.24F, 0.12F, 0.12F, 0.11F, 0.11F};
   private final SliderSetting count = this.setting(new SliderSetting("Частиц", "Силуэт", 300.0, 60.0, 600.0, 10.0));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Силуэт", 0.09, 0.04, 0.2, 0.005));
   private final SliderSetting hover = this.setting(new SliderSetting("Парение", "Силуэт", 0.35, 0.0, 1.5, 0.05));
   private final SliderSetting assembleMs = this.setting(new SliderSetting("Сборка (мс)", "Растворение", 300.0, 0.0, 800.0, 25.0));
   private final SliderSetting holdMs = this.setting(new SliderSetting("Фигура (мс)", "Растворение", 250.0, 0.0, 1500.0, 25.0));
   private final SliderSetting fadeMs = this.setting(new SliderSetting("Растворение (мс)", "Растворение", 1400.0, 600.0, 3000.0, 50.0));
   private final ModeSetting dissolveMode = this.setting(new ModeSetting("Направление", "Растворение", "Снизу вверх", "Снизу вверх", "Сверху вниз", "Случайно"));
   private final SliderSetting scatter = this.setting(new SliderSetting("Разлёт", "Растворение", 1.0, 0.2, 2.5, 0.05));
   private final SliderSetting rise = this.setting(new SliderSetting("Восходение", "Растворение", 0.45, 0.0, 1.5, 0.05));
   private final BooleanSetting theme = this.setting(new BooleanSetting("Цвет от темы", "Вид", true));
   private final ColorSetting color1 = this.setting(new ColorSetting("Цвет 1", "Вид", ColorUtil.rgb(90, 180, 255)).visibleWhen(() -> !this.theme.get()));
   private final ColorSetting color2 = this.setting(new ColorSetting("Цвет 2", "Вид", ColorUtil.rgb(70, 110, 255)).visibleWhen(() -> !this.theme.get()));
   private final Map<Integer, GlowKill.Tracked> tracked = new ConcurrentHashMap<>();
   private final List<GlowKill.Silhouette> silhouettes = new CopyOnWriteArrayList<>();
   private final Random random = new Random();

   public GlowKill() {
      super("GlowKill", "При убийстве убитый растворяется в облаке глоу-частиц, повторяющего его модель.", Category.VISUALS, "Эффекты");
   }

   @Override
   protected void onEnable() {
      this.tracked.clear();
      this.silhouettes.clear();
   }

   @Override
   protected void onDisable() {
      this.tracked.clear();
      this.silhouettes.clear();
   }

   @Override
   public void onAttack(Entity entity) {
      if (entity instanceof LivingEntity living && living.isAlive()) {
         this.tracked.put(living.getId(), new GlowKill.Tracked(living, System.currentTimeMillis()));
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         this.tracked.clear();
         this.silhouettes.clear();
      } else {
         long now = System.currentTimeMillis();
         Iterator<GlowKill.Tracked> it = this.tracked.values().iterator();

         while (it.hasNext()) {
            GlowKill.Tracked t = it.next();
            if (!t.entity.isRemoved()) {
               t.snapshot();
            }

            if (t.entity.isDeadOrDying() || t.entity.getHealth() <= 0.0F || t.entity.isRemoved()) {
               this.spawn(t, now);
               it.remove();
            } else if (now - t.attackedAt > 3200L) {
               it.remove();
            }
         }

         this.silhouettes.removeIf(s -> now > s.dieAt);
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.tracked.isEmpty() && packet instanceof ClientboundEntityEventPacket event && event.getEventId() == 3) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            Entity entity = event.getEntity(mc.level);
            if (entity != null) {
               GlowKill.Tracked t = this.tracked.remove(entity.getId());
               if (t != null) {
                  this.spawn(t, System.currentTimeMillis());
               }
            }
         }
      }
   }

   private void spawn(GlowKill.Tracked t, long now) {
      int total = Math.clamp(this.count.get().intValue(), 10, 800);
      List<GlowKill.Particle> particles = new ArrayList<>(total);
      float scatterScale = this.scatter.get().floatValue();
      float scale = t.baby ? 0.5F : 1.0F;
      List<GlowKill.CubeShape> cubes = new ArrayList<>();
      float modelTop = this.collectModelCubes(t.entity, cubes);
      if (modelTop > 0.0F) {
         this.spawnFromModel(t, cubes, modelTop, particles, total, scatterScale, scale);
      } else {
         this.spawnHumanoid(t, particles, total, scatterScale, scale);
      }

      long fade = this.fadeMs.get().longValue();
      long pre = this.assembleMs.get().longValue() + this.holdMs.get().longValue() + 420L;
      this.silhouettes.add(new GlowKill.Silhouette(now, now + pre + fade + 300L, particles));

      while (this.silhouettes.size() > 3) {
         this.silhouettes.remove(0);
      }
   }

   private float collectModelCubes(LivingEntity entity, List<GlowKill.CubeShape> out) {
      try {
         if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?, ?> living) {
            ModelPart root = living.getModel().root();
            float[] top = new float[]{0.0F};
            root.visit(new PoseStack(), (pose, name, index, cube) -> {
               float dx = cube.maxX - cube.minX;
               float dy = cube.maxY - cube.minY;
               float dz = cube.maxZ - cube.minZ;
               if (!(dx <= 0.0F) && !(dy <= 0.0F) && !(dz <= 0.0F)) {
                  Vector3f corner = new Vector3f((cube.minX + cube.maxX) * 0.5F / 16.0F, cube.minY / 16.0F, (cube.minZ + cube.maxZ) * 0.5F / 16.0F);
                  pose.pose().transformPosition(corner);
                  float cubeTop = 1.501F - corner.y;
                  if (cubeTop > top[0]) {
                     top[0] = cubeTop;
                  }

                  out.add(new GlowKill.CubeShape(new Matrix4f(pose.pose()), cube, dx * dy * dz));
               }
            });
            return top[0];
         } else {
            return 0.0F;
         }
      } catch (Throwable ignored) {
         return 0.0F;
      }
   }

   private void spawnFromModel(
      GlowKill.Tracked t, List<GlowKill.CubeShape> cubes, float modelTop, List<GlowKill.Particle> particles, int total, float scatterScale, float scale
   ) {
      float volumeTotal = 0.0F;

      for (GlowKill.CubeShape c : cubes) {
         volumeTotal += c.volume();
      }

      float beta = (float)Math.toRadians(180.0 - t.yaw);
      float cos = Mth.cos(beta);
      float sin = Mth.sin(beta);
      float hover = this.hover.get().floatValue();

      for (int i = 0; i < total; i++) {
         GlowKill.CubeShape shape = this.pickCube(cubes, volumeTotal);
         Vec3 u = this.sampleCube(shape.cube());
         Vector3f v = new Vector3f((float)u.x / 16.0F, (float)u.y / 16.0F, (float)u.z / 16.0F);
         shape.matrix().transformPosition(v);
         float flip = -v.x;
         float up = 1.501F - v.y;
         float fwd = v.z;
         Vec3 base = new Vec3(t.feet.x + scale * (flip * cos + fwd * sin), t.feet.y + hover + scale * up, t.feet.z + scale * (-flip * sin + fwd * cos));
         this.addParticle(particles, base, Math.clamp(up / modelTop, 0.0F, 1.0F), scatterScale);
      }
   }

   private void spawnHumanoid(GlowKill.Tracked t, List<GlowKill.Particle> particles, int total, float scatterScale, float scale) {
      float yawRad = (float)Math.toRadians(t.yaw);
      float cos = Mth.cos(yawRad);
      float sin = Mth.sin(yawRad);
      float hover = this.hover.get().floatValue();

      for (int i = 0; i < total; i++) {
         Vec3 m = this.samplePoint(BOXES[this.pickBox()]).scale(scale);
         Vec3 base = new Vec3(t.feet.x + m.x * cos - m.z * sin, t.feet.y + hover + m.y, t.feet.z + m.x * sin + m.z * cos);
         this.addParticle(particles, base, Math.clamp((float)m.y * 0.5F, 0.0F, 1.0F), scatterScale);
      }
   }

   private void addParticle(List<GlowKill.Particle> particles, Vec3 base, float heightFrac, float scatterScale) {
      double angle = this.random.nextDouble() * (float) (Math.PI * 2);
      double flat = 0.55 + this.random.nextDouble() * 0.45;
      Vec3 dir = new Vec3(Math.cos(angle) * flat, 0.18 + this.random.nextDouble() * 0.5, Math.sin(angle) * flat).normalize();
      double a2 = this.random.nextDouble() * (float) (Math.PI * 2);
      Vec3 from = new Vec3(Math.cos(a2), (this.random.nextDouble() - 0.35) * 1.4, Math.sin(a2)).normalize().scale(0.35 + this.random.nextDouble() * 0.55);

      float frac = switch (this.dissolveMode.get()) {
         case "Снизу вверх" -> heightFrac;
         case "Сверху вниз" -> 1.0F - heightFrac;
         default -> this.random.nextFloat();
      };
      particles.add(
         new GlowKill.Particle(
            base,
            from,
            dir,
            (1.2F + this.random.nextFloat() * 1.6F) * scatterScale,
            (long)(frac * 300.0F + this.random.nextInt(120)),
            this.size.get().floatValue() * (0.7F + this.random.nextFloat() * 0.6F),
            this.random.nextFloat() * (float) (Math.PI * 2),
            this.random.nextFloat()
         )
      );
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && !this.silhouettes.isEmpty()) {
         Vec3 cam = mc.gameRenderer.mainCamera().position();
         long now = System.currentTimeMillis();
         long assemble = this.assembleMs.get().longValue();
         long hold = this.holdMs.get().longValue();
         long fade = this.fadeMs.get().longValue();
         float riseSpeed = this.rise.get().floatValue();
         stack.pushPose();
         stack.translate(-cam.x, -cam.y, -cam.z);
         collector.submitCustomGeometry(stack, TYPE, (pose, out) -> {
            Matrix4f matrix = pose.pose();

            for (GlowKill.Silhouette s : this.silhouettes) {
               if (now > s.born) {
                  for (GlowKill.Particle p : s.particles) {
                     this.emit(matrix, out, s, p, cam, now, assemble, hold, fade, riseSpeed);
                  }
               }
            }
         });
         if (!ClientSettings.fpsBoost()) {
            collector.submitCustomGeometry(stack, WorldGlow.SURFACE_TYPE, (pose, out) -> {
               Matrix4f matrix = pose.pose();

               for (GlowKill.Silhouette s : this.silhouettes) {
                  if (now > s.born && !s.particles.isEmpty()) {
                     GlowKill.Particle p0 = s.particles.get(0);
                     long age = now - s.born;
                     float formT = assemble > 0L ? Math.clamp((float)age / (float)assemble, 0.0F, 1.0F) : 1.0F;
                     float fadeFrac = Math.clamp((float)(s.dieAt - now) / (float)Math.max(1L, fade), 0.0F, 1.0F);
                     float glowAlpha = formT * fadeFrac;
                     if (glowAlpha > 0.01F) {
                        int c = this.color(0.5F);
                        WorldGlow.emitSurfaceGlow(matrix, out, mc.level, p0.base(), 2.8F, c, glowAlpha * 0.75F);
                     }
                  }
               }
            });
         }

         stack.popPose();
      }
   }

   private void emit(
      Matrix4f matrix, VertexConsumer out, GlowKill.Silhouette s, GlowKill.Particle p, Vec3 cam, long now, long assemble, long hold, long fade, float riseSpeed
   ) {
      long age = now - s.born;
      float formT = assemble > 0L ? Math.clamp((float)age / (float)assemble, 0.0F, 1.0F) : 1.0F;
      float form = formT * formT * (3.0F - 2.0F * formT);
      long dissolveAt = assemble + hold + p.delay;
      float td = Math.max(0.0F, (float)(age - dissolveAt)) / 1000.0F;
      float travel = p.speed * (0.18F * td + 0.42F * td * td);
      double px = p.base.x + p.from.x * (1.0F - form) + p.dir.x * travel;
      double py = p.base.y + p.from.y * (1.0F - form) + p.dir.y * travel + riseSpeed * td;
      double pz = p.base.z + p.from.z * (1.0F - form) + p.dir.z * travel;
      px += 0.012 * Math.sin(now * 0.0028 + p.phase);
      py += 0.014 * Math.sin(now * 0.0032 + p.phase * 1.7);
      pz += 0.012 * Math.cos(now * 0.0025 + p.phase * 2.3);
      float x = Math.clamp(((float)(age - dissolveAt) + (float)p.delay * 0.6F) / (float)fade, 0.0F, 1.0F);
      float q = 1.0F - x;
      float alpha = form * (q * q * (3.0F - 2.0F * q));
      if (!(alpha <= 0.02F)) {
         alpha *= 0.9F + 0.1F * (float)Math.sin(now * 0.011 + p.phase);
         float half = p.size * (1.0F + 1.4F * x);
         Vec3 world = new Vec3(px, py, pz);
         Vec3 rel = world.subtract(cam);
         int base = this.color(p.seed);
         if (ClientSettings.fpsBoost()) {
            emitGlow(matrix, out, world, rel, half * 0.55F, additive(ColorUtil.lerp(base, 16777215, 0.45F), alpha * 0.95F));
         } else {
            emitGlow(matrix, out, world, rel, half * 2.2F, additive(base, alpha * 0.3F));
            emitGlow(matrix, out, world, rel, half * 1.15F, additive(base, alpha * 0.6F));
            emitGlow(matrix, out, world, rel, half * 0.55F, additive(ColorUtil.lerp(base, 16777215, 0.45F), alpha * 0.95F));
         }
      }
   }

   private int color(float seed) {
      if (this.theme.get()) {
         int accent = Theme.ACCENT;
         if ((accent >>> 24 & 0xFF) == 0) {
            accent = ColorUtil.withAlpha(accent, 255);
         }

         return accent;
      } else {
         return ColorUtil.lerp(this.color1.get(), this.color2.get(), seed);
      }
   }

   private Vec3 sampleCube(Cube c) {
      float x = c.minX + (c.maxX - c.minX) * this.random.nextFloat();
      float y = c.minY + (c.maxY - c.minY) * this.random.nextFloat();
      float z = c.minZ + (c.maxZ - c.minZ) * this.random.nextFloat();
      if (this.random.nextFloat() < 0.6F) {
         float ax = (c.maxY - c.minY) * (c.maxZ - c.minZ);
         float ay = (c.maxX - c.minX) * (c.maxZ - c.minZ);
         float az = (c.maxX - c.minX) * (c.maxY - c.minY);
         float pick = this.random.nextFloat() * 2.0F * (ax + ay + az);
         if (pick < 2.0F * ax) {
            x = this.random.nextBoolean() ? c.minX : c.maxX;
         } else if (pick < 2.0F * (ax + ay)) {
            y = this.random.nextBoolean() ? c.minY : c.maxY;
         } else {
            z = this.random.nextBoolean() ? c.minZ : c.maxZ;
         }
      }

      return new Vec3(x, y, z);
   }

   private GlowKill.CubeShape pickCube(List<GlowKill.CubeShape> cubes, float volumeTotal) {
      float pick = this.random.nextFloat() * volumeTotal;

      for (GlowKill.CubeShape c : cubes) {
         pick -= c.volume();
         if (pick <= 0.0F) {
            return c;
         }
      }

      return cubes.get(cubes.size() - 1);
   }

   private Vec3 samplePoint(float[] b) {
      double x = b[0] + (b[1] - b[0]) * this.random.nextDouble();
      double y = b[2] + (b[3] - b[2]) * this.random.nextDouble();
      double z = b[4] + (b[5] - b[4]) * this.random.nextDouble();
      if (this.random.nextFloat() < 0.62F) {
         float dx = b[1] - b[0];
         float dy = b[3] - b[2];
         float dz = b[5] - b[4];
         float ax = dy * dz;
         float ay = dx * dz;
         float az = dx * dy;
         float pick = this.random.nextFloat() * 2.0F * (ax + ay + az);
         if (pick < 2.0F * ax) {
            x = this.random.nextBoolean() ? b[0] : b[1];
         } else if (pick < 2.0F * (ax + ay)) {
            y = this.random.nextBoolean() ? b[2] : b[3];
         } else {
            z = this.random.nextBoolean() ? b[4] : b[5];
         }
      }

      return new Vec3(x, y, z);
   }

   private int pickBox() {
      float pick = this.random.nextFloat();

      for (int i = 0; i < BOX_WEIGHT.length; i++) {
         pick -= BOX_WEIGHT[i];
         if (pick <= 0.0F) {
            return i;
         }
      }

      return 0;
   }

   private static void emitGlow(Matrix4f matrix, VertexConsumer consumer, Vec3 world, Vec3 rel, float half, int color) {
      Vec3 view = rel.lengthSqr() < 1.0E-7 ? new Vec3(0.0, 0.0, 1.0) : rel.scale(-1.0).normalize();
      Vec3 right = view.cross(new Vec3(0.0, 1.0, 0.0));
      if (right.lengthSqr() < 1.0E-7) {
         right = new Vec3(1.0, 0.0, 0.0);
      } else {
         right = right.normalize();
      }

      Vec3 up = right.cross(view).normalize();
      Vec3 horizontal = right.scale(half);
      Vec3 vertical = up.scale(half);
      vertex(matrix, consumer, world.subtract(horizontal).add(vertical), 0.0F, 0.0F, color);
      vertex(matrix, consumer, world.add(horizontal).add(vertical), 1.0F, 0.0F, color);
      vertex(matrix, consumer, world.add(horizontal).subtract(vertical), 1.0F, 1.0F, color);
      vertex(matrix, consumer, world.subtract(horizontal).subtract(vertical), 0.0F, 1.0F, color);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer c, Vec3 pos, float u, float v, int color) {
      c.addVertex(matrix, (float)pos.x, (float)pos.y, (float)pos.z)
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24 & 0xFF)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static int additive(int color, float strength) {
      strength = Math.max(0.0F, Math.min(1.35F, strength));
      return ColorUtil.rgba(
         Math.min(255, Math.round((color >> 16 & 0xFF) * strength)),
         Math.min(255, Math.round((color >> 8 & 0xFF) * strength)),
         Math.min(255, Math.round((color & 0xFF) * strength)),
         255
      );
   }

   static {
      AfterTerrainTypes.register(TYPE);
   }

   private record CubeShape(Matrix4f matrix, Cube cube, float volume) {
      private CubeShape {
      }
   }

   private record Particle(
      Vec3 base,
      Vec3 from,
      Vec3 dir,
      float speed,
      long delay,
      float size,
      float phase,
      float seed
   ) {
      private Particle {
      }
   }

   private static final class Silhouette {
      private final long born;
      private final long dieAt;
      private final List<GlowKill.Particle> particles;

      private Silhouette(long born, long dieAt, List<GlowKill.Particle> particles) {
         this.born = born;
         this.dieAt = dieAt;
         this.particles = particles;
      }
   }

   private static final class Tracked {
      private final LivingEntity entity;
      private final long attackedAt;
      private Vec3 feet;
      private float yaw;
      private boolean baby;

      private Tracked(LivingEntity entity, long attackedAt) {
         this.entity = entity;
         this.attackedAt = attackedAt;
         this.snapshot();
      }

      private void snapshot() {
         this.feet = this.entity.position();
         this.yaw = this.entity.yBodyRot;
         this.baby = this.entity.isBaby();
      }
   }
}
