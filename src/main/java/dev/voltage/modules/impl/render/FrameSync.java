package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;

public class FrameSync extends Module {
   private static FrameSync INSTANCE;
   private static final double LEGIT_DISPLAY_SCALE = 3.5;

   public FrameSync() {
      super("FrameSync", "Синхронизация частоты кадров с частотой обновления экрана.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   @Override
   public void onDisable() {
      restoreConfiguredLimit();
   }

   public static FrameSync getInstance() {
      return INSTANCE;
   }

   public static FrameSync get() {
      return INSTANCE;
   }

   public static int displayedFps(int realFps) {
      FrameSync module = INSTANCE;
      return module != null && module.isEnabled() ? Math.clamp((int)Math.round(realFps * 3.5), 0, 9999) : realFps;
   }

   @Override
   public void onEnable() {
      restoreConfiguredLimit();
   }

   private static void restoreConfiguredLimit() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.options != null) {
         mc.getFramerateLimitTracker().setFramerateLimit((Integer)mc.options.framerateLimit().get());
      }
   }
}
