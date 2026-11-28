package dev.voltage.mixin;

import dev.voltage.modules.impl.render.ItemReplacer;
import dev.voltage.modules.impl.render.skin.TotemSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin extends Object {
   @ModifyVariable(
      method = "updateForLiving(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/entity/LivingEntity;)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private ItemStack hookUpdateForLiving(ItemStack stack, ItemStackRenderState state, ItemStack originalStack, ItemDisplayContext context, LivingEntity entity) {
      if (TotemSkins.INSTANCE != null) {
         stack = TotemSkins.INSTANCE.appearance(stack);
      }

      return ItemReplacer.INSTANCE != null && entity == Minecraft.getInstance().player ? ItemReplacer.INSTANCE.getRenderStack(stack) : stack;
   }

   @ModifyVariable(
      method = "updateForTopItem(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/ItemOwner;I)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private ItemStack hookUpdateForTopItem(ItemStack stack) {
      if (TotemSkins.INSTANCE != null) {
         stack = TotemSkins.INSTANCE.appearance(stack);
      }

      return ItemReplacer.INSTANCE != null ? ItemReplacer.INSTANCE.getRenderStack(stack) : stack;
   }
}
