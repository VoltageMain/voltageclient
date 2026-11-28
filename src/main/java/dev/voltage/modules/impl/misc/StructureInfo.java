package dev.voltage.modules.impl.misc;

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
import dev.voltage.modules.impl.render.AspectRatio;
import dev.voltage.modules.impl.render.Zoom;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class StructureInfo extends Module {
   public static StructureInfo INSTANCE;
   private final BooleanSetting render3DBox = this.setting(new BooleanSetting("3D Боксы", "Визуал", true));
   private final BooleanSetting renderCard = this.setting(new BooleanSetting("Индикатор по центру", "Визуал", true));
   private final BooleanSetting showTimerText = this.setting(new BooleanSetting("Таймер в секундах", "Визуал", true));
   private final BooleanSetting themeColors = this.setting(new BooleanSetting("В цвет темы", "Цвета", true));
   private final BooleanSetting trackTrap = this.setting(new BooleanSetting("Трапки", "Фильтры", true));
   private final BooleanSetting trackPlast = this.setting(new BooleanSetting("Пласты", "Фильтры", true));
   private final BooleanSetting trackStan = this.setting(new BooleanSetting("Стан 30x30", "Фильтры", true));
   private final SliderSetting boxAlpha = this.setting(new SliderSetting("Прозрачность бокса", "Визуал", 40.0, 5.0, 100.0, 1.0));
   private final SliderSetting edgeAlpha = this.setting(new SliderSetting("Яркость контура", "Визуал", 230.0, 50.0, 255.0, 5.0));
   private final ColorSetting trapColor = this.setting(
      new ColorSetting("Цвет трапки", "Цвета", ColorUtil.rgb(0, 230, 118)).visibleWhen(() -> !this.themeColors.get())
   );
   private final ColorSetting plastColor = this.setting(
      new ColorSetting("Цвет пласта", "Цвета", ColorUtil.rgb(0, 229, 255)).visibleWhen(() -> !this.themeColors.get())
   );
   private final ColorSetting stanColor = this.setting(
      new ColorSetting("Цвет стана", "Цвета", ColorUtil.rgb(59, 240, 228)).visibleWhen(() -> !this.themeColors.get())
   );
   public final List<StructureInfo.TrackedStructure> structures = new CopyOnWriteArrayList<>();
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final DepthStencilState DEPTH_TEST = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/structureinfo_fill"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(DEPTH_TEST)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderPipeline EDGE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/structureinfo_edge"))
         .withVertexShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("voltage", "core/world_glow"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier WHITE_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderType BOX_FILL_RENDER_TYPE = RenderType.create(
      "structure_box_fill",
      RenderSetup.builder(FILL_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );
   private static final RenderType BOX_EDGE_RENDER_TYPE = RenderType.create(
      "structure_box_edge",
      RenderSetup.builder(EDGE_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );

   public StructureInfo() {
      super("StructureInfo", "Отображение структур (трапки, пласты, стан 30x30).", Category.MISCELLANEOUS, "Утилиты");
      INSTANCE = this;
   }

   @Override
   protected void onDisable() {
      this.structures.clear();
      super.onDisable();
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         this.structures.removeIf(StructureInfo.TrackedStructure::isExpired);

         for (AbstractClientPlayer player : mc.level.players()) {
            if (player != mc.player) {
               if (this.trackStan.get() && (isStunItem(player.getMainHandItem()) || isStunItem(player.getOffhandItem())) && player.swinging) {
                  this.addOrUpdateStructure(player.position(), StructureInfo.StructureType.STAN, StructureInfo.StructureType.STAN.defaultDuration, null);
               }

               if (this.trackTrap.get() && (isTrapItem(player.getMainHandItem()) || isTrapItem(player.getOffhandItem())) && player.swinging) {
                  this.addOrUpdateStructure(player.position(), StructureInfo.StructureType.TRAPKA, StructureInfo.StructureType.TRAPKA.defaultDuration, null);
               }

               if (this.trackPlast.get() && (isPlastItem(player.getMainHandItem()) || isPlastItem(player.getOffhandItem())) && player.swinging) {
                  this.addOrUpdateStructure(player.position(), StructureInfo.StructureType.PLAST, StructureInfo.StructureType.PLAST.defaultDuration, null);
               }
            }
         }
      } else {
         this.structures.clear();
      }
   }

   public static boolean isStunItem(ItemStack stack) {
      return stack != null && !stack.isEmpty() ? stack.is(Items.NETHER_STAR) : false;
   }

   public static boolean isTrapItem(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      } else if (!stack.is(Items.NETHERITE_SCRAP) && !stack.is(Items.POPPED_CHORUS_FRUIT) && !stack.is(Items.PRISMARINE_SHARD)) {
         String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
         return name.contains("трапк") || name.contains("тряпк") || name.contains("trap");
      } else {
         return true;
      }
   }

   public static boolean isPlastItem(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      }

      if (stack.is(Items.DRIED_KELP)) {
         return true;
      }

      String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
      return name.contains("пласт") || name.contains("платформ");
   }

   public void addOrUpdateStructure(Vec3 center, StructureInfo.StructureType type, long duration, AABB customBounds) {
      if (this.isEnabled()) {
         double searchRadius = type == StructureInfo.StructureType.STAN ? 15.0 : 3.5;

         for (StructureInfo.TrackedStructure existing : this.structures) {
            if (existing.type == type && existing.center.distanceTo(center) <= searchRadius) {
               this.structures.remove(existing);
               break;
            }
         }

         AABB box = customBounds;
         if (box == null) {
            if (type == StructureInfo.StructureType.STAN) {
               box = new AABB(center.x - 15.0, center.y, center.z - 15.0, center.x + 15.0, center.y + 30.0, center.z + 15.0);
            } else if (type == StructureInfo.StructureType.TRAPKA) {
               box = new AABB(center.x - 1.5, center.y, center.z - 1.5, center.x + 1.5, center.y + 3.0, center.z + 1.5);
            } else {
               box = new AABB(center.x - 2.5, center.y, center.z - 2.5, center.x + 2.5, center.y + 3.0, center.z + 2.5);
            }
         }

         this.structures.add(new StructureInfo.TrackedStructure(center, type, duration, box));
      }
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (packet instanceof ServerboundUseItemPacket || packet instanceof ServerboundUseItemOnPacket) {
            ItemStack main = mc.player.getMainHandItem();
            ItemStack off = mc.player.getOffhandItem();
            if ((isStunItem(main) || isStunItem(off)) && this.trackStan.get()) {
               this.addOrUpdateStructure(mc.player.position(), StructureInfo.StructureType.STAN, StructureInfo.StructureType.STAN.defaultDuration, null);
            } else if ((isTrapItem(main) || isTrapItem(off)) && this.trackTrap.get()) {
               this.addOrUpdateStructure(mc.player.position(), StructureInfo.StructureType.TRAPKA, StructureInfo.StructureType.TRAPKA.defaultDuration, null);
            } else if ((isPlastItem(main) || isPlastItem(off)) && this.trackPlast.get()) {
               this.addOrUpdateStructure(mc.player.position(), StructureInfo.StructureType.PLAST, StructureInfo.StructureType.PLAST.defaultDuration, null);
            }
         }
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         if (packet instanceof ClientboundSystemChatPacket chatPacket) {
            String raw = chatPacket.content().getString().toLowerCase(Locale.ROOT);
            Vec3 pPos = mc.player.position();
            if ((raw.contains("использовал трапк") || raw.contains("активировал трапк") || raw.contains("used trap")) && this.trackTrap.get()) {
               this.addOrUpdateStructure(pPos, StructureInfo.StructureType.TRAPKA, StructureInfo.StructureType.TRAPKA.defaultDuration, null);
            } else if ((raw.contains("использовал пласт") || raw.contains("активировал пласт") || raw.contains("used plast")) && this.trackPlast.get()) {
               this.addOrUpdateStructure(pPos, StructureInfo.StructureType.PLAST, StructureInfo.StructureType.PLAST.defaultDuration, null);
            } else if ((raw.contains("использовал стан") || raw.contains("активировал стан") || raw.contains("used stun")) && this.trackStan.get()) {
               this.addOrUpdateStructure(pPos, StructureInfo.StructureType.STAN, StructureInfo.StructureType.STAN.defaultDuration, null);
            }
         }
      }
   }

   private int getStructureColor(StructureInfo.StructureType type) {
      if (this.themeColors.get()) {
         return Theme.ACCENT;
      }

      return switch (type) {
         case TRAPKA -> this.trapColor.get();
         case PLAST -> this.plastColor.get();
         case STAN -> this.stanColor.get();
      };
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (this.render3DBox.get() && !this.structures.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.gameRenderer.mainCamera() != null) {
            Vec3 camPos = mc.gameRenderer.mainCamera().position();
            int baseFillAlpha = this.boxAlpha.get().intValue();
            int baseEdgeAlpha = this.edgeAlpha.get().intValue();

            for (StructureInfo.TrackedStructure s : this.structures) {
               if ((s.type != StructureInfo.StructureType.TRAPKA || this.trackTrap.get())
                  && (s.type != StructureInfo.StructureType.PLAST || this.trackPlast.get())
                  && (s.type != StructureInfo.StructureType.STAN || this.trackStan.get())) {
                  AABB box = s.bounds;
                  if (box != null) {
                     int color = this.getStructureColor(s.type);
                     float progress = s.progress();
                     int fillA = (int)(baseFillAlpha * Math.max(0.35F, progress));
                     int edgeA = (int)(baseEdgeAlpha * Math.max(0.5F, progress));
                     float minX = (float)(box.minX - camPos.x);
                     float minY = (float)(box.minY - camPos.y);
                     float minZ = (float)(box.minZ - camPos.z);
                     float maxX = (float)(box.maxX - camPos.x);
                     float maxY = (float)(box.maxY - camPos.y);
                     float maxZ = (float)(box.maxZ - camPos.z);
                     poseStack.pushPose();
                     if (fillA > 0) {
                        collector.submitCustomGeometry(poseStack, BOX_FILL_RENDER_TYPE, (pose, consumer) -> {
                           Matrix4f matrix = pose.pose();
                           this.renderFaces(consumer, matrix, minX, minY, minZ, maxX, maxY, maxZ, color, fillA);
                        });
                     }

                     if (edgeA > 0) {
                        collector.submitCustomGeometry(poseStack, BOX_EDGE_RENDER_TYPE, (pose, consumer) -> {
                           Matrix4f matrix = pose.pose();
                           this.renderEdges(consumer, matrix, minX, minY, minZ, maxX, maxY, maxZ, color, edgeA);
                        });
                     }

                     poseStack.popPose();
                  }
               }
            }
         }
      }
   }

   private void renderFaces(
      VertexConsumer consumer, Matrix4f matrix, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int color, int fillAlpha
   ) {
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      this.addQuad(consumer, matrix, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, r, g, b, fillAlpha);
      this.addQuad(consumer, matrix, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, r, g, b, fillAlpha);
      this.addQuad(consumer, matrix, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, r, g, b, fillAlpha);
      this.addQuad(consumer, matrix, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, fillAlpha);
      this.addQuad(consumer, matrix, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, r, g, b, fillAlpha);
      this.addQuad(consumer, matrix, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, r, g, b, fillAlpha);
   }

   private void renderEdges(
      VertexConsumer consumer, Matrix4f matrix, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int color, int edgeAlpha
   ) {
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      float thick = 0.055F;
      this.addBoxEdge(consumer, matrix, minX, minY, minZ, maxX, minY, minZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, minY, maxZ, maxX, minY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, minY, minZ, minX, minY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, maxX, minY, minZ, maxX, minY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, maxY, minZ, maxX, maxY, minZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, maxY, maxZ, maxX, maxY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, maxY, minZ, minX, maxY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, minY, minZ, minX, maxY, minZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, maxX, minY, minZ, maxX, maxY, minZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, minX, minY, maxZ, minX, maxY, maxZ, thick, r, g, b, edgeAlpha);
      this.addBoxEdge(consumer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, thick, r, g, b, edgeAlpha);
   }

   private void addQuad(
      VertexConsumer c,
      Matrix4f m,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      float x3,
      float y3,
      float z3,
      float x4,
      float y4,
      float z4,
      int r,
      int g,
      int b,
      int a
   ) {
      c.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
      c.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
      c.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
      c.addVertex(m, x4, y4, z4).setColor(r, g, b, a).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setUv2(240, 240).setNormal(0.0F, 1.0F, 0.0F);
   }

   private void addBoxEdge(VertexConsumer c, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float thick, int r, int g, int b, int a) {
      float h = thick * 0.5F;
      float dx = x2 - x1;
      float dy = y2 - y1;
      float dz = z2 - z1;
      if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > Math.abs(dz)) {
         this.addQuad(c, m, x1 - h, y1, z1 - h, x1 + h, y1, z1 - h, x2 + h, y2, z2 - h, x2 - h, y2, z2 - h, r, g, b, a);
         this.addQuad(c, m, x1 - h, y1, z1 + h, x1 + h, y1, z1 + h, x2 + h, y2, z2 + h, x2 - h, y2, z2 + h, r, g, b, a);
      } else if (Math.abs(dx) > Math.abs(dz)) {
         this.addQuad(c, m, x1, y1 - h, z1 - h, x2, y2 - h, z2 - h, x2, y2 + h, z2 - h, x1, y1 + h, z1 - h, r, g, b, a);
         this.addQuad(c, m, x1, y1 - h, z1 + h, x2, y2 - h, z2 + h, x2, y2 + h, z2 + h, x1, y1 + h, z1 + h, r, g, b, a);
      } else {
         this.addQuad(c, m, x1 - h, y1 - h, z1, x2 - h, y2 - h, z2, x2 - h, y2 + h, z2, x1 - h, y1 + h, z1, r, g, b, a);
         this.addQuad(c, m, x1 + h, y1 - h, z1, x2 + h, y2 - h, z2, x2 + h, y2 + h, z2, x1 + h, y1 + h, z1, r, g, b, a);
      }
   }

   @Override
   public void onRender2D(Renderer2D renderer, DeltaTracker deltaTracker) {
      if (this.renderCard.get() && !this.structures.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            for (StructureInfo.TrackedStructure s : this.structures) {
               if ((s.type != StructureInfo.StructureType.TRAPKA || this.trackTrap.get())
                  && (s.type != StructureInfo.StructureType.PLAST || this.trackPlast.get())
                  && (s.type != StructureInfo.StructureType.STAN || this.trackStan.get())) {
                  Vec3 center = s.center;
                  Vec2 screenPos = this.worldToScreen(mc, center.x, center.y + 1.8, center.z);
                  double dist = mc.player.position().distanceTo(center);
                  float cx;
                  float cy;
                  float scale;
                  if (screenPos != null) {
                     cx = screenPos.x;
                     cy = screenPos.y;
                     scale = (float)Mth.clamp(1.0 - dist / 60.0 * 0.45, 0.65, 1.15);
                  } else {
                     if (!(dist <= 16.0)) {
                        continue;
                     }

                     cx = mc.getWindow().getGuiScaledWidth() / 2.0F;
                     cy = mc.getWindow().getGuiScaledHeight() * 0.68F;
                     scale = 1.0F;
                  }

                  float cardSize = 40.0F * scale;
                  float half = cardSize * 0.5F;
                  float radius = 10.0F * scale;
                  renderer.shadow(cx - half, cy - half, cardSize, cardSize, radius, 6.0F * scale, 1342177280);
                  renderer.blurRect(false, cx - half, cy - half, cardSize, cardSize, radius, ColorUtil.rgba(10, 14, 20, 160));
                  int color = this.getStructureColor(s.type);
                  float progress = s.progress();
                  float ringRadius = 13.5F * scale;
                  float thickness = 2.4F * scale;
                  renderer.ringArc(cx, cy, ringRadius, thickness, -90.0F, 270.0F, 587202559);
                  float endAngle = -90.0F + progress * 360.0F;
                  renderer.ringArc(cx, cy, ringRadius, thickness, -90.0F, endAngle, color);

                  ItemStack iconStack = switch (s.type) {
                     case TRAPKA -> new ItemStack(Items.NETHERITE_SCRAP);
                     case PLAST -> new ItemStack(Items.DRIED_KELP);
                     case STAN -> new ItemStack(Items.NETHER_STAR);
                  };
                  float itemSize = 16.0F;
                  float itemScale = 9.5F / itemSize * scale;
                  float itemX = cx - itemSize * itemScale * 0.5F;
                  float itemY = cy - 4.5F * scale - itemSize * itemScale * 0.5F;
                  renderer.itemOnly(iconStack, itemX, itemY, itemScale);
                  if (this.showTimerText.get()) {
                     int totalSec = (int)Math.ceil(s.remainingSeconds());
                     int min = totalSec / 60;
                     int sec = totalSec % 60;
                     String timeText = String.format(Locale.ROOT, "%d:%02d", min, sec);
                     float fontSize = 7.5F * scale;
                     float textW = Fonts.MEDIUM.width(timeText, fontSize);
                     float textY = cy + 1.8F * scale;
                     Fonts.MEDIUM.draw(renderer, timeText, cx - textW * 0.5F, textY, fontSize, -1);
                  }
               }
            }
         }
      }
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

   static {
      AfterTerrainTypes.register(BOX_FILL_RENDER_TYPE);
      AfterTerrainTypes.register(BOX_EDGE_RENDER_TYPE);
   }

   public enum StructureType {
      TRAPKA("Трапка", 15000L, 3.0, 3.0, 3.0),
      PLAST("Пласт", 15000L, 5.0, 3.0, 5.0),
      STAN("Стан 30x30", 15000L, 30.0, 30.0, 30.0);

      public final String title;
      public final long defaultDuration;
      public final double width;
      public final double height;
      public final double depth;

      StructureType(String title, long defaultDuration, double width, double height, double depth) {
         this.title = title;
         this.defaultDuration = defaultDuration;
         this.width = width;
         this.height = height;
         this.depth = depth;
      }
   }

   public static class TrackedStructure {
      public final Vec3 center;
      public final StructureInfo.StructureType type;
      public final long creationTime;
      public final long duration;
      public final AABB bounds;

      public TrackedStructure(Vec3 center, StructureInfo.StructureType type, long duration, AABB bounds) {
         this.center = center;
         this.type = type;
         this.creationTime = System.currentTimeMillis();
         this.duration = duration;
         this.bounds = bounds;
      }

      public float remainingSeconds() {
         long remaining = this.creationTime + this.duration - System.currentTimeMillis();
         return Math.max(0.0F, (float)remaining / 1000.0F);
      }

      public float progress() {
         long remaining = this.creationTime + this.duration - System.currentTimeMillis();
         return Math.max(0.0F, Math.min(1.0F, (float)remaining / (float)this.duration));
      }

      public boolean isExpired() {
         return System.currentTimeMillis() >= this.creationTime + this.duration;
      }
   }
}
