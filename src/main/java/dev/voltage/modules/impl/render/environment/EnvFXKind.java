package dev.voltage.modules.impl.render.environment;

/**
 * Стабильные ID мотивационных мировых эффектов. Порт WorldEffectKind из
 * Visual Client Community (Alatic, MIT) — оставлены только запрошенные виды.
 */
public enum EnvFXKind {
   SHARDS("prismshards", "Prism Shards", "Гранистые кристаллы парят над ландшафтом.", "#A893FF", "#D9F6FF", false, 12, .32),
   RIFTS("riftsparks", "Rift Sparks", "Разветвлённые фиолетовые трещины мигают в воздухе над землёй.", "#B984FF", "#FFFFFF", true, 5, .85);

   public final String id;
   public final String label;
   public final String description;
   public final String primary;
   public final String secondary;
   public final boolean grounded;
   public final int count;
   public final double size;

   EnvFXKind(String id, String label, String description, String primary, String secondary, boolean grounded, int count, double size) {
      this.id = id;
      this.label = label;
      this.description = description;
      this.primary = primary;
      this.secondary = secondary;
      this.grounded = grounded;
      this.count = count;
      this.size = size;
   }

   public static double fade(double age, double life) {
      return smooth(age / 1.2) * smooth((life - age) / 1.8);
   }

   public static double smooth(double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }
}
