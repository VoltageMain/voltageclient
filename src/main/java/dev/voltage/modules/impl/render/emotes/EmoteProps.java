package dev.voltage.modules.impl.render.emotes;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Дескрипторы рендер-моделей. Эти стеки не попадают в инвентарь и не пересекают сеть.
 * Порт EmoteProps из Visual Client Community (Alatic, MIT).
 */
public final class EmoteProps {
   public static final ItemStack CIGARETTE = prop("cigarette");
   public static final ItemStack LIGHTER = prop("lighter");
   private static int stage = -1;
   private static boolean lit;
   private static boolean open;

   private EmoteProps() {
   }

   private static ItemStack prop(String model) {
      ItemStack stack = new ItemStack(Items.PAPER);
      stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("smoking_module", model));
      return stack;
   }

   public static void update(boolean glowing, float burn, boolean lighterOpen) {
      int next = burn >= 0.66F ? 2 : burn >= 0.33F ? 1 : 0;
      if (next != stage || lit != glowing) {
         stage = next;
         lit = glowing;
         CIGARETTE.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(burn), List.of(glowing), List.of(), List.of()));
      }

      if (open != lighterOpen || !LIGHTER.has(DataComponents.CUSTOM_MODEL_DATA)) {
         open = lighterOpen;
         LIGHTER.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(open), List.of(), List.of()));
      }
   }
}
