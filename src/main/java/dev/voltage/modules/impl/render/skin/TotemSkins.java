package dev.voltage.modules.impl.render.skin;

import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Кастомные тотемы: 28 дизайн-моделей, три анимированных и Custom Vanilla.
 * Ресурсы портированы 1-в-1 (Alatic, MIT). Инвентарь и сервер не меняются —
 * подменяется только рендер-стек на этапе resolve item model.
 */
public final class TotemSkins extends Module {
   public static TotemSkins INSTANCE;

   // 32 дизайна из community-пакета (подменяемые модели + Animated-фреймы).
   private static final String[] DESIGNS = new String[]{
      "Void Monarch", "Solar Seraph", "Inferno Blade", "Cyber Samurai",
      "Smug Cat", "Frog King", "Sus", "Stonks", "Rubber Duck", "Banana",
      "Screaming Toast", "Tiny UFO", "Pixel Heart", "Lucky Star", "Classic Gold",
      "Astral Sovereign", "Frost Wyrm", "Eclipse Relic", "Storm Sentinel",
      "Phoenix Ascendant", "Living Singularity", "Flame Revenant", "Rainbow Cat",
      "Disco Duck", "Spirit Lantern", "Pulse Heart", "Custom Vanilla",
      "Astral Oracle", "Ember Phoenix", "Tidal Guardian", "Moonlit Kitsune",
      "Moss Golem", "Royal Capybara", "Money"
   };

   private static final Set<String> ANIMATED = Set.of("astral_oracle", "ember_phoenix", "tidal_guardian");

   private final ModeSetting style = this.setting(new ModeSetting("Дизайн тотема", "Основное", "Void Monarch", DESIGNS));
   private final BooleanSetting animated = this.setting(new BooleanSetting("Анимированные модели", "Основное", true));
   private final SliderSetting modelSpeed = this.setting(new SliderSetting("Скорость анимации", "Основное", 1.0, 0.25, 4.0, 0.05).visibleWhen(this.animated::get));
   private final BooleanSetting customTint = this.setting(new BooleanSetting("Кастомный цвет", "Тонирование", false));
   private final ColorSetting color = this.setting(new ColorSetting("Основной цвет", "Тонирование", ColorUtil.rgb(255, 255, 255)));
   private final ColorSetting secondary = this.setting(new ColorSetting("Акцентный цвет", "Тонирование", ColorUtil.rgb(255, 255, 255)));
   private final ModeSetting eyeMode = this.setting(
      new ModeSetting("Цвет глаз", "Custom Vanilla", "Сплошной", "Сплошной", "Градиент", "Анимированный градиент", "Радуга")
         .visibleWhen(() -> "Custom Vanilla".equals(this.style.get()))
   );
   private final ColorSetting eyeColor = this.setting(
      new ColorSetting("Основной цвет глаз", "Custom Vanilla", ColorUtil.rgb(64, 224, 255))
         .visibleWhen(() -> "Custom Vanilla".equals(this.style.get()))
   );
   private final ColorSetting eyeSecondary = this.setting(
      new ColorSetting("Акцентный цвет глаз", "Custom Vanilla", ColorUtil.rgb(64, 224, 255))
         .visibleWhen(() -> "Custom Vanilla".equals(this.style.get()))
   );
   private final SliderSetting eyeSpeed = this.setting(
      new SliderSetting("Скорость анимации глаз", "Custom Vanilla", 1.0, 0.1, 3.0, 0.05)
         .visibleWhen(() -> "Custom Vanilla".equals(this.style.get()) && "Анимированный градиент".equals(this.eyeMode.get()))
   );

   public TotemSkins() {
      super("Totem Skins", "Кастомные модели тотемов в руках, инвентаре и при эффекте срабатывания.", Category.VISUALS, "Игрок");
      INSTANCE = this;
   }

   /** Вызывается из ItemModelResolverMixin до resolve модели. */
   public ItemStack appearance(ItemStack original) {
      if (!this.isEnabled() || original == null || !original.is(Items.TOTEM_OF_UNDYING)) {
         return original;
      }

      String styleName = this.style.get();
      // Larp с флагом «Денежный тотем» рендерит тотем деньгами (LarpOverrides → totemtexture: Money).
      if (dev.voltage.modules.impl.render.larp.Larp.INSTANCE != null && dev.voltage.modules.impl.render.larp.Larp.INSTANCE.moneyTotemEnabled()) {
         styleName = "Money";
      }

      ItemStack customStack = original.copy();
      customStack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("voltage", "totem/" + path(styleName)));

      java.util.List<Integer> colors;
      if ("Custom Vanilla".equals(styleName)) {
         Minecraft mc = Minecraft.getInstance();
         double time = mc.level == null ? 0.0 : mc.level.getGameTime() / 20.0;
         colors = VanillaTotemEyes.colors(this.eyeMode.get(), this.eyeColor.get(), this.eyeSecondary.get(), time * this.eyeSpeed.get());
      } else {
         int primary = this.customTint.get() ? this.color.get() : 0xFFFFFF;
         int accent = this.customTint.get() ? this.secondary.get() : 0xFFFFFF;
         colors = List.of(0xFFFFFF | primary, 0xFFFFFF | accent);
      }

      customStack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), colors));
      return customStack;
   }

   /** Путь к item definition внутри assets/voltage/items/ (порт TotemDesigns.path). */
   private String path(String styleName) {
      String id = styleName.toLowerCase(Locale.ROOT).replace(' ', '_');
      if (!ANIMATED.contains(id) || !this.animated.get()) {
         return id;
      }

      Minecraft mc = Minecraft.getInstance();
      double seconds = mc.level == null ? 0.0 : mc.level.getGameTime() / 20.0;
      int frame = Math.floorMod((long)Math.floor(seconds * 8.0 * this.modelSpeed.get()), 16);
      return id + "/" + frame;
   }
}
