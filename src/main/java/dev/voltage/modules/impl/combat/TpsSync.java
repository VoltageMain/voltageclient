package dev.voltage.modules.impl.combat;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public class TpsSync extends Module {
   public static TpsSync INSTANCE;
   private static float TPS = 20.0F;
   private static long timestamp = 0L;
   private static long lastPacketTime = 0L;
   private static final int SAMPLE_SIZE = 20;
   private static final float[] tpsSamples = new float[20];
   private static int sampleIndex = 0;

   public TpsSync() {
      super("TpsSync", "Синхронизация с TPS сервера", Category.COMBAT, "Утилиты");
      INSTANCE = this;
   }

   public static void updateTPS() {
      long now = System.nanoTime();
      lastPacketTime = System.currentTimeMillis();
      if (timestamp == 0L) {
         timestamp = now;
      } else {
         long delay = now - timestamp;
         timestamp = now;
         if (delay > 0L) {
            float maxTPS = 20.0F;
            float rawTPS = maxTPS * (1.0E9F / (float)delay);
            float boundedTPS = Mth.clamp(rawTPS, 0.1F, maxTPS);
            tpsSamples[sampleIndex % 20] = boundedTPS;
            sampleIndex++;
            int sampleCount = Math.min(sampleIndex, 20);
            float sum = 0.0F;

            for (int i = 0; i < sampleCount; i++) {
               sum += tpsSamples[i];
            }

            TPS = (float)(Math.round(sum / sampleCount * 10.0) / 10.0);
         }
      }
   }

   public float getCurrentTPS() {
      if (lastPacketTime == 0L) {
         return TPS;
      }

      Minecraft mc = Minecraft.getInstance();
      return mc.getConnection() != null && System.currentTimeMillis() - lastPacketTime <= 3500L ? Mth.clamp(TPS, 0.1F, 20.0F) : 20.0F;
   }

   public long getAdjustedCooldown(long baseCooldown) {
      if (!this.isEnabled()) {
         return baseCooldown;
      }

      float tps = this.getCurrentTPS();
      if (tps >= 20.0F) {
         return baseCooldown;
      }

      float multiplier = 20.0F / tps;
      float additionalFactor = 1.0F + (20.0F - tps) * 0.05F;
      long adjusted = (long)((float)baseCooldown * multiplier * additionalFactor);
      return Math.min(adjusted, 3000L);
   }

   public boolean canAttack(long lastAttackTime, long baseCooldown, long currentTime) {
      if (!this.isEnabled()) {
         return currentTime >= lastAttackTime + baseCooldown;
      }

      long adjustedCooldown = this.getAdjustedCooldown(baseCooldown);
      return currentTime >= lastAttackTime + adjustedCooldown;
   }
}
