package dev.voltage.modules.setting;

import java.util.function.BooleanSupplier;

public abstract class Setting<T> {
   private final String name;
   private final String section;
   private BooleanSupplier visibility = () -> true;

   protected Setting(String name, String section) {
      this.name = name;
      this.section = section;
   }

   public String name() {
      return this.name;
   }

   public String section() {
      return this.section;
   }

   public boolean visible() {
      return this.visibility.getAsBoolean();
   }

   public <S extends Setting<T>> S visibleWhen(BooleanSupplier visibility) {
      this.visibility = visibility;
      return (S)this;
   }

   public abstract T get();
}
