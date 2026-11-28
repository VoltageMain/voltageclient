package dev.voltage.modules;

import java.util.List;

public enum Category {
   COMBAT("Бой", "Функции", List.of("Бой", "Утилиты")),
   MOVEMENT("Движение", "Функции", List.of("Движение", "Утилиты")),
   VISUALS("Визуалы", "Функции", List.of("Мир", "Эффекты", "Декор", "Камера", "ESP", "Геймплей", "Интерфейс", "Игрок")),
   PLAYER("Игрок", "Функции", List.of("Игрок", "Инвентарь")),
   PVE("PvE", "Функции", List.of("Фарм", "Авто")),
   MISCELLANEOUS("Разное", "Функции", List.of("Управление", "Утилиты")),
   SWORDS("Мечи", "Управление", List.of()),
   COSMETICS("Косметика", "Управление", List.of()),
   EVENTS("Ивенты", "Управление", List.of("HolyWorld", "FunTime")),
   SETTINGS("Настройки", "Управление", List.of());

   private final String displayName;
   private final String section;
   private final List<String> divisions;

   Category(String displayName, String section, List<String> divisions) {
      this.displayName = displayName;
      this.section = section;
      this.divisions = divisions;
   }

   public String displayName() {
      return this.displayName;
   }

   public String section() {
      return this.section;
   }

   public List<String> divisions() {
      return this.divisions;
   }

   public String iconGlyph() {
      return switch (this) {
         case COMBAT -> "b";
         case MOVEMENT -> "c";
         case VISUALS -> "d";
         case PLAYER -> "e";
         case PVE -> "f";
         case MISCELLANEOUS -> "h";
         case SWORDS -> "s";
         case COSMETICS -> "h";
         case EVENTS -> "A";
         case SETTINGS -> "i";
      };
   }
}
