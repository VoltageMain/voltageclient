package dev.voltage.modules.impl.render.environment;

/**
 * Shared particle-wind contract; Wind FX registers its world-space flow.
 * Port of AtmosphericWind from Visual Client Community (Alatic, MIT).
 */
public final class AtmosphericWind {
   public record Flow(double x, double z) {
   }

   @FunctionalInterface
   public interface Source {
      Flow sample(double seconds);
   }

   private static Source source;

   public static void setSource(Source controller) {
      source = controller;
   }

   public static Flow sample(double seconds) {
      if (source != null) {
         return source.sample(seconds);
      }
      return fallback(seconds);
   }

   public static Flow fallback(double seconds) {
      double strength = (0.12 + 0.35 * (WindFX.running() ? 1.0 : 0.0)) * (1.0 + 0.2 * Math.sin(seconds * 0.31));
      double angle = 0.55 + Math.sin(seconds * 0.06) * 0.22;
      return new Flow(Math.cos(angle) * strength, Math.sin(angle) * strength);
   }

   private AtmosphericWind() {
   }
}
