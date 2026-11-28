package dev.voltage.modules.impl.player;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;

public final class NoPush extends Module {
   public static NoPush INSTANCE;
   private final BooleanSetting players = this.setting(new BooleanSetting("Игроки", "Основное", true));
   private final BooleanSetting blocks = this.setting(new BooleanSetting("Блоки", "Основное", true));

   public NoPush() {
      super("NoPush", "Prevents pushes from players and pistons", Category.PLAYER, "Игрок");
      INSTANCE = this;
   }

   public BooleanSetting players() {
      return this.players;
   }

   public BooleanSetting blocks() {
      return this.blocks;
   }
}
