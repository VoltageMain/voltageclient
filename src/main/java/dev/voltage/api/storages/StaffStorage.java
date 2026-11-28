package dev.voltage.api.storages;

import java.util.ArrayList;
import java.util.List;

public final class StaffStorage {
   private final List<String> staffs = new ArrayList<>();

   public List<String> getStaffs() {
      return this.staffs;
   }

   public void add(String staff) {
      if (!staff.isEmpty() && !this.staffs.contains(staff)) {
         this.staffs.add(staff);
      }
   }

   public void remove(String staff) {
      this.staffs.remove(staff);
   }

   public void clear() {
      this.staffs.clear();
   }

   public boolean isStaff(String staff) {
      return this.staffs.contains(staff);
   }

   public boolean isEmpty() {
      return this.staffs.isEmpty();
   }
}
