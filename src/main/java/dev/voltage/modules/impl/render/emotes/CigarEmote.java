package dev.voltage.modules.impl.render.emotes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.AfterTerrainTypes;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Локальная эмуация «сигарета+зажигалка» на клавише H (переназначается ниже).
 * Атака, использование предметов и открытие меню останавливают её.
 * Инпут, стеки в руках, инвентарь и сеть не затрагиваются.
 * Порт SmokingModule / SmokingClient из Visual Client Community (Alatic, MIT).
 */
public final class CigarEmote extends Module {
   private static final Identifier PIPE = Identifier.fromNamespaceAndPath("voltage", "pipeline/particles");
   private static final Identifier SMOKE_TEX = Identifier.fromNamespaceAndPath("smoking_module", "textures/particle/cigarette_smoke.png");
   private static RenderType smokeType;
   private static final List<Puff> PUFFS = new ArrayList<>();
   private static final Random RANDOM = new Random();

   private static final SoundEvent OPEN = event("lighter_open");
   private static final SoundEvent STRIKE = event("lighter_strike");
   private static final SoundEvent CLOSE = event("lighter_close");
   private static final SoundEvent IGNITE = event("ignite");
   private static final SoundEvent DRAW = event("draw");
   private static final SoundEvent EXHALE = event("exhale");
   private static final SoundEvent EXTINGUISH = event("extinguish");

   private static SoundEvent event(String path) {
      return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("smoking_module", path));
   }

   private static CigarEmote INSTANCE;
   private static net.minecraft.client.renderer.entity.state.AvatarRenderState localAvatar;
   private boolean active;
   private int ticks;
   private float previousRaise;
   private float raise;
   private float previousLight;
   private float light;
   private float previousBurn;
   private float burn;
   private Object world;

   private final ModeSetting key = this.setting(new ModeSetting("Клавиша", "Основное", "H", "H", "G", "R", "X", "V", "C"));
   private final BooleanSetting smoke = this.setting(new BooleanSetting("Дым", "Основное", true));
   private final BooleanSetting sounds = this.setting(new BooleanSetting("Звуки", "Основное", true));
   private final SliderSetting volume = this.setting(new SliderSetting("Громкость", "Основное", 1.0, 0.0, 1.0, 0.05));

   public CigarEmote() {
      super("Cigar Emote", "Локальная эмуация: сигарета и зажигалка на своей клавише. Атака, использование предметов и открытие меню останавливают её.", Category.VISUALS, "Игрок");
      INSTANCE = this;
      smokeType = RenderType.create(
         "cigar_smoke",
         RenderSetup.builder(dev.voltage.modules.impl.render.Particles.PARTICLE_PIPELINE)
            .withTexture("Sampler0", SMOKE_TEX)
            .sortOnUpload()
            .createRenderSetup()
      );
   }

   private static CigarEmote instance() {
      return INSTANCE;
   }

   public static boolean isActive() {
      CigarEmote self = instance();
      return self != null && self.active && self.isEnabled();
   }

   public static boolean lit(float delta) {
      CigarEmote self = instance();
      return self != null && isActive() && self.lightAt(delta) > 0.6F;
   }

   public static float raise(float delta) {
      CigarEmote self = instance();
      return self == null ? 0.0F : self.raiseAt(delta);
   }

   public static float lightValue(float delta) {
      CigarEmote self = instance();
      return self == null ? 0.0F : self.lightAt(delta);
   }

   /** Состояние локального аватара в этом кадре (из AvatarRendererMixin). */
   public static void captureLocalAvatar(net.minecraft.client.renderer.entity.state.AvatarRenderState state) {
      localAvatar = state;
   }

   public static boolean isLocalAvatar(Object state) {
      return state == localAvatar && isActive();
   }

   /** Третье лицо: сигарета в основной руке и зажигалка в второй, как в оригинальном SmokingFeatureRenderer. */
   public static void renderThirdPersonProps(net.minecraft.client.renderer.entity.state.AvatarRenderState state, PoseStack matrices, SubmitNodeCollector collector, int light) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || state.isInvisible) {
         return;
      }

      drawProp(state, matrices, collector, light, state.mainArm, true);
      if (lightValue(1.0F) > 0.05F) {
         drawProp(state, matrices, collector, light, state.mainArm.getOpposite(), false);
      }
   }

   private static void drawProp(
      net.minecraft.client.renderer.entity.state.AvatarRenderState state,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light,
      net.minecraft.world.entity.HumanoidArm arm,
      boolean cigarette
   ) {
      Minecraft mc = Minecraft.getInstance();
      net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?> renderer = (net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?>)mc.getEntityRenderDispatcher().getRenderer(state);
      net.minecraft.client.model.HumanoidModel<?> model = (net.minecraft.client.model.HumanoidModel<?>)renderer.getModel();
      matrices.pushPose();
      model.translateToHand(state, arm, matrices);
      matrices.mulPose(Axis.XP.rotationDegrees(-90.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(180.0F));
      matrices.translate((arm == net.minecraft.world.entity.HumanoidArm.LEFT ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
      if (cigarette) {
         matrices.scale(0.75F, 0.75F, 0.75F);
      }

      mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
         (net.minecraft.world.entity.LivingEntity)mc.player,
         cigarette ? EmoteProps.CIGARETTE : EmoteProps.LIGHTER,
         cigarette
            ? net.minecraft.world.item.ItemDisplayContext.NONE
            : arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
         matrices,
         collector,
         light
      );
      matrices.popPose();
   }

   private float raiseAt(float delta) {
      return this.previousRaise + (this.raise - this.previousRaise) * delta;
   }

   private float lightAt(float delta) {
      return this.previousLight + (this.light - this.previousLight) * delta;
   }

   private float burnAt(float delta) {
      return this.previousBurn + (this.burn - this.previousBurn) * delta;
   }

   @Override
   protected void onDisable() {
      this.stop(false);
      synchronized (PUFFS) {
         PUFFS.clear();
      }
   }

   @Override
   public void onKeyPress(int keyIndex) {
      if (!this.isEnabled() || !this.key.get().equals(KeyName.of(keyIndex))) {
         return;
      }

      if (this.active) {
         this.stop(true);
      } else {
         this.start();
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      synchronized (PUFFS) {
         PUFFS.removeIf(puff -> System.currentTimeMillis() - puff.spawnTime >= puff.lifeMs);
      }

      if (mc.level != this.world) {
         this.stop(false);
         this.world = mc.level;
      }

      if (!this.isEnabled()) {
         if (this.active) {
            this.stop(false);
         }

         return;
      }

      if (!this.active) {
         return;
      }

      LocalPlayer player = mc.player;
      if (mc.player == null
         || mc.level == null
         || !player.isAlive()
         || player.isSpectator()
         || player.isInWater()
         || mc.gui.screen() != null
         || mc.options.keyAttack.isDown()
         || mc.options.keyUse.isDown()
         || player.isUsingItem()) {
         this.stop(false);
         return;
      }

      if (mc.isPaused()) {
         return;
      }

      this.previousBurn = this.burn;
      this.previousRaise = this.raise;
      this.previousLight = this.light;
      int t = this.ticks++;
      if (t == 8) {
         this.play(STRIKE, 0.7F);
      }

      if (t == SmokingTimeline.IGNITION) {
         this.play(IGNITE, 0.5F);
         this.play(DRAW, 0.38F);
      }

      if (t == SmokingTimeline.IGNITION + 5) {
         this.play(CLOSE, 0.55F);
      }

      float targetRaise;
      float targetLight;
      if (t < SmokingTimeline.IGNITION) {
         targetRaise = SmokingTimeline.smooth(t / 10.0F);
         targetLight = SmokingTimeline.smooth((t - 3) / 9.0F);
      } else {
         int phase = SmokingTimeline.phase(t, false);
         targetRaise = SmokingTimeline.drawPose(phase);
         targetLight = 1.0F - SmokingTimeline.smooth((t - SmokingTimeline.IGNITION) / 10.0F);
         if (phase == 0 && t > SmokingTimeline.IGNITION) {
            this.play(DRAW, 0.38F);
         }

         int breath = phase - SmokingTimeline.DRAW - SmokingTimeline.EXHALE_DELAY;
         if (breath == 0) {
            this.play(EXHALE, 0.5F);
         }

         if (breath >= 0 && breath < SmokingTimeline.EXHALE_LENGTH && t % 2 == 0) {
            this.exhale(mc, breath);
         }

         if (t % 8 == 0) {
            this.idleSmoke(mc);
         }
      }

      this.raise += (targetRaise - this.raise) * 0.48F;
      this.light += (targetLight - this.light) * 0.4F;
      this.burn = Math.min(1.0F, this.ticks / (float)SmokingTimeline.LIFETIME);
      EmoteProps.update(this.lightAt(1.0F) > 0.6F, this.burn, this.lightAt(1.0F) > 0.6F);
      if (this.ticks >= SmokingTimeline.LIFETIME) {
         this.stop(true);
      }
   }

   private void start() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui.screen() != null
         || mc.isPaused()
         || mc.player == null
         || mc.level == null
         || !mc.player.isAlive()
         || mc.player.isSpectator()
         || mc.player.isInWater()
         || mc.player.isUsingItem()) {
         return;
      }

      this.stop(false);
      this.active = true;
      this.ticks = 0;
      this.raise = this.previousRaise = this.light = this.previousLight = this.burn = this.previousBurn = 0.0F;
      this.world = mc.level;
      EmoteProps.update(false, 0.0F, false);
      this.play(OPEN, 0.65F);
   }

   private void stop(boolean audible) {
      boolean wasActive = this.active;
      boolean wasLit = this.light > 0.6F;
      this.active = false;
      this.ticks = 0;
      this.raise = this.previousRaise = this.light = this.previousLight = this.burn = this.previousBurn = 0.0F;
      Minecraft mc = Minecraft.getInstance();
      if (audible && wasActive && mc.player != null && mc.level != null) {
         this.play(wasLit ? EXTINGUISH : CLOSE, 0.45F);
      }
   }

   private void play(SoundEvent event, float volumeScale) {
      if (!this.sounds.get() || this.volume.get() <= 0.0) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      float vol = volumeScale * this.volume.get().floatValue();
      mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(event, 0.95F + RANDOM.nextFloat() * 0.08F, vol));
   }

   private void puff(Vec3 position, Vec3 velocity) {
      if (!this.smoke.get()) {
         return;
      }

      synchronized (PUFFS) {
         if (PUFFS.size() >= 120) {
            PUFFS.removeFirst();
         }

         PUFFS.add(new Puff(position, velocity, System.currentTimeMillis(), 1900 + RANDOM.nextInt(900)));
      }
   }

   private void idleSmoke(Minecraft mc) {
      LocalPlayer player = mc.player;
      Vec3 look = player.getLookAngle();
      Vec3 right = new Vec3(-look.z, 0.0, look.x).normalize();
      int side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
      Vec3 pos = player.getEyePosition()
         .add(look.scale(0.55))
         .add(right.scale((0.22 - 0.2 * this.raiseAt(1.0F)) * side))
         .add(0.0, -0.5 + 0.35 * this.raiseAt(1.0F), 0.0);
      this.puff(pos, new Vec3(0.0, 0.008, 0.0));
   }

   private void exhale(Minecraft mc, int breath) {
      LocalPlayer player = mc.player;
      Vec3 direction = player.getLookAngle();
      Vec3 pos = player.getEyePosition().add(direction.scale(0.6)).add(0.0, -0.12, 0.0);
      double speed = 0.05 * (1.0 - breath / (double)SmokingTimeline.EXHALE_LENGTH) + 0.025;
      for (int i = 0; i < 3; i++) {
         this.puff(
            pos,
            direction.scale(speed).add((RANDOM.nextDouble() - 0.5) * 0.012, 0.01, (RANDOM.nextDouble() - 0.5) * 0.012)
         );
      }
   }

   @Override
   public void onWorldRender(PoseStack poseStack, SubmitNodeCollector collector) {
      synchronized (PUFFS) {
         if (PUFFS.isEmpty()) {
            return;
         }
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }

      Vec3 camera = mc.gameRenderer.mainCamera().position();
      float yaw = mc.gameRenderer.mainCamera().yRot();
      float pitch = mc.gameRenderer.mainCamera().xRot();
      synchronized (PUFFS) {
         Iterator<Puff> iterator = PUFFS.iterator();

         while (iterator.hasNext()) {
            Puff puff = iterator.next();
            float age = Math.min((float)(System.currentTimeMillis() - puff.spawnTime) / puff.lifeMs, 1.0F);
            if (age >= 1.0F) {
               iterator.remove();
            } else {
               float x = (float)puff.position.x;
               float y = (float)(puff.position.y + age * 0.6);
               float z = (float)puff.position.z;
               if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z)) {
                  Vec3 rel = new Vec3(x - camera.x, y - camera.y, z - camera.z);
                  if (!(rel.lengthSqr() > 4096.0)) {
                     float alpha = 0.5F * Math.min(1.0F, age / 0.13F) * (1.0F - age) * (1.0F - age);
                     float size = 0.035F + age * 0.13F;
                     if (alpha > 0.01F) {
                        poseStack.pushPose();
                        poseStack.translate(rel.x, rel.y, rel.z);
                        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(puff.rotation));
                        int color = ColorUtil.rgba(
                           Math.round(0.88F * 255.0F),
                           Math.round(0.89F * 255.0F),
                           Math.round(0.91F * 255.0F),
                           Math.round(alpha * 255.0F)
                        );
                        collector.submitCustomGeometry(poseStack, smokeType, (pose, consumer) -> emitQuad(pose.pose(), consumer, size * 0.5F, color));
                        poseStack.popPose();
                     }
                  }
               }
            }
         }
      }
   }

   private static void emitQuad(Matrix4f matrix, com.mojang.blaze3d.vertex.VertexConsumer consumer, float half, int color) {
      int a = color >>> 24 & 0xFF;
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
      vertex(matrix, consumer, -half, half, 0.0F, 0.0F, r, g, b, a);
      vertex(matrix, consumer, half, half, 1.0F, 0.0F, r, g, b, a);
      vertex(matrix, consumer, half, -half, 1.0F, 1.0F, r, g, b, a);
      vertex(matrix, consumer, -half, -half, 0.0F, 1.0F, r, g, b, a);
   }

   private static void vertex(Matrix4f matrix, com.mojang.blaze3d.vertex.VertexConsumer consumer, float x, float y, float u, float v, int r, int g, int b, int a) {
      consumer.addVertex(matrix, x, y, 0.0F)
         .setColor(r, g, b, a)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 0.0F, 1.0F);
   }

   private static final class Puff {
      private final Vec3 position;
      private final Vec3 velocity;
      private final long spawnTime;
      private final int lifeMs;
      private final float rotation;

      private Puff(Vec3 position, Vec3 velocity, long spawnTime, int lifeMs) {
         this.position = position;
         this.velocity = velocity;
         this.spawnTime = spawnTime;
         this.lifeMs = lifeMs;
         this.rotation = RANDOM.nextFloat() * (float)Math.PI * 2.0F;
      }
   }

   /** Карта клавиш (маленькая, только для настройки эмуации). */
   private static final class KeyName {
      private KeyName() {
      }

      static String of(int keyCode) {
         return org.lwjgl.glfw.GLFW.glfwGetKeyName(keyCode, 0) == null ? ""
            : org.lwjgl.glfw.GLFW.glfwGetKeyName(keyCode, 0).toUpperCase(java.util.Locale.ROOT);
      }
   }
}
