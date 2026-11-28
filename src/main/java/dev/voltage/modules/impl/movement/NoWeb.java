package dev.voltage.modules.impl.movement;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.utils.player.MoveUtils;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class NoWeb extends Module {
   public static NoWeb INSTANCE;
   public final ModeSetting web = this.setting(new ModeSetting("Мод", "Основное", "Коллизия", "Коллизия", "Обычный", "Тест"));

   public NoWeb() {
      super("NoWeb", "Убирает замедление от паутины", Category.MOVEMENT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (this.web.get().equals("Коллизия")) {
            BlockPos playerPos = mc.player.blockPosition();

            for (int x = -1; x <= 1; x++) {
               for (int y = 0; y <= 2; y++) {
                  for (int z = -1; z <= 1; z++) {
                     BlockPos pos = playerPos.offset(x, y, z);
                     if (mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
                        mc.getConnection().send(new ServerboundPlayerActionPacket(Action.ABORT_DESTROY_BLOCK, pos, Direction.UP));
                     }
                  }
               }
            }
         }

         if (this.web.get().equals("Обычный") && (!mc.player.isCrouching() || !mc.player.onGround())) {
            boolean headInWeb = false;
            boolean feetInWeb = false;

            label334:
            for (double x = -0.295; x <= 0.295; x += 0.05) {
               for (double z = -0.295; z <= 0.295; z += 0.05) {
                  for (double y = mc.player.getEyeHeight(); y >= 0.0; y -= 0.1) {
                     BlockPos headPos = BlockPos.containing(mc.player.getX() + x, mc.player.getY() + y, mc.player.getZ() + z);
                     if (mc.level.getBlockState(headPos).is(Blocks.COBWEB)) {
                        headInWeb = true;
                        continue label334;
                     }
                  }
               }
            }

            if (!headInWeb) {
               label314:
               for (double var20 = -0.295; var20 <= 0.295; var20 += 0.05) {
                  for (double z = -0.295; z <= 0.295; z += 0.05) {
                     BlockPos pos = BlockPos.containing(mc.player.getX() + var20, mc.player.getY(), mc.player.getZ() + z);
                     if (mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
                        feetInWeb = true;
                        break label314;
                     }
                  }
               }
            }

            BlockPos aboveHeadPos = BlockPos.containing(mc.player.getX(), mc.player.getY() + mc.player.getEyeHeight() + 0.2F, mc.player.getZ());
            if (!headInWeb && !feetInWeb && mc.level.getBlockState(aboveHeadPos).is(Blocks.COBWEB)) {
               headInWeb = true;
            }

            if (headInWeb || feetInWeb) {
               if (mc.options.keyJump.isDown()) {
                  mc.player.setDeltaMovement(0.0, 0.8, 0.0);
               } else if (mc.options.keyShift.isDown()) {
                  mc.player.setDeltaMovement(0.0, -0.8, 0.0);
               } else {
                  mc.player.setDeltaMovement(0.0, 0.0, 0.0);
               }

               MoveUtils.setMotion(0.21);
            }
         }

         if (this.web.get().equals("Тест")) {
            boolean cobweb = false;
            AABB box = mc.player.getBoundingBox();
            Iterator<BlockPos> it = BlockPos.betweenClosedStream(
                  Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)
               )
               .iterator();

            while (it.hasNext()) {
               BlockPos pos = it.next();
               if (mc.level.getBlockState(pos).is(Blocks.COBWEB)) {
                  cobweb = true;
               }
            }

            if (cobweb) {
               Vec3 velocity = mc.player.getDeltaMovement();
               float yaw = mc.player.getYRot();
               double forward = 0.0;
               double strafe = 0.0;
               if (mc.player.input.getMoveVector().y > 0.0F) {
                  forward++;
               }

               if (mc.player.input.getMoveVector().y < 0.0F) {
                  forward--;
               }

               if (mc.player.input.getMoveVector().x > 0.0F) {
                  strafe++;
               }

               if (mc.player.input.getMoveVector().x < 0.0F) {
                  strafe--;
               }

               if (forward != 0.0 || strafe != 0.0) {
                  if (forward != 0.0) {
                     if (strafe > 0.0) {
                        yaw += forward > 0.0 ? -45 : 45;
                     } else if (strafe < 0.0) {
                        yaw += forward > 0.0 ? 45 : -45;
                     }

                     strafe = 0.0;
                     if (forward > 0.0) {
                        forward = 1.0;
                     } else {
                        forward = -1.0;
                     }
                  }

                  double movementYaw = Math.toDegrees(Math.atan2(strafe, forward)) + yaw;
                  yaw = (float)((movementYaw % 360.0 + 360.0) % 360.0);
               }

               float result = 0.63F;
               if ((!(yaw >= 313.0F) || !(yaw <= 317.0F))
                  && (!(yaw >= 223.0F) || !(yaw <= 227.0F))
                  && (!(yaw >= 133.0F) || !(yaw <= 137.0F))
                  && (!(yaw >= 43.0F) || !(yaw <= 47.0F))) {
                  if ((!(yaw >= 311.0F) || !(yaw <= 319.0F))
                     && (!(yaw >= 221.0F) || !(yaw <= 229.0F))
                     && (!(yaw >= 131.0F) || !(yaw <= 139.0F))
                     && (!(yaw >= 41.0F) || !(yaw <= 49.0F))) {
                     if ((!(yaw >= 310.8F) || !(yaw <= 320.8F))
                        && (!(yaw >= 220.8F) || !(yaw <= 230.8F))
                        && (!(yaw >= 130.8F) || !(yaw <= 140.8F))
                        && (!(yaw >= 40.8F) || !(yaw <= 50.8F))) {
                        if ((!(yaw >= 308.7F) || !(yaw <= 322.7F))
                           && (!(yaw >= 218.7F) || !(yaw <= 232.7F))
                           && (!(yaw >= 128.7F) || !(yaw <= 142.7F))
                           && (!(yaw >= 38.7F) || !(yaw <= 52.7F))) {
                           if ((!(yaw >= 306.5F) || !(yaw <= 324.5F))
                              && (!(yaw >= 216.5F) || !(yaw <= 234.5F))
                              && (!(yaw >= 126.5F) || !(yaw <= 144.5F))
                              && (!(yaw >= 36.5F) || !(yaw <= 54.5F))) {
                              if (yaw >= 304.0F && yaw <= 327.0F
                                 || yaw >= 214.0F && yaw <= 237.0F
                                 || yaw >= 124.0F && yaw <= 147.0F
                                 || yaw >= 34.0F && yaw <= 57.0F) {
                                 result = 0.75F;
                              }
                           } else {
                              result = 0.79F;
                           }
                        } else {
                           result = 0.81F;
                        }
                     } else {
                        result = 0.83F;
                     }
                  } else {
                     result = 0.85F;
                  }
               } else {
                  result = 0.88F;
               }

               if (!mc.options.keyJump.isDown()) {
                  if (mc.options.keyShift.isDown()) {
                     mc.player.setDeltaMovement(velocity.x, -3.6, velocity.z);
                  } else {
                     mc.player.setDeltaMovement(velocity.x, 0.0, velocity.z);
                  }
               } else {
                  mc.player.setDeltaMovement(velocity.x, forward == 0.0 && strafe == 0.0 ? 1.4 : 1.2, velocity.z);
               }

               MoveUtils.setVelocity(result);
            }
         }
      }
   }
}
