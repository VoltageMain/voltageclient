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
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class Bubbles extends Module {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline SHELL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/bubble_shell"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/bubble_shell"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/bubble_shell"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType SHELL = RenderType.create(
      "voltage_bubble_shell",
      RenderSetup.builder(SHELL_PIPELINE).withTexture("Sampler0", WHITE).withTexture("Sampler2", WHITE).sortOnUpload().createRenderSetup()
   );
   private static final long POP_TIME_MS = 420L;
   private final SliderSetting count = this.setting(new SliderSetting("Количество", "Основное", 12.0, 1.0, 40.0, 1.0));
   private final SliderSetting radius = this.setting(new SliderSetting("Размер", "Основное", 0.52, 0.18, 1.35, 0.01));
   private final SliderSetting lifetime = this.setting(new SliderSetting("Время жизни", "Анимация", 7.0, 2.0, 18.0, 0.5));
   private final SliderSetting distance = this.setting(new SliderSetting("Радиус появления", "Основное", 9.0, 3.0, 22.0, 0.5));
   private final BooleanSetting collisions = this.setting(new BooleanSetting("Коллизия с блоками", "Физика", true));
   private final List<Bubbles.Bubble> bubbles = new ArrayList<>();
   private final List<Bubbles.Droplet> droplets = new ArrayList<>();
   private final Random random = new Random();
   private long nextSpawn;

   public Bubbles() {
      super("Bubbles", "Живые 3D-пузыри: переливаются, деформируются и лопаются.", Category.VISUALS, "Декор");
   }

   @Override
   protected void onEnable() {
      synchronized (this.bubbles) {
         this.bubbles.clear();
         this.droplets.clear();
      }

      this.nextSpawn = 0L;
   }

   @Override
   protected void onDisable() {
      synchronized (this.bubbles) {
         this.bubbles.clear();
         this.droplets.clear();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         long now = System.currentTimeMillis();
         Vec3 playerPos = player.position();
         synchronized (this.bubbles) {
            for (Bubbles.Bubble bubble : this.bubbles) {
               bubble.tick(now);
               if (!bubble.burstCreated && now >= bubble.popAt) {
                  bubble.burstCreated = true;
                  this.burst(bubble, now);
               }
            }

            this.bubbles.removeIf(bubble -> now >= bubble.popAt + 420L || bubble.position.distanceToSqr(playerPos) > 2025.0);

            for (Bubbles.Droplet d : this.droplets) {
               d.tick();
            }

            this.droplets.removeIf(dx -> now >= dx.dieAt);
            int target = this.count.get().intValue();

            while (this.bubbles.size() > target) {
               this.bubbles.remove(this.bubbles.size() - 1);
            }

            if (this.bubbles.size() < target && now >= this.nextSpawn) {
               this.spawn(playerPos, now);
               this.nextSpawn = now + 90L + this.random.nextInt(180);
            }
         }
      } else {
         synchronized (this.bubbles) {
            this.bubbles.clear();
            this.droplets.clear();
         }
      }
   }

   private void spawn(Vec3 center, long now) {
      double range = this.distance.get();
      double angle = this.random.nextDouble() * (float) (Math.PI * 2);
      double d = 1.5 + Math.sqrt(this.random.nextDouble()) * Math.max(0.5, range - 1.5);
      Vec3 pos = center.add(Math.cos(angle) * d, 0.4 + this.random.nextDouble() * 3.2, Math.sin(angle) * d);

      for (int i = 0; i < 10 && this.collisions.get() && !this.free(pos, 0.25); i++) {
         angle = this.random.nextDouble() * (float) (Math.PI * 2);
         d = 1.5 + Math.sqrt(this.random.nextDouble()) * Math.max(0.5, range - 1.5);
         pos = center.add(Math.cos(angle) * d, 0.5 + this.random.nextDouble() * 4.0, Math.sin(angle) * d);
      }

      float size = (float)(this.radius.get() * (0.72 + this.random.nextDouble() * 0.58));
      long life = (long)(this.lifetime.get() * 1000.0 * (0.72 + this.random.nextDouble() * 0.55));
      Vec3 velocity = new Vec3((this.random.nextDouble() - 0.5) * 0.018, 0.018 + this.random.nextDouble() * 0.018, (this.random.nextDouble() - 0.5) * 0.018);
      this.bubbles.add(new Bubbles.Bubble(pos, velocity, size, now, now + life, this.random.nextFloat() * 100.0F, this.random.nextInt()));
   }

   private void burst(Bubbles.Bubble b, long now) {
      int pieces = 16 + this.random.nextInt(9);

      for (int i = 0; i < pieces; i++) {
         double y = this.random.nextDouble() * 2.0 - 1.0;
         double a = this.random.nextDouble() * (float) (Math.PI * 2);
         double h = Math.sqrt(Math.max(0.0, 1.0 - y * y));
         Vec3 normal = new Vec3(Math.cos(a) * h, y, Math.sin(a) * h);
         int color = filmColor(this.random.nextFloat(), 0.9F, 220);
         this.droplets
            .add(
               new Bubbles.Droplet(
                  b.position.add(normal.scale(b.size)),
                  normal.scale(0.035 + this.random.nextDouble() * 0.055).add(b.velocity),
                  now + 350L + this.random.nextInt(350),
                  color,
                  0.035F + this.random.nextFloat() * 0.045F
               )
            );
      }
   }

   private boolean free(Vec3 p, double r) {
      Minecraft mc = Minecraft.getInstance();
      return mc.level != null && mc.level.noCollision(new AABB(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r));
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.mainCamera();
      if (camera != null) {
         Vec3 cam = camera.position();
         long now = System.currentTimeMillis();
         float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         if (!this.bubbles.isEmpty() || !this.droplets.isEmpty()) {
            collector.submitCustomGeometry(stack, SHELL, (pose, out) -> {
               Matrix4f matrix = pose.pose();

               for (Bubbles.Bubble b : this.bubbles) {
                  emitBubble(matrix, out, b, cam, now, partialTick);
               }

               for (Bubbles.Droplet d : this.droplets) {
                  float visibility = Math.clamp((float)(d.dieAt - now) / 500.0F, 0.0F, 1.0F);
                  float phase = (d.color & 0xFF) / 255.0F;
                  emitBillboard(matrix, out, d.interpolated(partialTick).subtract(cam), d.size * (0.55F + visibility * 0.45F), phase, 0.0F, visibility, true);
               }
            });
         }
      }
   }

   private static void emitBubble(Matrix4f matrix, VertexConsumer out, Bubbles.Bubble b, Vec3 cam, long now, float partialTick) {
      float age = (float)(now - b.born) / 1000.0F;
      float appear = smooth(Math.clamp(age / 0.55F, 0.0F, 1.0F));
      float pop = Math.clamp((float)(now - b.popAt) / 420.0F, 0.0F, 1.0F);
      float pulse = 1.0F + 0.018F * (float)Math.sin(age * 1.7F + b.phase);
      float baseRadius = b.size * (0.58F + 0.42F * appear) * (1.0F + pop * 0.16F) * pulse;
      Vec3 rel = b.interpolated(partialTick).subtract(cam);
      float phase = (b.phase * 0.017F + age * 0.025F) % 1.0F;
      emitBillboard(matrix, out, rel, baseRadius, phase, pop, appear, false);
   }

   private static int filmColor(float phase, float strength, int alpha) {
      float a = phase * (float) (Math.PI * 2);
      int r = Math.clamp(Math.round(185.0F + 70.0F * (float)Math.sin(a)), 0, 255);
      int g = Math.clamp(Math.round(205.0F + 50.0F * (float)Math.sin(a + 2.094)), 0, 255);
      int b = Math.clamp(Math.round(220.0F + 35.0F * (float)Math.sin(a + 4.188)), 0, 255);
      r = Math.round(235.0F + (r - 235) * strength);
      g = Math.round(240.0F + (g - 240) * strength);
      b = Math.round(245.0F + (b - 245) * strength);
      return alpha << 24 | r << 16 | g << 8 | b;
   }

   private static float smooth(float t) {
      return t * t * (3.0F - 2.0F * t);
   }

   private static void emitBillboard(Matrix4f m, VertexConsumer c, Vec3 center, float size, float phase, float pop, float appear, boolean droplet) {
      Vec3 view = center.lengthSqr() < 1.0E-7 ? new Vec3(0.0, 0.0, 1.0) : center.scale(-1.0).normalize();
      Vec3 right = view.cross(new Vec3(0.0, 1.0, 0.0));
      if (right.lengthSqr() < 1.0E-7) {
         right = new Vec3(1.0, 0.0, 0.0);
      } else {
         right = right.normalize();
      }

      Vec3 up = right.cross(view).normalize();
      Vec3 r = right.scale(size);
      Vec3 u = up.scale(size);
      int params = 0xFF000000
         | Math.clamp(Math.round(phase * 255.0F), 0, 255) << 16
         | Math.clamp(Math.round(pop * 255.0F), 0, 255) << 8
         | Math.clamp(Math.round(appear * 255.0F), 0, 255);
      vertex(m, c, center.subtract(r).add(u), 0.0F, 0.0F, params, droplet);
      vertex(m, c, center.add(r).add(u), 1.0F, 0.0F, params, droplet);
      vertex(m, c, center.add(r).subtract(u), 1.0F, 1.0F, params, droplet);
      vertex(m, c, center.subtract(r).subtract(u), 0.0F, 1.0F, params, droplet);
   }

   private static void vertex(Matrix4f m, VertexConsumer c, Vec3 p, float u, float v, int color, boolean droplet) {
      c.addVertex(m, (float)p.x, (float)p.y, (float)p.z)
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, 255)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, droplet ? -1.0F : 1.0F);
   }

   private final class Bubble {
      private Vec3 previousPosition;
      private Vec3 position;
      private Vec3 velocity;
      private final float size;
      private final float phase;
      private final long born;
      private long popAt;
      private final int seed;
      private boolean burstCreated;

      private Bubble(Vec3 p, Vec3 v, float size, long born, long popAt, float phase, int seed) {
         this.previousPosition = p;
         this.position = p;
         this.velocity = v;
         this.size = size;
         this.born = born;
         this.popAt = popAt;
         this.phase = phase;
         this.seed = seed;
      }

      private void tick(long now) {
         this.previousPosition = this.position;
         if (now >= this.popAt) {
            this.velocity = this.velocity.scale(0.92);
         } else {
            double t = (now - this.born) / 1000.0 + this.phase;
            Vec3 wind = new Vec3(Math.sin(t * 0.71 + this.seed * 0.001) * 0.0018, 0.0, Math.cos(t * 0.59 - this.seed * 0.001) * 0.0018);
            this.velocity = this.velocity.add(wind).multiply(0.985, 0.995, 0.985);
            this.velocity = new Vec3(
               Mth.clamp(this.velocity.x, -0.045, 0.045), Mth.clamp(this.velocity.y + 5.5E-4, 0.012, 0.052), Mth.clamp(this.velocity.z, -0.045, 0.045)
            );
            Vec3 next = this.position.add(this.velocity);
            if (Bubbles.this.collisions.get()) {
               double r = this.size * 0.72;
               boolean bx = !Bubbles.this.free(this.position.add(this.velocity.x, 0.0, 0.0), r);
               boolean by = !Bubbles.this.free(this.position.add(0.0, this.velocity.y, 0.0), r);
               boolean bz = !Bubbles.this.free(this.position.add(0.0, 0.0, this.velocity.z), r);
               if (bx) {
                  this.velocity = new Vec3(-this.velocity.x * 0.55, this.velocity.y, this.velocity.z);
               }

               if (by) {
                  this.velocity = new Vec3(this.velocity.x, -this.velocity.y * 0.35, this.velocity.z);
                  if (this.velocity.y > 0.0) {
                     this.popAt = Math.min(this.popAt, now + 250L + Bubbles.this.random.nextInt(500));
                  }
               }

               if (bz) {
                  this.velocity = new Vec3(this.velocity.x, this.velocity.y, -this.velocity.z * 0.55);
               }

               next = this.position.add(bx ? 0.0 : this.velocity.x, by ? 0.0 : this.velocity.y, bz ? 0.0 : this.velocity.z);
            }

            this.position = next;
         }
      }

      private Vec3 interpolated(float partialTick) {
         return this.previousPosition.lerp(this.position, Math.clamp(partialTick, 0.0F, 1.0F));
      }
   }

   private static final class Droplet {
      private Vec3 previousPosition;
      private Vec3 position;
      private Vec3 velocity;
      private final long dieAt;
      private final int color;
      private final float size;

      private Droplet(Vec3 p, Vec3 v, long dieAt, int color, float size) {
         this.previousPosition = p;
         this.position = p;
         this.velocity = v;
         this.dieAt = dieAt;
         this.color = color;
         this.size = size;
      }

      private void tick() {
         this.previousPosition = this.position;
         this.position = this.position.add(this.velocity);
         this.velocity = this.velocity.multiply(0.96, 0.94, 0.96).add(0.0, -0.002, 0.0);
      }

      private Vec3 interpolated(float partialTick) {
         return this.previousPosition.lerp(this.position, Math.clamp(partialTick, 0.0F, 1.0F));
      }
   }
}
