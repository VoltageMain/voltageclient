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
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import net.minecraft.client.Camera;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * BoxEsp для cherry.pizza — на сервере персонажи отрисованы боксами,
 * поэтому рисуем вокруг них чистый бокс: рёбра + опциональная заливка.
 */
public final class BoxEsp extends Module {
   public static BoxEsp INSTANCE;
   private static final DepthStencilState DEPTH_TEST = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderPipeline LINE_PIPE_D = glowPipeline("boxesp_line_d", DEPTH_TEST);
   private static final RenderPipeline LINE_PIPE_W = glowPipeline("boxesp_line_w", NO_DEPTH);
   private static final RenderPipeline FILL_PIPE_D = glowPipeline("boxesp_fill_d", DEPTH_TEST);
   private static final RenderPipeline FILL_PIPE_W = glowPipeline("boxesp_fill_w", NO_DEPTH);
   private static final RenderType LINE_D = dummyType("boxesp_line_d", LINE_PIPE_D);
   private static final RenderType LINE_W = dummyType("boxesp_line_w", LINE_PIPE_W);
   private static final RenderType FILL_D = dummyType("boxesp_fill_d", FILL_PIPE_D);
   private static final RenderType FILL_W = dummyType("boxesp_fill_w", FILL_PIPE_W);
   private final BooleanSetting players = this.setting(new BooleanSetting("Игроки", "Цели", true));
   private final BooleanSetting mobs = this.setting(new BooleanSetting("Мобы", "Цели", false));
   private final BooleanSetting localPlayer = this.setting(new BooleanSetting("Локальный игрок", "Цели", false));
   private final BooleanSetting throughWalls = this.setting(new BooleanSetting("Через стены", "Основное", true));
   private final SliderSetting range = this.setting(new SliderSetting("Дистанция", "Основное", 64.0, 8.0, 192.0, 1.0));
   private final ModeSetting colorMode = this.setting(new ModeSetting("Режим цвета", "Цвет", "Тема", "Тема", "Свой"));
   private final ColorSetting color = this.setting(new ColorSetting("Цвет", "Цвет", -52395).visibleWhen(() -> this.colorMode.is("Свой")));
   private final SliderSetting lineWidth = this.setting(new SliderSetting("Толщина", "Основное", 0.012, 0.004, 0.05, 0.002));
   private final SliderSetting fillOpacity = this.setting(new SliderSetting("Заливка", "Основное", 0.18, 0.0, 1.0, 0.01));

   public BoxEsp() {
      super("BoxEsp", "Боксы вокруг персонажей для cherry.pizza", Category.VISUALS, "ESP");
      INSTANCE = this;
      this.setDeveloperOnly();
   }

   private int color() {
      return this.colorMode.is("Тема") ? Theme.ACCENT : this.color.get();
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null) {
         return;
      }

      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cam = camera.position();
      Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
      Matrix4f matrix = poseStack.last().pose();
      RenderType lineType = this.throughWalls.get() ? LINE_W : LINE_D;
      RenderType fillType = this.throughWalls.get() ? FILL_W : FILL_D;
      double range = this.range.get();
      int base = this.color();
      float lw = this.lineWidth.get().floatValue();
      float fillAlpha = this.fillOpacity.get().floatValue();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!this.shouldBox(mc, entity)) {
            continue;
         }

         if (mc.player.position().distanceTo(entity.position()) > range) {
            continue;
         }

         Vec3 pos = new Vec3(
            Mth.lerp(tickDelta, entity.xo, entity.getX()),
            Mth.lerp(tickDelta, entity.yo, entity.getY()),
            Mth.lerp(tickDelta, entity.zo, entity.getZ())
         );
         AABB box = entity.getBoundingBox().move(pos.subtract(entity.position())).move(-cam.x, -cam.y, -cam.z);
         collector.submitCustomGeometry(poseStack, lineType, (pose, consumer) -> {
            Matrix4f m = pose.pose();
            this.emitEdges(consumer, m, box, right, lw, base, 220);
         });
         if (fillAlpha > 0.01F) {
            collector.submitCustomGeometry(poseStack, fillType, (pose, consumer) -> {
               Matrix4f m = pose.pose();
               this.emitFaces(consumer, m, box, base, (int)(fillAlpha * 255.0F));
            });
         }
      }
   }

   private boolean shouldBox(Minecraft mc, Entity entity) {
      if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isSpectator()) {
         return false;
      }

      if (entity == mc.player) {
         return this.localPlayer.get();
      }

      if (living instanceof Player) {
         return this.players.get();
      }

      return living instanceof Mob && this.mobs.get();
   }

   private void emitEdges(VertexConsumer consumer, Matrix4f matrix, AABB box, Vector3f right, float width, int base, int alpha) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      float[][] corners = new float[][]{
         {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1},
         {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}
      };
      int[][] edges = new int[][]{
         {0, 1}, {1, 2}, {2, 3}, {3, 0},
         {4, 5}, {5, 6}, {6, 7}, {7, 4},
         {0, 4}, {1, 5}, {2, 6}, {3, 7}
      };
      float half = width * 0.5F;
      float rx = right.x() * half;
      float ry = right.y() * half;
      float rz = right.z() * half;
      int r = base >> 16 & 0xFF;
      int g = base >> 8 & 0xFF;
      int b = base & 0xFF;

      for (int[] edge : edges) {
         float[] p1 = corners[edge[0]];
         float[] p2 = corners[edge[1]];
         this.vertex(consumer, matrix, p1[0] - rx, p1[1] - ry, p1[2] - rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p1[0] + rx, p1[1] + ry, p1[2] + rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p2[0] + rx, p2[1] + ry, p2[2] + rz, r, g, b, alpha);
         this.vertex(consumer, matrix, p2[0] - rx, p2[1] - ry, p2[2] - rz, r, g, b, alpha);
      }
   }

   private void emitFaces(VertexConsumer consumer, Matrix4f matrix, AABB box, int base, int alpha) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      int r = base >> 16 & 0xFF;
      int g = base >> 8 & 0xFF;
      int b = base & 0xFF;
      float[][][] faces = new float[][][]{
         {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
         {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},
         {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}},
         {{x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}},
         {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},
         {{x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}}
      };

      for (float[][] face : faces) {
         for (float[] v : face) {
            this.vertex(consumer, matrix, v[0], v[1], v[2], r, g, b, alpha);
         }
      }
   }

   private void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, int r, int g, int b, int a) {
      consumer.addVertex(matrix, x, y, z)
         .setColor(r, g, b, a)
         .setUv(0.0F, 0.0F)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static RenderPipeline glowPipeline(String name, DepthStencilState depth) {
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

   private static RenderType dummyType(String name, RenderPipeline pipe) {
      return RenderType.create(
         name,
         RenderSetup.builder(pipe)
            .withTexture("Sampler0", DUMMY_TEXTURE)
            .withTexture("Sampler2", DUMMY_TEXTURE)
            .sortOnUpload()
            .createRenderSetup()
      );
   }
}
