package dev.voltage.modules.setting;

import dev.voltage.api.storages.ConfigStorage;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

public final class MultiSetting extends Setting<Set<String>> {
   private final List<String> options;
   private final Set<String> selected = new LinkedHashSet<>();

   public MultiSetting(String name, String section, List<String> options, String... selected) {
      super(name, section);
      if (options != null && !options.isEmpty()) {
         this.options = List.copyOf(options);

         for (String option : this.options) {
            if (option == null || option.isBlank()) {
               throw new IllegalArgumentException("Options must not be blank");
            }
         }

         this.setSelected(List.of(selected));
      } else {
         throw new IllegalArgumentException("Multi setting requires at least one option");
      }
   }

   public Set<String> get() {
      return Set.copyOf(this.selected);
   }

   public List<String> options() {
      return this.options;
   }

   public boolean isSelected(String option) {
      if (option == null) {
         return false;
      }

      for (String candidate : this.options) {
         if (candidate.equalsIgnoreCase(option)) {
            return this.selected.contains(candidate);
         }
      }

      return false;
   }

   public void select(String option) {
      this.selected.add(this.resolveOption(option));
      ConfigStorage.markDirty();
   }

   public void deselect(String option) {
      this.selected.remove(this.resolveOption(option));
      ConfigStorage.markDirty();
   }

   public void toggle(String option) {
      String resolved = this.resolveOption(option);
      if (!this.selected.remove(resolved)) {
         this.selected.add(resolved);
      }
      ConfigStorage.markDirty();
   }

   public void setSelected(Collection<String> values) {
      ConfigStorage.markDirty();
      Objects.requireNonNull(values, "selected options");
      LinkedHashSet<String> normalized = new LinkedHashSet<>();

      for (String value : values) {
         normalized.add(this.resolveOption(value));
      }

      this.selected.clear();
      this.selected.addAll(normalized);
   }

   public int total() {
      return this.options.size();
   }

   public String count() {
      return this.selected.size() + "/" + this.options.size();
   }

   public String preview() {
      if (this.selected.isEmpty()) {
         return "None";
      }

      StringJoiner joiner = new StringJoiner(", ");
      this.selected.forEach(joiner::add);
      return joiner.toString();
   }

   private String resolveOption(String option) {
      Objects.requireNonNull(option, "option");

      for (String candidate : this.options) {
         if (candidate.equalsIgnoreCase(option)) {
            return candidate;
         }
      }

      throw new IllegalArgumentException("Unknown option '" + option + "' for setting " + this.name());
   }
}
