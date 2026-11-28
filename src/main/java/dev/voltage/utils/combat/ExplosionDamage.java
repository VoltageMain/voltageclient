package dev.voltage.utils.combat;

import java.util.Collection;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Порт mio DamageUtils: оценка урона взрыва с окклюзией по сэмплам хитбокса,
 * игнорируемыми позициями, "твёрдой" позицией (опора, которая появится),
 * игнорированием блоков с низким сопротивлением, бронёй, сопротивлением,
 * зачарованиями, щитом и сложностью мира.
 */
public final class ExplosionDamage {
   private static final Set<net.minecraft.world.level.block.Block> BLAST_RESISTANT = Set.of(
      Blocks.OBSIDIAN,
      Blocks.CRYING_OBSIDIAN,
      Blocks.BEDROCK,
      Blocks.ANCIENT_DEBRIS,
      Blocks.NETHERITE_BLOCK,
      Blocks.ENCHANTING_TABLE,
      Blocks.ANVIL,
      Blocks.CHIPPED_ANVIL,
      Blocks.DAMAGED_ANVIL,
      Blocks.RESPAWN_ANCHOR,
      Blocks.END_PORTAL_FRAME,
      Blocks.END_PORTAL,
      Blocks.REINFORCED_DEEPSLATE
   );

   private ExplosionDamage() {
   }

   public static float crystal(Vec3 explosionPosition, LivingEntity target) {
      return explosion(explosionPosition, target, target.getBoundingBox(), 6.0, true, Set.of(), null);
   }

   public static float crystal(Vec3 explosionPosition, LivingEntity target, AABB bounds) {
      return explosion(explosionPosition, target, bounds, 6.0, true, Set.of(), null);
   }

   public static float anchor(Vec3 explosionPosition, LivingEntity target, BlockPos ignoredPosition) {
      return explosion(explosionPosition, target, target.getBoundingBox(), 5.0, true, ignoredPosition == null ? Set.of() : Set.of(ignoredPosition), null);
   }

   public static float explosion(
      Vec3 explosionPosition,
      LivingEntity target,
      AABB bounds,
      double power,
      boolean ignoreLowResistance,
      Collection<BlockPos> ignoredPositions,
      BlockPos solidPosition
   ) {
      Level level = Minecraft.getInstance().level;
      if (level == null || target == null || target.isSpectator() || target instanceof net.minecraft.world.entity.player.Player player && player.isCreative()) {
         return 0.0F;
      }

      double diameter = power * 2.0;
      Vec3 bottomCenter = new Vec3(
         net.minecraft.util.Mth.lerp(0.5, bounds.minX, bounds.maxX), bounds.minY, net.minecraft.util.Mth.lerp(0.5, bounds.minZ, bounds.maxZ)
      );
      double normalizedDistance = bottomCenter.distanceTo(explosionPosition) / diameter;
      if (normalizedDistance > 1.0) {
         return 0.0F;
      }

      float exposure = exposure(level, explosionPosition, target, bounds, ignoredPositions, solidPosition, ignoreLowResistance);
      double impact = (1.0 - normalizedDistance) * (double)exposure;
      double rawDamage = (impact * impact + impact) / 2.0 * 7.0 * diameter;
      float damage = (float)(rawDamage + 1.0);
      damage = scaleForDifficulty(level, damage);
      damage = applyDamageReduction(target, damage);
      damage = resolveBlockingDamage(level, target, explosionPosition, damage);
      return Math.max(damage, 0.0F);
   }

   private static float exposure(
      Level level,
      Vec3 explosionPosition,
      LivingEntity target,
      AABB bounds,
      Collection<BlockPos> ignoredPositions,
      BlockPos solidPosition,
      boolean ignoreLowResistance
   ) {
      double stepX = 1.0 / ((bounds.maxX - bounds.minX) * 2.0 + 1.0);
      double stepY = 1.0 / ((bounds.maxY - bounds.minY) * 2.0 + 1.0);
      double stepZ = 1.0 / ((bounds.maxZ - bounds.minZ) * 2.0 + 1.0);
      if (stepX < 0.0 || stepY < 0.0 || stepZ < 0.0) {
         return 0.0F;
      }

      double offsetX = (1.0 - Math.floor(1.0 / stepX) * stepX) / 2.0;
      double offsetZ = (1.0 - Math.floor(1.0 / stepZ) * stepZ) / 2.0;
      OverrideGetter view = new OverrideGetter(level, ignoredPositions, solidPosition, ignoreLowResistance);
      int visibleSamples = 0;
      int totalSamples = 0;

      for (double fractionX = 0.0; fractionX <= 1.0; fractionX += stepX) {
         for (double fractionY = 0.0; fractionY <= 1.0; fractionY += stepY) {
            for (double fractionZ = 0.0; fractionZ <= 1.0; fractionZ += stepZ) {
               double sampleX = net.minecraft.util.Mth.lerp(fractionX, bounds.minX, bounds.maxX) + offsetX;
               double sampleY = net.minecraft.util.Mth.lerp(fractionY, bounds.minY, bounds.maxY);
               double sampleZ = net.minecraft.util.Mth.lerp(fractionZ, bounds.minZ, bounds.maxZ) + offsetZ;
               Vec3 point = new Vec3(sampleX, sampleY, sampleZ);
               BlockHitResult hit = view.clip(new ClipContext(point, explosionPosition, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
               if (hit.getType() == HitResult.Type.MISS) {
                  visibleSamples++;
               }

               totalSamples++;
            }
         }
      }

      return totalSamples == 0 ? 0.0F : (float)visibleSamples / (float)totalSamples;
   }

   public static float scaleForDifficulty(Level level, float damage) {
      return switch (level.getDifficulty()) {
         case PEACEFUL -> 0.0F;
         case EASY -> Math.min(damage / 2.0F + 1.0F, damage);
         case HARD -> damage * 1.5F;
         default -> damage;
      };
   }

   public static float applyDamageReduction(LivingEntity target, float damage) {
      float armor = (float)target.getArmorValue();
      float toughness = (float)target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
      float armorReduction = Math.max(armor * 0.2F, Math.min(armor - damage / (2.0F + toughness / 4.0F), 20.0F));
      damage *= 1.0F - armorReduction / 25.0F;

      var autoCrystal = dev.voltage.modules.impl.combat.AutoCrystal.INSTANCE;
      boolean assumeBestArmor = autoCrystal != null && autoCrystal.isEnabled() && autoCrystal.assumeBestArmorSetting.get();
      MobEffectInstance resistance = target.getEffect(MobEffects.RESISTANCE);
      if (resistance != null || assumeBestArmor) {
         float resistanceLevel = resistance != null ? resistance.getAmplifier() + 1.0F : 1.0F;
         damage = damage * (25.0F - resistanceLevel * 5.0F) / 25.0F;
      }

      if (target instanceof net.minecraft.world.entity.player.Player player) {
         int protectionScore = 0;
         int armorUnits = 1;

         for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) {
               continue;
            }

            protectionScore += enchantLevel(stack, Enchantments.BLAST_PROTECTION) * 2 + enchantLevel(stack, Enchantments.PROTECTION);
            armorUnits++;
         }

         if (assumeBestArmor) {
            protectionScore = (int)((float)armorUnits / 4.0F * 20.0F);
         }

         if (protectionScore > 20) {
            protectionScore = 20;
         }

         damage *= 1.0F - (float)protectionScore / 25.0F;
      }

      return Math.max(damage, 0.0F);
   }

   private static int enchantLevel(ItemStack stack, net.minecraft.resources.ResourceKey<Enchantment> key) {
      return dev.voltage.utils.player.InventoryUtils.getEnchantmentLevel(stack, key);
   }

   private static float resolveBlockingDamage(Level level, LivingEntity target, Vec3 explosionPosition, float damage) {
      if (!target.isUsingItem()) {
         return damage;
      }

      try {
         ItemStack usedItem = target.getUseItem();
         BlocksAttacks blocksAttacks = usedItem.get(DataComponents.BLOCKS_ATTACKS);
         if (blocksAttacks == null) {
            return damage;
         }

         DamageSource source = level.damageSources().explosion(null, null);
         Vec3 viewVector = target.getViewVector(1.0F);
         Vec3 attackDirection = explosionPosition.subtract(target.position()).normalize();
         Vec3 horizontal = new Vec3(attackDirection.x, 0.0, attackDirection.z).normalize();
         double dot = Math.max(-1.0, Math.min(1.0, horizontal.dot(viewVector)));
         double angle = Math.acos(dot);
         return blocksAttacks.resolveBlockedDamage(source, damage, angle);
      } catch (Throwable ignored) {
         return damage;
      }
   }

   /**
    * Обёртка над миром: игнорируемые позиции считаются воздухом, "твёрдая"
    * позиция — обсидианом (опора, появляющаяся в момент взрыва), а блоки с
    * низким сопротивлением при ignoreLowResistance пропускаются.
    */
   private record OverrideGetter(Level level, Collection<BlockPos> ignored, BlockPos solid, boolean ignoreLowResistance) implements BlockGetter {
      @Override
      public BlockEntity getBlockEntity(BlockPos pos) {
         return this.level.getBlockEntity(pos);
      }

      @Override
      public BlockState getBlockState(BlockPos pos) {
         if (this.ignored != null && this.ignored.contains(pos)) {
            return Blocks.AIR.defaultBlockState();
         }

         if (pos.equals(this.solid)) {
            return Blocks.OBSIDIAN.defaultBlockState();
         }

         BlockState state = this.level.getBlockState(pos);
         if (this.ignoreLowResistance && !state.isAir() && !BLAST_RESISTANT.contains(state.getBlock())) {
            return Blocks.AIR.defaultBlockState();
         }

         return state;
      }

      @Override
      public FluidState getFluidState(BlockPos pos) {
         return this.getBlockState(pos).getFluidState();
      }

      @Override
      public int getHeight() {
         return this.level.getHeight();
      }

      @Override
      public int getMinY() {
         return this.level.getMinY();
      }
   }
}
