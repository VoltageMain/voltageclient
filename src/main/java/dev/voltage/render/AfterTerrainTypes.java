package dev.voltage.render;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class AfterTerrainTypes {
   private static final Set<RenderType> TYPES = ConcurrentHashMap.newKeySet();
   private static final Set<RenderType> ALWAYS_ON_TOP = ConcurrentHashMap.newKeySet();

   private AfterTerrainTypes() {
   }

   public static void register(RenderType type) {
      TYPES.add(type);
   }

   public static void registerAlwaysOnTop(RenderType type) {
      ALWAYS_ON_TOP.add(type);
   }

   public static boolean contains(RenderType type) {
      return TYPES.contains(type);
   }

   public static boolean isAlwaysOnTop(RenderType type) {
      return ALWAYS_ON_TOP.contains(type);
   }
}
