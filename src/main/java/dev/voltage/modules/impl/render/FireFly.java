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
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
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

public final class FireFly extends Module {
   private static final float SPAWN_RADIUS = 35.0F;
   private static final int TRAIL_LENGTH = 25;
   private static final double COLLISION_RADIUS = 0.12;
   private static final Identifier DUMMY_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/firefly_glow"))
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
      "firefly", RenderSetup.builder(PIPELINE).withTexture("Sampler0", DUMMY_TEX).withTexture("Sampler2", DUMMY_TEX).sortOnUpload().createRenderSetup()
   );
   private static final int[] PALETTE = new int[]{16766720, 16776960, 65280, 65535, 16738740, 16753920, 49151};
   private final SliderSetting count = this.setting(new SliderSetting("Количество", "Основное", 20.0, 5.0, 120.0, 1.0));
   private final BooleanSetting themeColor = this.setting(new BooleanSetting("Цвет от темы", "Основное", true));
   private final List<FireFly.Fly> flies = new ArrayList<>();
   private final Random random = new Random();

   public FireFly() {
      super("FireFly", "Светлячки вокруг игрока.", Category.VISUALS, "Декор");
   }

   @Override
   protected void onEnable() {
      synchronized (this.flies) {
         this.flies.clear();
      }
   }

   @Override
   protected void onDisable() {
      synchronized (this.flies) {
         this.flies.clear();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         Vec3 center = player.position();
         synchronized (this.flies) {
            this.flies.forEach(fly -> fly.tick(center));
            this.flies.removeIf(fly -> fly.position.distanceToSqr(center) > 6400.0);
            int target = this.count.get().intValue();

            while (this.flies.size() > target) {
               this.flies.remove(this.flies.size() - 1);
            }

            while (this.flies.size() < target) {
               this.spawn(center);
            }
         }
      } else {
         synchronized (this.flies) {
            this.flies.clear();
         }
      }
   }

   private void spawn(Vec3 center) {
      double distance = 5.0 + this.random.nextDouble() * 30.0;
      double yaw = this.random.nextDouble() * (float) (Math.PI * 2);
      double pitch = (this.random.nextDouble() - 0.5) * Math.toRadians(60.0);
      Vec3 velocity = new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch) * 0.5, Math.cos(yaw) * Math.cos(pitch)).scale(0.35);
      Vec3 position = center.add(-Math.sin(yaw) * distance, (this.random.nextDouble() - 0.3) * 8.0 + 1.0, Math.cos(yaw) * distance);
      if (Minecraft.getInstance().level != null) {
         for (int attempt = 0; attempt < 12 && !isFree(position); attempt++) {
            distance = 5.0 + this.random.nextDouble() * 30.0;
            yaw = this.random.nextDouble() * (float) (Math.PI * 2);
            position = center.add(-Math.sin(yaw) * distance, this.random.nextDouble() * 7.0 + 1.0, Math.cos(yaw) * distance);
         }
      }

      this.flies.add(new FireFly.Fly(position, velocity, PALETTE[this.random.nextInt(PALETTE.length)]));
   }

   private static boolean isFree(Vec3 point) {
      Minecraft mc = Minecraft.getInstance();
      return mc.level != null && mc.level.noCollision(new AABB(point.x - 0.12, point.y - 0.12, point.z - 0.12, point.x + 0.12, point.y + 0.12, point.z + 0.12));
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cam = camera.position();
      long now = System.currentTimeMillis();

      for (int index = 0; index < this.flies.size(); index++) {
         FireFly.Fly fly = this.flies.get(index);
         float life = Math.min(1.0F, (float)(now - fly.born) / 1000.0F);
         int color = this.themeColor.get() ? Theme.ACCENT : fly.color;
         renderTrail(stack, collector, fly, cam, life, color);
         float pulse = (0.8F + 0.2F * (float)Math.sin((now - fly.born) / 200.0)) * life;
         Vec3 rel = fly.position.subtract(cam);
         stack.pushPose();
         stack.translate(rel.x, rel.y, rel.z);
         stack.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
         stack.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
         submit(stack, collector, 0.7F, additive(color, pulse * 0.15F));
         submit(stack, collector, 0.4F, additive(color, pulse * 0.38F));
         submit(stack, collector, 0.18F, additive(color, pulse * 0.75F));
         submit(stack, collector, 0.07F, additive(ColorUtil.lerp(color, 16777215, 0.25F), pulse * 0.85F));
         stack.popPose();
      }
   }

   private static void renderTrail(PoseStack stack, SubmitNodeCollector collector, FireFly.Fly fly, Vec3 cam, float life, int color) {
      if (fly.trail.size() >= 2) {
         collector.submitCustomGeometry(stack, TYPE, (pose, consumer) -> {
            Matrix4f matrix = pose.pose();
            int trailSize = fly.trail.size();

            for (int i = 1; i < trailSize; i++) {
               Vec3 a = fly.trail.get(i - 1).subtract(cam);
               Vec3 b = fly.trail.get(i).subtract(cam);
               Vec3 segment = b.subtract(a);
               if (!(segment.lengthSqr() < 1.0E-7)) {
                  float fade = 1.0F - (float)i / (trailSize - 1);
                  fade *= fade * life;
                  if (!(fade < 0.01F)) {
                     float width = (0.095F + 0.14F * life) * (0.6F + 0.4F * fade);
                     int stamps = Math.max(2, Mth.ceil((float)(segment.length() / (width * 0.65F))));

                     for (int stamp = 0; stamp <= stamps; stamp++) {
                        float t = (float)stamp / stamps;
                        float localFade = fade * (1.0F - t * 0.08F);
                        Vec3 point = a.lerp(b, t);
                        if (ClientSettings.fpsBoost()) {
                           emitGlow(matrix, consumer, point, width * 0.5F, additive(ColorUtil.lerp(color, 16777215, 0.2F), localFade * 0.75F));
                        } else {
                           emitGlow(matrix, consumer, point, width * 2.0F, additive(color, localFade * 0.35F));
                           emitGlow(matrix, consumer, point, width * 1.1F, additive(color, localFade * 0.65F));
                           emitGlow(matrix, consumer, point, width * 0.5F, additive(ColorUtil.lerp(color, 16777215, 0.2F), localFade * 0.75F));
                        }
                     }
                  }
               }
            }
         });
      }
   }

   private static void submit(PoseStack stack, SubmitNodeCollector collector, float half, int color) {
      collector.submitCustomGeometry(stack, TYPE, (pose, consumer) -> quad(pose.pose(), consumer, half, color));
   }

   private static void quad(Matrix4f matrix, VertexConsumer consumer, float half, int color) {
      vertex(matrix, consumer, -half, half, 0.0F, 0.0F, color);
      vertex(matrix, consumer, half, half, 1.0F, 0.0F, color);
      vertex(matrix, consumer, half, -half, 1.0F, 1.0F, color);
      vertex(matrix, consumer, -half, -half, 0.0F, 1.0F, color);
   }

   private static void emitGlow(Matrix4f matrix, VertexConsumer consumer, Vec3 center, float half, int color) {
      Vec3 view = center.lengthSqr() < 1.0E-7 ? new Vec3(0.0, 0.0, 1.0) : center.scale(-1.0).normalize();
      Vec3 right = view.cross(new Vec3(0.0, 1.0, 0.0));
      if (right.lengthSqr() < 1.0E-7) {
         right = new Vec3(1.0, 0.0, 0.0);
      } else {
         right = right.normalize();
      }

      Vec3 up = right.cross(view).normalize();
      Vec3 horizontal = right.scale(half);
      Vec3 vertical = up.scale(half);
      vertex(matrix, consumer, center.subtract(horizontal).add(vertical), 0.0F, 0.0F, color);
      vertex(matrix, consumer, center.add(horizontal).add(vertical), 1.0F, 0.0F, color);
      vertex(matrix, consumer, center.add(horizontal).subtract(vertical), 1.0F, 1.0F, color);
      vertex(matrix, consumer, center.subtract(horizontal).subtract(vertical), 0.0F, 1.0F, color);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer c, float x, float y, float u, float v, int color) {
      vertex(matrix, c, x, y, 0.0F, u, v, color);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer c, float x, float y, float z, float u, float v, int color) {
      c.addVertex(matrix, x, y, z)
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24 & 0xFF)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static void vertex(Matrix4f matrix, VertexConsumer c, Vec3 pos, float u, float v, int color) {
      vertex(matrix, c, (float)pos.x, (float)pos.y, (float)pos.z, u, v, color);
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

   private final class Fly {
      private Vec3 position;
      private Vec3 velocity;
      private Vec3 targetVelocity;
      private final List<Vec3> trail = new ArrayList<>();
      private final long born = System.currentTimeMillis();
      private long directionChanged = this.born;
      private final int color;

      private Fly(Vec3 position, Vec3 velocity, int color) {
         this.position = position;
         this.velocity = this.targetVelocity = velocity;
         this.color = color;
      }

      private void tick(Vec3 center) {
         long now = System.currentTimeMillis();
         if (now - this.directionChanged > 2000 + FireFly.this.random.nextInt(2000)) {
            double yaw = FireFly.this.random.nextDouble() * (float) (Math.PI * 2);
            double pitch = (FireFly.this.random.nextDouble() - 0.5) * Math.toRadians(40.0);
            this.targetVelocity = new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch) * 0.3, Math.cos(yaw) * Math.cos(pitch)).scale(0.35);
            this.directionChanged = now;
         }

         Vec3 toward = center.add(0.0, 1.0, 0.0).subtract(this.position);
         if (toward.length() > 35.0) {
            this.targetVelocity = this.targetVelocity.add(toward.normalize().scale(0.0525));
         }

         this.velocity = this.velocity
            .add(this.targetVelocity.subtract(this.velocity).scale(0.02))
            .add(
               (FireFly.this.random.nextDouble() - 0.5) * 0.03,
               (FireFly.this.random.nextDouble() - 0.5) * 0.03,
               (FireFly.this.random.nextDouble() - 0.5) * 0.03
            );
         this.velocity = new Vec3(
            Mth.clamp(this.velocity.x, -0.525, 0.525), Mth.clamp(this.velocity.y, -0.525, 0.525), Mth.clamp(this.velocity.z, -0.525, 0.525)
         );
         Vec3 next = this.position;
         boolean blockedX = !FireFly.isFree(next.add(this.velocity.x, 0.0, 0.0));
         if (!blockedX) {
            next = next.add(this.velocity.x, 0.0, 0.0);
         }

         boolean blockedY = !FireFly.isFree(next.add(0.0, this.velocity.y, 0.0));
         if (!blockedY) {
            next = next.add(0.0, this.velocity.y, 0.0);
         }

         boolean blockedZ = !FireFly.isFree(next.add(0.0, 0.0, this.velocity.z));
         if (!blockedZ) {
            next = next.add(0.0, 0.0, this.velocity.z);
         }

         if (blockedX || blockedY || blockedZ) {
            this.velocity = new Vec3(
                  blockedX ? -this.velocity.x : this.velocity.x, blockedY ? -this.velocity.y : this.velocity.y, blockedZ ? -this.velocity.z : this.velocity.z
               )
               .scale(0.72);
            this.targetVelocity = this.velocity;
         }

         this.position = next;
         this.trail.add(0, this.position);

         while (this.trail.size() > 25) {
            this.trail.remove(this.trail.size() - 1);
         }
      }
   }
}
