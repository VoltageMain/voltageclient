package dev.voltage.modules.impl.player.autobuy;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;

public final class AutoBuyHistoryEntry {
   private static final DecimalFormat PRICE_FORMAT;
   private final ItemStack stack;
   private final String displayName;
   private final int count;
   private final long price;
   private final int ping;
   private final long timestamp;

   public AutoBuyHistoryEntry(ItemStack stack, String displayName, int count, long price, int ping) {
      this.stack = stack != null ? stack.copy() : ItemStack.EMPTY;
      this.displayName = displayName != null ? displayName : "";
      this.count = Math.max(1, count);
      this.price = price;
      this.ping = Math.max(0, ping);
      this.timestamp = System.currentTimeMillis();
   }

   public ItemStack getStack() {
      return this.stack;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public int getCount() {
      return this.count;
   }

   public long getPrice() {
      return this.price;
   }

   public int getPing() {
      return this.ping;
   }

   public String getPingText() {
      return this.ping > 0 ? this.ping + "ms" : "";
   }

   public long getTimestamp() {
      return this.timestamp;
   }

   public String getFormattedPrice() {
      return this.price <= 0L ? "0$" : PRICE_FORMAT.format(this.price) + "$";
   }

   public String getCountText() {
      return "x" + this.count;
   }

   static {
      DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
      symbols.setGroupingSeparator(' ');
      PRICE_FORMAT = new DecimalFormat("#,###", symbols);
   }
}
