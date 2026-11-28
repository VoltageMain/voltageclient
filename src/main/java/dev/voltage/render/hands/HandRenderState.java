package dev.voltage.render.hands;

public final class HandRenderState {
   private static boolean renderingHand;

   private HandRenderState() {
   }

   public static boolean isRenderingHand() {
      return renderingHand;
   }

   public static void setRenderingHand(boolean value) {
      renderingHand = value;
   }
}
