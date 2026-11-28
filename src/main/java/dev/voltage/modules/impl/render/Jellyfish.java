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

public final class Jellyfish extends Module {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/jellyfish"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType TYPE = RenderType.create(
      "voltage_jellyfish", RenderSetup.builder(PIPELINE).withTexture("Sampler0", WHITE).withTexture("Sampler2", WHITE).sortOnUpload().createRenderSetup()
   );
   private final SliderSetting count = this.setting(new SliderSetting("Количество", "Основное", 8.0, 1.0, 24.0, 1.0));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 0.55, 0.12, 1.45, 0.01));
   private final SliderSetting distance = this.setting(new SliderSetting("Радиус", "Основное", 14.0, 5.0, 30.0, 1.0));
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Анимация", 1.0, 0.35, 2.2, 0.05));
   private final BooleanSetting glow = this.setting(new BooleanSetting("Свечение", "Вид", true));
   private final List<Jellyfish.Jelly> jellies = new ArrayList<>();
   private final Random random = new Random();

   public Jellyfish() {
      super("Jellyfish", "Живые 3D-медузы с анимированными щупальцами и коллизией мира.", Category.VISUALS, "Декор");
   }

   @Override
   protected void onEnable() {
      synchronized (this.jellies) {
         this.jellies.clear();
      }
   }

   @Override
   protected void onDisable() {
      synchronized (this.jellies) {
         this.jellies.clear();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         Vec3 center = player.position().add(0.0, 1.5, 0.0);
         synchronized (this.jellies) {
            this.jellies.forEach(j -> j.tick(center));
            double despawn = this.distance.get() + 18.0;
            this.jellies.removeIf(j -> j.position.distanceToSqr(center) > despawn * despawn);
            int target = this.count.get().intValue();

            while (this.jellies.size() > target) {
               this.jellies.remove(this.jellies.size() - 1);
            }

            while (this.jellies.size() < target) {
               this.spawn(center);
            }
         }
      } else {
         synchronized (this.jellies) {
            this.jellies.clear();
         }
      }
   }

   private void spawn(Vec3 center) {
      float scale = (float)(this.size.get() * (0.78 + this.random.nextDouble() * 0.45));
      Vec3 pos = center;

      for (int attempt = 0; attempt < 30; attempt++) {
         double angle = this.random.nextDouble() * (float) (Math.PI * 2);
         double range = 3.5 + this.random.nextDouble() * Math.max(1.0, this.distance.get() - 3.5);
         Vec3 candidate = center.add(Math.cos(angle) * range, -0.5 + this.random.nextDouble() * 7.0, Math.sin(angle) * range);
         if (free(candidate, scale)) {
            pos = candidate;
            break;
         }
      }

      double heading = this.random.nextDouble() * (float) (Math.PI * 2);
      Vec3 velocity = new Vec3(Math.cos(heading) * 0.025, (this.random.nextDouble() - 0.45) * 0.012, Math.sin(heading) * 0.025);
      this.jellies
         .add(new Jellyfish.Jelly(pos, velocity, scale, this.random.nextFloat() * (float) (Math.PI * 2), this.random.nextFloat() * (float) (Math.PI * 2)));
   }

   private static boolean free(Vec3 p, float s) {
      Minecraft mc = Minecraft.getInstance();
      double r = s * 0.76;
      double down = s * 1.62;
      double up = s * 0.74;
      return mc.level != null && mc.level.noCollision(new AABB(p.x - r, p.y - down, p.z - r, p.x + r, p.y + up, p.z + r));
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (!this.jellies.isEmpty() && mc.level != null) {
         Camera camera = mc.gameRenderer.mainCamera();
         Vec3 cam = camera.position();
         float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         float time = (float)(System.currentTimeMillis() % 1000000L) / 1000.0F * this.speed.get().floatValue();
         collector.submitCustomGeometry(stack, TYPE, (pose, out) -> {
            Matrix4f matrix = pose.pose();

            for (Jellyfish.Jelly jelly : this.jellies) {
               this.renderJelly(matrix, out, jelly, jelly.interpolated(partial).subtract(cam), time);
            }
         });
      }
   }

   private void renderJelly(Matrix4f m, VertexConsumer out, Jellyfish.Jelly j, Vec3 origin, float time) {
      boolean detailed = origin.lengthSqr() < 144.0 && j.scale >= 0.25F;
      int sides = detailed ? 24 : 16;
      int rings = detailed ? 9 : 6;
      float pulse = 0.5F + 0.5F * Mth.sin(time * 2.7F + j.phase);
      float squash = 1.0F - pulse * 0.075F;
      float flare = 1.0F + pulse * 0.055F;

      for (int ring = 0; ring < rings; ring++) {
         float v0 = (float)ring / rings;
         float v1 = (ring + 1.0F) / rings;
         float a0 = v0 * 1.82F;
         float a1 = v1 * 1.82F;
         float r0 = j.scale * (float)Math.pow(Mth.sin(a0), 0.82) * flare;
         float r1 = j.scale * (float)Math.pow(Mth.sin(a1), 0.82) * flare;
         float y0 = j.scale * (0.72F * Mth.cos(a0) * squash - 0.035F);
         float y1 = j.scale * (0.72F * Mth.cos(a1) * squash - 0.035F);
         int alpha0 = 226 + Math.round(v0 * 20.0F);
         int alpha1 = 226 + Math.round(v1 * 20.0F);

         for (int side = 0; side < sides; side++) {
            float t0 = side * (float) (Math.PI * 2) / sides;
            float t1 = (side + 1.0F) * (float) (Math.PI * 2) / sides;
            float scallop0 = 1.0F - 0.05F * (float)Math.pow(v0, 4.0) * (0.5F + 0.5F * Mth.cos(t0 * 8.0F));
            float scallop1 = 1.0F - 0.05F * (float)Math.pow(v0, 4.0) * (0.5F + 0.5F * Mth.cos(t1 * 8.0F));
            float scallop2 = 1.0F - 0.05F * (float)Math.pow(v1, 4.0) * (0.5F + 0.5F * Mth.cos(t1 * 8.0F));
            float scallop3 = 1.0F - 0.05F * (float)Math.pow(v1, 4.0) * (0.5F + 0.5F * Mth.cos(t0 * 8.0F));
            Vec3 p00 = local(origin, j.yaw, Mth.cos(t0) * r0 * scallop0, y0, Mth.sin(t0) * r0 * scallop0);
            Vec3 p01 = local(origin, j.yaw, Mth.cos(t1) * r0 * scallop1, y0, Mth.sin(t1) * r0 * scallop1);
            Vec3 p11 = local(origin, j.yaw, Mth.cos(t1) * r1 * scallop2, y1, Mth.sin(t1) * r1 * scallop2);
            Vec3 p10 = local(origin, j.yaw, Mth.cos(t0) * r1 * scallop3, y1, Mth.sin(t0) * r1 * scallop3);
            float light0 = 0.82F + 0.18F * Math.max(0.0F, Mth.cos(t0 - 0.65F));
            float light1 = 0.82F + 0.18F * Math.max(0.0F, Mth.cos(t1 - 0.65F));
            quadColors(m, out, p00, p01, p11, p10, pearl(light0, alpha0), pearl(light1, alpha0), pearl(light1, alpha1), pearl(light0, alpha1));
         }
      }

      float lipAngle = 1.82F;
      float lipR = j.scale * (float)Math.pow(Mth.sin(lipAngle), 0.82) * flare;
      float lipY = j.scale * (0.72F * Mth.cos(lipAngle) * squash - 0.035F);
      int rim = rgba(249, 190, 255, 252);

      for (int side = 0; side < sides; side++) {
         float t0 = side * (float) (Math.PI * 2) / sides;
         float t1 = (side + 1.0F) * (float) (Math.PI * 2) / sides;
         Vec3 a = local(origin, j.yaw, Mth.cos(t0) * lipR, lipY, Mth.sin(t0) * lipR);
         Vec3 b = local(origin, j.yaw, Mth.cos(t1) * lipR, lipY, Mth.sin(t1) * lipR);
         Vec3 c = local(origin, j.yaw, Mth.cos(t1) * lipR * 0.7F, lipY + j.scale * 0.13F, Mth.sin(t1) * lipR * 0.7F);
         Vec3 d = local(origin, j.yaw, Mth.cos(t0) * lipR * 0.7F, lipY + j.scale * 0.13F, Mth.sin(t0) * lipR * 0.7F);
         quad(m, out, a, b, c, d, rgba(218, 125, 230, 238));
         Vec3 a2 = local(origin, j.yaw, Mth.cos(t0) * lipR, lipY - j.scale * 0.025F, Mth.sin(t0) * lipR);
         Vec3 b2 = local(origin, j.yaw, Mth.cos(t1) * lipR, lipY - j.scale * 0.025F, Mth.sin(t1) * lipR);
         quad(m, out, a, b, b2, a2, rim);
      }

      int canalCount = detailed ? 8 : 4;

      for (int canal = 0; canal < canalCount; canal++) {
         float angle = canal * (float) (Math.PI * 2) / canalCount + 0.18F;

         for (int ring = 2; ring < rings - 1; ring++) {
            float v0 = (float)ring / rings;
            float v1 = (ring + 1.0F) / rings;
            float a0 = v0 * 1.82F;
            float a1 = v1 * 1.82F;
            float rr0 = j.scale * (float)Math.pow(Mth.sin(a0), 0.82) * flare * 1.006F;
            float rr1 = j.scale * (float)Math.pow(Mth.sin(a1), 0.82) * flare * 1.006F;
            float y0 = j.scale * (0.72F * Mth.cos(a0) * squash - 0.035F);
            float y1 = j.scale * (0.72F * Mth.cos(a1) * squash - 0.035F);
            float w = canal % 2 == 0 ? 0.017F : 0.01F;
            Vec3 a = local(origin, j.yaw, Mth.cos(angle - w) * rr0, y0, Mth.sin(angle - w) * rr0);
            Vec3 b = local(origin, j.yaw, Mth.cos(angle + w) * rr0, y0, Mth.sin(angle + w) * rr0);
            Vec3 c = local(origin, j.yaw, Mth.cos(angle + w) * rr1, y1, Mth.sin(angle + w) * rr1);
            Vec3 d = local(origin, j.yaw, Mth.cos(angle - w) * rr1, y1, Mth.sin(angle - w) * rr1);
            quad(m, out, a, b, c, d, rgba(255, 218, 255, this.glow.get() ? 220 : 190));
         }
      }

      renderGonads(m, out, j, origin, time, pulse, detailed ? 10 : 6);

      for (int arm = 0; arm < 4; arm++) {
         renderOralArm(m, out, j, origin, time, pulse, arm, detailed ? 10 : 7);
      }

      int tentacleCount = detailed ? 12 : 8;

      for (int tentacle = 0; tentacle < tentacleCount; tentacle++) {
         renderTentacle(m, out, j, origin, time, pulse, tentacle, tentacleCount, detailed ? 9 : 6, detailed ? 4 : 3, rgba(238, 164, 246, 244));
      }
   }

   private static void renderGonads(Matrix4f m, VertexConsumer out, Jellyfish.Jelly j, Vec3 origin, float time, float pulse, int segments) {
      for (int lobe = 0; lobe < 4; lobe++) {
         float base = lobe * (float) (Math.PI / 2) + j.tentaclePhase * 0.035F;
         Vec3 previousInner = null;
         Vec3 previousOuter = null;

         for (int segment = 0; segment <= segments; segment++) {
            float q = (float)segment / segments;
            float angle = base + (q - 0.5F) * 1.55F + 0.1F * Mth.sin(time * 0.7F + j.phase + lobe);
            float radius = j.scale * (0.23F + 0.25F * Mth.sin(q * (float) Math.PI));
            float width = j.scale * (0.05F + 0.018F * Mth.sin(q * (float) Math.PI));
            float y = j.scale * (0.03F - pulse * 0.018F);
            Vec3 inner = local(origin, j.yaw, Mth.cos(angle) * (radius - width), y, Mth.sin(angle) * (radius - width));
            Vec3 outer = local(origin, j.yaw, Mth.cos(angle) * (radius + width), y - 0.012F * j.scale, Mth.sin(angle) * (radius + width));
            if (segment > 0) {
               quad(m, out, previousInner, previousOuter, outer, inner, rgba(255, 203, 238, 246));
            }

            previousInner = inner;
            previousOuter = outer;
         }
      }
   }

   private static void renderTentacle(
      Matrix4f m, VertexConsumer out, Jellyfish.Jelly j, Vec3 origin, float time, float pulse, int index, int total, int segments, int tubeSides, int color
   ) {
      float angle = index * (float) (Math.PI * 2) / total + 0.25F;
      float anchorRadius = j.scale * (0.67F + 0.035F * (index & 1));
      float length = j.scale * (1.08F + 0.14F * (index % 5)) * (1.0F - pulse * 0.22F);
      Vec3[] previous = new Vec3[tubeSides];

      for (int seg = 0; seg <= segments; seg++) {
         float q = (float)seg / segments;
         float wave = Mth.sin(time * 2.25F + j.phase + index * 0.8F - q * 2.8F) * j.scale * 0.12F * q;
         float curl = Mth.sin(time * 1.55F + j.tentaclePhase + index - q * 3.4F) * j.scale * 0.09F * q * q;
         float x = Mth.cos(angle) * anchorRadius + Mth.cos(angle) * wave + Mth.sin(angle) * curl;
         float z = Mth.sin(angle) * anchorRadius + Mth.sin(angle) * wave - Mth.cos(angle) * curl;
         float y = -j.scale * 0.1F - length * q + pulse * j.scale * 0.1F * Mth.sin(q * (float) Math.PI);
         float radius = j.scale * (0.038F * (1.0F - q * 0.72F));
         Vec3 center = local(origin, j.yaw, x, y, z);
         Vec3[] current = new Vec3[tubeSides];

         for (int side = 0; side < tubeSides; side++) {
            float a = side * (float) (Math.PI * 2) / tubeSides;
            current[side] = center.add(Mth.cos(a) * radius, 0.0, Mth.sin(a) * radius);
         }

         if (seg > 0) {
            for (int side = 0; side < tubeSides; side++) {
               quad(m, out, previous[side], previous[(side + 1) % tubeSides], current[(side + 1) % tubeSides], current[side], color);
            }
         }

         previous = current;
      }
   }

   private static void renderOralArm(Matrix4f m, VertexConsumer out, Jellyfish.Jelly j, Vec3 origin, float time, float pulse, int index, int segments) {
      float angle = index * (float) (Math.PI / 2) + j.tentaclePhase * 0.08F;
      float length = j.scale * (1.02F - pulse * 0.2F);
      Vec3 left = null;
      Vec3 right = null;

      for (int seg = 0; seg <= segments; seg++) {
         float q = (float)seg / segments;
         float wave = Mth.sin(time * 2.0F + j.phase + index * 1.4F - q * 4.5F) * j.scale * 0.11F * q;
         float radius = j.scale * (0.17F + q * 0.07F);
         float cx = Mth.cos(angle) * (j.scale * 0.22F + wave);
         float cz = Mth.sin(angle) * (j.scale * 0.22F + wave);
         float y = -j.scale * 0.34F - length * q;
         float width = j.scale * (0.115F * (1.0F - q * 0.45F)) * (0.76F + 0.24F * Mth.sin(q * (float) Math.PI * 5.0F + time * 2.0F));
         Vec3 nl = local(origin, j.yaw, cx + Mth.cos(angle + (float) (Math.PI / 2)) * width, y, cz + Mth.sin(angle + (float) (Math.PI / 2)) * width);
         Vec3 nr = local(origin, j.yaw, cx - Mth.cos(angle + (float) (Math.PI / 2)) * width, y, cz - Mth.sin(angle + (float) (Math.PI / 2)) * width);
         if (seg > 0) {
            quad(m, out, left, right, nr, nl, rgba(226, 142, 238, 246));
         }

         left = nl;
         right = nr;
      }
   }

   private static int pearl(float light, int alpha) {
      return rgba(
         Math.min(255, Math.round(225.0F * light + 24.0F)),
         Math.min(255, Math.round(126.0F * light + 25.0F)),
         Math.min(255, Math.round(238.0F * light + 17.0F)),
         alpha
      );
   }

   private static void quadColors(Matrix4f m, VertexConsumer c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, int ca, int cb, int cd, int ce) {
      vertex(m, c, a, ca);
      vertex(m, c, b, cb);
      vertex(m, c, d, cd);
      vertex(m, c, e, ce);
   }

   private static Vec3 local(Vec3 o, float yaw, float x, float y, float z) {
      float c = Mth.cos(yaw);
      float s = Mth.sin(yaw);
      return o.add(x * c - z * s, y, x * s + z * c);
   }

   private static void quad(Matrix4f m, VertexConsumer c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, int color) {
      vertex(m, c, a, color);
      vertex(m, c, b, color);
      vertex(m, c, d, color);
      vertex(m, c, e, color);
   }

   private static void vertex(Matrix4f m, VertexConsumer c, Vec3 p, int color) {
      c.addVertex(m, (float)p.x, (float)p.y, (float)p.z)
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24 & 0xFF)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static int rgba(int r, int g, int b, int a) {
      return a << 24 | r << 16 | g << 8 | b;
   }

   private final class Jelly {
      private Vec3 previousPosition;
      private Vec3 position;
      private Vec3 velocity;
      private Vec3 targetVelocity;
      private final float scale;
      private final float phase;
      private final float tentaclePhase;
      private float yaw;
      private int retargetTicks;

      private Jelly(Vec3 p, Vec3 velocity, float scale, float phase, float tentaclePhase) {
         this.previousPosition = this.position = p;
         this.velocity = this.targetVelocity = velocity;
         this.scale = scale;
         this.phase = phase;
         this.tentaclePhase = tentaclePhase;
         this.yaw = (float)Math.atan2(velocity.z, velocity.x);
      }

      private void tick(Vec3 center) {
         this.previousPosition = this.position;
         if (--this.retargetTicks <= 0) {
            double a = Jellyfish.this.random.nextDouble() * (float) (Math.PI * 2);
            this.targetVelocity = new Vec3(Math.cos(a) * 0.035, (Jellyfish.this.random.nextDouble() - 0.48) * 0.018, Math.sin(a) * 0.035);
            this.retargetTicks = 70 + Jellyfish.this.random.nextInt(110);
         }

         Vec3 home = center.subtract(this.position);
         if (home.length() > Jellyfish.this.distance.get()) {
            this.targetVelocity = this.targetVelocity.add(home.normalize().scale(0.018));
         }

         this.velocity = this.velocity.add(this.targetVelocity.subtract(this.velocity).scale(0.035));
         double cap = 0.055 * Jellyfish.this.speed.get();
         if (this.velocity.length() > cap) {
            this.velocity = this.velocity.normalize().scale(cap);
         }

         Vec3 next = this.position;
         boolean bx = !Jellyfish.free(next.add(this.velocity.x, 0.0, 0.0), this.scale);
         if (!bx) {
            next = next.add(this.velocity.x, 0.0, 0.0);
         }

         boolean by = !Jellyfish.free(next.add(0.0, this.velocity.y, 0.0), this.scale);
         if (!by) {
            next = next.add(0.0, this.velocity.y, 0.0);
         }

         boolean bz = !Jellyfish.free(next.add(0.0, 0.0, this.velocity.z), this.scale);
         if (!bz) {
            next = next.add(0.0, 0.0, this.velocity.z);
         }

         if (bx || by || bz) {
            this.velocity = new Vec3(bx ? -this.velocity.x : this.velocity.x, by ? -this.velocity.y : this.velocity.y, bz ? -this.velocity.z : this.velocity.z)
               .scale(0.72);
            this.targetVelocity = this.velocity;
            this.retargetTicks = 15 + Jellyfish.this.random.nextInt(25);
         }

         this.position = next;
         float wanted = (float)Math.atan2(this.velocity.z, this.velocity.x);
         this.yaw = this.yaw + Mth.wrapDegrees((wanted - this.yaw) * (180.0F / (float)Math.PI)) * (float) (Math.PI / 180.0) * 0.08F;
      }

      private Vec3 interpolated(float partial) {
         return this.previousPosition.lerp(this.position, Mth.clamp(partial, 0.0F, 1.0F));
      }
   }
}
