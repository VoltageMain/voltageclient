package dev.voltage.api.storages;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class WaypointStorage {
   private final List<Waypoint> waypoints = new CopyOnWriteArrayList<>();

   public List<Waypoint> getWaypoints() {
      return this.waypoints;
   }

   public void add(Waypoint waypoint) {
      this.removeByName(waypoint.getName());
      this.waypoints.add(waypoint);
   }

   public boolean removeByName(String name) {
      for (int i = 0; i < this.waypoints.size(); i++) {
         if (this.waypoints.get(i).getName().equalsIgnoreCase(name)) {
            this.waypoints.remove(i);
            return true;
         }
      }

      return false;
   }

   public void clear() {
      this.waypoints.clear();
   }

   public boolean isEmpty() {
      return this.waypoints.isEmpty();
   }
}
