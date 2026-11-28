package dev.voltage.modules.impl.render.larp;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.render.environment.EnvFXEngine;
import dev.voltage.modules.impl.render.environment.EnvFXKind;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import dev.voltage.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Деньги: складные банкноты, сплошные крутящиеся монеты и выбросы кэша по тотемампопам.
 * Порт LarpDesigns / LarpEffects из Visual Client Community (Alatic, MIT).
 * Льва-тоんどъсяcape'/totem-переопределения других модулей не портированы — их модулей в этой сборке нет.
 */
public final class Larp extends Module {
   private static final int MAX_SPRITES = 144;

   private record Sprite(Vec3 position, double spin, boolean coin, double alpha) {
   }

   private static final List<Sprite> SPRITES = new ArrayList<>(MAX_SPRITES);
   public static Larp INSTANCE;

   private final ModeSetting style = this.setting(new ModeSetting("Эффект денег", "Основное", "Money Rain", "Money Rain", "Cash Cyclone", "Royal Orbit"));
   private final SliderSetting amount = this.setting(new SliderSetting("Количество", "Основное", 40.0, 8.0, 96.0, 1.0));
   private final BooleanSetting coins = this.setting(new BooleanSetting("Монеты", "Основное", true));
   private final BooleanSetting bursts = this.setting(new BooleanSetting("Выброс при тотеме", "Основное", true));
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Основное", 2.2, 0.8, 4.0, 0.1));
   private final SliderSetting size = this.setting(new SliderSetting("Размер", "Основное", 1.0, 0.4, 2.0, 0.05));
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Основное", 1.0, 0.25, 2.5, 0.05));
   private final BooleanSetting moneyTotem = this.setting(new BooleanSetting("Денежный тотем", "Основное", true));

   /** Модули, которые Larp глушит на время работы (порт MUTED из LarpOverrides). */
   private static final String[] MUTED = new String[]{"Particles", "Trails", "JumpCircles", "TotemPop", "HitColor", "HitPop", "FireFly"};
   private final Map<Module, Boolean> mutedState = new java.util.HashMap<>();

   private static RenderType notesType;
   private static RenderType coinsType;

   private static Object world;
   private static long burstTick = -100L;
   private static Vec3 burstOrigin = Vec3.ZERO;

   public Larp() {
      super("Larp", "Летающие складные банкноты, сплошные крутящиеся монеты и выбросы кэша по тотемампопам.", Category.VISUALS, "Декор");
      INSTANCE = this;
      notesType = EnvFXEngine.translucentType("larp_banknote", "pipeline/envfx", Identifier.fromNamespaceAndPath("voltage", "textures/larp/banknote.png"));
      coinsType = EnvFXEngine.translucentType("larp_coin", "pipeline/envfx", Identifier.fromNamespaceAndPath("voltage", "textures/larp/coin.png"));
      AfterTerrainTypes.register(notesType);
      AfterTerrainTypes.register(coinsType);
   }

   /** Денежный тотем активен, пока включён Larp с этим флагом (как в оригинале). */
   public boolean moneyTotemEnabled() {
      return this.isEnabled() && this.moneyTotem.get();
   }

   @Override
   protected void onEnable() {
      this.mutedState.clear();
      for (Module module : dev.voltage.core.ClientCore.INSTANCE.modules().modules()) {
         for (String name : MUTED) {
            if (module.name().equalsIgnoreCase(name) && module.isEnabled()) {
               this.mutedState.put(module, Boolean.TRUE);
               module.setEnabledSilent(false);
               break;
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      for (Map.Entry<Module, Boolean> entry : this.mutedState.entrySet()) {
         if (entry.getValue()) {
            entry.getKey().setEnabledSilent(true);
         }
      }

      this.mutedState.clear();
   }

   private static Minecraft mc() {
      return Minecraft.getInstance();
   }

   private static boolean ready() {
      Minecraft mc = mc();
      if (mc.level != world) {
         burstTick = -100L;
         world = mc.level;
      }
      return mc.level != null && mc.player != null && INSTANCE != null && INSTANCE.isEnabled();
   }

   /** Каскадный выброс кэша вокруг игрока при тотемампопе (event 35, как в TotemPop). */
   private static void burst() {
      if (!ready() || !INSTANCE.bursts.get()) {
         return;
      }

      Minecraft mc = mc();
      burstTick = mc.level.getGameTime();
      burstOrigin = mc.player.position().add(0.0, 1.0, 0.0);
   }

   public static Vec3 note(String style, int i, double time, double radius) {
      double seed = i * 2.39996323;
      double phase = fract(i * 0.618033 + time * 0.23);
      double r = radius * (0.35 + 0.65 * fract(i * 0.754877));
      double angle = seed;
      double x;
      double y;
      double z;
      switch (style) {
         case "Cash Cyclone" -> {
            angle += time * 1.4 + phase * 3.0;
            r *= 0.35 + phase * 0.65;
            y = 0.15 + phase * 3.1;
         }
         case "Royal Orbit" -> {
            angle += time * 0.55;
            r = radius * (0.55 + 0.18 * Math.sin(seed));
            y = 1.45 + 0.9 * Math.sin(seed * 0.5 + time * 0.7);
         }
         default -> {
            y = 0.1 + (1.0 - phase) * 3.4;
         }
      }

      x = Math.cos(angle) * r + 0.1 * Math.sin(time * 2.0 + seed);
      z = Math.sin(angle) * r + 0.1 * Math.cos(time + seed);
      return new Vec3(x, y, z);
   }

   private static double fract(double n) {
      return n - Math.floor(n);
   }

   private void queue(Vec3 p, double spin, boolean coin, double alpha) {
      if (alpha > 0.005 && SPRITES.size() < MAX_SPRITES) {
         SPRITES.add(new Sprite(p, spin, coin, alpha));
      }
   }

   @Override
   public void onReceivePacket(Packet<?> packet, CallbackInfo ci) {
      if (packet instanceof ClientboundEntityEventPacket event && event.getEventId() == 35) {
         Minecraft mc = mc();
         if (mc.level != null && event.getEntity(mc.level) != null && event.getEntity(mc.level) == mc.player) {
            burst();
         }
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      SPRITES.clear();
      if (!ready()) {
         burstTick = -100L;
         return;
      }

      Minecraft mc = mc();
      float partial = mc.levelRenderer == null ? 0.0F : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      double time = (mc.level.getGameTime() + partial) / 20.0 * this.speed.get();
      Vec3 center = mc.player.position();
      int count = Math.min(96, this.amount.get().intValue());

      for (int i = 0; i < count; i++) {
         Vec3 p = note(this.style.get(), i, time, this.radius.get());
         Vec3 worldPos = center.add(p.x, p.y, p.z);
         double seed = i * 2.39996323;
         double phase = fract(i * 0.618033 + time * 0.23);
         double alpha = Math.min(1.0, Math.min(phase, 1.0 - phase) * 12.0);
         queue(worldPos, time * 1.5 + seed, false, alpha);
      }

      if (this.coins.get()) {
         for (int i = 0; i < 12; i++) {
            double a = time * 0.8 + i * Math.PI / 6.0;
            queue(center.add(Math.cos(a) * this.radius.get() * 0.48, 1.0 + 0.3 * Math.sin(a * 2.0), Math.sin(a) * this.radius.get() * 0.48), time * 2.0 + i, true, 1.0);
         }
      }

      double age = (mc.level.getGameTime() + partial - burstTick) / 20.0;
      if (this.bursts.get() && age >= 0.0 && age < 1.6) {
         for (int i = 0; i < 24; i++) {
            double a = i * 2.39996;
            queue(burstOrigin.add(Math.cos(a) * age * 2.4, 2.7 * age - 2.3 * age * age, Math.sin(a) * age * 2.4), time * 3.0 + i, i % 3 == 0, Math.min(1.0, (1.6 - age) * 2.0));
         }
      }

      Minecraft client = mc();
      Vec3 eye = client.gameRenderer.mainCamera().position();
      SPRITES.sort(Comparator.comparingDouble((Sprite p) -> p.position().distanceToSqr(eye)).reversed());
      double size = this.size.get();

      collector.submitCustomGeometry(poseStack, notesType, (pose, consumer) -> {
         for (Sprite sprite : SPRITES) {
            if (!sprite.coin() && sprite.position().distanceToSqr(eye) >= 0.20) {
               drawNote(consumer, pose.pose(), sprite.position().subtract(eye), sprite.spin(), size, sprite.alpha());
            }
         }
      });
      collector.submitCustomGeometry(poseStack, coinsType, (pose, consumer) -> {
         for (Sprite sprite : SPRITES) {
            if (sprite.coin() && sprite.position().distanceToSqr(eye) >= 0.20) {
               drawCoin(consumer, pose.pose(), sprite.position().subtract(eye), sprite.spin(), size, sprite.alpha());
            }
         }
      });
   }

   private static void drawNote(VertexConsumer out, Matrix4f matrix, Vec3 p, double spin, double size, double alpha) {
      Quaternionf q = new Quaternionf()
         .rotateY((float)spin)
         .rotateX((float)(Math.sin(spin * 0.7) * 0.6))
         .rotateZ((float)(Math.cos(spin) * 0.28));
      int color = ColorUtil.withAlpha(0xFFFFFF, (int)(alpha * 255.0));
      for (int i = 0; i < 4; i++) {
         float x0 = i / 4.0F - 0.5F;
         float x1 = (i + 1) / 4.0F - 0.5F;
         float z0 = (float)(Math.sin(x0 * 4.0 + spin) * 0.045 * size);
         float z1 = (float)(Math.sin(x1 * 4.0 + spin) * 0.045 * size);
         point(out, matrix, p, q, x0 * 0.58 * size, 0.145 * size, z0, i / 4.0F, 0.0F, color);
         point(out, matrix, p, q, x0 * 0.58 * size, -0.145 * size, z0, i / 4.0F, 1.0F, color);
         point(out, matrix, p, q, x1 * 0.58 * size, -0.145 * size, z1, (i + 1) / 4.0F, 1.0F, color);
         point(out, matrix, p, q, x1 * 0.58 * size, 0.145 * size, z1, (i + 1) / 4.0F, 0.0F, color);
      }
   }

   private static void drawCoin(VertexConsumer out, Matrix4f matrix, Vec3 p, double spin, double size, double alpha) {
      Quaternionf q = new Quaternionf()
         .rotateY((float)spin)
         .rotateX((float)(Math.sin(spin * 0.7) * 0.6))
         .rotateZ((float)(Math.cos(spin) * 0.28));
      int color = ColorUtil.withAlpha(0xFFFFFF, (int)(alpha * 255.0));
      double r = 0.155 * size;
      double d = 0.025 * size;
      for (int side : new int[]{-1, 1}) {
         point(out, matrix, p, q, -r, r, side * d, 0.0F, 0.0F, color);
         point(out, matrix, p, q, -r, -r, side * d, 0.0F, 1.0F, color);
         point(out, matrix, p, q, r, -r, side * d, 1.0F, 1.0F, color);
         point(out, matrix, p, q, r, r, side * d, 1.0F, 0.0F, color);
      }

      for (int i = 0; i < 16; i++) {
         double a = i * Math.PI / 8.0;
         double b = (i + 1) * Math.PI / 8.0;
         double x = Math.cos(a) * r;
         double y = Math.sin(a) * r;
         double xx = Math.cos(b) * r;
         double yy = Math.sin(b) * r;
         point(out, matrix, p, q, x, y, -d, 0.25F, 0.25F, color);
         point(out, matrix, p, q, xx, yy, -d, 0.3F, 0.25F, color);
         point(out, matrix, p, q, xx, yy, d, 0.3F, 0.3F, color);
         point(out, matrix, p, q, x, y, d, 0.25F, 0.3F, color);
      }
   }

   private static void point(VertexConsumer out, Matrix4f matrix, Vec3 p, Quaternionf q, double x, double y, double z, float u, float v, int color) {
      Vector3f a = new Vector3f((float)x, (float)y, (float)z).rotate(q);
      int alpha = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      out.addVertex(matrix, (float)(p.x + a.x), (float)(p.y + a.y), (float)(p.z + a.z))
         .setColor(r, g, b, alpha)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
