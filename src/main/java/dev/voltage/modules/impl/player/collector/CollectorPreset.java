package dev.voltage.modules.impl.player.collector;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class CollectorPreset {
   public static final int SLOT_COUNT = 41;
   public static final int SLOT_HELMET = 0;
   public static final int SLOT_CHEST = 1;
   public static final int SLOT_LEGS = 2;
   public static final int SLOT_BOOTS = 3;
   public static final int SLOT_OFFHAND = 4;
   public static final int SLOT_MAIN_START = 5;
   public static final int SLOT_MAIN_END = 31;
   public static final int SLOT_HOTBAR_START = 32;
   public static final int SLOT_HOTBAR_END = 40;
   private String id;
   private String name;
   private final CollectorSlotConfig[] slots = new CollectorSlotConfig[41];

   public CollectorPreset(String name) {
      this(UUID.randomUUID().toString(), name);
   }

   public CollectorPreset(String id, String name) {
      this.id = id;
      this.name = name;

      for (int i = 0; i < 41; i++) {
         this.slots[i] = new CollectorSlotConfig();
      }
   }

   public String getId() {
      return this.id;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public CollectorSlotConfig getSlot(int index) {
      return index >= 0 && index < 41 ? this.slots[index] : null;
   }

   public void setSlot(int index, CollectorSlotConfig config) {
      if (index >= 0 && index < 41) {
         this.slots[index] = config != null ? config : new CollectorSlotConfig();
      }
   }

   public void setSlotFromStack(int index, ItemStack stack) {
      if (index >= 0 && index < 41) {
         this.slots[index] = CollectorSlotConfig.fromStack(stack);
      }
   }

   public int totalItemCount() {
      int count = 0;

      for (int i = 0; i < 41; i++) {
         if (!this.slots[i].isEmpty()) {
            count++;
         }
      }

      return count;
   }

   public void captureFromPlayer(Minecraft mc) {
      if (mc.player != null) {
         this.slots[0] = CollectorSlotConfig.fromStack(mc.player.getItemBySlot(EquipmentSlot.HEAD));
         this.slots[1] = CollectorSlotConfig.fromStack(mc.player.getItemBySlot(EquipmentSlot.CHEST));
         this.slots[2] = CollectorSlotConfig.fromStack(mc.player.getItemBySlot(EquipmentSlot.LEGS));
         this.slots[3] = CollectorSlotConfig.fromStack(mc.player.getItemBySlot(EquipmentSlot.FEET));
         this.slots[4] = CollectorSlotConfig.fromStack(mc.player.getOffhandItem());

         for (int i = 9; i < 36; i++) {
            int targetSlot = 5 + (i - 9);
            ItemStack stack = mc.player.getInventory().getItem(i);
            this.slots[targetSlot] = CollectorSlotConfig.fromStack(stack);
         }

         for (int i = 0; i < 9; i++) {
            int targetSlot = 32 + i;
            ItemStack stack = mc.player.getInventory().getItem(i);
            this.slots[targetSlot] = CollectorSlotConfig.fromStack(stack);
         }
      }
   }

   public JsonObject toJson() {
      JsonObject obj = new JsonObject();
      obj.addProperty("id", this.id);
      obj.addProperty("name", this.name);
      JsonArray array = new JsonArray();

      for (int i = 0; i < 41; i++) {
         array.add(this.slots[i].toJson());
      }

      obj.add("slots", array);
      return obj;
   }

   public static CollectorPreset fromJson(JsonObject obj) {
      if (obj == null) {
         return new CollectorPreset("Пресет");
      }

      String id = obj.has("id") ? obj.get("id").getAsString() : UUID.randomUUID().toString();
      String name = obj.has("name") ? obj.get("name").getAsString() : "Пресет";
      CollectorPreset preset = new CollectorPreset(id, name);
      if (obj.has("slots") && obj.get("slots").isJsonArray()) {
         JsonArray array = obj.getAsJsonArray("slots");

         for (int i = 0; i < Math.min(41, array.size()); i++) {
            preset.slots[i] = CollectorSlotConfig.fromJson(array.get(i).getAsJsonObject());
         }
      }

      return preset;
   }
}
