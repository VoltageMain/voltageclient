package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.ModeSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

public class ItemReplacer extends Module {
   public static ItemReplacer INSTANCE;
   public final ModeSetting model;

   public ItemReplacer() {
      super("Item Replacer", "Заменяет визуальные 3D модели мечей в руках и инвентаре.", Category.SWORDS, "Мечи");
      INSTANCE = this;
      List<String> options = new ArrayList<>();
      options.add("None");

      for (SwordsData.SwordEntry entry : SwordsData.ALL) {
         options.add(entry.name());
      }

      this.model = this.setting(new ModeSetting("Модель", "Модель", "None", options.toArray(new String[0])));
   }

   public static ItemReplacer getInstance() {
      return INSTANCE;
   }

   public ItemStack getRenderStack(ItemStack stack) {
      if (this.isEnabled() && stack != null && !stack.isEmpty()) {
         String selectedModel = this.model.get();
         if (selectedModel == null || selectedModel.isEmpty() || "None".equalsIgnoreCase(selectedModel)) {
            return stack;
         }

         if (!stack.is(ItemTags.SWORDS)) {
            return stack;
         }

         CustomModelData cmd = (CustomModelData)stack.get(DataComponents.CUSTOM_MODEL_DATA);
         if (cmd != null && !cmd.strings().isEmpty()) {
            return stack;
         }

         ItemStack copy = stack.copy();
         this.applyModel(copy, selectedModel);
         return copy;
      } else {
         return stack;
      }
   }

   private void applyModel(ItemStack stack, String modelName) {
      stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(modelName), List.of()));
   }
}
