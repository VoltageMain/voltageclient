package dev.voltage.modules;

public final class KeyNames {
   private KeyNames() {
   }

   public static String of(int key) {
      if (key == -1) {
         return "None";
      }

      if (key >= 0 && key <= 7) {
         return switch (key) {
            case 0 -> "LCLICK";
            case 1 -> "RCLICK";
            case 2 -> "MCLICK";
            default -> "MB" + (key + 1);
         };
      } else {
         return switch (key) {
            case 32 -> "SPACE";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 161 -> "WORLD 1";
            case 162 -> "WORLD 2";
            case 256 -> "ESC";
            case 257 -> "ENTER";
            case 258 -> "TAB";
            case 259 -> "BACKSPACE";
            case 260 -> "INSERT";
            case 261 -> "DELETE";
            case 262 -> "RIGHT";
            case 263 -> "LEFT";
            case 264 -> "DOWN";
            case 265 -> "UP";
            case 266 -> "PG UP";
            case 267 -> "PG DOWN";
            case 268 -> "HOME";
            case 269 -> "END";
            case 280 -> "CAPS";
            case 281 -> "SCR LOCK";
            case 282 -> "NUM LOCK";
            case 283 -> "PRINT";
            case 284 -> "PAUSE";
            case 330 -> "NUM .";
            case 331 -> "NUM /";
            case 332 -> "NUM *";
            case 333 -> "NUM -";
            case 334 -> "NUM +";
            case 335 -> "KP ENTER";
            case 336 -> "NUM =";
            case 340 -> "L SHIFT";
            case 341 -> "L CTRL";
            case 342 -> "L ALT";
            case 344 -> "R SHIFT";
            case 345 -> "R CTRL";
            case 346 -> "R ALT";
            case 348 -> "MENU";
            default -> defaultName(key);
         };
      }
   }

   private static String defaultName(int key) {
      if (key >= 65 && key <= 90) {
         return String.valueOf((char)(65 + (key - 65)));
      } else if (key >= 48 && key <= 57) {
         return String.valueOf((char)(48 + (key - 48)));
      } else if (key >= 290 && key <= 314) {
         return "F" + (key - 290 + 1);
      } else {
         return key >= 320 && key <= 329 ? "NUM " + (key - 320) : "KEY " + key;
      }
   }
}
