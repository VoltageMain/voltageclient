package dev.voltage.api.storages;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class FakePlayerStorage {
   private static final AtomicInteger NAME_COUNTER = new AtomicInteger(1);
   private static final AtomicInteger FAKE_ENTITY_ID = new AtomicInteger(-10000);
   private final List<RemotePlayer> fakePlayers = new CopyOnWriteArrayList<>();

   public List<RemotePlayer> getFakePlayers() {
      this.prune();
      return Collections.unmodifiableList(new ArrayList<>(this.fakePlayers));
   }

   public boolean isEmpty() {
      this.prune();
      return this.fakePlayers.isEmpty();
   }

   public int size() {
      this.prune();
      return this.fakePlayers.size();
   }

   public boolean isFake(Entity entity) {
      if (entity == null) {
         return false;
      }

      if (entity instanceof FakePlayerEntity) {
         return true;
      }

      for (RemotePlayer fake : this.fakePlayers) {
         if (fake == entity || fake.getId() == entity.getId()) {
            return true;
         }
      }

      return false;
   }

   public RemotePlayer add(String name) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level instanceof ClientLevel level) {
         this.prune();
         String resolvedName = resolveName(name);
         UUID uuid = UUID.nameUUIDFromBytes(("FakePlayer:" + resolvedName + ":" + System.nanoTime()).getBytes(StandardCharsets.UTF_8));
         GameProfile profile = new GameProfile(uuid, resolvedName);
         FakePlayerEntity fake = new FakePlayerEntity(level, profile);
         Vec3 spawn = computeSpawnPos(mc);
         float yaw = mc.player.getYRot();
         float pitch = 0.0F;
         fake.snapTo(spawn.x, spawn.y, spawn.z, yaw, pitch);
         fake.setYHeadRot(yaw);
         fake.setYBodyRot(yaw);
         fake.setOldPosAndRot();
         fake.setHealth(fake.getMaxHealth());
         fake.noPhysics = true;
         fake.setNoGravity(true);
         fake.setDeltaMovement(Vec3.ZERO);
         fake.tickCount = 2;
         fake.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
         fake.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
         fake.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
         fake.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
         fake.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
         fake.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         fake.setId(FAKE_ENTITY_ID.getAndDecrement());
         level.addEntity(fake);
         this.fakePlayers.add(fake);
         return fake;
      } else {
         return null;
      }
   }

   public void handleHit(Player attacker, Entity target) {
      if (target instanceof LivingEntity livingTarget) {
         Minecraft mc = Minecraft.getInstance();
         ThreadLocalRandom random = ThreadLocalRandom.current();
         if (attacker == mc.player) {
            mc.player.swing(InteractionHand.MAIN_HAND);
         }

         float attackCooldown = 1.0F;
         if (attacker == mc.player) {
            attackCooldown = mc.player.getAttackStrengthScale(0.5F);
            mc.player.resetAttackStrengthTicker();
         }

         float baseDamage = 7.0F;
         if (attacker != null) {
            ItemStack held = attacker.getMainHandItem();
            if (held.is(Items.NETHERITE_SWORD) || held.is(Items.NETHERITE_AXE)) {
               baseDamage = 9.0F;
            } else if (held.is(Items.DIAMOND_SWORD) || held.is(Items.DIAMOND_AXE)) {
               baseDamage = 8.0F;
            } else if (held.is(Items.IRON_SWORD) || held.is(Items.IRON_AXE)) {
               baseDamage = 6.0F;
            }
         }

         float damage = baseDamage * (0.2F + attackCooldown * attackCooldown * 0.8F);
         boolean isCrit = attacker != null
            && attacker.fallDistance > 0.0
            && !attacker.onGround()
            && !attacker.isInWater()
            && !attacker.isInLava()
            && !attacker.isPassenger()
            && !attacker.isSprinting()
            && attackCooldown > 0.9F;
         if (isCrit) {
            damage *= 1.5F;
            if (attacker == mc.player) {
               mc.player.crit(target);
            }
         } else if (attacker != null
            && !attacker.getMainHandItem().isEmpty()
            && attacker.getMainHandItem().isEnchanted()
            && attackCooldown > 0.9F
            && attacker == mc.player) {
            mc.player.magicCrit(target);
         }

         if (attacker == mc.player && attacker.onGround() && !attacker.isSprinting() && !isCrit && attackCooldown > 0.9F) {
            ItemStack mainItem = attacker.getMainHandItem();
            if (mainItem.is(Items.NETHERITE_SWORD)
               || mainItem.is(Items.DIAMOND_SWORD)
               || mainItem.is(Items.IRON_SWORD)
               || mainItem.is(Items.GOLDEN_SWORD)
               || mainItem.is(Items.STONE_SWORD)
               || mainItem.is(Items.WOODEN_SWORD)) {
               Vec3 look = attacker.getLookAngle();
               if (mc.level instanceof ClientLevel clientLevel) {
                  clientLevel.addParticle(
                     ParticleTypes.SWEEP_ATTACK, attacker.getX() + look.x * 1.5, attacker.getY() + 1.0, attacker.getZ() + look.z * 1.5, 0.0, 0.0, 0.0
                  );
               }
            }
         }

         livingTarget.hurtTime = 10;
         livingTarget.hurtDuration = 10;
         livingTarget.handleEntityEvent((byte)2);
         if (mc.level instanceof ClientLevel clientLevel) {
            for (int i = 0; i < (isCrit ? 6 : 3); i++) {
               clientLevel.addParticle(
                  isCrit ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR,
                  target.getX() + (random.nextDouble() - 0.5) * 0.5,
                  target.getY() + target.getBbHeight() * 0.5 + (random.nextDouble() - 0.5) * 0.5,
                  target.getZ() + (random.nextDouble() - 0.5) * 0.5,
                  (random.nextDouble() - 0.5) * 0.2,
                  random.nextDouble() * 0.2,
                  (random.nextDouble() - 0.5) * 0.2
               );
            }
         }

         applyKnockback(attacker, livingTarget);
         float finalDamage = applyArmorReduction(livingTarget, damage);
         float currentHealth = livingTarget.getHealth();
         float newHealth = currentHealth - finalDamage;
         if (newHealth <= 0.0F) {
            popTotem(mc, livingTarget, target);
         } else {
            livingTarget.setHealth(newHealth);
         }
      }
   }

   private static void applyKnockback(Player attacker, LivingEntity target) {
      if (attacker != null) {
         double dx = target.getX() - attacker.getX();
         double dz = target.getZ() - attacker.getZ();
         double len = Math.sqrt(dx * dx + dz * dz);
         if (!(len < 1.0E-4)) {
            dx /= len;
            dz /= len;
            target.setDeltaMovement(target.getDeltaMovement().multiply(0.5, 1.0, 0.5).add(dx * 0.4, 0.35, dz * 0.4));
         }
      }
   }

   private static float applyArmorReduction(LivingEntity target, float damage) {
      float armor = target.getArmorValue();
      if (armor <= 0.0F) {
         return damage;
      }

      float toughness = (float)target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
      float clamped = Math.min(20.0F, Math.max(armor / 5.0F, armor - damage / (2.0F + toughness / 4.0F)));
      return Math.max(0.0F, damage * (1.0F - clamped / 25.0F));
   }

   private static void popTotem(Minecraft mc, LivingEntity livingTarget, Entity target) {
      ThreadLocalRandom random = ThreadLocalRandom.current();
      livingTarget.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
      livingTarget.setHealth(livingTarget.getMaxHealth());
      livingTarget.hurtTime = 0;
      livingTarget.hurtDuration = 0;
      livingTarget.handleEntityEvent((byte)35);

      try {
         mc.gameRenderer.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING));
      } catch (Throwable var18) {
      }

      if (mc.level instanceof ClientLevel clientLevel) {
         for (int i = 0; i < 60; i++) {
            double px = target.getX() + (random.nextDouble() - 0.5) * 1.0;
            double py = target.getY() + random.nextDouble() * target.getBbHeight();
            double pz = target.getZ() + (random.nextDouble() - 0.5) * 1.0;
            double vx = (random.nextDouble() - 0.5) * 0.6;
            double vy = random.nextDouble() * 0.6;
            double vz = (random.nextDouble() - 0.5) * 0.6;
            clientLevel.addParticle(ParticleTypes.TOTEM_OF_UNDYING, px, py, pz, vx, vy, vz);
         }

         for (int i = 0; i < 20; i++) {
            double px = target.getX() + (random.nextDouble() - 0.5) * 0.8;
            double py = target.getY() + random.nextDouble() * target.getBbHeight();
            double pz = target.getZ() + (random.nextDouble() - 0.5) * 0.8;
            clientLevel.addParticle(ParticleTypes.HAPPY_VILLAGER, px, py, pz, 0.0, 0.15, 0.0);
         }
      }

      livingTarget.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
   }

   public int clear() {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level instanceof ClientLevel clientLevel ? clientLevel : null;
      int removed = 0;

      for (RemotePlayer fake : this.fakePlayers) {
         if (removeFromWorld(level, fake)) {
            removed++;
         }
      }

      this.fakePlayers.clear();
      return removed;
   }

   public void prune() {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level instanceof ClientLevel clientLevel ? clientLevel : null;
      Iterator<RemotePlayer> it = this.fakePlayers.iterator();
      List<RemotePlayer> alive = new ArrayList<>();

      for (RemotePlayer fake : this.fakePlayers) {
         if (level != null && !fake.isRemoved() && level.getEntity(fake.getId()) == fake) {
            alive.add(fake);
         } else if (level != null && !fake.isRemoved()) {
            removeFromWorld(level, fake);
         }
      }

      if (alive.size() != this.fakePlayers.size()) {
         this.fakePlayers.clear();
         this.fakePlayers.addAll(alive);
      }
   }

   private static boolean removeFromWorld(ClientLevel level, RemotePlayer fake) {
      if (fake == null) {
         return false;
      } else if (level != null && level.getEntity(fake.getId()) == fake) {
         level.removeEntity(fake.getId(), RemovalReason.DISCARDED);
         return true;
      } else if (!fake.isRemoved()) {
         fake.setRemoved(RemovalReason.DISCARDED);
         return true;
      } else {
         return false;
      }
   }

   private static String resolveName(String name) {
      if (name != null && !name.isBlank()) {
         String trimmed = name.trim();
         if (trimmed.length() > 16) {
            trimmed = trimmed.substring(0, 16);
         }

         return trimmed;
      } else {
         return "Fake" + NAME_COUNTER.getAndIncrement();
      }
   }

   private static Vec3 computeSpawnPos(Minecraft mc) {
      Vec3 look = mc.player.getLookAngle();
      double x = mc.player.getX() + look.x * 2.0;
      double y = mc.player.getY();
      double z = mc.player.getZ() + look.z * 2.0;
      return new Vec3(x, y, z);
   }
}
