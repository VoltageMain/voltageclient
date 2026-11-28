package dev.voltage.modules.impl.render;

import dev.voltage.gui.hud.AuctionOverlay;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.player.autobuy.HolyPriceParser;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.Renderer2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class AuctionHelper extends Module {
   public static AuctionHelper INSTANCE;
   private static final int DEAL_COLOR = 1714662143;
   private static final int BEST_PRICE_COLOR = 1717098239;
   private final SliderSetting minDiscount = this.setting(new SliderSetting("Минимальная скидка (%)", "Аукцион", 20.0, 5.0, 80.0, 5.0));

   public AuctionHelper() {
      super("AuctionHelper", "Подсвечивает выгодные лоты на аукционе.", Category.PLAYER, "Аукцион");
      INSTANCE = this;
   }

   public void renderHighlights(AbstractContainerScreen<?> screen, Renderer2D renderer, int leftPos, int topPos) {
      if (this.isEnabled() && AuctionOverlay.isAuctionScreen(screen) && screen.getMenu() instanceof ChestMenu menu) {
         int auctionSlotCount = Math.max(0, menu.slots.size() - 36);
         if (auctionSlotCount != 0) {
            List<AuctionHelper.Offer> offers = new ArrayList<>();
            Map<String, List<AuctionHelper.Offer>> comparableOffers = new HashMap<>();

            for (int i = 0; i < auctionSlotCount; i++) {
               Slot slot = menu.getSlot(i);
               if (slot != null && slot.hasItem()) {
                  ItemStack stack = slot.getItem();
                  double unitPrice = HolyPriceParser.parseUnitPrice(stack);
                  if (!(unitPrice <= 0.0) && Double.isFinite(unitPrice)) {
                     AuctionHelper.Offer offer = new AuctionHelper.Offer(slot, unitPrice, unitPrice * Math.max(1, stack.getCount()), comparisonKey(stack));
                     offers.add(offer);
                     comparableOffers.computeIfAbsent(offer.comparisonKey, ignored -> new ArrayList<>()).add(offer);
                  }
               }
            }

            if (!offers.isEmpty()) {
               List<AuctionHelper.Offer> deals = new ArrayList<>();
               double discount = this.minDiscount.get() / 100.0;

               for (List<AuctionHelper.Offer> group : comparableOffers.values()) {
                  if (group.size() >= 2) {
                     List<Double> prices = group.stream().map(offerx -> offerx.unitPrice).sorted(Comparator.naturalOrder()).toList();
                     double median = median(prices);
                     double dealCeiling = median * (1.0 - discount);

                     for (AuctionHelper.Offer offer : group) {
                        if (offer.unitPrice <= dealCeiling) {
                           deals.add(offer);
                        }
                     }
                  }
               }

               if (deals.isEmpty()) {
                  AuctionHelper.Offer cheapestLot = offers.stream().min(Comparator.comparingDouble(o -> o.totalPrice)).orElse(null);
                  AuctionHelper.Offer bestUnitPrice = offers.stream().min(Comparator.comparingDouble(o -> o.unitPrice)).orElse(null);
                  if (cheapestLot != null) {
                     drawSlot(renderer, cheapestLot.slot, leftPos, topPos, 1717098239);
                  }

                  if (bestUnitPrice != null && bestUnitPrice != cheapestLot) {
                     drawSlot(renderer, bestUnitPrice.slot, leftPos, topPos, 1714662143);
                  }
               } else {
                  for (AuctionHelper.Offer offer : deals) {
                     drawSlot(renderer, offer.slot, leftPos, topPos, 1714662143);
                  }
               }
            }
         }
      }
   }

   private static double median(List<Double> sortedPrices) {
      int middle = sortedPrices.size() / 2;
      return (sortedPrices.size() & 1) == 1 ? sortedPrices.get(middle) : (sortedPrices.get(middle - 1) + sortedPrices.get(middle)) * 0.5;
   }

   private static String comparisonKey(ItemStack stack) {
      String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      String name = stack.getHoverName().getString().trim().toLowerCase(Locale.ROOT);
      return itemId + "|" + name;
   }

   private static void drawSlot(Renderer2D renderer, Slot slot, int leftPos, int topPos, int color) {
      renderer.rect(leftPos + slot.x, topPos + slot.y, 16.0F, 16.0F, color);
   }

   private static final class Offer {
      private final Slot slot;
      private final double unitPrice;
      private final double totalPrice;
      private final String comparisonKey;

      private Offer(Slot slot, double unitPrice, double totalPrice, String comparisonKey) {
         this.slot = slot;
         this.unitPrice = unitPrice;
         this.totalPrice = totalPrice;
         this.comparisonKey = comparisonKey;
      }
   }
}
