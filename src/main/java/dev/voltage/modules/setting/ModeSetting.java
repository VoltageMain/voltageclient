package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ModeSetting extends Setting<String> {
   private final List<String> modes;
   private int index;

   public ModeSetting(String name, String section, String current, String... modes) {
      super(name, section);
      if (modes != null && modes.length != 0) {
         List<String> values = new ArrayList<>(modes.length);

         for (String mode : modes) {
            if (mode == null || mode.isBlank()) {
               throw new IllegalArgumentException("Mode values must not be blank");
            }

            if (values.stream().anyMatch(value -> value.equalsIgnoreCase(mode))) {
               throw new IllegalArgumentException("Duplicate mode: " + mode);
            }

            values.add(mode);
         }

         this.modes = List.copyOf(values);
         this.index = this.indexOf(current);
         if (this.index < 0) {
            throw new IllegalArgumentException("Default mode must exist in modes: " + current);
         }
      } else {
         throw new IllegalArgumentException("Mode setting requires at least one mode");
      }
   }

   public String get() {
      return this.modes.get(this.index);
   }

   public List<String> modes() {
      return this.modes;
   }

   public void cycle(int direction) {
      this.index = Math.floorMod(this.index + direction, this.modes.size());
   }

   public void cycle() {
      this.cycle(1);
   }

   public boolean is(String mode) {
      return this.get().equalsIgnoreCase(mode);
   }

   public void set(String mode) {
      int next = this.indexOf(Objects.requireNonNull(mode, "mode"));
      if (next < 0) {
         throw new IllegalArgumentException("Unknown mode '" + mode + "' for setting " + this.name());
      }

      this.index = next;
      ConfigStorage.markDirty();
   }

   public boolean containsMode(String mode) {
      return this.indexOf(mode) >= 0;
   }

   public int indexOf(String mode) {
      if (mode == null) {
         return -1;
      }

      for (int i = 0; i < this.modes.size(); i++) {
         if (this.modes.get(i).equalsIgnoreCase(mode)) {
            return i;
         }
      }

      return -1;
   }
}
