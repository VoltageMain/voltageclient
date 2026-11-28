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
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * HoleESP — подсветка безопасных дыр рядом с игроком.
 * <p>
 * Классификация дыр портирована из Mio ({@code HoleManager}): дыра — это
 * свободный столб в два блока с прочным полом и стенами, в который не
 * достаёт взрыв кристалла. Отдельно размечаются ловушки (с крышей), 2x1
 * и «небезопасные» дыры с разрушаемыми стенами.
 */
public final class HoleESP extends Module {
   public static HoleESP INSTANCE;

   private static final DepthStencilState DEPTH_TEST = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderPipeline LINE_PIPE_D = glowPipeline("holesp_line_d", DEPTH_TEST);
   private static final RenderPipeline LINE_PIPE_W = glowPipeline("holesp_line_w", NO_DEPTH);
   private static final RenderPipeline FILL_PIPE_D = glowPipeline("holesp_fill_d", DEPTH_TEST);
   private static final RenderPipeline FILL_PIPE_W = glowPipeline("holesp_fill_w", NO_DEPTH);
   private static final RenderType LINE_D = dummyType("holesp_line_d", LINE_PIPE_D);
   private static final RenderType LINE_W = dummyType("holesp_line_w", LINE_PIPE_W);
   private static final RenderType FILL_D = dummyType("holesp_fill_d", FILL_PIPE_D);
   private static final RenderType FILL_W = dummyType("holesp_fill_w", FILL_PIPE_W);
   private static final Direction[] HORIZONTAL = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

   private final ModeSetting fillMode = this.setting(new ModeSetting("Заливка", "Вид", "Градиент", "Выкл", "Сплошная", "Градиент"));
   private final ModeSetting lineMode = this.setting(new ModeSetting("Контур", "Вид", "Сплошной", "Выкл", "Сплошной", "Градиент"));
   private final SliderSetting lineWidth = this.setting(new SliderSetting("Толщина", "Вид", 0.012, 0.004, 0.05, 0.002));
   private final SliderSetting height = this.setting(new SliderSetting("Высота", "Вид", 0.0, -1.0, 1.0, 0.05));
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Поиск", 10.0, 1.0, 24.0, 1.0));
   private final BooleanSetting throughWalls = this.setting(new BooleanSetting("Через стены", "Основное", true));
   private final BooleanSetting bloom = this.setting(new BooleanSetting("Bloom", "Вид", false));
   private final BooleanSetting hideOwn = this.setting(new BooleanSetting("Скрывать свою", "Вид", false));
   private final BooleanSetting fade = this.setting(new BooleanSetting("Затухание", "Вид", false));
   private final SliderSetting fadeRadius = this.setting(
      new SliderSetting("Радиус затухания", "Вид", 7.0, 1.0, 24.0, 1.0).visibleWhen(this.fade::get)
   );
   private final BooleanSetting trapped = this.setting(new BooleanSetting("Ловушки", "Цвета", false));
   private final ColorSetting trappedFill = this.setting(
      new ColorSetting("Заливка ловушки", "Цвета", ColorUtil.rgba(30, 200, 90, 70)).visibleWhen(this.trapped::get)
   );
   private final ColorSetting trappedOutline = this.setting(
      new ColorSetting("Контур ловушки", "Цвета", ColorUtil.rgba(30, 200, 90, 200)).visibleWhen(this.trapped::get)
   );
   private final BooleanSetting safe = this.setting(new BooleanSetting("Безопасные", "Цвета", true));
   private final ColorSetting safeFill = this.setting(
      new ColorSetting("Заливка безопасной", "Цвета", ColorUtil.rgba(60, 160, 255, 60)).visibleWhen(this.safe::get)
   );
   private final ColorSetting safeOutline = this.setting(
      new ColorSetting("Контур безопасной", "Цвета", ColorUtil.rgba(60, 160, 255, 190)).visibleWhen(this.safe::get)
   );
   private final BooleanSetting unsafe = this.setting(new BooleanSetting("Небезопасные", "Цвета", true));
   private final ColorSetting unsafeFill = this.setting(
      new ColorSetting("Заливка небезопасной", "Цвета", ColorUtil.rgba(255, 90, 90, 55)).visibleWhen(this.unsafe::get)
   );
   private final ColorSetting unsafeOutline = this.setting(
      new ColorSetting("Контур небезопасной", "Цвета", ColorUtil.rgba(255, 90, 90, 180)).visibleWhen(this.unsafe::get)
   );

   private final List<Hole> holes = new ArrayList<>();
   private int scanTimer;

   public HoleESP() {
      super("HoleESP", "Подсветка безопасных дыр 1x1 и 2x1", Category.VISUALS, "ESP");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      if (this.scanTimer-- > 0) {
         return;
      }

      this.scanTimer = 5;
      this.scan();
   }

   @Override
   protected void onDisable() {
      this.holes.clear();
      super.onDisable();
   }

   // ================================================================ поиск

   private void scan() {
      Minecraft mc = Minecraft.getInstance();
      this.holes.clear();
      if (mc.level == null || mc.player == null) {
         return;
      }

      int range = (int)Math.round(this.radius.get());
      BlockPos origin = mc.player.blockPosition();
      Set<Long> covered = new HashSet<>();

      for (int dx = -range; dx <= range; dx++) {
         for (int dz = -range; dz <= range; dz++) {
            for (int dy = -5; dy <= 3; dy++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               long key = pos.asLong();
               if (covered.contains(key)) {
                  continue;
               }

               Hole hole = this.classify(pos, null);
               if (hole == null) {
                  continue;
               }

               this.holes.add(hole);
               AABB bounds = hole.bounds();
               for (int x = (int)bounds.minX; x < (int)bounds.maxX; x++) {
                  for (int z = (int)bounds.minZ; z < (int)bounds.maxZ; z++) {
                     for (int y = (int)bounds.minY; y <= (int)bounds.minY + 2; y++) {
                        covered.add(BlockPos.asLong(x, y, z));
                     }
                  }
               }
            }
         }
      }
   }

   private Hole classify(BlockPos pos, Direction from) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      }

      if (this.isBlockingExceptCarpet(pos)) {
         return null;
      }

      BlockPos floorPos = pos.below();
      BlockState floor = mc.level.getBlockState(floorPos);
      if (!this.isBlocking(floor, floorPos)) {
         return null;
      }

      Block floorBlock = floor.getBlock();
      if (floorBlock instanceof Portal || floorBlock instanceof LiquidBlock) {
         return null;
      }

      if (this.isBlocking(pos.above(2))) {
         return null;
      }

      boolean trapped = this.isBlocking(pos.above());
      boolean safeHole = floorBlock.getExplosionResistance() >= 600.0F && floorBlock.defaultDestroyTime() < 0.0F;
      Direction doubleDirection = null;

      for (Direction direction : HORIZONTAL) {
         if (from == direction.getOpposite()) {
            continue;
         }

         BlockPos sidePos = pos.relative(direction);
         BlockState sideState = mc.level.getBlockState(sidePos);
         if (!this.isBlocking(sideState, sidePos)) {
            if (doubleDirection != null || from != null) {
               return null;
            }

            Hole adjacent = this.classify(sidePos, direction);
            if (adjacent == null) {
               return null;
            }

            if (!adjacent.trapped) {
               trapped = false;
            }

            if (safeHole) {
               safeHole = adjacent.safety == Safety.SAFE;
            }

            doubleDirection = direction;
            continue;
         }

         if (sideState.is(Blocks.RESPAWN_ANCHOR) && mc.level.dimension() != Level.NETHER) {
            return null;
         }

         if (this.isWeakOrInstantlyBreakable(sideState)) {
            return null;
         }

         if (sideState.getBlock().getExplosionResistance() >= 600.0F) {
            safeHole = false;
         }
      }

      return new Hole(safeHole ? Safety.SAFE : Safety.UNSAFE, pos.immutable(), bounds(pos, doubleDirection), trapped);
   }

   private static AABB bounds(BlockPos pos, Direction face) {
      AABB box = new AABB(pos);
      return face == null ? box : box.expandTowards(face.getStepX(), 0.0, face.getStepZ());
   }

   private boolean isBlockingExceptCarpet(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      BlockState state = mc.level.getBlockState(pos);
      return this.isBlocking(state, pos) && !(state.getBlock() instanceof CarpetBlock);
   }

   private boolean isBlocking(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      return this.isBlocking(mc.level.getBlockState(pos), pos);
   }

   private boolean isBlocking(BlockState state, BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      if (state.isAir()) {
         return false;
      }

      if (state.is(Blocks.FIRE)
         || state.is(Blocks.SOUL_FIRE)
         || state.is(Blocks.GLOW_LICHEN)
         || state.is(Blocks.LIGHT)
         || state.is(Blocks.TRIPWIRE_HOOK)
         || state.is(Blocks.TRIPWIRE)) {
         return false;
      }

      if (state.is(Blocks.SNOW) && state.hasProperty(BlockStateProperties.LAYERS) && state.getValue(BlockStateProperties.LAYERS) < 5) {
         return false;
      }

      return !state.getCollisionShape(mc.level, pos).isEmpty();
   }

   private boolean isWeakOrInstantlyBreakable(BlockState state) {
      Block block = state.getBlock();
      if (block.getExplosionResistance() < 600.0F) {
         return true;
      }

      return block.defaultDestroyTime() == 0.0F;
   }

   // ============================================================== отрисовка

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null || this.holes.isEmpty()) {
         return;
      }

      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cam = camera.position();
      Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
      RenderType lineType = this.throughWalls.get() ? LINE_W : LINE_D;
      RenderType fillType = this.throughWalls.get() ? FILL_W : FILL_D;
      float width = this.lineWidth.get().floatValue();
      double range = this.radius.get();
      double fadeFrom = this.fadeRadius.get();
      AABB ownBounds = new AABB(mc.player.blockPosition());
      float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      double playerY = mc.player.getY();

      for (Hole hole : this.holes) {
         if (!this.trapped.get() && hole.trapped) {
            continue;
         }

         if (hole.safety == Safety.SAFE && !this.safe.get()) {
            continue;
         }

         if (hole.safety == Safety.UNSAFE && !this.unsafe.get()) {
            continue;
         }

         Vec3 center = Vec3.atCenterOf(hole.pos);
         double distance = cam.distanceTo(center);
         if (distance > range) {
            continue;
         }

         boolean ownHole = hole.bounds.intersects(ownBounds);
         if (ownHole && this.hideOwn.get() && !this.fade.get()) {
            continue;
         }

         float alphaFactor = 1.0F;
         if (this.fade.get() && distance >= fadeFrom) {
            alphaFactor = (float)(1.0 - (distance - fadeFrom) / Math.max(1.0E-3, range - fadeFrom));
         }

         if (ownHole && this.hideOwn.get()) {
            alphaFactor = (float)(playerY - Math.floor(playerY));
         }

         alphaFactor = Math.max(0.0F, Math.min(1.0F, alphaFactor));
         if (alphaFactor <= 0.01F) {
            continue;
         }

         int fill = hole.trapped ? this.trappedFill.get() : hole.safety == Safety.SAFE ? this.safeFill.get() : this.unsafeFill.get();
         int outline = hole.trapped
            ? this.trappedOutline.get()
            : hole.safety == Safety.SAFE ? this.safeOutline.get() : this.unsafeOutline.get();
         fill = ColorUtil.withAlpha(fill, (int)(ColorUtil.getAlpha(fill) * alphaFactor));
         outline = ColorUtil.withAlpha(outline, (int)(ColorUtil.getAlpha(outline) * alphaFactor));
         AABB box = hole.bounds.move(-cam.x, -cam.y, -cam.z);
         double maxY = hole.pos.getY() + this.height.get();
         AABB drawBox = box.setMaxY(maxY - cam.y);
         int fillAlpha = ColorUtil.getAlpha(fill);
         int lineAlpha = ColorUtil.getAlpha(outline);
         int fillColor = fill;
         int outlineColor = outline;

         if (!this.fillMode.is("Выкл") && fillAlpha > 2) {
            collector.submitCustomGeometry(poseStack, fillType, (pose, consumer) -> {
               Matrix4f matrix = pose.pose();
               if (this.fillMode.is("Градиент")) {
                  this.emitGradientFaces(consumer, matrix, drawBox, fillColor);
               } else {
                  this.emitFaces(consumer, matrix, drawBox, fillColor);
               }
            });
         }

         if (this.bloom.get() && lineAlpha > 2) {
            float bloomWidth = width + 0.02F;
            int bloomColor = ColorUtil.withAlpha(outline, (int)(lineAlpha * 0.15F));
            collector.submitCustomGeometry(poseStack, lineType, (pose, consumer) -> {
               Matrix4f matrix = pose.pose();
               this.emitEdges(consumer, matrix, drawBox, right, bloomWidth, bloomColor, ColorUtil.getAlpha(bloomColor));
            });
         }

         if (!this.lineMode.is("Выкл") && lineAlpha > 2) {
            boolean gradient = this.lineMode.is("Градиент");
            collector.submitCustomGeometry(poseStack, lineType, (pose, consumer) -> {
               Matrix4f matrix = pose.pose();
               if (gradient) {
                  this.emitGradientEdges(consumer, matrix, drawBox, right, width, outlineColor);
               } else {
                  this.emitEdges(consumer, matrix, drawBox, right, width, outlineColor, lineAlpha);
               }
            });
         }
      }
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
      int r = (base >> 16) & 0xFF;
      int g = (base >> 8) & 0xFF;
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

   private void emitGradientEdges(VertexConsumer consumer, Matrix4f matrix, AABB box, Vector3f right, float width, int base) {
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
      int r = (base >> 16) & 0xFF;
      int g = (base >> 8) & 0xFF;
      int b = base & 0xFF;
      int alpha = ColorUtil.getAlpha(base);

      for (int[] edge : edges) {
         float[] p1 = corners[edge[0]];
         float[] p2 = corners[edge[1]];
         int a1 = (int)(alpha * this.heightFactor(p1[1], y0, y1));
         int a2 = (int)(alpha * this.heightFactor(p2[1], y0, y1));
         this.vertex(consumer, matrix, p1[0] - rx, p1[1] - ry, p1[2] - rz, r, g, b, a1);
         this.vertex(consumer, matrix, p1[0] + rx, p1[1] + ry, p1[2] + rz, r, g, b, a1);
         this.vertex(consumer, matrix, p2[0] + rx, p2[1] + ry, p2[2] + rz, r, g, b, a2);
         this.vertex(consumer, matrix, p2[0] - rx, p2[1] - ry, p2[2] - rz, r, g, b, a2);
      }
   }

   private void emitFaces(VertexConsumer consumer, Matrix4f matrix, AABB box, int color) {
      int alpha = ColorUtil.getAlpha(color);

      for (float[][] face : this.faces(box)) {
         for (float[] point : face) {
            this.vertex(consumer, matrix, point[0], point[1], point[2], (color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, alpha);
         }
      }
   }

   private void emitGradientFaces(VertexConsumer consumer, Matrix4f matrix, AABB box, int color) {
      int alpha = ColorUtil.getAlpha(color);
      float y0 = (float)box.minY;
      float y1 = (float)box.maxY;

      for (float[][] face : this.faces(box)) {
         for (float[] point : face) {
            int a = (int)(alpha * this.heightFactor(point[1], y0, y1));
            this.vertex(consumer, matrix, point[0], point[1], point[2], (color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, a);
         }
      }
   }

   private float[][][] faces(AABB box) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      return new float[][][]{
         {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
         {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},
         {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}},
         {{x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}},
         {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},
         {{x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}}
      };
   }

   private float heightFactor(float y, float y0, float y1) {
      if (y1 - y0 < 1.0E-4F) {
         return 1.0F;
      }

      return Math.max(0.0F, Math.min(1.0F, 1.0F - (y - y0) / (y1 - y0)));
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

   private enum Safety {
      SAFE,
      UNSAFE
   }

   private record Hole(Safety safety, BlockPos pos, AABB bounds, boolean trapped) {
   }
}
