package dev.voltage.api.commands.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.voltage.api.commands.Command;
import dev.voltage.utils.chat.ChatUtils;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class VClipCommand extends Command {
   public VClipCommand() {
      super("vclip");
   }

   @Override
   public void execute(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(this.arg("Y", IntegerArgumentType.integer()).executes(context -> {
         if (this.mc.player == null) {
            return 1;
         }

         int y = (Integer)context.getArgument("Y", Integer.class);
         this.mc.player.setPos(this.mc.player.getX(), this.mc.player.getY() + y, this.mc.player.getZ());
         ChatUtils.sendMessage("Телепортировано на " + y + " блоков по вертикали.");
         return 1;
      }));
      builder.then(this.literal("up").executes(context -> {
         this.clipToSafeBlock(true);
         return 1;
      }));
      builder.then(this.literal("down").executes(context -> {
         this.clipToSafeBlock(false);
         return 1;
      }));
   }

   private void clipToSafeBlock(boolean up) {
      if (this.mc.player != null && this.mc.level != null) {
         int startY = this.mc.player.blockPosition().getY();
         int minY = this.mc.level.getMinY();
         int maxY = this.mc.level.getMaxY() - 2;
         int step = up ? 1 : -1;
         int from = up ? startY + 1 : startY - 1;
         int to = up ? maxY : minY;

         for (int y = from; up ? y <= to : y >= to; y += step) {
            if (this.isSafeStandPosition(y)) {
               BlockPos floorPos = new BlockPos(this.mc.player.blockPosition().getX(), y - 1, this.mc.player.blockPosition().getZ());
               VoxelShape shape = this.mc.level.getBlockState(floorPos).getCollisionShape(this.mc.level, floorPos);
               double offsetY = shape.isEmpty() ? 0.0 : shape.max(Axis.Y);
               this.mc.player.setPos(this.mc.player.getX(), y + offsetY, this.mc.player.getZ());
               ChatUtils.sendMessage("Безопасно телепортировано на высоту " + (y + offsetY));
               return;
            }
         }

         ChatUtils.sendMessage("Не удалось найти безопасную позицию для телепортации!");
      }
   }

   private boolean isSafeStandPosition(int y) {
      if (this.mc.player != null && this.mc.level != null) {
         int px = this.mc.player.blockPosition().getX();
         int pz = this.mc.player.blockPosition().getZ();
         BlockPos floorPos = new BlockPos(px, y - 1, pz);
         BlockPos feetPos = new BlockPos(px, y, pz);
         BlockPos headPos = new BlockPos(px, y + 1, pz);
         BlockState floorState = this.mc.level.getBlockState(floorPos);
         return floorState.getCollisionShape(this.mc.level, floorPos).isEmpty()
            ? false
            : this.mc.level.getBlockState(feetPos).getCollisionShape(this.mc.level, feetPos).isEmpty()
               && this.mc.level.getBlockState(headPos).getCollisionShape(this.mc.level, headPos).isEmpty();
      } else {
         return false;
      }
   }
}
