package dev.voltage.modules.impl.pve;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.utils.chat.ChatUtils;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.client.ServerUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class AutoWarden extends Module {
   public static AutoWarden INSTANCE;

   private enum State {
      SEEK,
      LOOT,
      HOME,
      DEPOSIT
   }

   private final BooleanSetting useSpeed = this.setting(new BooleanSetting("Использовать скорость", "Основное", false));
   private final BooleanSetting reportKillers = this.setting(new BooleanSetting("Репортить обидчиков", "Основное", false));
   private final ModeSetting lootPriority = this.setting(new ModeSetting("Приоритеты лута", "Лут", "Средний", "Низкий", "Средний", "Высокий"));
   private final SliderSetting escapeLoot = this.setting(new SliderSetting("Лута до сдачи", "Лут", 8.0, 1.0, 27.0, 1.0));
   private final BooleanSetting humanLook = this.setting(new BooleanSetting("Человеческий взгляд", "Движение", true));
   private final TextSetting homeAnarchy = this.setting(new TextSetting("Анархия дома", "Анархии", ""));
   private final TextSetting wardenAnarchies = this.setting(new TextSetting("Анархии Вардена", "Анархии", "303, 304, 318"));

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private final Set<BlockPos> visited = new HashSet<>();
   private State state = State.SEEK;
   private BlockPos chest;
   private long timer;
   private int looted;
   private int scanCooldown;
   private boolean wasDead;

   public AutoWarden() {
      super("AutoWarden", "Автофарм сундуков Вардена со складом и перезаходом", Category.PVE, "Авто");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.state = State.SEEK;
      this.chest = null;
      this.visited.clear();
      this.timer = System.currentTimeMillis();
      this.looted = 0;
      this.scanCooldown = 0;
      this.wasDead = false;
      this.navigator.stop();
      NotificationManager.success("AutoWarden запущен");
   }

   @Override
   protected void onDisable() {
      this.navigator.stop();
      this.state = State.SEEK;
   }

   @Override
   public void onClientTick() {
      if (this.mc.player == null || this.mc.level == null || this.mc.gameMode == null) {
         return;
      }

      boolean dead = !this.mc.player.isAlive();
      if (dead && !this.wasDead) {
         this.navigator.stop();
         if (this.reportKillers.get()) {
            ChatUtils.sendMessage("§cAutoWarden: смерть на анархии " + ServerUtil.getAnarchy());
         }
      }
      this.wasDead = dead;

      if (dead) {
         if (this.mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen && this.mc.player.deathTime > 5) {
            this.mc.player.respawn();
         }
         return;
      }

      if (ClientCore.INSTANCE.rct().isActive()) {
         return;
      }

      if (this.useSpeed.get()) {
         this.drinkSpeed();
      }

      if (this.mc.gui.screen() != null) {
         this.handleChest();
         return;
      }

      List<Integer> anarchies = this.anarchies();
      int current = ServerUtil.getAnarchy();
      int home = this.home();

      if (this.state == State.HOME) {
         if (System.currentTimeMillis() - this.timer > 4000L) {
            this.state = current == home ? State.DEPOSIT : State.SEEK;
         }
         return;
      }

      if (this.state == State.DEPOSIT) {
         this.deposit();
         return;
      }

      if (!anarchies.isEmpty() && !anarchies.contains(current)) {
         if (current == home && this.freeSlots() > (int)this.escapeLoot.get().doubleValue()) {
            this.state = State.DEPOSIT;
            return;
         }
         this.reconnect(anarchies.get(0));
         return;
      }

      if (this.freeSlots() <= (int)this.escapeLoot.get().doubleValue()) {
         PveHelper.command("home");
         this.state = State.HOME;
         this.timer = System.currentTimeMillis();
         this.navigator.stop();
         return;
      }

      if (this.state == State.SEEK) {
         if (this.chest == null && --this.scanCooldown <= 0) {
            this.scanCooldown = 20;
            this.chest = this.findChest();
         }
         if (this.chest == null) {
            this.navigator.stop();
            return;
         }
         this.state = State.LOOT;
      }

      if (this.chest == null || !this.isChest(this.chest)) {
         this.state = State.SEEK;
         return;
      }

      double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(this.chest));
      if (distance > 9.0) {
         this.navigator.setGoal(this.chest);
         this.navigator.tick();
      } else {
         this.navigator.stop();
         PveHelper.useOn(this.chest, Direction.UP, this.navigator);
      }
   }

   private void handleChest() {
      if (!(this.mc.player.containerMenu instanceof ChestMenu)) {
         PveHelper.close();
         return;
      }

      int limit = switch (this.lootPriority.get()) {
         case "Низкий" -> 3;
         case "Высокий" -> 9;
         default -> 6;
      };

      int moved = PveHelper.loot(stack -> !PveHelper.isTrash(stack) && !stack.is(Items.ROTTEN_FLESH), limit - this.looted);
      this.looted += moved;

      if (moved == 0) {
         if (this.chest != null) {
            this.visited.add(this.chest);
         }
         this.chest = null;
         this.looted = 0;
         this.state = State.SEEK;
         PveHelper.close();
      }
   }

   private void deposit() {
      if (this.mc.gui.screen() == null) {
         BlockPos homeChest = this.findChest();
         if (homeChest == null) {
            return;
         }
         double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(homeChest));
         if (distance > 9.0) {
            this.navigator.setGoal(homeChest);
            this.navigator.tick();
         } else {
            this.navigator.stop();
            PveHelper.useOn(homeChest, Direction.UP, this.navigator);
         }
         return;
      }

      if (!(this.mc.player.containerMenu instanceof ChestMenu)) {
         return;
      }

      int moved = PveHelper.deposit(stack -> !stack.isEmpty(), 36);
      if (moved == 0) {
         PveHelper.close();
         List<Integer> anarchies = this.anarchies();
         if (!anarchies.isEmpty()) {
            this.reconnect(anarchies.get(0));
         }
         this.state = State.SEEK;
      }
   }

   private void reconnect(int anarchy) {
      this.navigator.stop();
      this.state = State.SEEK;
      this.chest = null;
      this.visited.clear();
      ClientCore.INSTANCE.rct().reconnect(anarchy);
   }

   private BlockPos findChest() {
      BlockPos origin = this.mc.player.blockPosition();
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;

      for (int dx = -32; dx <= 32; dx += 2) {
         for (int dy = -6; dy <= 6; dy++) {
            for (int dz = -32; dz <= 32; dz += 2) {
               BlockPos pos = origin.offset(dx, dy, dz);
               if (this.visited.contains(pos) || !this.isChest(pos)) {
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

   private boolean isChest(BlockPos pos) {
      return this.mc.level.getBlockState(pos).is(Blocks.CHEST)
         || this.mc.level.getBlockState(pos).is(Blocks.TRAPPED_CHEST)
         || this.mc.level.getBlockState(pos).is(Blocks.BARREL);
   }

   private int freeSlots() {
      int free = 0;
      for (int i = 0; i < 36; i++) {
         if (this.mc.player.getInventory().getItem(i).isEmpty()) {
            free++;
         }
      }
      return free;
   }

   private void drinkSpeed() {
      if (this.mc.player.hasEffect(MobEffects.SPEED)) {
         return;
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = this.mc.player.getInventory().getItem(i);
         if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION)) {
            continue;
         }
         String name = stack.getHoverName().getString().toLowerCase();
         if (!name.contains("скорост") && !name.contains("speed")) {
            continue;
         }
         HotbarUtil.switchTo(i);
         if (!this.mc.player.isUsingItem()) {
            this.mc.gameMode.useItem(this.mc.player, InteractionHand.MAIN_HAND);
         }
         return;
      }
   }

   private List<Integer> anarchies() {
      List<Integer> result = new ArrayList<>();
      for (String part : this.wardenAnarchies.get().split("[,;\\s]+")) {
         try {
            int value = Integer.parseInt(part.trim());
            if (value > 0) {
               result.add(value);
            }
         } catch (NumberFormatException ignored) {
         }
      }
      return result;
   }

   private int home() {
      try {
         return Integer.parseInt(this.homeAnarchy.get().trim());
      } catch (NumberFormatException e) {
         List<Integer> list = this.anarchies();
         return list.isEmpty() ? -1 : -1;
      }
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
