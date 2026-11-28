package dev.voltage.modules.impl.movement;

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
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class Blink extends Module {
   public static Blink INSTANCE;

   private static final int MAX_BUFFERED = 400;
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final Identifier DUMMY_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderPipeline LINE_PIPE = glowPipeline("blink_line", NO_DEPTH);
   private static final RenderPipeline FILL_PIPE = glowPipeline("blink_fill", NO_DEPTH);
   private static final RenderType LINE_TYPE = dummyType("blink_line", LINE_PIPE);
   private static final RenderType FILL_TYPE = dummyType("blink_fill", FILL_PIPE);

   private final BooleanSetting pulse = this.setting(new BooleanSetting("Пульс", "Основное", false));
   private final SliderSetting pulseTicks = this.setting(
      new SliderSetting("Время пульса", "Основное", 20.0, 2.0, 100.0, 1.0).visibleWhen(this.pulse::get)
   );
   private final BooleanSetting crits = this.setting(new BooleanSetting("Криты", "Основное", true));
   private final BooleanSetting display = this.setting(new BooleanSetting("Виртуализация", "Основное", true));
   private final BindSetting flushKey = this.setting(new BindSetting("Флеш", "Основное", -1));

   private final List<Packet<?>> buffer = new ArrayList<>();
   private boolean flushing;
   private Vec3 serverPos;
   private ClientLevel level;
   private int pulseCounter;

   public Blink() {
      super("Blink", "Задерживает движение и отпускает его по выключению", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   public int buffered() {
      return this.buffer.size();
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();
      this.buffer.clear();
      this.serverPos = mc.player != null ? mc.player.position() : null;
      this.level = mc.level;
      this.pulseCounter = 0;
   }

   @Override
   protected void onDisable() {
      this.flush();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.getConnection() == null) {
         this.buffer.clear();
         return;
      }

      if (this.level != mc.level) {
         this.buffer.clear();
         this.serverPos = mc.player.position();
         this.level = mc.level;
         this.pulseCounter = 0;
         return;
      }

      if (this.buffer.isEmpty()) {
         return;
      }

      if (this.pulse.get() && ++this.pulseCounter >= (int)Math.round(this.pulseTicks.get())) {
         this.pulseCounter = 0;
         this.flush();
      }
   }

   @Override
   public void onKeyPress(int key) {
      if (key != -1 && key == this.flushKey.get()) {
         this.flush();
      }
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (this.flushing) {
         return;
      }

      if (packet instanceof ServerboundMovePlayerPacket move) {
         this.buffer.add(move);
         ci.cancel();
         if (this.buffer.size() >= MAX_BUFFERED) {
            this.flush();
         }

         return;
      }

      if (this.crits.get() && this.isAttack(packet) && !this.buffer.isEmpty()) {
         this.flush();
      }
   }

   private boolean isAttack(Packet<?> packet) {
      if (packet instanceof ServerboundAttackPacket) {
         return true;
      }

      return packet instanceof ServerboundInteractPacket interact && !interact.usingSecondaryAction();
   }

   public void flush() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() == null) {
         this.buffer.clear();
         return;
      }

      this.flushing = true;

      try {
         for (Packet<?> packet : this.buffer) {
            mc.getConnection().send(packet);
            if (packet instanceof ServerboundMovePlayerPacket move && this.serverPos != null) {
               this.serverPos = new Vec3(
                  move.getX(this.serverPos.x), move.getY(this.serverPos.y), move.getZ(this.serverPos.z)
               );
            }
         }
      } finally {
         this.buffer.clear();
         this.flushing = false;
         this.pulseCounter = 0;
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      if (!this.display.get() || this.serverPos == null || mc.player == null || mc.level == null) {
         return;
      }

      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cameraPos = camera.position();
      AABB box = mc.player.getBoundingBox()
         .move(this.serverPos.subtract(mc.player.position()))
         .move(-cameraPos.x, -cameraPos.y, -cameraPos.z);
      int accent = Theme.ACCENT;
      Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());

      collector.submitCustomGeometry(
         poseStack, LINE_TYPE, (pose, consumer) -> this.emitEdges(consumer, pose.pose(), box, right, 0.012F, accent, 220)
      );
      collector.submitCustomGeometry(
         poseStack, FILL_TYPE, (pose, consumer) -> this.emitFaces(consumer, pose.pose(), box, accent, 40)
      );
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
         for (float[] vertex : face) {
            this.vertex(consumer, matrix, vertex[0], vertex[1], vertex[2], r, g, b, alpha);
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
