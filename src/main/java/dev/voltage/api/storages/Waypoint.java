package dev.voltage.api.storages;

public final class Waypoint {
   private final String name;
   private final double x;
   private final double z;

   public Waypoint(String name, double x, double z) {
      this.name = name;
      this.x = x;
      this.z = z;
   }

   public String getName() {
      return this.name;
   }

   public double getX() {
      return this.x;
   }

   public double getZ() {
      return this.z;
   }
}
