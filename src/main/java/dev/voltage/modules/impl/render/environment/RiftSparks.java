package dev.voltage.modules.impl.render.environment;

import dev.voltage.modules.Category;

public final class RiftSparks extends EnvFXModule {
   public RiftSparks() {
      super("RiftSparks", "Разветвлённые фиолетовые трещины мигают в воздухе над землёй.", Category.VISUALS, "Эффекты");
   }

   @Override
   public EnvFXKind kind() {
      return EnvFXKind.RIFTS;
   }
}
