package dev.voltage.modules.setting;

public final class ActionSetting extends Setting<Void> {
   private final Runnable action;

   public ActionSetting(String name, String section, Runnable action) {
      super(name, section);
      this.action = action;
   }

   public Void get() {
      return null;
   }

   public void run() {
      if (this.action != null) {
         this.action.run();
      }
   }
}
