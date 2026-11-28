package dev.voltage.modules.impl.render.cosmetics;

public enum CosmeticSlot {
   FREE,
   BODY,
   HEAD,
   ABOVE_HEAD,
   RIGHT_ARM,
   LEFT_ARM,
   RIGHT_LEG,
   LEFT_LEG;

   public static CosmeticSlot fromName(String name) {
      if (name == null) {
         return BODY;
      }

      return switch (name) {
         case "FREE" -> FREE;
         case "HEAD" -> HEAD;
         case "ABOVE_HEAD" -> ABOVE_HEAD;
         case "RIGHT_ARM" -> RIGHT_ARM;
         case "LEFT_ARM" -> LEFT_ARM;
         case "RIGHT_LEG" -> RIGHT_LEG;
         case "LEFT_LEG" -> LEFT_LEG;
         default -> BODY;
      };
   }
}
