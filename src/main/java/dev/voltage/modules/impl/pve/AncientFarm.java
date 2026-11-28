package dev.voltage.modules.impl.pve;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.player.HotbarUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class AncientFarm extends Module {
   public static AncientFarm INSTANCE;

   private final ModeSetting searchMode = this.setting(new ModeSetting("Поиск территории", "Фарм", "Сверху", "Сверху", "Снизу"));
   private final SliderSetting tntPerRun = this.setting(new SliderSetting("Динамита за заход", "Фарм", 16.0, 0.0, 64.0, 1.0));
   private final SliderSetting scanRadius = this.setting(new SliderSetting("Радиус поиска обломков", "Фарм", 32.0, 16.0, 64.0, 4.0));
   private final SliderSetting tolerance = this.setting(new SliderSetting("Допуск поворота", "Фарм", 4.0, 0.0, 15.0, 1.0));
   private final BooleanSetting autoEat = this.setting(new BooleanSetting("Автоеда", "Фарм", true));
   private final BooleanSetting autoFireRes = this.setting(new BooleanSetting("Огнестойкость", "Фарм", true));
   private final SliderSetting blastsPerArea = this.setting(new SliderSetting("Зарядов на территорию", "Фарм", 4.0, 1.0, 8.0, 1.0));
   private final SliderSetting rangeWeight = this.setting(new SliderSetting("Экономия перелёта", "Фарм", 0.5, 0.0, 1.0, 0.05));
   private final BooleanSetting render = this.setting(new BooleanSetting("Отрисовка", "Фарм", true));
   private final BooleanSetting debug = this.setting(new BooleanSetting("Отладка", "Фарм", false));

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private BlockPos target;
   private int cooldown;
   private int tntLeft;
   private int blasts;

   public AncientFarm() {
      super("AncientFarm", "Автоферма древних обломков в Незере", Category.PVE, "Фарм");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.target = null;
      this.cooldown = 0;
      this.tntLeft = (int)this.tntPerRun.get().doubleValue();
      this.blasts = 0;
      NotificationManager.success("AncientFarm запущен");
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

      if (this.mc.level.dimension() != Level.NETHER) {
         NotificationManager.fail("AncientFarm работает только в Незере");
         this.setEnabled(false);
         return;
      }

      if (!this.mc.player.isAlive()) {
         this.setEnabled(false);
         return;
      }

      if (this.autoEat.get() && this.eat()) {
         return;
      }

      if (this.autoFireRes.get() && this.fireRes()) {
         return;
      }

      if (this.mc.gui.screen() != null) {
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
         return;
      }

      if (this.target != null && !this.mc.level.getBlockState(this.target).is(Blocks.ANCIENT_DEBRIS)) {
         this.target = null;
      }

      if (this.target == null) {
         this.target = this.findDebris();
      }

      if (this.target == null) {
         this.navigator.stop();
         return;
      }

      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(this.target));
      if (distance > 20.25) {
         this.navigator.setGoal(this.target);
         this.navigator.tick();
         return;
      }

      this.navigator.stop();

      if (!PveHelper.canSee(Vec3.atCenterOf(this.target)) && this.tntLeft > 0 && this.blasts < (int)this.blastsPerArea.get().doubleValue()) {
         this.detonate(this.target);
         return;
      }

      PveHelper.select(Items.NETHERITE_PICKAXE, Items.DIAMOND_PICKAXE);
      if (PveHelper.breakBlock(this.target, this.navigator)) {
         this.target = null;
         this.cooldown = 3;
      }
   }

   private boolean eat() {
      if (this.mc.player.getFoodData().getFoodLevel() >= 19) {
         return false;
      }

      int slot = PveHelper.hotbarSlot(Items.GOLDEN_CARROT, Items.COOKED_BEEF, Items.BREAD, Items.COOKED_PORKCHOP);
      if (slot < 0) {
         return false;
      }

      HotbarUtil.switchTo(slot);
      if (!this.mc.player.isUsingItem()) {
         this.mc.gameMode.useItem(this.mc.player, InteractionHand.MAIN_HAND);
      }
      return true;
   }

   private boolean fireRes() {
      if (this.mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
         return false;
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = this.mc.player.getInventory().getItem(i);
         if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION)) {
            continue;
         }

         String name = stack.getHoverName().getString().toLowerCase();
         if (!name.contains("огнестой") && !name.contains("fire")) {
            continue;
         }

         HotbarUtil.switchTo(i);
         if (!this.mc.player.isUsingItem()) {
            this.mc.gameMode.useItem(this.mc.player, InteractionHand.MAIN_HAND);
         }
         return true;
      }

      return false;
   }

   private BlockPos findDebris() {
      BlockPos origin = this.mc.player.blockPosition();
      int radius = (int)this.scanRadius.get().doubleValue();
      int minY = this.searchMode.is("Снизу") ? -64 : 0;
      int maxY = this.searchMode.is("Снизу") ? 0 : 120;
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -radius; dx <= radius; dx += 2) {
         for (int dz = -radius; dz <= radius; dz += 2) {
            for (int y = Math.max(minY, origin.getY() - 24); y <= Math.min(maxY, origin.getY() + 24); y++) {
               BlockPos pos = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
               if (!this.mc.level.getBlockState(pos).is(Blocks.ANCIENT_DEBRIS)) {
                  continue;
               }
               double distance = pos.distSqr(origin) + Math.abs(pos.getY() - origin.getY()) * this.rangeWeight.get();
               if (distance < bestDistance) {
                  bestDistance = distance;
                  best = pos;
               }
            }
         }
      }

      return best;
   }

   private void detonate(BlockPos debris) {
      if (this.tntLeft <= 0) {
         return;
      }

      BlockPos place = debris.above();
      if (!this.mc.level.getBlockState(place).isAir()) {
         place = null;
         for (Direction direction : Direction.values()) {
            BlockPos side = debris.relative(direction);
            if (this.mc.level.getBlockState(side).isAir()) {
               place = side;
               break;
            }
         }
      }

      if (place == null || !PveHelper.select(Items.TNT)) {
         this.tntLeft = 0;
         return;
      }

      PveHelper.place(place, this.navigator, Items.TNT);
      if (!this.mc.level.getBlockState(place).is(Blocks.TNT)) {
         return;
      }

      if (PveHelper.select(Items.FLINT_AND_STEEL)) {
         PveHelper.useOn(place, Direction.UP, this.navigator);
      }

      this.tntLeft--;
      this.blasts++;
      this.cooldown = 100;
      this.target = null;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
