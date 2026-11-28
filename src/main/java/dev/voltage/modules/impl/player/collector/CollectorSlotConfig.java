package dev.voltage.modules.impl.player.collector;

import com.google.gson.JsonObject;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CollectorSlotConfig {
   private String itemId;
   private int count;
   private String customName;
   private transient ItemStack cachedStack;

   public CollectorSlotConfig() {
      this("", 0, "");
   }

   public CollectorSlotConfig(String itemId, int count, String customName) {
      this.itemId = itemId == null ? "" : itemId;
      this.count = Math.max(0, count);
      this.customName = customName == null ? "" : customName;
      this.rebuildStack();
   }

   public static CollectorSlotConfig fromStack(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
         String name = stack.has(DataComponents.CUSTOM_NAME) ? stack.getHoverName().getString() : "";
         CollectorSlotConfig cfg = new CollectorSlotConfig(id.toString(), stack.getCount(), name);
         cfg.cachedStack = stack.copy();
         return cfg;
      } else {
         return new CollectorSlotConfig("", 0, "");
      }
   }

   public boolean isEmpty() {
      return this.itemId.isEmpty() || this.count <= 0;
   }

   public String getItemId() {
      return this.itemId;
   }

   public void setItemId(String itemId) {
      this.itemId = itemId == null ? "" : itemId;
      this.rebuildStack();
   }

   public int getCount() {
      return this.count;
   }

   public void setCount(int count) {
      this.count = Math.max(0, count);
      if (this.cachedStack != null && !this.cachedStack.isEmpty()) {
         this.cachedStack.setCount(this.count);
      }
   }

   public String getCustomName() {
      return this.customName;
   }

   public void setCustomName(String customName) {
      this.customName = customName == null ? "" : customName;
      this.rebuildStack();
   }

   public void clear() {
      this.itemId = "";
      this.count = 0;
      this.customName = "";
      this.cachedStack = ItemStack.EMPTY;
   }

   public ItemStack getStack() {
      if (this.cachedStack == null || this.cachedStack.isEmpty()) {
         this.rebuildStack();
      }

      return this.cachedStack;
   }

   public void rebuildStack() {
      if (this.itemId != null && !this.itemId.isEmpty() && this.count > 0) {
         try {
            Identifier id = Identifier.tryParse(this.itemId);
            if (id == null) {
               this.cachedStack = ItemStack.EMPTY;
               return;
            }

            Item item = (Item)BuiltInRegistries.ITEM.getValue(id);
            if (item == null || item == Items.AIR) {
               this.cachedStack = ItemStack.EMPTY;
               return;
            }

            this.cachedStack = new ItemStack(item, this.count);
            if (this.customName != null && !this.customName.isEmpty()) {
               this.cachedStack.set(DataComponents.CUSTOM_NAME, Component.literal(this.customName));
            }
         } catch (Throwable t) {
            this.cachedStack = ItemStack.EMPTY;
         }
      } else {
         this.cachedStack = ItemStack.EMPTY;
      }
   }

   public JsonObject toJson() {
      JsonObject obj = new JsonObject();
      obj.addProperty("id", this.itemId);
      obj.addProperty("count", this.count);
      if (this.customName != null && !this.customName.isEmpty()) {
         obj.addProperty("name", this.customName);
      }

      return obj;
   }

   public static CollectorSlotConfig fromJson(JsonObject obj) {
      if (obj == null) {
         return new CollectorSlotConfig();
      }

      String id = obj.has("id") ? obj.get("id").getAsString() : "";
      int count = obj.has("count") ? obj.get("count").getAsInt() : 0;
      String name = obj.has("name") ? obj.get("name").getAsString() : "";
      return new CollectorSlotConfig(id, count, name);
   }
}
