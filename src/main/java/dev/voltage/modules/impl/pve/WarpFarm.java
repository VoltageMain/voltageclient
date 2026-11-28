package dev.voltage.modules.impl.pve;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.client.ServerUtil;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class WarpFarm extends Module {
   public static WarpFarm INSTANCE;

   private enum State {
      IDLE,
      WARP,
      SCAN,
      FARM
   }

   private static final BlockPos CENTER = new BlockPos(-320, 59, 25);

   private final ModeSetting farmMode = this.setting(new ModeSetting("Режим", "Фарм", "Монеты", "Монеты", "Опыт"));
   private final SliderSetting deathLimit = this.setting(new SliderSetting("Смертей до смены", "Фарм", 3.0, 1.0, 50.0, 1.0));

   private final Minecraft mc = Minecraft.getInstance();
   private final PveNavigator navigator = new PveNavigator();
   private State state = State.IDLE;
   private long timer;
   private boolean teleported;
   private int lastAnarchy = Integer.MIN_VALUE;
   private int deaths;
   private boolean dead;
   private int lastRandom;

   public WarpFarm() {
      super("WarpFarm", "Поиск пустой анархии с нужной голограммой и фарм в центре", Category.PVE, "Авто");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.state = State.IDLE;
      this.timer = System.currentTimeMillis();
      this.teleported = false;
      this.lastAnarchy = Integer.MIN_VALUE;
      this.deaths = 0;
      this.dead = false;
      this.lastRandom = -1;
      this.navigator.stop();
      NotificationManager.success("WarpFarm запущен");
   }

   @Override
   protected void onDisable() {
      this.navigator.stop();
      this.state = State.IDLE;
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.state == State.WARP && packet instanceof ClientboundPlayerPositionPacket) {
         this.teleported = true;
      }
   }

   @Override
   public void onClientTick() {
      if (this.mc.player == null || this.mc.level == null) {
         return;
      }

      long now = System.currentTimeMillis();
      boolean isDead = !this.mc.player.isAlive() || this.mc.player.getHealth() <= 0.0F;

      if (isDead && !this.dead) {
         this.deaths++;
         this.navigator.stop();
      }
      this.dead = isDead;

      if (isDead) {
         if (this.mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen && this.mc.player.deathTime > 5) {
            this.mc.player.respawn();
         }
         return;
      }

      if (ClientCore.INSTANCE.rct().isActive()) {
         this.navigator.stop();
         return;
      }

      int anarchy = ServerUtil.getAnarchy();
      if (anarchy != this.lastAnarchy) {
         this.lastAnarchy = anarchy;
         this.deaths = 0;
         this.teleported = false;
         this.navigator.stop();

         if (anarchy == -1) {
            this.reconnect(now);
            return;
         }

         this.state = State.WARP;
         this.timer = now;
         PveHelper.command("warp pvp");
         return;
      }

      switch (this.state) {
         case WARP -> {
            if (this.teleported) {
               this.timer = now;
               this.state = State.SCAN;
            } else if (now - this.timer > 15000L) {
               this.reconnect(now);
            }
         }
         case SCAN -> {
            if (now - this.timer < 2000L) {
               return;
            }

            if (this.deaths >= (int)this.deathLimit.get().doubleValue()) {
               this.reconnect(now);
               return;
            }

            if (this.hasPlayerNearby()) {
               PveHelper.command("hub");
               this.reconnect(now);
               return;
            }

            Entity hologram = this.findHologram();
            if (hologram == null) {
               this.reconnect(now);
               return;
            }

            this.state = State.FARM;
            this.navigator.setGoal(hologram.blockPosition());
         }
         case FARM -> {
            if (this.hasPlayerNearby()) {
               PveHelper.command("hub");
               this.reconnect(now);
               return;
            }

            Entity hologram = this.findHologram();
            BlockPos goal = hologram != null ? hologram.blockPosition() : CENTER;
            double distance = this.mc.player.position().distanceToSqr(Vec3.atCenterOf(goal));
            if (distance > 9.0) {
               this.navigator.setGoal(goal);
               this.navigator.tick();
            } else {
               this.navigator.stop();
            }
         }
         default -> {
         }
      }
   }

   private void reconnect(long now) {
      this.navigator.stop();
      this.state = State.IDLE;
      this.teleported = false;
      this.lastAnarchy = Integer.MIN_VALUE;

      int current = ServerUtil.getAnarchy();
      int next;
      do {
         next = ThreadLocalRandom.current().nextInt(1, 75);
      } while (next == current || next == this.lastRandom);

      this.lastRandom = next;
      ClientCore.INSTANCE.rct().reconnect(next);
      this.timer = now;
   }

   private Entity findHologram() {
      if (this.mc.level == null) {
         return null;
      }

      String mode = this.farmMode.get();
      for (Entity entity : this.mc.level.entitiesForRendering()) {
         if (!(entity instanceof Display.TextDisplay display)) {
            continue;
         }

         if (entity.distanceToSqr(Vec3.atCenterOf(CENTER)) > 256.0) {
            continue;
         }

         String text = display.getText().getString().toLowerCase();
         if (text.contains(mode.toLowerCase())) {
            return entity;
         }
      }

      return null;
   }

   private boolean hasPlayerNearby() {
      if (this.mc.level == null || this.mc.player == null) {
         return false;
      }

      Vec3 center = Vec3.atCenterOf(CENTER);
      for (Player player : this.mc.level.players()) {
         if (player != this.mc.player && player.distanceToSqr(center) <= 900.0) {
            return true;
         }
      }

      return false;
   }

   @Override
   public void onMoveInput(ClientInput input) {
      this.navigator.applyInput(input);
   }
}
