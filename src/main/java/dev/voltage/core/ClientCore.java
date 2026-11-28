package dev.voltage.core;

import dev.voltage.api.commands.ClientCommandStorage;
import dev.voltage.api.storages.ConfigStorage;
import dev.voltage.api.storages.FakePlayerStorage;
import dev.voltage.api.storages.FriendStorage;
import dev.voltage.api.storages.RCTRepository;
import dev.voltage.api.storages.StaffStorage;
import dev.voltage.api.storages.WaypointStorage;
import dev.voltage.modules.ModuleManager;

public final class ClientCore {
   public static final ClientCore INSTANCE = new ClientCore();
    public static final String NAME = "voltage";
    public static final String VERSION = "1.0";
    public static final String TITLE = "Voltage Client";
   private final ModuleManager modules = new ModuleManager();
   private final FriendStorage friendStorage = new FriendStorage();
   private final FakePlayerStorage fakePlayerStorage = new FakePlayerStorage();
   private final StaffStorage staffStorage = new StaffStorage();
   private final WaypointStorage waypointStorage = new WaypointStorage();
   private final ConfigStorage configStorage = new ConfigStorage();
   private final ClientCommandStorage commandStorage = new ClientCommandStorage();
   private final RCTRepository rctRepository = new RCTRepository();

   private ClientCore() {
   }

   public ModuleManager modules() {
      return this.modules;
   }

   public FriendStorage friendStorage() {
      return this.friendStorage;
   }

   public FakePlayerStorage fakePlayers() {
      return this.fakePlayerStorage;
   }

   public StaffStorage staffStorage() {
      return this.staffStorage;
   }

   public WaypointStorage waypoints() {
      return this.waypointStorage;
   }

   public ConfigStorage configStorage() {
      return this.configStorage;
   }

   public ClientCommandStorage commandStorage() {
      return this.commandStorage;
   }

   public RCTRepository rct() {
      return this.rctRepository;
   }
}
