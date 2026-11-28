package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.player.HotbarUtil;
import dev.voltage.utils.player.SlotSearchResult;
import dev.voltage.utils.rotate.Rotation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TpAura — самодостаточный модуль: сам поднимается, сам копит пакеты движения
 * (логика Blink, пульс 20) во время падения, телепортируется вниз к цели (setPos,
 * как ClickTP), бьёт булавой и возвращается. Ротации — сайлент (только на сервер).
 * По флагу античита (коррекция позиции) гасится.
 */
public final class TpAura extends Module {
   public static TpAura INSTANCE;

   private static final int ROTATION_PRIORITY = 20;
   private static final int MAX_BUFFERED = 400;

   private final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Основное", 40.0, 5.0, 150.0, 1.0));
   private final SliderSetting riseHeight = this.setting(new SliderSetting("Высота подъёма", "Основное", 30.0, 5.0, 150.0, 1.0));
   private final SliderSetting impulse = this.setting(new SliderSetting("Сила подъёма", "Основное", 1.0, 0.1, 3.0, 0.05));
   private final SliderSetting teleportOffset = this.setting(new SliderSetting("Смещение над целью", "Основное", 2.0, 0.0, 8.0, 0.5));
   private final SliderSetting fallTicks = this.setting(new SliderSetting("Тики падения", "Основное", 3.0, 0.0, 40.0, 1.0));
   private final SliderSetting pulse = this.setting(new SliderSetting("Пульс", "Основное", 20.0, 2.0, 100.0, 1.0));
   private final BooleanSetting takeMace = this.setting(new BooleanSetting("Брать булаву", "Основное", true));
   private final BooleanSetting returnPlayer = this.setting(new BooleanSetting("Возврат", "Основное", true));
   private final BooleanSetting spin = this.setting(new BooleanSetting("Крутилка", "Обход", true));
   private final SliderSetting spinTicks = this.setting(
      new SliderSetting("Тики крутилки", "Обход", 6.0, 0.0, 40.0, 1.0).visibleWhen(this.spin::get)
   );
   private final SliderSetting spinSpeed = this.setting(
      new SliderSetting("Скорость крутилки", "Обход", 25.0, 1.0, 180.0, 1.0).visibleWhen(this.spin::get)
   );
   private final SliderSetting lookUpAngle = this.setting(
      new SliderSetting("Угол вверх", "Обход", 80.0, 0.0, 90.0, 1.0).visibleWhen(this.spin::get)
   );
   private final SliderSetting flagTimeout = this.setting(new SliderSetting("Таймаут флага", "Флаг", 60.0, 10.0, 300.0, 1.0));
   private final BooleanSetting disableOnFlag = this.setting(new BooleanSetting("Выключить после флага", "Флаг", true));

   private enum Phase { IDLE, ASCEND, WAIT_FALL, POST_TP, WAIT_FLAG }

   private Phase phase = Phase.IDLE;
   private LivingEntity target;
   private Vec3 origin;
   private int savedSlot = -1;
   private int phaseTick;
   private int pulseCounter;
   private float spinBaseYaw;
   private boolean buffering;
   private boolean flushing;
   private boolean flagged;
   private final List<Packet<?>> buffer = new ArrayList<>();

   public TpAura() {
      super("TpAura", "Подъём, буфер Blink, телепорт вниз к цели, удар булавой и возврат", Category.COMBAT, "Бой");
      INSTANCE = this;
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.cleanup();
      super.onDisable();
   }

   private void reset() {
      this.phase = Phase.IDLE;
      this.target = null;
      this.origin = null;
      this.savedSlot = -1;
      this.phaseTick = 0;
      this.pulseCounter = 0;
      this.buffering = false;
      this.flushing = false;
      this.flagged = false;
      this.buffer.clear();
   }

   private void cleanup() {
      Minecraft mc = Minecraft.getInstance();
      RotationStorage storage = RotationStorage.instance;
      if (storage != null && storage.isRotating() && storage.currentPriority() == ROTATION_PRIORITY) {
         storage.stopRotation();
      }
      if (mc.player != null && this.savedSlot >= 0) {
         HotbarUtil.switchTo(this.savedSlot);
      }
      this.reset();
   }

   @Override
   public void onSendPacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.buffering || this.flushing) {
         return;
      }
      if (packet instanceof ServerboundMovePlayerPacket move) {
         this.buffer.add(move);
         ci.cancel();
         if (this.buffer.size() >= MAX_BUFFERED) {
            this.flush();
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || !mc.player.isAlive()) {
         if (this.phase != Phase.IDLE) {
            this.cleanup();
         }
         return;
      }

      switch (this.phase) {
         case IDLE -> this.onIdle(mc);
         case ASCEND -> this.onAscend(mc);
         case WAIT_FALL -> this.onWaitFall(mc);
         case POST_TP -> this.onPostTp(mc);
         case WAIT_FLAG -> this.onWaitFlag(mc);
      }
   }

   private void onIdle(Minecraft mc) {
      if (this.target == null || !this.target.isAlive() || mc.player.distanceTo(this.target) > this.radius.get()) {
         this.target = this.findTarget(mc);
      }
      if (this.target == null) {
         return;
      }

      // Авто-старт: включаемся в работу сразу, как только есть цель.
      this.origin = mc.player.position();
      this.savedSlot = this.swapToMace(mc) ? mc.player.getInventory().getSelectedSlot() : -1;
      this.phaseTick = 0;
      this.pulseCounter = 0;
      this.spinBaseYaw = mc.player.getYRot();
      this.phase = Phase.ASCEND;
   }

   private void onAscend(Minecraft mc) {
      if (this.target == null || !this.target.isAlive()) {
         this.abort("TpAura: цель пропала");
         return;
      }

      this.phaseTick++;
      double needY = this.target.getY() + this.riseHeight.get();
      if (mc.player.getY() < needY && this.phaseTick < 120) {
         Vec3 v = mc.player.getDeltaMovement();
         mc.player.setDeltaMovement(v.x, this.impulse.get(), v.z);
         mc.player.setOnGround(false);
         return;
      }

      // Набрали высоту — с этого момента начинаем копить пакеты (как Blink),
      // чтобы сервер не видел падение+телепорт до флаша.
      this.buffering = true;
      this.pulseCounter = 0;
      this.phaseTick = 0;
      this.phase = Phase.WAIT_FALL;
   }

   private void onWaitFall(Minecraft mc) {
      this.tickPulse();

      if (this.target == null || !this.target.isAlive()) {
         this.abort("TpAura: цель пропала");
         return;
      }

      this.phaseTick++;
      this.applyRotation(mc);

      // Ждём момента падения (вверх больше не летим), затем телепорт вниз.
      if (mc.player.getDeltaMovement().y < 0.0 && this.phaseTick >= (int)Math.round(this.fallTicks.get())) {
         double destY = this.target.getY() + this.teleportOffset.get();
         if (mc.player.getY() > destY + 0.5) {
            mc.player.setPos(this.target.getX(), destY, this.target.getZ());
            this.phaseTick = 0;
            this.phase = Phase.POST_TP;
         }
      }
   }

   private void onPostTp(Minecraft mc) {
      this.tickPulse();

      if (this.target != null) {
         this.applySilentAim(mc);
      }

      // Даём клиенту сгенерировать пакет телепорта и накопить его в буфере.
      this.phaseTick++;
      if (this.phaseTick < 2) {
         return;
      }

      this.flush();
      this.attack(mc);
      this.buffering = false;
      this.returnToOrigin(mc);
      this.phaseTick = 0;
      this.phase = Phase.WAIT_FLAG;
   }

   private void onWaitFlag(Minecraft mc) {
      if (this.phaseTick++ >= (int)Math.round(this.flagTimeout.get())) {
         // Не флагнуло — снова готов к следующему заходу.
         this.phase = Phase.IDLE;
         this.target = null;
      }
   }

   private void tickPulse() {
      if (this.buffering && ++this.pulseCounter >= (int)Math.round(this.pulse.get())) {
         this.pulseCounter = 0;
         this.flush();
      }
   }

   private void applyRotation(Minecraft mc) {
      int spins = this.spin.get() ? (int)Math.round(this.spinTicks.get()) : 0;
      if (this.phaseTick <= spins) {
         float yaw = this.spinBaseYaw + (float)(this.spinSpeed.get() * this.phaseTick);
         float pitch = -this.lookUpAngle.get().floatValue();
         this.applySilent(new Rotation(yaw, pitch));
      } else {
         this.applySilentAim(mc);
      }
   }

   private void applySilentAim(Minecraft mc) {
      if (this.target != null) {
         this.applySilent(Rotation.from(mc.player, this.target));
      }
   }

   /** Сайлент-ротация: уходит только на сервер, клиентский взгляд не крутится. */
   private void applySilent(Rotation rotation) {
      RotationStorage.updateRaw(rotation, 180.0F, 180.0F, 180.0F, 180.0F, 3, ROTATION_PRIORITY, false);
   }

   private void attack(Minecraft mc) {
      if (mc.player == null || mc.gameMode == null || this.target == null || !this.target.isAlive()) {
         return;
      }
      if (mc.player.getEyePosition().distanceTo(this.target.getBoundingBox().getCenter()) > 3.2) {
         return;
      }
      mc.gameMode.attack(mc.player, this.target);
      mc.player.swing(InteractionHand.MAIN_HAND);
   }

   private void returnToOrigin(Minecraft mc) {
      if (!this.returnPlayer.get() || this.origin == null) {
         return;
      }
      mc.player.setPos(this.origin);
      if (mc.getConnection() != null) {
         mc.getConnection().send(new ServerboundMovePlayerPacket.Pos(
            this.origin.x, this.origin.y, this.origin.z, mc.player.onGround(), mc.player.horizontalCollision
         ));
      }
   }

   private void flush() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() == null) {
         this.buffer.clear();
         return;
      }
      this.flushing = true;
      try {
         for (Packet<?> packet : this.buffer) {
            mc.getConnection().send(packet);
         }
      } finally {
         this.buffer.clear();
         this.flushing = false;
         this.pulseCounter = 0;
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (this.phase != Phase.WAIT_FLAG || this.flagged) {
         return;
      }
      // Флаг античита: сервер прислал коррекцию позиции (rubber-band).
      if (packet instanceof ClientboundPlayerPositionPacket) {
         this.flagged = true;
         NotificationManager.fail("TpAura: флаг античита");
         if (this.disableOnFlag.get()) {
            this.setEnabled(false);
         }
      }
   }

   private void abort(String text) {
      NotificationManager.fail(text);
      this.cleanup();
   }

   private boolean swapToMace(Minecraft mc) {
      if (!this.takeMace.get()) {
         return false;
      }
      SlotSearchResult mace = HotbarUtil.findInHotBar(stack -> stack.is(Items.MACE));
      if (!mace.found() || mace.isOffhand() || mace.isHolding()) {
         return false;
      }
      HotbarUtil.switchTo(mace.slot());
      return true;
   }

   private LivingEntity findTarget(Minecraft mc) {
      Player best = null;
      double bestDist = this.radius.get() * this.radius.get();
      for (Player player : mc.level.players()) {
         if (player == mc.player || !player.isAlive() || player.isSpectator() || player.isCreative()) {
            continue;
         }
         if (ClientCore.INSTANCE.friendStorage().isFriend(player.getName().getString())) {
            continue;
         }
         double dist = mc.player.distanceToSqr(player);
         if (dist <= bestDist) {
            bestDist = dist;
            best = player;
         }
      }
      return best;
   }
}
