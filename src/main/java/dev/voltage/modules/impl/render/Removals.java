package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.MultiSetting;
import java.util.List;
import net.minecraft.client.particle.ExplodeParticle;
import net.minecraft.client.particle.HugeExplosionParticle;
import net.minecraft.client.particle.Particle;

public final class Removals extends Module {
   public static Removals INSTANCE;
   public final MultiSetting elements = this.setting(
      new MultiSetting(
         "Элементы",
         "Визуальные",
         List.of(
            "Огонь",
            "Плохие эффекты",
            "Оверлей в блоке",
            "Частицы",
            "Взрывы",
            "Погода",
            "Облака",
            "Блок-сущности",
            "Тени",
            "Анимацию тотема",
            "Солнце"
         )
      )
   );

   public Removals() {
      super("Removals", "Убирает выбранные элементы рендера.", Category.VISUALS, "Мир");
      INSTANCE = this;
   }

   public boolean isEnabled(String element) {
      return this.isEnabled() && this.elements.isSelected(element);
   }

   public boolean isTotemAnimationDisabled() {
      return this.isEnabled("Анимацию тотема");
   }

   /**
    * Убирает частицы взрывов: вспышку кристалла Энда, взрыв ТНТ, якоря
    * возрождения и прочие {@code EXPLOSION} / {@code EXPLOSION_EMITTER}
    * (порт Mio NoRender → Explosions).
    */
   public boolean shouldRemoveParticle(Particle particle) {
      if (!this.isEnabled("Взрывы") || particle == null) {
         return false;
      }

      return particle instanceof HugeExplosionParticle || particle instanceof ExplodeParticle;
   }
}
