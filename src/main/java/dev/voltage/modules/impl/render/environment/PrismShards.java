package dev.voltage.modules.impl.render.environment;

import dev.voltage.modules.Category;

public final class PrismShards extends EnvFXModule {
   public PrismShards() {
      super("PrismShards", "Гранистые кристаллы парят над ландшафтом.", Category.VISUALS, "Эффекты");
   }

   @Override
   public EnvFXKind kind() {
      return EnvFXKind.SHARDS;
   }
}
