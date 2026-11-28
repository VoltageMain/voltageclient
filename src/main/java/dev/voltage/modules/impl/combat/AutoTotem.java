package dev.voltage.modules.impl.combat;

import dev.voltage.core.ClientCore;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.input.MovingUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class AutoTotem extends Module {
   public static AutoTotem INSTANCE;
   private static final int RETURN_DELAY = 6;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Default", "Default", "Fast"));
   private final BooleanSetting saveEnchanted = this.setting(new BooleanSetting("Сохранять зачар", "Основное", true));
   private final SliderSetting health = this.setting(
      new SliderSetting("Max Health", "Default", 4.0, 2.0, 8.0, 0.5).visibleWhen(() -> this.mode.is("Default"))
   );
   private final MultiSetting triggers = this.setting(
      new MultiSetting("Triggers", "Default", List.of("Crystal", "TNT"), "Crystal", "TNT").visibleWhen(() -> this.mode.is("Default"))
   );
   private final SliderSetting tntRange = this.setting(
      new SliderSetting("TNT Distance", "Default", 8.0, 0.0, 50.0, 0.5).visibleWhen(() -> this.mode.is("Default") && this.triggers.isSelected("TNT"))
   );
   private final SliderSetting fastHealth = this.setting(
      new SliderSetting("Здоровье", "Fast", 4.0, 1.0, 20.0, 0.1).visibleWhen(() -> this.mode.is("Fast"))
   );
   private final SliderSetting fastHealthElytra = this.setting(
      new SliderSetting("Здоровье на элитре", "Fast", 11.0, 1.0, 20.0, 0.1).visibleWhen(() -> this.mode.is("Fast"))
   );
   private final SliderSetting fastNoArmorHealth = this.setting(
      new SliderSetting("Отсутствие брони", "Fast", 10.0, 1.0, 20.0, 0.1).visibleWhen(() -> this.mode.is("Fast"))
   );
   private final BooleanSetting fastFall = this.setting(new BooleanSetting("Падение", "Fast", false).visibleWhen(() -> this.mode.is("Fast")));
   private final SliderSetting fastFallHealth = this.setting(
      new SliderSetting("При падении", "Fast", 10.0, 3.0, 20.0, 1.0).visibleWhen(() -> this.mode.is("Fast") && this.fastFall.get())
   );
   private final SliderSetting fastFallElytraHealth = this.setting(
      new SliderSetting("При падении на элитре", "Fast", 30.0, 25.0, 65.0, 1.0).visibleWhen(() -> this.mode.is("Fast") && this.fastFall.get())
   );
   private final BooleanSetting fastMace = this.setting(new BooleanSetting("Булава", "Fast", true).visibleWhen(() -> this.mode.is("Fast")));
   private final SliderSetting fastMaceRange = this.setting(
      new SliderSetting("Дистанция булавы", "Fast", 6.0, 3.0, 12.0, 0.5).visibleWhen(() -> this.mode.is("Fast") && this.fastMace.get())
   );
   private final BooleanSetting fastCrystal = this.setting(new BooleanSetting("Работать на крисы", "Fast", false).visibleWhen(() -> this.mode.is("Fast")));
   private final BooleanSetting fastMinecart = this.setting(new BooleanSetting("Вагонетки с ТНТ", "Fast", true).visibleWhen(() -> this.mode.is("Fast")));
   private final SliderSetting fastMinecartRange = this.setting(
      new SliderSetting("Дистанция вагонетки", "Fast", 7.0, 3.0, 12.0, 0.5).visibleWhen(() -> this.mode.is("Fast") && this.fastMinecart.get())
   );
   private int savedSlot = -1;
   private boolean swappedByUs;
   private ItemStack originalOffhand = ItemStack.EMPTY;
   private int returnDelay;
   private boolean swapStopping;
   private int stopTicks;
   private int pendingSlot = -1;
   private boolean pendingIsReturn;
   private boolean sprintPaused;
   private ItemStack fastOriginal = null;
   private ItemStack fastOriginalEnchanted = null;
   private long fastLastSwapMs = 0L;
   private int fastPopCooldown = 0;
   private final Map<UUID, Vec3> fastLastPositions = new HashMap<>();
   private Level fastLastLevel;
   private Player fastLastPlayer;
   private long fastMaceThreatUntil = 0L;
   private boolean fastMaceThreat = false;

   public AutoTotem() {
      super("AutoTotem", "Автоматически берет тотем в руку при опасности", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      this.resetState();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.resetState();
      super.onDisable();
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (this.mode.is("Default") && this.swapStopping) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.setSprinting(false);
         }

         MovingUtil.setMoveVector(input, Vec2.ZERO);
         if (input.keyPresses != null) {
            input.keyPresses = new Input(false, false, false, false, false, input.keyPresses.shift(), false);
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.resetState();
      } else if (this.mode.is("Fast")) {
         this.fastTick(mc);
      } else if (!this.swapStopping) {
         boolean hasTotem = mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
         if (this.trigger()) {
            this.returnDelay = 0;
            if (!hasTotem) {
               int slot = this.findTotemSlot();
               if (slot != -1) {
                  if (!this.swappedByUs) {
                     this.originalOffhand = mc.player.getOffhandItem().copy();
                     this.swappedByUs = true;
                  }

                  this.savedSlot = slot;
                  this.startStop(slot, false);
               }
            }
         } else if (this.swappedByUs && ++this.returnDelay >= 6) {
            int slot = this.findMatchingSlot(this.originalOffhand);
            if (slot == -1) {
               slot = this.savedSlot;
            }

            if (slot != -1) {
               this.startStop(slot, true);
               return;
            }

            this.resetState();
         }
      } else if (this.stopTicks > 0) {
         this.stopTicks--;
      } else {
         this.swapStopping = false;
         if (this.pendingSlot != -1) {
            this.swap(this.pendingSlot);
            if (this.pendingIsReturn) {
               this.resetState();
               return;
            }
         }

         this.restoreSprint();
         this.pendingSlot = -1;
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (!this.mode.is("Fast")) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }

      if (packet instanceof ClientboundEntityEventPacket event
         && event.getEventId() == 35
         && event.getEntity(mc.level) == mc.player) {
         this.fastPopCooldown = Math.max(this.fastPopCooldown, 6);
         return;
      }

      if (packet instanceof ClientboundRemoveEntitiesPacket removal) {
         for (int id : removal.getEntityIds()) {
            Entity removed = mc.level.getEntity(id);
            if (removed == null) {
               continue;
            }

            if (removed instanceof EndCrystal
               && Math.abs(removed.getX() - mc.player.getX()) < 7.0
               && Math.abs(removed.getY() - mc.player.getY()) < 4.0
               && mc.player.getY() >= removed.getY()
               && Math.abs(removed.getZ() - mc.player.getZ()) < 7.0) {
               this.fastPopCooldown = 10;
            } else if (removed instanceof MinecartTNT && mc.player.distanceTo(removed) <= 8.0F) {
               this.fastPopCooldown = 10;
            }
         }
      }
   }

   public boolean isFast() {
      return this.mode.is("Fast");
   }

   /**
    * Оффхенд занят автоматикой тотема — другим модулям (AutoGapple и т.п.)
    * нельзя в него влезать. Пока true, оффхенд под управлением AutoTotem.
    */
   public boolean isOffhandBusy() {
      if (this.mode.is("Default")) {
         return this.swapStopping || this.swappedByUs;
      } else {
         return this.fastOriginal != null;
      }
   }

   private void fastTick(Minecraft mc) {
      this.fastResetIfWorldChanged(mc);
      this.fastUpdateMaceThreat(mc);

      if (this.fastPopCooldown > 0) {
         this.fastPopCooldown--;
      }

      if (mc.player.containerMenu.containerId != 0) {
         return;
      }

      boolean triggered = this.fastTrigger(mc);
      if (triggered) {
         int slot = this.fastFindTotemSlot(mc);
         ItemStack offhand = mc.player.getOffhandItem();
         boolean offEnchantedTotem = offhand.is(Items.TOTEM_OF_UNDYING) && offhand.isEnchanted();
         if (this.saveEnchanted.get() && offEnchantedTotem && this.fastOriginalEnchanted == null) {
            this.fastOriginalEnchanted = offhand.copy();
         }

         boolean needSwap = slot != -1
            && (!offhand.is(Items.TOTEM_OF_UNDYING) || offEnchantedTotem && this.fastHasPlainTotem(mc));
         boolean emergency = this.fastMaceThreat && !offhand.is(Items.TOTEM_OF_UNDYING);
         if (needSwap && (emergency || System.currentTimeMillis() - this.fastLastSwapMs >= 300L)) {
            if (this.fastOriginal == null
               && !offhand.isEmpty()
               && (!offhand.is(Items.TOTEM_OF_UNDYING) || offEnchantedTotem)) {
               this.fastOriginal = offhand.copy();
            }

            this.fastSwapIn(mc, slot);
            this.fastLastSwapMs = System.currentTimeMillis();
         }
      } else if (this.fastOriginal != null && this.fastPopCooldown == 0) {
         this.fastSwapBack(mc);
      }
   }

   private void fastResetIfWorldChanged(Minecraft mc) {
      if (this.fastLastLevel != mc.level || this.fastLastPlayer != mc.player) {
         this.fastLastPositions.clear();
         this.fastMaceThreatUntil = 0L;
         this.fastMaceThreat = false;
         this.fastLastLevel = mc.level;
         this.fastLastPlayer = mc.player;
      }
   }

   private void fastUpdateMaceThreat(Minecraft mc) {
      if (!this.fastMace.get()) {
         this.fastLastPositions.clear();
         this.fastMaceThreatUntil = 0L;
         this.fastMaceThreat = false;
         return;
      }

      PlayerInfo selfInfo = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(mc.player.getUUID()) : null;
      int latency = selfInfo != null ? Math.max(0, Math.min(1000, selfInfo.getLatency())) : 0;
      int predictTicks = 10 + Math.min(8, latency / 50);
      boolean threat = false;
      Vec3 selfPos = mc.player.position();
      Vec3 selfVel = mc.player.getDeltaMovement();
      if (mc.player.onGround()) {
         selfVel = new Vec3(selfVel.x, 0.0, selfVel.z);
      }

      double maceRange = this.fastMaceRange.get();
      UUID selfUuid = mc.player.getUUID();

      for (Player other : mc.level.players()) {
         if (other == mc.player || !(other instanceof RemotePlayer)) {
            continue;
         }

         Vec3 lastPos = this.fastLastPositions.put(other.getUUID(), other.position());
         if (!other.isAlive()
            || other.isSpectator()
            || ClientCore.INSTANCE.friendStorage().isFriend(other.getName().getString())
            || !AutoTotem.holdsMace(other.getMainHandItem()) && !AutoTotem.holdsMace(other.getOffhandItem())) {
            continue;
         }

         Vec3 vel = other.getDeltaMovement();
         if (other.onGround()) {
            vel = new Vec3(vel.x, 0.0, vel.z);
         }

         if (lastPos != null) {
            Vec3 delta = other.position().subtract(lastPos);
            if (delta.lengthSqr() < 256.0) {
               vel = new Vec3(
                  Math.abs(delta.x) > Math.abs(vel.x) ? delta.x : vel.x,
                  Math.min(delta.y, vel.y),
                  Math.abs(delta.z) > Math.abs(vel.z) ? delta.z : vel.z
               );
            }
         }

         Vec3 rel = other.position().subtract(selfPos);
         if (AutoTotem.maceThreatCheck(
            rel.x,
            rel.y,
            rel.z,
            vel.x,
            vel.y,
            vel.z,
            selfVel.x,
            selfVel.y,
            selfVel.z,
            !other.onGround() || vel.y < -0.05,
            maceRange,
            predictTicks
         )) {
            threat = true;
         }
      }

      this.fastLastPositions.keySet().removeIf(uuid -> uuid != selfUuid && mc.level.getPlayerByUUID(uuid) == null);
      long now = System.currentTimeMillis();
      if (threat) {
         this.fastMaceThreatUntil = now + Math.max(750L, latency + 300L);
      }

      this.fastMaceThreat = threat || now < this.fastMaceThreatUntil;
   }

   private static boolean holdsMace(ItemStack stack) {
      return !stack.isEmpty()
         && (stack.is(Items.MACE) || stack.getHoverName().getString().equalsIgnoreCase("1.21 Mace"));
   }

   private boolean fastTrigger(Minecraft mc) {
      float absorption = 0.0F;
      MobEffectInstance absorptionEffect = mc.player.getEffect(MobEffects.ABSORPTION);
      if (absorptionEffect != null && absorptionEffect.getDuration() > 25) {
         absorption = mc.player.getAbsorptionAmount();
      }

      float hp = mc.player.getHealth() + absorption;
      boolean elytraEquipped = mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
      boolean byHealth = elytraEquipped ? hp <= this.fastHealthElytra.get().floatValue() : hp <= this.fastHealth.get().floatValue();
      boolean noArmor = (mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            || mc.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            || mc.player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            || mc.player.getItemBySlot(EquipmentSlot.FEET).isEmpty())
         && hp <= this.fastNoArmorHealth.get().floatValue();

      EndCrystal nearCrystal = null;

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity instanceof EndCrystal crystal
            && !(mc.player.getEyePosition().distanceTo(crystal.getBoundingBox().getCenter()) > 9.0)
            && !(Math.abs(mc.player.getY() - crystal.getY()) > 8.0)
            && !(mc.player.getY() < crystal.getY())) {
            nearCrystal = crystal;
         }
      }

      boolean obsidianAim = false;
      for (Player other : mc.level.players()) {
         if (other == mc.player || !(other instanceof RemotePlayer)) {
            continue;
         }

         Vec3 eye = other.getEyePosition();
         Vec3 end = eye.add(other.getViewVector(1.0F).scale(4.5));
         HitResult hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, other));
         if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = ((BlockHitResult)hit).getBlockPos();
            ItemUseAnimation useAnim = other.getMainHandItem().getUseAnimation();
            if (mc.level.getBlockState(hitPos).is(Blocks.OBSIDIAN)
               && Math.abs(mc.player.blockPosition().getY() - hitPos.getY()) <= 5
               && mc.player.getY() >= hitPos.getY()
               && (useAnim == ItemUseAnimation.BLOCK || useAnim == ItemUseAnimation.NONE)
               && Math.hypot(
                  Math.abs(mc.player.blockPosition().getX() - hitPos.getX()),
                  Math.abs(mc.player.blockPosition().getZ() - hitPos.getZ())
               ) < 10.0) {
               obsidianAim = true;
            }
         }
      }

      boolean byFall = false;
      if (this.fastFall.get()) {
         float fallLimit = mc.player.isFallFlying() ? this.fastFallElytraHealth.get().floatValue() : this.fastFallHealth.get().floatValue();
         if (mc.player.fallDistance > fallLimit) {
            byFall = true;
            this.fastPopCooldown = Math.max(this.fastPopCooldown, 6);
         }
      }

      boolean byMinecart = false;
      if (this.fastMinecart.get()) {
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof MinecartTNT && mc.player.distanceTo(entity) <= this.fastMinecartRange.get().floatValue()) {
               byMinecart = true;
               break;
            }
         }
      }

      return byHealth
         || noArmor
         || byFall
         || this.fastMaceThreat
         || byMinecart
         || this.fastCrystal.get() && (nearCrystal != null || obsidianAim);
   }

   private boolean fastHasPlainTotem(Minecraft mc) {
      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.TOTEM_OF_UNDYING) && !stack.isEnchanted()) {
            return true;
         }
      }

      return false;
   }

   private int fastFindTotemSlot(Minecraft mc) {
      int plain = -1;
      int enchantedNotSaved = -1;
      int enchanted = -1;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.TOTEM_OF_UNDYING)) {
            if (!stack.isEnchanted()) {
               if (plain == -1) {
                  plain = i;
               }
            } else {
               if (enchantedNotSaved == -1 && (this.fastOriginalEnchanted == null || !ItemStack.isSameItemSameComponents(stack, this.fastOriginalEnchanted))) {
                  enchantedNotSaved = i;
               }

               if (enchanted == -1) {
                  enchanted = i;
               }
            }
         }
      }

      if (this.saveEnchanted.get()) {
         if (plain != -1) {
            return plain;
         } else if (enchantedNotSaved != -1) {
            return enchantedNotSaved;
         } else {
            return enchanted;
         }
      } else {
         return plain != -1 ? plain : enchanted;
      }
   }

   private void fastSwapIn(Minecraft mc, int invSlot) {
      int menuSlot = invSlot < 9 ? 36 + invSlot : invSlot;
      mc.gameMode.handleContainerInput(0, menuSlot, 40, ContainerInput.SWAP, mc.player);
   }

   private void fastSwapBack(Minecraft mc) {
      int slot = -1;
      int fallback = -1;

      for (int i = 0; i <= 45; i++) {
         if (i >= 5 && i <= 8) {
            continue;
         }

         ItemStack stack = mc.player.containerMenu.getSlot(i).getItem();
         if (stack.isEmpty()) {
            continue;
         }

         if (ItemStack.isSameItemSameComponents(stack, this.fastOriginal)) {
            slot = i;
            break;
         }

         if (fallback == -1 && stack.getItem() == this.fastOriginal.getItem()) {
            fallback = i;
         }
      }

      if (slot == -1) {
         slot = fallback;
      }

      if (slot != -1 && (slot < 5 || slot > 8)) {
         if (slot >= 36 && slot <= 44) {
            mc.gameMode.handleContainerInput(0, 45, slot - 36, ContainerInput.SWAP, mc.player);
         } else {
            mc.gameMode.handleContainerInput(0, slot, 40, ContainerInput.SWAP, mc.player);
         }
      }

      this.fastOriginal = null;
      this.fastOriginalEnchanted = null;
   }

   private static boolean maceThreatCheck(
      double x, double y, double z, double attackerX, double attackerY, double attackerZ, double localX, double localY, double localZ, boolean airborne, double range, int ticks
   ) {
      double upperHeight = airborne ? Math.max(3.5, range * 2.0) : 3.5;
      if (AutoTotem.maceSegmentHits(x, y, z, x, y, z, range, upperHeight)) {
         return true;
      } else {
         for (int i = 0; i < ticks; i++) {
            double nextX = x + attackerX - localX;
            double nextY = y + attackerY - localY;
            double nextZ = z + attackerZ - localZ;
            if (AutoTotem.maceSegmentHits(x, y, z, nextX, nextY, nextZ, range, 3.5)) {
               return true;
            }

            x = nextX;
            y = nextY;
            z = nextZ;
            if (airborne) {
               attackerY = (attackerY - 0.08) * 0.98;
            }
         }

         return false;
      }
   }

   private static boolean maceSegmentHits(double x, double y, double z, double nextX, double nextY, double nextZ, double range, double upperHeight) {
      double tMin = 0.0;
      double tMax = 1.0;
      double dy = nextY - y;
      if (Math.abs(dy) < 1.0E-9) {
         if (y < -3.5 || y > upperHeight) {
            return false;
         }
      } else {
         double tLow = (-3.5 - y) / dy;
         double tHigh = (upperHeight - y) / dy;
         tMin = Math.max(tMin, Math.min(tLow, tHigh));
         tMax = Math.min(tMax, Math.max(tLow, tHigh));
         if (tMin > tMax) {
            return false;
         }
      }

      double dx = nextX - x;
      double dz = nextZ - z;
      double distSq = dx * dx + dz * dz;
      double t = distSq < 1.0E-9 ? tMin : Math.max(tMin, Math.min(tMax, -(x * dx + z * dz) / distSq));
      double hitX = x + dx * t;
      double hitZ = z + dz * t;
      return hitX * hitX + hitZ * hitZ <= range * range;
   }

   private void startStop(int slot, boolean isReturn) {
      this.swapStopping = true;
      this.stopTicks = 1;
      this.pendingSlot = slot;
      this.pendingIsReturn = isReturn;
      this.disableSprint();
   }

   private boolean trigger() {
      Minecraft mc = Minecraft.getInstance();
      float absorption = mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) ? 4.0F : 0.0F;
      if (mc.player.getHealth() + mc.player.getAbsorptionAmount() < this.health.get().floatValue() + absorption) {
         return true;
      }

      boolean checkCrystal = this.triggers.isSelected("Crystal");
      boolean checkTnt = this.triggers.isSelected("TNT");
      if (!checkCrystal && !checkTnt) {
         return false;
      }

      float maxTntRange = this.tntRange.get().floatValue();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (checkCrystal && entity instanceof EndCrystal && mc.player.distanceTo(entity) < 5.0F && entity.getY() > mc.player.getY()) {
            return true;
         }

         if (checkTnt && entity instanceof PrimedTnt && mc.player.distanceTo(entity) < maxTntRange) {
            return true;
         }
      }

      return false;
   }

   private int findTotemSlot() {
      Minecraft mc = Minecraft.getInstance();
      int enchanted = -1;

      for (int i = 9; i < 45; i++) {
         ItemStack stack = mc.player.containerMenu.getSlot(i).getItem();
         if (stack.is(Items.TOTEM_OF_UNDYING)) {
            if (!this.saveEnchanted.get() || !stack.isEnchanted()) {
               return i;
            }

            if (enchanted == -1) {
               enchanted = i;
            }
         }
      }

      return enchanted;
   }

   private int findMatchingSlot(ItemStack wanted) {
      if (wanted.isEmpty()) {
         return -1;
      }

      Minecraft mc = Minecraft.getInstance();

      for (int i = 9; i < 45; i++) {
         ItemStack stack = mc.player.containerMenu.getSlot(i).getItem();
         if (ItemStack.matches(stack, wanted)) {
            return i;
         }
      }

      return -1;
   }

   private void swap(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gameMode != null && mc.getConnection() != null) {
         int sync = mc.player.containerMenu.containerId;
         if (slot >= 36 && slot <= 44) {
            mc.gameMode.handleContainerInput(sync, 45, slot - 36, ContainerInput.SWAP, mc.player);
         } else {
            mc.gameMode.handleContainerInput(sync, slot, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(sync, 45, 0, ContainerInput.SWAP, mc.player);
            mc.gameMode.handleContainerInput(sync, slot, 0, ContainerInput.SWAP, mc.player);
         }

         mc.getConnection().send(new ServerboundContainerClosePacket(sync));
      }
   }

   private void disableSprint() {
      if (!this.sprintPaused) {
         Sprint.pushPause(1500L);
         this.sprintPaused = true;
      }
   }

   private void restoreSprint() {
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }
   }

   private void resetState() {
      this.savedSlot = -1;
      this.swappedByUs = false;
      this.originalOffhand = ItemStack.EMPTY;
      this.returnDelay = 0;
      this.swapStopping = false;
      this.stopTicks = 0;
      this.pendingSlot = -1;
      this.pendingIsReturn = false;
      this.fastOriginal = null;
      this.fastOriginalEnchanted = null;
      this.fastMaceThreat = false;
      this.fastMaceThreatUntil = 0L;
      this.fastPopCooldown = 0;
      this.restoreSprint();
   }
}
