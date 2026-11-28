package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;

public final class NoInteract extends Module {
   public static NoInteract INSTANCE;

   public NoInteract() {
      super("NoInteract", "Предотвращает взаимодействие с блоками", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }
}
