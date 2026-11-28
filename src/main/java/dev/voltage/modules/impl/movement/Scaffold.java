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
import dev.voltage.api.storages.FreeLookStorage;
import dev.voltage.api.storages.RotationStorage;
import dev.voltage.gui.theme.Theme;
import dev.voltage.mixin.MinecraftAccessor;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.Fonts;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.math.GCDUtil;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.rotate.Rotation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.joml.Matrix4f;

public final class Scaffold extends Module {
   public static Scaffold INSTANCE;
   public final ModeSetting lookDir = this.setting(new ModeSetting("Взгляд", "Ротация", "Назад", "Назад", "На грань", "Диагональ", "Вперед"));
   public final ModeSetting rotMode = this.setting(new ModeSetting("Режим ротации", "Ротация", "Polar", "Polar", "Legit", "Snap"));
   public final ModeSetting rotVisual = this.setting(new ModeSetting("Визуал ротации", "Ротация", "Silent", "Silent", "Client"));
   public final SliderSetting yawSpeed = this.setting(new SliderSetting("Скорость Yaw", "Ротация", 180.0, 30.0, 180.0, 5.0));
   public final SliderSetting pitchSpeed = this.setting(new SliderSetting("Скорость Pitch", "Ротация", 180.0, 30.0, 180.0, 5.0));
   public final ModeSetting towerMode = this.setting(new ModeSetting("Башня", "Механика", "Legit", "Legit", "None"));
   public final BooleanSetting allowSprint = this.setting(new BooleanSetting("Спринт", "Механика", true));
   public final BooleanSetting raycastCheck = this.setting(new BooleanSetting("Проверка луча (Polar)", "Механика", true));
   public final BooleanSetting safeWalk = this.setting(new BooleanSetting("SafeWalk", "Механика", false));
   public final BooleanSetting eagle = this.setting(new BooleanSetting("Eagle (AutoSneak)", "Механика", false));
   public final BooleanSetting keepY = this.setting(new BooleanSetting("Keep Y", "Механика", false));
   public final ModeSetting swing = this.setting(new ModeSetting("Свинг", "Механика", "Client", "Client", "Packet", "None"));
   public final BooleanSetting autoSwap = this.setting(new BooleanSetting("Авто-выбор блоков", "Механика", true));
   public final SliderSetting delay = this.setting(new SliderSetting("Задержка (тики)", "Механика", 0.0, 0.0, 5.0, 1.0));
   public final BooleanSetting renderBlock = this.setting(new BooleanSetting("Рендер блока", "Визуал", true));
   public final BooleanSetting themeColors = this.setting(new BooleanSetting("Цвета темы", "Визуал", true));
   public final ColorSetting customColor = this.setting(
      new ColorSetting("Цвет бокса", "Визуал", ColorUtil.rgb(90, 160, 255)).visibleWhen(() -> !this.themeColors.get())
   );
   public final BooleanSetting hudCounter = this.setting(new BooleanSetting("Счетчик блоков", "Визуал", true));
   public final BooleanSetting hudLiquid = this.setting(new BooleanSetting("Liquid (HUD)", "Визуал", false).visibleWhen(this.hudCounter::get));
   public final SliderSetting hudX = this.setting(new SliderSetting("hudX", "Position", 20.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   public final SliderSetting hudY = this.setting(new SliderSetting("hudY", "Position", 240.0, 0.0, 2000.0, 1.0).visibleWhen(() -> false));
   private Scaffold.PlaceData currentData;
   private Rotation activeRotation;
   private BlockPos lastPlacedPos;
   private int startY = -1;
   private int towerBaseY = -1;
   private int placeTicks = 0;
   private int lastSlot = -1;
   private boolean isSneakingEagle = false;
   private float animatedBlockCount = 0.0F;
   private static final DepthStencilState NO_DEPTH = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
   private static final RenderPipeline SCAFFOLD_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/scaffold_box"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
         .withDepthStencilState(NO_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final Identifier WHITE_TEX = Identifier.fromNamespaceAndPath("voltage", "textures/targetesp/white.png");
   private static final RenderType SCAFFOLD_RENDER_TYPE = RenderType.create(
      "scaffold_box_render",
      RenderSetup.builder(SCAFFOLD_PIPELINE).withTexture("Sampler0", WHITE_TEX).withTexture("Sampler2", WHITE_TEX).sortOnUpload().createRenderSetup()
   );

   public Scaffold() {
      super("Scaffold", "Автоматически строит мост под игроком с легитными сайлент-ротациями головы.", Category.MOVEMENT, "Движение");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         this.startY = (int)Math.floor(mc.player.getY());
         this.towerBaseY = -1;
         this.lastSlot = mc.player.getInventory().getSelectedSlot();
         this.activeRotation = null;
      }

      this.currentData = null;
      this.lastPlacedPos = null;
      this.placeTicks = 0;
      this.isSneakingEagle = false;
   }

   @Override
   protected void onDisable() {
      Minecraft mc = Minecraft.getInstance();
      if (RotationStorage.instance != null && RotationStorage.instance.isRotating()) {
         RotationStorage.instance.stopRotation();
      }

      if (mc.player != null
         && this.lastSlot != -1
         && this.autoSwap.get()
         && this.lastSlot >= 0
         && this.lastSlot < 9
         && mc.player.getInventory().getSelectedSlot() != this.lastSlot) {
         HotbarUtil.switchTo(this.lastSlot);
      }

      this.currentData = null;
      this.activeRotation = null;
      this.lastPlacedPos = null;
      this.startY = -1;
      this.towerBaseY = -1;
      this.lastSlot = -1;
      this.isSneakingEagle = false;
   }

   @Override
   public void onClientTickStart() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (!this.allowSprint.get() && mc.player.isSprinting()) {
            mc.player.setSprinting(false);
         }

         if (mc.player.onGround()) {
            this.startY = (int)Math.floor(mc.player.getY());
         }

         this.handleTower();
         this.currentData = this.findPlacementData();
         this.updateRotation();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         this.placeTicks++;
         if (this.placeTicks >= this.delay.get().intValue()) {
            if (this.currentData != null) {
               if (this.currentData.targetPos.equals(this.lastPlacedPos)) {
                  BlockState state = mc.level.getBlockState(this.currentData.targetPos);
                  if (!state.canBeReplaced() && !state.isAir()) {
                     return;
                  }
               }

               InteractionHand hand = this.getBlockHand();
               if (hand == null && this.autoSwap.get()) {
                  int slot = getBestBlockSlot();
                  if (slot != -1) {
                     mc.player.getInventory().setSelectedSlot(slot);
                     mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
                     hand = InteractionHand.MAIN_HAND;
                  }
               }

               if (hand != null) {
                  if (!(mc.player.getEyePosition().distanceTo(this.currentData.hitVec) > 4.2)) {
                     if (this.towerBaseY == -1 || !mc.options.keyJump.isDown() || !(mc.player.getBoundingBox().minY < this.currentData.targetPos.getY() + 0.95)
                        )
                      {
                        BlockHitResult finalHit;
                        if (this.raycastCheck.get()) {
                           BlockHitResult raycastHit = this.raycastServer(this.currentData.neighborPos, this.currentData.facing);
                           if (raycastHit == null) {
                              return;
                           }

                           finalHit = raycastHit;
                        } else {
                           finalHit = new BlockHitResult(this.currentData.hitVec, this.currentData.facing, this.currentData.neighborPos, false);
                        }

                        float savedYaw = mc.player.getYRot();
                        float savedPitch = mc.player.getXRot();
                        boolean needSwap = RotationStorage.instance != null
                           && RotationStorage.instance.isRotating()
                           && !RotationStorage.instance.clientRotation();
                        if (needSwap) {
                           mc.player.setYRot(RotationStorage.instance.serverYaw());
                           mc.player.setXRot(RotationStorage.instance.serverPitch());
                        }

                        try {
                           InteractionResult result = mc.gameMode.useItemOn(mc.player, hand, finalHit);
                           if (result.consumesAction()) {
                              this.lastPlacedPos = this.currentData.targetPos;
                              this.placeTicks = 0;
                              this.handleSwing(hand);
                              if (mc instanceof MinecraftAccessor accessor) {
                                 accessor.setRightClickDelay(4);
                              }

                              if (this.eagle.get() && this.isSneakingEagle) {
                                 this.isSneakingEagle = false;
                              }
                           }
                        } finally {
                           if (needSwap) {
                              mc.player.setYRot(savedYaw);
                              mc.player.setXRot(savedPitch);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private BlockHitResult raycastServer(BlockPos targetNeighbor, Direction targetFacing) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         float yaw = RotationStorage.instance != null && RotationStorage.instance.isRotating() ? RotationStorage.instance.serverYaw() : mc.player.getYRot();
         float pitch = RotationStorage.instance != null && RotationStorage.instance.isRotating() ? RotationStorage.instance.serverPitch() : mc.player.getXRot();
         Vec3 eyePos = mc.player.getEyePosition();
         Vec3 rotVec = getRotationVector(yaw, pitch);
         Vec3 endPos = eyePos.add(rotVec.scale(4.5));
         BlockHitResult hit = mc.level.clip(new ClipContext(eyePos, endPos, Block.OUTLINE, Fluid.NONE, mc.player));
         return hit == null
               || hit.getType() != Type.BLOCK
               || !hit.getBlockPos().equals(targetNeighbor)
               || targetFacing != null && hit.getDirection() != targetFacing
            ? null
            : hit;
      } else {
         return null;
      }
   }

   public static Vec3 getRotationVector(float yaw, float pitch) {
      float f = pitch * (float) (Math.PI / 180.0);
      float g = -yaw * (float) (Math.PI / 180.0);
      float h = Mth.cos(g);
      float i = Mth.sin(g);
      float j = Mth.cos(f);
      float k = Mth.sin(f);
      return new Vec3(i * j, -k, h * j);
   }

   @Override
   public void onMoveInput(ClientInput input) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         boolean moving = isPlayerMoving();
         if (this.eagle.get() && mc.player.onGround() && moving) {
            boolean nearEdge = this.isNearEdge();
            if (nearEdge && this.currentData != null) {
               this.isSneakingEagle = true;
            } else {
               this.isSneakingEagle = false;
            }

            if (this.isSneakingEagle && input.keyPresses != null) {
               input.keyPresses = new Input(
                  input.keyPresses.forward(),
                  input.keyPresses.backward(),
                  input.keyPresses.left(),
                  input.keyPresses.right(),
                  input.keyPresses.jump(),
                  true,
                  input.keyPresses.sprint()
               );
            }
         }

         if (this.safeWalk.get() && mc.player.onGround() && !this.isSneakingEagle) {
            double[] offset = getMovementOffset(0.2);
            Vec3 pos = mc.player.position();
            BlockPos futurePos = BlockPos.containing(pos.x + offset[0], pos.y - 0.5, pos.z + offset[1]);
            if (mc.level.getBlockState(futurePos).isAir() && this.currentData == null && input.keyPresses != null) {
               input.keyPresses = new Input(
                  input.keyPresses.forward(),
                  input.keyPresses.backward(),
                  input.keyPresses.left(),
                  input.keyPresses.right(),
                  input.keyPresses.jump(),
                  true,
                  input.keyPresses.sprint()
               );
            }
         }

         if (RotationStorage.instance != null && RotationStorage.instance.isRotating() && !RotationStorage.instance.clientRotation()) {
            MovingUtil.fixMovementFree(input);
         }
      }
   }

   private boolean isNearEdge() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         double x = mc.player.getX();
         double y = mc.player.getY();
         double z = mc.player.getZ();
         BlockPos p1 = BlockPos.containing(x - 0.25, y - 0.5, z - 0.25);
         BlockPos p2 = BlockPos.containing(x + 0.25, y - 0.5, z - 0.25);
         BlockPos p3 = BlockPos.containing(x - 0.25, y - 0.5, z + 0.25);
         BlockPos p4 = BlockPos.containing(x + 0.25, y - 0.5, z + 0.25);
         return mc.level.getBlockState(p1).isAir()
            || mc.level.getBlockState(p2).isAir()
            || mc.level.getBlockState(p3).isAir()
            || mc.level.getBlockState(p4).isAir();
      } else {
         return false;
      }
   }

   public static boolean isPlayerMoving() {
      Minecraft mc = Minecraft.getInstance();
      return mc.options == null
         ? false
         : mc.options.keyUp.isDown() || mc.options.keyDown.isDown() || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
   }

   public static float getPlayerMovementYaw() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0.0F;
      }

      float yaw = FreeLookStorage.isActive() ? FreeLookStorage.getFreeYaw() : mc.player.getYRot();
      boolean forward = mc.options.keyUp.isDown();
      boolean backward = mc.options.keyDown.isDown();
      boolean left = mc.options.keyLeft.isDown();
      boolean right = mc.options.keyRight.isDown();
      if (forward && !backward) {
         if (left && !right) {
            yaw -= 45.0F;
         } else if (right && !left) {
            yaw += 45.0F;
         }
      } else if (backward && !forward) {
         if (left && !right) {
            yaw -= 135.0F;
         } else if (right && !left) {
            yaw += 135.0F;
         } else {
            yaw += 180.0F;
         }
      } else if (left && !right) {
         yaw -= 90.0F;
      } else if (right && !left) {
         yaw += 90.0F;
      }

      return Mth.wrapDegrees(yaw);
   }

   public static double[] getMovementOffset(double distance) {
      if (!isPlayerMoving()) {
         return new double[]{0.0, 0.0};
      }

      float moveYaw = getPlayerMovementYaw();
      double rad = Math.toRadians(moveYaw);
      double dx = -Math.sin(rad) * distance;
      double dz = Math.cos(rad) * distance;
      return new double[]{dx, dz};
   }

   private void handleTower() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if ("Legit".equals(this.towerMode.get())) {
            if (!mc.options.keyJump.isDown()) {
               this.towerBaseY = -1;
            } else {
               if (mc.player.onGround()) {
                  this.towerBaseY = (int)Math.floor(mc.player.getY());
                  mc.player.jumpFromGround();
               }
            }
         }
      }
   }

   private Scaffold.PlaceData findPlacementData() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         double px = mc.player.getX();
         double py = mc.player.getY();
         double pz = mc.player.getZ();
         int targetY;
         if (this.towerBaseY != -1 && mc.options.keyJump.isDown()) {
            targetY = this.towerBaseY;
         } else if (this.keepY.get() && this.startY != -1 && !mc.options.keyJump.isDown()) {
            targetY = this.startY - 1;
         } else {
            targetY = (int)Math.floor(py - 0.8);
         }

         Vec3 eyePos = mc.player.getEyePosition();
         BlockPos underPos = BlockPos.containing(px, targetY, pz);
         if (mc.level.getBlockState(underPos).canBeReplaced()) {
            Scaffold.PlaceData data = this.getBestPlaceData(underPos, eyePos);
            if (data != null) {
               return data;
            }
         }

         if (isPlayerMoving()) {
            double[] offset1 = getMovementOffset(0.45);
            BlockPos edgePos1 = BlockPos.containing(px + offset1[0], targetY, pz + offset1[1]);
            if (mc.level.getBlockState(edgePos1).canBeReplaced()) {
               Scaffold.PlaceData data = this.getBestPlaceData(edgePos1, eyePos);
               if (data != null) {
                  return data;
               }
            }

            double[] offset2 = getMovementOffset(0.9);
            BlockPos edgePos2 = BlockPos.containing(px + offset2[0], targetY, pz + offset2[1]);
            if (mc.level.getBlockState(edgePos2).canBeReplaced()) {
               Scaffold.PlaceData data = this.getBestPlaceData(edgePos2, eyePos);
               if (data != null) {
                  return data;
               }
            }
         }

         BlockPos[] horizontal = new BlockPos[]{underPos.north(), underPos.south(), underPos.west(), underPos.east()};

         for (BlockPos h : horizontal) {
            if (mc.level.getBlockState(h).canBeReplaced()) {
               Scaffold.PlaceData data = this.getBestPlaceData(h, eyePos);
               if (data != null) {
                  return data;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private Scaffold.PlaceData getBestPlaceData(BlockPos targetPos, Vec3 eyePos) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      }

      List<Scaffold.PlaceData> candidates = new ArrayList<>();
      BlockPos below = targetPos.below();
      if (this.isSolid(below)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, below, Direction.UP, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      BlockPos north = targetPos.north();
      if (this.isSolid(north)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, north, Direction.SOUTH, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      BlockPos south = targetPos.south();
      if (this.isSolid(south)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, south, Direction.NORTH, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      BlockPos west = targetPos.west();
      if (this.isSolid(west)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, west, Direction.EAST, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      BlockPos east = targetPos.east();
      if (this.isSolid(east)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, east, Direction.WEST, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      BlockPos above = targetPos.above();
      if (this.isSolid(above)) {
         Scaffold.PlaceData data = this.createPlaceData(targetPos, above, Direction.DOWN, eyePos);
         if (data != null) {
            candidates.add(data);
         }
      }

      if (candidates.isEmpty()) {
         BlockPos[] diagonalBelow = new BlockPos[]{targetPos.north().below(), targetPos.south().below(), targetPos.west().below(), targetPos.east().below()};

         for (BlockPos diag : diagonalBelow) {
            if (this.isSolid(diag)) {
               Scaffold.PlaceData data = this.createPlaceData(targetPos, diag, Direction.UP, eyePos);
               if (data != null) {
                  candidates.add(data);
               }
            }
         }
      }

      if (candidates.isEmpty()) {
         return null;
      }

      Scaffold.PlaceData best = null;
      double minDist = Double.MAX_VALUE;

      for (Scaffold.PlaceData candidate : candidates) {
         double dist = eyePos.distanceTo(candidate.hitVec);
         if (dist < minDist) {
            minDist = dist;
            best = candidate;
         }
      }

      return best != null ? best : candidates.get(0);
   }

   private boolean isSolid(BlockPos pos) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return false;
      }

      BlockState state = mc.level.getBlockState(pos);
      return !state.canBeReplaced() && !state.isAir();
   }

   private Scaffold.PlaceData createPlaceData(BlockPos targetPos, BlockPos neighbor, Direction facing, Vec3 eyePos) {
      double nx = neighbor.getX();
      double ny = neighbor.getY();
      double nz = neighbor.getZ();
      double hitX;
      double hitY;
      double hitZ;
      if (facing == Direction.UP) {
         hitX = nx + 0.5;
         hitY = ny + 1.0;
         hitZ = nz + 0.5;
      } else if (facing == Direction.DOWN) {
         hitX = nx + 0.5;
         hitY = ny;
         hitZ = nz + 0.5;
      } else if (facing == Direction.NORTH) {
         hitX = nx + 0.5;
         hitY = ny + 0.8;
         hitZ = nz;
      } else if (facing == Direction.SOUTH) {
         hitX = nx + 0.5;
         hitY = ny + 0.8;
         hitZ = nz + 1.0;
      } else if (facing == Direction.WEST) {
         hitX = nx;
         hitY = ny + 0.8;
         hitZ = nz + 0.5;
      } else {
         hitX = nx + 1.0;
         hitY = ny + 0.8;
         hitZ = nz + 0.5;
      }

      Vec3 hitVec = new Vec3(hitX, hitY, hitZ);
      if (eyePos.distanceTo(hitVec) > 4.2) {
         return null;
      }

      Rotation rot = toRotation(eyePos, hitVec);
      float fixedYaw = GCDUtil.getFixedRotation(rot.getYaw());
      float fixedPitch = GCDUtil.getFixedRotation(rot.getPitch());
      fixedPitch = Mth.clamp(fixedPitch, 10.0F, 89.5F);
      return new Scaffold.PlaceData(targetPos, neighbor, facing, hitVec, new Rotation(fixedYaw, fixedPitch));
   }

   private void updateRotation() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         float moveYaw = getPlayerMovementYaw();
         String mode = this.lookDir.get();
         if ("Назад".equals(mode)) {
            float targetYaw = Mth.wrapDegrees(moveYaw + 180.0F);
            float targetPitch = this.currentData != null ? this.currentData.rotation.getPitch() : 79.5F;
            this.activeRotation = new Rotation(GCDUtil.getFixedRotation(targetYaw), GCDUtil.getFixedRotation(targetPitch));
         } else if ("Диагональ".equals(mode)) {
            float targetYaw = Mth.wrapDegrees(moveYaw + 135.0F);
            float targetPitch = this.currentData != null ? this.currentData.rotation.getPitch() : 79.5F;
            this.activeRotation = new Rotation(GCDUtil.getFixedRotation(targetYaw), GCDUtil.getFixedRotation(targetPitch));
         } else if ("Вперед".equals(mode)) {
            float targetYaw = moveYaw;
            float targetPitch = this.currentData != null ? this.currentData.rotation.getPitch() : 79.5F;
            this.activeRotation = new Rotation(GCDUtil.getFixedRotation(targetYaw), GCDUtil.getFixedRotation(targetPitch));
         } else if (this.currentData != null) {
            this.activeRotation = this.currentData.rotation;
         }

         if (this.activeRotation != null) {
            boolean client = "Client".equals(this.rotVisual.get());
            float ySpeed = (float)this.yawSpeed.get().doubleValue();
            float pSpeed = (float)this.pitchSpeed.get().doubleValue();
            if (!"Snap".equals(this.rotMode.get()) && !"Polar".equals(this.rotMode.get())) {
               RotationStorage.update(this.activeRotation, ySpeed, pSpeed, 28.0F, 22.0F, 100, 2, client);
            } else {
               RotationStorage.updateRaw(this.activeRotation, Float.MAX_VALUE, Float.MAX_VALUE, 35.0F, 30.0F, 100, 2, client);
            }
         }
      }
   }

   public static Rotation toRotation(Vec3 from, Vec3 to) {
      double dx = to.x - from.x;
      double dy = to.y - from.y;
      double dz = to.z - from.z;
      double dist = Math.hypot(dx, dz);
      float yaw = (float)Mth.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float pitch = (float)Mth.wrapDegrees(Math.toDegrees(-Math.atan2(dy, dist)));
      return new Rotation(yaw, pitch);
   }

   private InteractionHand getBlockHand() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return null;
      } else if (isValidBlock(mc.player.getOffhandItem())) {
         return InteractionHand.OFF_HAND;
      } else {
         return isValidBlock(mc.player.getMainHandItem()) ? InteractionHand.MAIN_HAND : null;
      }
   }

   private void handleSwing(InteractionHand hand) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         String s = this.swing.get();
         if ("Client".equals(s)) {
            mc.player.swing(hand);
         } else if ("Packet".equals(s)) {
            mc.getConnection().send(new ServerboundSwingPacket(hand));
         }
      }
   }

   public static boolean isValidBlock(ItemStack stack) {
      if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem) {
         net.minecraft.world.level.block.Block block = blockItem.getBlock();
         if (block instanceof FallingBlock) {
            return false;
         } else if (block instanceof BaseEntityBlock) {
            return false;
         } else if (block instanceof BushBlock || block instanceof WebBlock) {
            return false;
         } else if (block instanceof LadderBlock || block instanceof TorchBlock) {
            return false;
         } else if (block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock) {
            return false;
         } else if (block instanceof TntBlock || block instanceof SlimeBlock || block instanceof HoneyBlock) {
            return false;
         } else if (block instanceof SlabBlock || block instanceof StairBlock || block instanceof WallBlock || block instanceof FenceBlock) {
            return false;
         } else {
            return block instanceof AnvilBlock || block instanceof CraftingTableBlock
               ? false
               : !(block instanceof BedBlock) && !(block instanceof ScaffoldingBlock);
         }
      } else {
         return false;
      }
   }

   public static int getBestBlockSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }

      int bestSlot = -1;
      int maxCount = 0;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (isValidBlock(stack) && stack.getCount() > maxCount) {
            maxCount = stack.getCount();
            bestSlot = i;
         }
      }

      return bestSlot;
   }

   public static int getTotalBlockCount() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return 0;
      }

      int count = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (isValidBlock(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      if (this.renderBlock.get() && this.currentData != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.gameRenderer.mainCamera() != null) {
            Vec3 cam = mc.gameRenderer.mainCamera().position();
            BlockPos pos = this.currentData.targetPos;
            double minX = pos.getX() - cam.x;
            double minY = pos.getY() - cam.y;
            double minZ = pos.getZ() - cam.z;
            double maxX = minX + 1.0;
            double maxY = minY + 1.0;
            double maxZ = minZ + 1.0;
            int color = this.themeColors.get() ? Theme.ACCENT : this.customColor.get();
            int r = color >> 16 & 0xFF;
            int g = color >> 8 & 0xFF;
            int b = color & 0xFF;
            int fillAlpha = 45;
            int edgeAlpha = 220;
            poseStack.pushPose();
            collector.submitCustomGeometry(
               poseStack,
               SCAFFOLD_RENDER_TYPE,
               (pose, consumer) -> {
                  Matrix4f matrix = pose.pose();
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)minX,
                     (float)minY,
                     (float)minZ,
                     (float)maxX,
                     (float)minY,
                     (float)minZ,
                     (float)maxX,
                     (float)minY,
                     (float)maxZ,
                     (float)minX,
                     (float)minY,
                     (float)maxZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)minX,
                     (float)maxY,
                     (float)minZ,
                     (float)minX,
                     (float)maxY,
                     (float)maxZ,
                     (float)maxX,
                     (float)maxY,
                     (float)maxZ,
                     (float)maxX,
                     (float)maxY,
                     (float)minZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)minX,
                     (float)minY,
                     (float)minZ,
                     (float)minX,
                     (float)maxY,
                     (float)minZ,
                     (float)maxX,
                     (float)maxY,
                     (float)minZ,
                     (float)maxX,
                     (float)minY,
                     (float)minZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)minX,
                     (float)minY,
                     (float)maxZ,
                     (float)maxX,
                     (float)minY,
                     (float)maxZ,
                     (float)maxX,
                     (float)maxY,
                     (float)maxZ,
                     (float)minX,
                     (float)maxY,
                     (float)maxZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)minX,
                     (float)minY,
                     (float)minZ,
                     (float)minX,
                     (float)minY,
                     (float)maxZ,
                     (float)minX,
                     (float)maxY,
                     (float)maxZ,
                     (float)minX,
                     (float)maxY,
                     (float)minZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  this.addQuad(
                     consumer,
                     matrix,
                     (float)maxX,
                     (float)minY,
                     (float)minZ,
                     (float)maxX,
                     (float)maxY,
                     (float)minZ,
                     (float)maxX,
                     (float)maxY,
                     (float)maxZ,
                     (float)maxX,
                     (float)minY,
                     (float)maxZ,
                     r,
                     g,
                     b,
                     fillAlpha
                  );
                  float thick = 0.035F;
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)minY, (float)minZ, (float)maxX, (float)minY, (float)minZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)minY, (float)maxZ, (float)maxX, (float)minY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)minY, (float)minZ, (float)minX, (float)minY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)maxX, (float)minY, (float)minZ, (float)maxX, (float)minY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)maxY, (float)minZ, (float)maxX, (float)maxY, (float)minZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)maxY, (float)maxZ, (float)maxX, (float)maxY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)maxY, (float)minZ, (float)minX, (float)maxY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)maxX, (float)maxY, (float)minZ, (float)maxX, (float)maxY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)minY, (float)minZ, (float)minX, (float)maxY, (float)minZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)maxX, (float)minY, (float)minZ, (float)maxX, (float)maxY, (float)minZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)minX, (float)minY, (float)maxZ, (float)minX, (float)maxY, (float)maxZ, thick, r, g, b, edgeAlpha);
                  this.addBoxEdge(consumer, matrix, (float)maxX, (float)minY, (float)maxZ, (float)maxX, (float)maxY, (float)maxZ, thick, r, g, b, edgeAlpha);
               }
            );
            poseStack.popPose();
         }
      }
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
      if (this.hudCounter.get()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            int totalBlocks = getTotalBlockCount();
            this.animatedBlockCount = this.animatedBlockCount + (totalBlocks - this.animatedBlockCount) * 0.15F;
            float x = this.hudX.get().floatValue();
            float y = this.hudY.get().floatValue();
            float width = 94.0F;
            float height = 20.0F;
            float radius = 6.0F;
            renderer.blurRect(this.hudLiquid.get(), x, y, width, height, radius, 10.0F, ColorUtil.rgba(8, 10, 14, 196));
            renderer.rounded(x, y, width, height, radius, ColorUtil.rgba(14, 16, 22, 180));
            int accent = this.themeColors.get() ? Theme.ACCENT : this.customColor.get();
            renderer.rounded(x, y, 2.5F, height, radius, accent);
            String text = Math.round(this.animatedBlockCount) + " шт";
            Fonts.SF_SEMIBOLD.draw(renderer, "Scaffold", x + 8.0F, y + 5.5F, 8.5F, ColorUtil.rgba(245, 247, 250, 255));
            Fonts.REGULAR.draw(renderer, text, x + width - Fonts.REGULAR.width(text, 8.5F) - 8.0F, y + 5.5F, 8.5F, ColorUtil.rgba(180, 190, 210, 220));
         }
      }
   }

   private record PlaceData(
      BlockPos targetPos,
      BlockPos neighborPos,
      Direction facing,
      Vec3 hitVec,
      Rotation rotation
   ) {
      private PlaceData {
      }
   }
}
