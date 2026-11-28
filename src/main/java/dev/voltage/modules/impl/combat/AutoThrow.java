package dev.voltage.modules.impl.combat;

import dev.voltage.api.storages.RotationStorage;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.movement.Sprint;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.utils.client.NotificationManager;
import dev.voltage.utils.input.MovingUtil;
import dev.voltage.utils.player.InventoryUtils;
import dev.voltage.utils.rotate.Rotation;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class AutoThrow extends Module {
   public static AutoThrow INSTANCE;
   private static final int STEP_DELAY_TICKS = 1;
   private static final int THROW_COOLDOWN_TICKS = 15;
   private static final int FAIL_COOLDOWN_TICKS = 40;
   private static final int AIM_TIMEOUT_TICKS = 15;
   private static final int ROTATION_PRIORITY = 6;
   private static final double POTION_SPEED = 0.5;
   private static final double POTION_GRAVITY = 0.03;
   private static final double POTION_DRAG = 0.99;
   private static final float POTION_PITCH_OFFSET = 20.0F;
   private final SliderSetting healthThreshold = this.setting(new SliderSetting("ХП таргета", "Основное", 12.0, 1.0, 20.0, 0.5));
   private final SliderSetting distance = this.setting(new SliderSetting("Дистанция", "Основное", 6.0, 3.0, 8.0, 0.5));
   private final SliderSetting targetMemory = this.setting(new SliderSetting("Память таргета (сек)", "Основное", 5.0, 0.0, 10.0, 0.5));
   private final BooleanSetting bypassGrim = this.setting(new BooleanSetting("Обходить Grim", "Основное", true));
   private final BooleanSetting notifications = this.setting(new BooleanSetting("Уведомления", "Основное", true));
   private AutoThrow.Stage stage = AutoThrow.Stage.IDLE;
   private int delay;
   private int cooldown;
   private LivingEntity victim;
   private LivingEntity drankVictim;
   private int aimTicks;
   private LivingEntity lastAuraTarget;
   private long lastAuraTargetAt;
   private InteractionHand hand = InteractionHand.MAIN_HAND;
   private int inventorySlot = -1;
   private int hotbarSlot = -1;
   private int previousSlot;
   private boolean inventorySwapped;
   private boolean slotSwitched;
   private boolean sprintPaused;

   public AutoThrow() {
      super("AutoThrow", "Кидает взрывную зельку исцеления в таргета, когда тот пьет зелье", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   @Override
   public void onEnable() {
      this.hardReset(false);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.hardReset(true);
      super.onDisable();
   }

   @Override
   public void onMoveInput(ClientInput input) {
      if (this.bypassGrim.get() && this.stage != AutoThrow.Stage.IDLE) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.setSprinting(false);
         }

         MovingUtil.setMoveVector(input, Vec2.ZERO);
         if (input.keyPresses != null) {
            input.keyPresses = new Input(false, false, false, false, input.keyPresses.jump(), input.keyPresses.shift(), false);
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.gameMode != null && mc.getConnection() != null) {
         if (this.victim != null && !this.victim.isAlive()) {
            this.victim = null;
         }

         if (this.drankVictim != null && (!this.drankVictim.isAlive() || !this.isDrinkingHeal(this.drankVictim))) {
            this.drankVictim = null;
         }

         if (this.stage != AutoThrow.Stage.IDLE && this.delay > 0) {
            this.delay--;
         } else {
            switch (this.stage) {
               case IDLE:
                  this.tryTrigger(mc);
                  break;
               case PREPARE:
                  this.prepare(mc);
                  break;
               case AIM:
                  this.aim(mc);
                  break;
               case USE:
                  this.use(mc);
                  break;
               case RESTORE:
                  this.restore(mc);
            }
         }
      } else {
         this.hardReset(false);
      }
   }

   private void tryTrigger(Minecraft mc) {
      if (this.cooldown > 0) {
         this.cooldown--;
      } else if (mc.gui.screen() == null && mc.player.containerMenu.containerId == 0) {
         if (!mc.player.getCooldowns().isOnCooldown(new ItemStack(Items.SPLASH_POTION))) {
            LivingEntity target = this.getAuraTarget(mc);
            if (this.isValidVictim(mc, target)) {
               if (!(target.getHealth() > this.healthThreshold.get())) {
                  if (this.isDrinkingHeal(target)) {
                     if (target != this.drankVictim) {
                        this.victim = target;
                        if (!this.beginUse(mc)) {
                           this.victim = null;
                           if (this.notifications.get()) {
                              NotificationManager.fail("Взрывное зелье исцеления не найдено!");
                           }

                           this.cooldown = 40;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private LivingEntity getAuraTarget(Minecraft mc) {
      Aura aura = Aura.INSTANCE;
      LivingEntity current = aura != null && aura.isEnabled() ? Aura.target : null;
      if (current != null && !(current instanceof Player)) {
         current = null;
      }

      if (current != null) {
         this.lastAuraTarget = current;
         this.lastAuraTargetAt = System.currentTimeMillis();
         return current;
      }

      long memoryMs = (long)(this.targetMemory.get() * 1000.0);
      if (memoryMs > 0L && this.lastAuraTarget != null) {
         if (System.currentTimeMillis() - this.lastAuraTargetAt <= memoryMs && this.lastAuraTarget.isAlive() && !this.lastAuraTarget.isSpectator()) {
            return this.lastAuraTarget;
         }

         this.lastAuraTarget = null;
         return null;
      } else {
         return null;
      }
   }

   private boolean isValidVictim(Minecraft mc, LivingEntity entity) {
      if (entity == null || entity == mc.player || !entity.isAlive() || entity.isSpectator()) {
         return false;
      } else if (!(entity instanceof Player)) {
         return false;
      } else {
         return mc.player.distanceTo(entity) > this.distance.get() ? false : this.hasLineOfSight(mc, entity);
      }
   }

   private boolean hasLineOfSight(Minecraft mc, LivingEntity entity) {
      Vec3 from = mc.player.getEyePosition();
      Vec3 to = entity.getEyePosition();
      return mc.level.clip(new ClipContext(from, to, Block.COLLIDER, Fluid.NONE, mc.player)).getType() == Type.MISS;
   }

   private boolean beginUse(Minecraft mc) {
      this.previousSlot = mc.player.getInventory().getSelectedSlot();
      this.inventorySlot = -1;
      this.hotbarSlot = -1;
      this.inventorySwapped = false;
      this.slotSwitched = false;
      if (this.isHealSplash(mc.player.getMainHandItem())) {
         this.hand = InteractionHand.MAIN_HAND;
         this.startAiming();
         return true;
      } else if (this.isHealSplash(mc.player.getOffhandItem())) {
         this.hand = InteractionHand.OFF_HAND;
         this.startAiming();
         return true;
      } else {
         int foundHotbar = this.findHealSplash(0, 8);
         if (foundHotbar != -1) {
            this.hand = InteractionHand.MAIN_HAND;
            this.hotbarSlot = foundHotbar;
            this.slotSwitched = foundHotbar != this.previousSlot;
            this.stage = AutoThrow.Stage.PREPARE;
            this.delay = 0;
            return true;
         } else {
            int foundInventory = this.findHealSplash(9, 35);
            if (foundInventory != -1) {
               this.hand = InteractionHand.MAIN_HAND;
               this.inventorySlot = foundInventory;
               this.hotbarSlot = this.previousSlot;
               this.inventorySwapped = true;
               this.slotSwitched = true;
               this.stage = AutoThrow.Stage.PREPARE;
               this.delay = 0;
               return true;
            } else {
               return false;
            }
         }
      }
   }

   private void startAiming() {
      this.stage = AutoThrow.Stage.AIM;
      this.aimTicks = 0;
      this.delay = 1;
   }

   private void prepare(Minecraft mc) {
      if (this.inventorySwapped) {
         this.pauseSprint();
         mc.gameMode.handleContainerInput(0, this.inventorySlot, this.hotbarSlot, ContainerInput.SWAP, mc.player);
         mc.getConnection().send(new ServerboundContainerClosePacket(0));
      } else if (this.slotSwitched) {
         this.switchToSlot(this.hotbarSlot);
      }

      this.stage = AutoThrow.Stage.AIM;
      this.delay = 1;
   }

   private void aim(Minecraft mc) {
      if (this.victim != null && this.victim.isAlive() && this.isDrinkingHeal(this.victim)) {
         Rotation rotation = this.computeThrowRotation(mc, this.victim);
         RotationStorage.update(rotation, 75.0F, 50.0F, 28.0F, 22.0F, 0, 6, false);
         this.aimTicks++;
         if (RotationStorage.instance.isTargetRotationReached() || this.aimTicks >= 15) {
            this.stage = AutoThrow.Stage.USE;
            this.delay = 0;
         }
      } else {
         this.abortUse(mc);
      }
   }

   private void use(Minecraft mc) {
      ItemStack held = this.hand == InteractionHand.MAIN_HAND ? mc.player.getMainHandItem() : mc.player.getOffhandItem();
      if (this.isHealSplash(held) && this.victim != null && this.victim.isAlive() && this.isDrinkingHeal(this.victim)) {
         InventoryUtils.useItemServerRot(this.hand);
         mc.player.swing(this.hand);
         this.drankVictim = this.victim;
         if (this.notifications.get()) {
            NotificationManager.success("Сбил зельевание у " + this.victim.getName().getString());
         }
      }

      this.stage = AutoThrow.Stage.RESTORE;
      this.delay = 1;
   }

   private void restore(Minecraft mc) {
      if (this.inventorySwapped) {
         mc.gameMode.handleContainerInput(0, this.inventorySlot, this.hotbarSlot, ContainerInput.SWAP, mc.player);
         mc.getConnection().send(new ServerboundContainerClosePacket(0));
         this.inventorySwapped = false;
      }

      if (this.slotSwitched) {
         this.switchToSlot(this.previousSlot);
         this.slotSwitched = false;
      }

      this.releaseRotation();
      this.resumeSprint();
      this.stage = AutoThrow.Stage.IDLE;
      this.delay = 0;
      this.inventorySlot = -1;
      this.hotbarSlot = -1;
      this.victim = null;
      this.cooldown = 15;
   }

   private void abortUse(Minecraft mc) {
      if (this.inventorySwapped && mc.gameMode != null && mc.getConnection() != null) {
         mc.gameMode.handleContainerInput(0, this.inventorySlot, this.hotbarSlot, ContainerInput.SWAP, mc.player);
         mc.getConnection().send(new ServerboundContainerClosePacket(0));
         this.inventorySwapped = false;
      }

      if (this.slotSwitched) {
         this.switchToSlot(this.previousSlot);
         this.slotSwitched = false;
      }

      this.releaseRotation();
      this.resumeSprint();
      this.stage = AutoThrow.Stage.IDLE;
      this.delay = 0;
      this.aimTicks = 0;
      this.inventorySlot = -1;
      this.hotbarSlot = -1;
      this.victim = null;
      this.cooldown = 15;
   }

   private void hardReset(boolean tryRestore) {
      Minecraft mc = Minecraft.getInstance();
      if (tryRestore && mc.player != null && mc.gameMode != null && mc.getConnection() != null) {
         try {
            if (this.inventorySwapped) {
               mc.gameMode.handleContainerInput(0, this.inventorySlot, this.hotbarSlot, ContainerInput.SWAP, mc.player);
               mc.getConnection().send(new ServerboundContainerClosePacket(0));
            }

            if (this.slotSwitched) {
               this.switchToSlot(this.previousSlot);
            }
         } catch (Exception var4) {
         }
      }

      this.stage = AutoThrow.Stage.IDLE;
      this.delay = 0;
      this.cooldown = 0;
      this.victim = null;
      this.drankVictim = null;
      this.aimTicks = 0;
      this.lastAuraTarget = null;
      this.inventorySlot = -1;
      this.hotbarSlot = -1;
      this.inventorySwapped = false;
      this.slotSwitched = false;
      this.releaseRotation();
      this.resumeSprint();
   }

   private void releaseRotation() {
      RotationStorage storage = RotationStorage.instance;
      if (storage.isRotating() && storage.currentPriority() == 6) {
         storage.stopRotation();
      }
   }

   private void switchToSlot(int slot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && slot >= 0 && slot <= 8) {
         mc.player.getInventory().setSelectedSlot(slot);
         if (mc.getConnection() != null) {
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
         }
      }
   }

   private void pauseSprint() {
      if (this.bypassGrim.get() && !this.sprintPaused) {
         Sprint.pushPause(3000L);
         if (Sprint.INSTANCE == null || !Sprint.INSTANCE.isEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options != null) {
               mc.options.keySprint.setDown(false);
            }
         }

         this.sprintPaused = true;
      }
   }

   private void resumeSprint() {
      if (this.sprintPaused) {
         this.sprintPaused = false;
         Sprint.popPause();
      }
   }

   private Rotation computeThrowRotation(Minecraft mc, LivingEntity target) {
      Vec3 from = mc.player.getEyePosition();
      Vec3 aimPoint = target.position().add(0.0, target.getBbHeight() * 0.35, 0.0);
      double dx = aimPoint.x - from.x;
      double dy = aimPoint.y - from.y;
      double dz = aimPoint.z - from.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
      float bestPitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      double bestMiss = Double.MAX_VALUE;

      for (float pitch = 70.0F; pitch >= -70.0F; pitch -= 0.5F) {
         double miss = this.simulateMiss(from, yaw, pitch, aimPoint);
         if (miss < bestMiss) {
            bestMiss = miss;
            bestPitch = pitch;
         }
      }

      return new Rotation(yaw, bestPitch);
   }

   private double simulateMiss(Vec3 origin, float yaw, float pitch, Vec3 aimPoint) {
      double yawRad = Math.toRadians(yaw);
      double launchRad = Math.toRadians(pitch - 20.0F);
      double cos = Math.cos(launchRad);
      double x = origin.x;
      double y = origin.y;
      double z = origin.z;
      double vx = -Math.sin(yawRad) * cos * 0.5;
      double vz = Math.cos(yawRad) * cos * 0.5;
      double vy = -Math.sin(launchRad) * 0.5;
      double best = Double.MAX_VALUE;

      for (int tick = 0; tick < 100; tick++) {
         x += vx;
         y += vy;
         z += vz;
         double ddx = x - aimPoint.x;
         double ddy = y - aimPoint.y;
         double ddz = z - aimPoint.z;
         double missSq = ddx * ddx + ddy * ddy + ddz * ddz;
         if (missSq < best) {
            best = missSq;
            if (best < 0.0625) {
               break;
            }
         }

         vx *= 0.99;
         vz *= 0.99;
         vy = vy * 0.99 - 0.03;
         if (y < origin.y - 16.0) {
            break;
         }
      }

      return best;
   }

   private int findHealSplash(int start, int end) {
      Minecraft mc = Minecraft.getInstance();

      for (int slot = start; slot <= end; slot++) {
         if (this.isHealSplash(mc.player.getInventory().getItem(slot))) {
            return slot;
         }
      }

      return -1;
   }

   private boolean isHealSplash(ItemStack stack) {
      return stack != null && !stack.isEmpty() && stack.getItem() == Items.SPLASH_POTION && this.isHealingPotion(stack);
   }

   private boolean isDrinkingHeal(LivingEntity entity) {
      if (entity != null && entity.isUsingItem()) {
         ItemStack useStack = entity.getUseItem();
         return !useStack.isEmpty() && useStack.getUseAnimation() == ItemUseAnimation.DRINK ? this.isHealingPotion(useStack) : false;
      } else {
         return false;
      }
   }

   private boolean isHealingPotion(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         if (stack.getItem() != Items.POTION && stack.getItem() != Items.SPLASH_POTION) {
            return false;
         }

         String name = this.normalizeText(this.getFullItemText(stack));
         if (!name.contains("исцелен") && !name.contains("лечени") && !name.contains("хил") && !name.contains("healing") && !name.contains("health")) {
            PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
            if (contents == null) {
               return false;
            }

            if (!contents.is(Potions.HEALING) && !contents.is(Potions.STRONG_HEALING)) {
               if (contents.potion().isPresent()) {
                  Holder<Potion> holder = (Holder<Potion>)contents.potion().get();
                  if (holder.is(Potions.HEALING) || holder.is(Potions.STRONG_HEALING)) {
                     return true;
                  }

                  for (MobEffectInstance effect : ((Potion)holder.value()).getEffects()) {
                     if (effect.getEffect().is(MobEffects.INSTANT_HEALTH)) {
                        return true;
                     }
                  }
               }

               for (MobEffectInstance effect : contents.customEffects()) {
                  if (effect.getEffect().is(MobEffects.INSTANT_HEALTH)) {
                     return true;
                  }
               }

               return false;
            } else {
               return true;
            }
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private String getFullItemText(ItemStack stack) {
      StringBuilder sb = new StringBuilder();
      sb.append(stack.getHoverName().getString()).append(" ");
      Component customName = (Component)stack.get(DataComponents.CUSTOM_NAME);
      if (customName != null) {
         sb.append(customName.getString()).append(" ");
      }

      ItemLore lore = (ItemLore)stack.get(DataComponents.LORE);
      if (lore != null) {
         for (Component line : lore.lines()) {
            sb.append(line.getString()).append(" ");
         }
      }

      return sb.toString();
   }

   private String normalizeText(String text) {
      return text != null && !text.isEmpty()
         ? text.replaceAll("(?i)§[0-9a-fk-or]", "").replace(' ', ' ').replace('\u200b', ' ').toLowerCase(Locale.ROOT).replace('ё', 'е').trim()
         : "";
   }

   private enum Stage {
      IDLE,
      PREPARE,
      AIM,
      USE,
      RESTORE;
   }
}
