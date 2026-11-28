package dev.voltage.modules.impl.render;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class CustomModels extends Module {
   public static CustomModels INSTANCE;
   private final ModeSetting model = this.setting(new ModeSetting("Модель", "Модель", "Bacon", "Bacon"));
   private final BooleanSetting onlySelf = this.setting(new BooleanSetting("Только своя модель", "Отображение", true));
   private final BooleanSetting animations = this.setting(new BooleanSetting("Кастомные анимации", "Анимации", true));
   private final SliderSetting scale = this.setting(new SliderSetting("Размер модели", "Отображение", 1.0, 0.75, 1.25, 0.01));

   public CustomModels() {
      super("CustomModels", "Roblox Bacon: полная модель, волосы, анимации и рука от первого лица.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   public boolean shouldReplace(AvatarRenderState state) {
      if (this.isEnabled() && this.model.is("Bacon") && state != null) {
         Minecraft minecraft = Minecraft.getInstance();
         return !this.onlySelf.get() || minecraft.player != null && state.id == minecraft.player.getId();
      } else {
         return false;
      }
   }

   public boolean animations() {
      return this.animations.get();
   }

   public float modelScale() {
      return this.scale.get().floatValue();
   }
}
