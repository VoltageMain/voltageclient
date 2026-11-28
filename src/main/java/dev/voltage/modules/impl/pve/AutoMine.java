package dev.voltage.modules.impl.pve;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.utils.client.NotificationManager;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class AutoMine extends Module {
   public static AutoMine INSTANCE;

   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Шахта", "Обычная", "Обычная", "Незер", "Совмещённая"));
   private final MultiSetting priority = this.setting(
      new MultiSetting(
         "Приоритетные блоки",
         "Шахта",
         List.of("Уголь", "Медь", "Железо", "Золото", "Редстоун", "Лазурит", "Алмаз", "Изумруд", "Кварц", "Древние обломки"),
         "Уголь", "Медь", "Железо", "Золото", "Редстоун", "Лазурит", "Алмаз", "Изумруд", "Кварц", "Древние обломки"
      )
   );

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private BlockPos target;
   private int scanCooldown;
   private int stuckTicks;
   private BlockPos lastTarget;

   public AutoMine() {
      super("AutoMine", "Автошахта с обходом руды", Category.PVE, "Авто");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.target = null;
      this.scanCooldown = 0;
      this.stuckTicks = 0;
      this.lastTarget = null;
      NotificationManager.success("AutoMine запущен");
   }

   @Override
   protected void onDisable() {
      this.navigator.stop();
      this.target = null;
   }

   @Override
   public void onClientTick() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return;
      }

      if (!this.mc.player.isAlive() || PveHelper.busy()) {
         this.navigator.stop();
         return;
      }

      if (this.target != null && !this.valid(this.mc.level.getBlockState(this.target))) {
         this.target = null;
      }

      if (this.target == null && --this.scanCooldown <= 0) {
         this.scanCooldown = 8;
         this.target = this.findTarget();
      }

      if (this.target == null) {
         this.navigator.stop();
         return;
      }

      if (this.target.equals(this.lastTarget)) {
         this.stuckTicks++;
      } else {
         this.stuckTicks = 0;
         this.lastTarget = this.target;
      }

      if (this.stuckTicks > 240) {
         this.target = null;
         this.stuckTicks = 0;
         return;
      }

      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(this.target));
      if (distance <= 20.25) {
         this.navigator.stop();
         PveHelper.select(Items.NETHERITE_PICKAXE, Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE, Items.STONE_PICKAXE, Items.WOODEN_PICKAXE);
         if (PveHelper.breakBlock(this.target, this.navigator)) {
            this.target = null;
            this.stuckTicks = 0;
         }
      } else {
         this.navigator.setGoal(this.target);
         this.navigator.tick();
      }
   }

   private BlockPos findTarget() {
      BlockPos origin = this.mc.player.blockPosition();
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -24; dx <= 24; dx += 2) {
         for (int dy = -12; dy <= 8; dy++) {
            for (int dz = -24; dz <= 24; dz += 2) {
               BlockPos pos = origin.offset(dx, dy, dz);
               if (!this.valid(this.mc.level.getBlockState(pos))) {
                  continue;
               }

               double distance = pos.distSqr(origin);
               if (distance < bestDistance) {
                  bestDistance = distance;
                  best = pos;
               }
            }
         }
      }

      return best;
   }

   private boolean valid(net.minecraft.world.level.block.state.BlockState state) {
      Block block = state.getBlock();
      boolean nether = this.mode.is("Незер") || this.mode.is("Совмещённая");
      boolean normal = this.mode.is("Обычная") || this.mode.is("Совмещённая");

      if (block == Blocks.ANCIENT_DEBRIS) {
         return nether && this.priority.isSelected("Древние обломки");
      }
      if (block == Blocks.NETHER_QUARTZ_ORE) {
         return nether && this.priority.isSelected("Кварц");
      }
      if (block == Blocks.NETHER_GOLD_ORE) {
         return nether && this.priority.isSelected("Золото");
      }
      if (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE) {
         return normal && this.priority.isSelected("Уголь");
      }
      if (block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE) {
         return normal && this.priority.isSelected("Медь");
      }
      if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) {
         return normal && this.priority.isSelected("Железо");
      }
      if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE) {
         return normal && this.priority.isSelected("Золото");
      }
      if (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE) {
         return normal && this.priority.isSelected("Редстоун");
      }
      if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) {
         return normal && this.priority.isSelected("Лазурит");
      }
      if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
         return normal && this.priority.isSelected("Алмаз");
      }
      if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) {
         return normal && this.priority.isSelected("Изумруд");
      }

      return false;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
