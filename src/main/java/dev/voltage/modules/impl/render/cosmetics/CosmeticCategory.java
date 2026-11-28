package dev.voltage.modules.impl.render.cosmetics;

public enum CosmeticCategory {
   WINGS("Крылья", "Wings"),
   HATS("Шляпы", "Hats"),
   BACK("Спина", "Back"),
   PETS("Питомцы", "Pets"),
   CAPES("Плащи", "Capes");

   private final String displayName;
   private final String englishName;

   CosmeticCategory(String displayName, String englishName) {
      this.displayName = displayName;
      this.englishName = englishName;
   }

   public String displayName() {
      return this.displayName;
   }

   public String englishName() {
      return this.englishName;
   }
}
