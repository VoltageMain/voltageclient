package dev.voltage.render.spirits;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.voltage.gui.theme.Theme;
import dev.voltage.render.AfterTerrainTypes;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Порт FX-движка "Spirits" (духи, орбитирующие вокруг игрока) под Voltage:
 * рендер через SubmitNodeCollector + RenderType (как в Trails), Mojang-маппинги.
 */
public final class SpiritsFX {
   public static final class Config {
      public int count = 8;
      public String palette = "Тема";
      public int color1 = 0xFF7DF9FF;
      public int color2 = 0xFFB45CFF;
      public float size = 1.0F;
      public float speed = 1.0F;
      public float radius = 1.15F;
      public float trailLength = 0.55F;
      public float trailWidth = 1.0F;
      public float brightness = 1.0F;
      public float sparkDensity = 1.0F;
   }

   public final Config config = new Config();

   private static final float TWO_PI = (float)(Math.PI * 2.0);
   private static final int MAX_SPARKS = 900;
   private static final float SUBSTEP = 1.0F / 240.0F;
   private static final double MAX_SPIRIT_SPEED = 42.0;
   private static final double TELEPORT_DISTANCE = 12.0;
   private static final float RING_DURATION = 0.9F;
   private static final int MAX_RIBBON_POINTS = 170;

   private static final int COLOR_NOVA = 0xFFD45A;
   private static final int COLOR_LIFE = 0x7CFF9B;
   private static final int COLOR_WHITE = 0xFFFFFF;

   private static final int[] PALETTE_FLAME = new int[]{0xFFF4B8, 0xFFB43C, 0xFF5A1F, 0xD81E3A};
   private static final int[] PALETTE_PHANTOM = new int[]{0x7DF9FF, 0xA9B8FF, 0xF2F7FF, 0x7DF9FF};
   private static final int[] PALETTE_VOID = new int[]{0x9B5CFF, 0x4B1BD6, 0xFF4FD8, 0x9B5CFF};

   private static final Identifier BLOOM_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/bloom.png");
   private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/glow.png");
   private static final Identifier STAR_TEXTURE = Identifier.fromNamespaceAndPath("voltage", "textures/particles/star.png");
   private static final DepthStencilState WORLD_DEPTH = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.ENTITY_EMISSIVE_SNIPPET})
         .withLocation(Identifier.fromNamespaceAndPath("voltage", "pipeline/spirits"))
         .withShaderDefine("NO_OVERLAY")
         .withCull(false)
         .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
         .withDepthStencilState(WORLD_DEPTH)
         .withVertexBinding(0, DefaultVertexFormat.ENTITY)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .build()
   );
   private static final RenderType LAYER_GLOW = layer("spirits_glow", GLOW_TEXTURE);
   private static final RenderType LAYER_BLOOM = layer("spirits_bloom", BLOOM_TEXTURE);
   private static final RenderType LAYER_SPARKLE = layer("spirits_sparkle", STAR_TEXTURE);

   private static RenderType layer(String name, Identifier texture) {
      RenderType type = RenderType.create(
         name, RenderSetup.builder(PIPELINE).withTexture("Sampler0", texture).withTexture("Sampler2", texture).createRenderSetup()
      );
      AfterTerrainTypes.register(type);
      return type;
   }

   private enum Mood {
      NOVA,
      CHARGE,
      HUNT,
      STREAM,
      HALO,
      ORBIT
   }

   private final Random random = new Random();
   private final List<SpiritsFX.Spirit> spirits = new ArrayList<>();
   private final List<SpiritsFX.Spark> sparks = new ArrayList<>();

   private SpiritsFX.Mood mood = SpiritsFX.Mood.ORBIT;
   private float moodAge;
   private float time;
   private long lastFrameNanos;

   private boolean hasAnchor;
   private double px;
   private double py;
   private double pz;
   private double pvx;
   private double pvy;
   private double pvz;
   private float bodyHeight = 1.8F;
   private float yawRad;
   private boolean gliding;
   private float idleTime;

   private LivingEntity huntTarget;
   private float huntTimer;
   private float lastAttackAge = 99.0F;
   private int pendingDashes;
   private boolean hasHuntAnchor;
   private double hx;
   private double hy;
   private double hz;
   private double hvx;
   private double hvy;
   private double hvz;
   private float huntRadius = 1.0F;

   private float charge;
   private boolean charging;
   private boolean chargeFullAnnounced;

   private float novaTimer;
   private float novaGlow;

   private float linkAlpha;
   private float linkRange = 1.0F;

   private float ringAge = -1.0F;
   private float ringPower;
   private double ringX;
   private double ringY;
   private double ringZ;

   private final float[] ptX = new float[MAX_RIBBON_POINTS];
   private final float[] ptY = new float[MAX_RIBBON_POINTS];
   private final float[] ptZ = new float[MAX_RIBBON_POINTS];
   private final float[] ptT = new float[MAX_RIBBON_POINTS];
   private final float[] sideX = new float[MAX_RIBBON_POINTS];
   private final float[] sideY = new float[MAX_RIBBON_POINTS];
   private final float[] sideZ = new float[MAX_RIBBON_POINTS];
   private Matrix4f mat;
   private float rightX;
   private float rightY;
   private float rightZ;
   private float upX;
   private float upY;
   private float upZ;
   private double camX;
   private double camY;
   private double camZ;

   public void reset() {
      this.spirits.clear();
      this.sparks.clear();
      this.mood = SpiritsFX.Mood.ORBIT;
      this.moodAge = 0.0F;
      this.time = 0.0F;
      this.lastFrameNanos = 0L;
      this.hasAnchor = false;
      this.pvx = this.pvy = this.pvz = 0.0;
      this.idleTime = 0.0F;
      this.huntTarget = null;
      this.huntTimer = 0.0F;
      this.pendingDashes = 0;
      this.hasHuntAnchor = false;
      this.charge = 0.0F;
      this.charging = false;
      this.chargeFullAnnounced = false;
      this.novaTimer = 0.0F;
      this.novaGlow = 0.0F;
      this.linkAlpha = 0.0F;
      this.ringAge = -1.0F;
   }

   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || this.huntTarget == null) {
         return;
      }

      boolean dead = this.huntTarget.isDeadOrDying() || this.huntTarget.getHealth() <= 0.0F;
      boolean vanishedAfterHit = this.huntTarget.isRemoved() && this.lastAttackAge < 1.0F;
      if (dead || vanishedAfterHit) {
         this.onHuntKill();
         this.huntTarget = null;
      } else if (this.huntTarget.isRemoved() || this.huntTarget.distanceToSqr(player) > 24.0 * 24.0) {
         this.huntTarget = null;
      }
   }

   public void onAttack(Entity entity) {
      if (!(entity instanceof LivingEntity living) || entity == Minecraft.getInstance().player) {
         return;
      }

      if (this.huntTarget != living) {
         this.hasHuntAnchor = false;
      }

      this.huntTarget = living;
      this.huntTimer = 4.0F;
      this.lastAttackAge = 0.0F;
      this.pendingDashes = Mth.clamp(this.spirits.size() / 3, 1, 4);
   }

   public void onTotemPop(Entity player) {
      Minecraft mc = Minecraft.getInstance();
      if (player != mc.player || this.spirits.isEmpty()) {
         return;
      }

      this.novaTimer = 0.85F;
      this.novaGlow = 1.0F;
      this.charging = false;
      this.charge = 0.0F;

      for (SpiritsFX.Spirit s : this.spirits) {
         double[] dir = this.randomDirection(0.45);
         double speed = 10.0 + this.random.nextDouble() * 7.0;
         s.vx = dir[0] * speed;
         s.vy = dir[1] * speed;
         s.vz = dir[2] * speed;
         s.stun = 0.55F + this.random.nextFloat() * 0.25F;
         s.recover = 0.0F;
         s.dashTime = 0.0F;
         s.flash = 1.0F;
      }

      this.burst(this.px, this.py + this.bodyHeight * 0.55, this.pz, 150, 9.0F, COLOR_NOVA, COLOR_LIFE, 0.35F, true, 2.4F);
      this.spawnRing(this.px, this.py + 0.03, this.pz, 1.35F);
   }

   public void onRender(PoseStack matrices, SubmitNodeCollector collector, float tickDelta) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.reset();
         return;
      }

      this.frame(tickDelta);
      this.draw(matrices, collector);
   }

   private void onHuntKill() {
      if (!this.hasHuntAnchor) {
         return;
      }

      int n = Math.max(1, this.spirits.size());

      for (SpiritsFX.Spirit s : this.spirits) {
         s.flash = 1.0F;
         s.dashTime = 0.0F;
      }

      for (int i = 0; i < 80; i++) {
         double a = this.random.nextDouble() * TWO_PI;
         double r = this.random.nextDouble() * 1.4;
         SpiritsFX.Spark p = this.spark(this.hx + Math.cos(a) * 0.2, this.hy - 0.3, this.hz + Math.sin(a) * 0.2);
         if (p == null) {
            break;
         }

         p.vx = Math.cos(a) * r;
         p.vz = Math.sin(a) * r;
         p.vy = 3.5 + this.random.nextDouble() * 5.0;
         p.life = 1.1F + this.random.nextFloat() * 0.8F;
         p.size = 0.05F + this.random.nextFloat() * 0.07F;
         p.gravity = 4.0F;
         p.drag = 1.1F;
         p.star = this.random.nextFloat() < 0.35F;
         p.color = lerpColor(this.spiritColor(this.random.nextInt(n), n), COLOR_WHITE, this.random.nextFloat() * 0.5F);
      }

      this.spawnRing(this.hx, this.hy - (this.huntTarget != null ? this.huntTarget.getBbHeight() * 0.55F : 0.9F) + 0.03, this.hz, 0.9F);
      this.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7F, 1.4F);
   }

   private void frame(float tickDelta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;

      long now = System.nanoTime();
      float dt = this.lastFrameNanos == 0L ? 0.0F : (float)(now - this.lastFrameNanos) / 1.0E9F;
      this.lastFrameNanos = now;
      dt = Mth.clamp(dt, 0.0F, 0.05F);
      if (mc.isPaused()) {
         dt = 0.0F;
      }

      Vec3 pos = player.getPosition(tickDelta);
      this.bodyHeight = player.getBbHeight();
      this.yawRad = (float)Math.toRadians(player.getYRot());
      this.gliding = player.isFallFlying();

      boolean teleported = !this.hasAnchor || sq(pos.x - this.px, pos.y - this.py, pos.z - this.pz) > TELEPORT_DISTANCE * TELEPORT_DISTANCE;
      if (teleported) {
         this.pvx = this.pvy = this.pvz = 0.0;
      } else if (dt > 0.0F) {
         float a = 1.0F - (float)Math.exp(-dt * 10.0F);
         this.pvx += ((pos.x - this.px) / dt - this.pvx) * a;
         this.pvy += ((pos.y - this.py) / dt - this.pvy) * a;
         this.pvz += ((pos.z - this.pz) / dt - this.pvz) * a;
      }

      this.px = pos.x;
      this.py = pos.y;
      this.pz = pos.z;
      this.hasAnchor = true;

      this.syncCount();
      if (teleported) {
         this.snapAll();
      }

      if (dt <= 0.0F) {
         return;
      }

      this.time += dt;
      this.updateHunt(tickDelta, dt);
      this.updateStates(player, dt);
      this.simulate(dt);
      this.updateSparks(dt);

      if (this.ringAge >= 0.0F) {
         this.ringAge += dt;
         if (this.ringAge > RING_DURATION) {
            this.ringAge = -1.0F;
         }
      }
   }

   private void syncCount() {
      int want = Mth.clamp(this.config.count, 1, 32);
      boolean fresh = this.spirits.isEmpty();

      while (this.spirits.size() < want) {
         SpiritsFX.Spirit s = new SpiritsFX.Spirit(this.random);
         this.placeAtChest(s);
         s.spawnDelay = fresh ? 0.02F + this.spirits.size() * 0.075F : 0.01F;
         this.spirits.add(s);
      }

      while (this.spirits.size() > want) {
         SpiritsFX.Spirit s = this.spirits.remove(this.spirits.size() - 1);
         if (s.spawn > 0.2F) {
            this.burst(s.x, s.y, s.z, 10, 2.2F, this.spiritColor(this.spirits.size(), want + 1), COLOR_WHITE, 0.2F, true, 0.8F);
         }
      }
   }

   private void placeAtChest(SpiritsFX.Spirit s) {
      s.x = this.px + (this.random.nextDouble() - 0.5) * 0.1;
      s.y = this.py + this.bodyHeight * 0.6;
      s.z = this.pz + (this.random.nextDouble() - 0.5) * 0.1;
      s.vx = s.vy = s.vz = 0.0;
      s.trail.clear();
   }

   private void snapAll() {
      for (SpiritsFX.Spirit s : this.spirits) {
         this.placeAtChest(s);
         s.dashTime = 0.0F;
         s.stun = 0.0F;
      }

      this.sparks.clear();
   }

   private void updateHunt(float tickDelta, float dt) {
      this.lastAttackAge += dt;
      if (this.huntTimer > 0.0F) {
         this.huntTimer -= dt;
      }

      if (this.huntTarget == null || this.huntTimer <= 0.0F) {
         this.huntTarget = null;
         this.hasHuntAnchor = false;
         this.pendingDashes = 0;
         return;
      }

      Vec3 tp = this.huntTarget.getPosition(tickDelta);
      double cx = tp.x;
      double cy = tp.y + this.huntTarget.getBbHeight() * 0.55;
      double cz = tp.z;
      if (this.hasHuntAnchor) {
         float a = 1.0F - (float)Math.exp(-dt * 10.0F);
         this.hvx += ((cx - this.hx) / dt - this.hvx) * a;
         this.hvy += ((cy - this.hy) / dt - this.hvy) * a;
         this.hvz += ((cz - this.hz) / dt - this.hvz) * a;
      } else {
         this.hvx = this.hvy = this.hvz = 0.0;
      }

      this.hx = cx;
      this.hy = cy;
      this.hz = cz;
      this.hasHuntAnchor = true;
      this.huntRadius = this.huntTarget.getBbWidth() * 0.7F + 0.5F * this.config.radius;

      if (this.pendingDashes > 0) {
         this.launchDashes();
      }
   }

   private void launchDashes() {
      for (int k = 0; k < this.pendingDashes; k++) {
         SpiritsFX.Spirit best = null;
         double bestDist = Double.MAX_VALUE;

         for (SpiritsFX.Spirit s : this.spirits) {
            if (s.dashTime > 0.0F || s.spawn < 0.9F || s.stun > 0.0F) {
               continue;
            }

            double d = sq(s.x - this.hx, s.y - this.hy, s.z - this.hz);
            if (d < bestDist) {
               bestDist = d;
               best = s;
            }
         }

         if (best == null) {
            break;
         }

         double dx = this.hx - best.x;
         double dy = this.hy - best.y;
         double dz = this.hz - best.z;
         double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (len < 0.2) {
            double[] r = this.randomDirection(0.0);
            dx = r[0];
            dy = r[1];
            dz = r[2];
            len = 1.0;
         }

         dx /= len;
         dy /= len;
         dz /= len;
         double pierce = this.huntRadius * 0.9 + 0.6;
         best.dashX = this.hx + dx * pierce;
         best.dashY = this.hy + dy * pierce * 0.5;
         best.dashZ = this.hz + dz * pierce;
         best.dashTime = 0.32F;
         best.dashHit = false;
         best.vx += dx * 6.0;
         best.vy += dy * 6.0;
         best.vz += dz * 6.0;
      }

      this.pendingDashes = 0;
   }

   private void updateStates(LocalPlayer player, float dt) {
      double horizontal = Math.sqrt(this.pvx * this.pvx + this.pvz * this.pvz);
      boolean grounded = player.onGround();
      if (horizontal < 0.8 && grounded) {
         this.idleTime += dt;
      } else {
         this.idleTime = 0.0F;
      }

      this.updateCharge(player, horizontal, grounded, dt);
      if (this.novaTimer > 0.0F) {
         this.novaTimer -= dt;
      }

      this.novaGlow = Math.max(0.0F, this.novaGlow - dt * 0.55F);
      SpiritsFX.Mood next;
      if (this.novaTimer > 0.0F) {
         next = SpiritsFX.Mood.NOVA;
      } else if (this.charging) {
         next = SpiritsFX.Mood.CHARGE;
      } else if (this.huntTarget != null && this.hasHuntAnchor) {
         next = SpiritsFX.Mood.HUNT;
      } else if (player.isSprinting() && horizontal > 4.5 || this.gliding && horizontal > 3.0 || horizontal > 8.0) {
         next = SpiritsFX.Mood.STREAM;
      } else if (this.idleTime > 1.6F) {
         next = SpiritsFX.Mood.HALO;
      } else {
         next = SpiritsFX.Mood.ORBIT;
      }

      if (next != this.mood) {
         this.mood = next;
         this.moodAge = 0.0F;
      } else {
         this.moodAge += dt;
      }

      float linkTarget = switch (this.mood) {
         case HALO -> 1.0F;
         case CHARGE -> 0.75F;
         default -> 0.0F;
      };
      this.linkAlpha = approach(this.linkAlpha, linkTarget, dt * 2.5F);
   }

   private void updateCharge(LocalPlayer player, double horizontal, boolean grounded, float dt) {
      boolean want = player.isShiftKeyDown() && grounded && horizontal < 1.2 && this.novaTimer <= 0.0F;
      if (want) {
         this.charging = true;
         this.charge = Math.min(1.0F, this.charge + dt / 1.25F);
         if (this.charge >= 1.0F && !this.chargeFullAnnounced) {
            this.chargeFullAnnounced = true;

            for (SpiritsFX.Spirit s : this.spirits) {
               s.flash = Math.max(s.flash, 0.6F);
            }

            this.burst(this.px, this.py + this.bodyHeight * 0.45, this.pz, 24, 2.5F, this.spiritColor(0, this.spirits.size()), COLOR_WHITE, 0.6F, true, 0.8F);
            this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.6F);
         }

         if (this.random.nextFloat() < dt * 40.0F * this.charge * this.config.sparkDensity) {
            double a = this.random.nextDouble() * TWO_PI;
            double r = 0.6 + this.charge * 1.3;
            SpiritsFX.Spark p = this.spark(this.px + Math.cos(a) * r, this.py + 0.05, this.pz + Math.sin(a) * r);
            if (p != null) {
               p.vx = -Math.cos(a) * r * 2.2;
               p.vz = -Math.sin(a) * r * 2.2;
               p.vy = 0.6 + this.random.nextDouble() * 1.2;
               p.life = 0.45F;
               p.size = 0.04F + this.random.nextFloat() * 0.03F;
               p.gravity = 0.0F;
               p.drag = 0.4F;
               p.color = this.spiritColor(this.random.nextInt(Math.max(1, this.spirits.size())), this.spirits.size());
            }
         }
      } else {
         if (this.charging && this.charge > 0.3F) {
            this.release(this.charge);
         }

         this.charging = false;
         this.chargeFullAnnounced = false;
         this.charge = Math.max(0.0F, this.charge - dt * 4.0F);
      }
   }

   private void release(float power) {
      int n = this.spirits.size();

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit s = this.spirits.get(i);
         double a = TWO_PI * i / Math.max(1, n) + this.random.nextDouble() * 0.3;
         double speed = 7.0 + power * 11.0;
         s.vx = Math.cos(a) * speed;
         s.vz = Math.sin(a) * speed;
         s.vy = 2.0 + power * 3.0;
         s.stun = 0.25F + power * 0.2F;
         s.recover = 0.0F;
         s.flash = 1.0F;
         s.dashTime = 0.0F;
      }

      int count = (int)((30.0F + 70.0F * power) * this.config.sparkDensity);

      for (int i = 0; i < count; i++) {
         double a = this.random.nextDouble() * TWO_PI;
         double speed = (5.0 + this.random.nextDouble() * 6.0) * power;
         SpiritsFX.Spark p = this.spark(this.px + Math.cos(a) * 0.3, this.py + 0.1 + this.random.nextDouble() * 0.2, this.pz + Math.sin(a) * 0.3);
         if (p == null) {
            break;
         }

         p.vx = Math.cos(a) * speed;
         p.vz = Math.sin(a) * speed;
         p.vy = this.random.nextDouble() * 1.5;
         p.life = 0.6F + this.random.nextFloat() * 0.4F;
         p.size = 0.05F + this.random.nextFloat() * 0.05F;
         p.gravity = 2.0F;
         p.drag = 2.0F;
         p.star = this.random.nextFloat() < 0.25F;
         p.color = lerpColor(this.spiritColor(this.random.nextInt(Math.max(1, n)), n), COLOR_WHITE, this.random.nextFloat() * 0.4F);
      }

      this.spawnRing(this.px, this.py + 0.03, this.pz, 0.5F + power * 0.8F);
      this.playSound(SoundEvents.EVOKER_CAST_SPELL, 0.6F + power * 0.4F, 1.5F - power * 0.4F);
      this.charge = 0.0F;
   }

   private void simulate(float dt) {
      int n = this.spirits.size();
      if (n == 0) {
         return;
      }

      float baseK = 46.0F * (0.55F + 0.45F * this.config.speed);
      float ramp = 0.3F + 0.7F * smooth(Math.min(1.0F, this.moodAge / 0.6F));
      float separation = 0.28F * this.config.size * (1.0F - this.charge * 0.6F);
      float sepSq = separation * separation;

      for (int i = 0; i < n; i++) {
         this.formation(this.spirits.get(i), i, n);
      }

      this.linkRange = this.computeLinkRange(n);
      int steps = Math.max(1, Math.min(12, (int)Math.ceil(dt / SUBSTEP)));
      float h = dt / steps;

      for (int step = 0; step < steps; step++) {
         for (int i = 0; i < n; i++) {
            SpiritsFX.Spirit s = this.spirits.get(i);
            if (s.spawnDelay > 0.0F) {
               continue;
            }

            double ax;
            double ay;
            double az;
            if (s.dashTime > 0.0F) {
               float k = 380.0F;
               float c = 2.0F * (float)Math.sqrt(k) * 0.42F;
               ax = k * (s.dashX - s.x) - c * s.vx;
               ay = k * (s.dashY - s.y) - c * s.vy;
               az = k * (s.dashZ - s.z) - c * s.vz;
            } else if (s.stun > 0.0F) {
               ax = -1.2 * s.vx;
               ay = -1.2 * s.vy - 6.0;
               az = -1.2 * s.vz;
            } else {
               float k = baseK * s.kMul * ramp * (0.12F + 0.88F * s.recover);
               float c = 2.0F * (float)Math.sqrt(k) * 0.7F;
               ax = k * (s.tx - s.x) + c * (s.tvx - s.vx);
               ay = k * (s.ty - s.y) + c * (s.tvy - s.vy);
               az = k * (s.tz - s.z) + c * (s.tvz - s.vz);
            }

            for (int j = 0; j < n; j++) {
               if (j == i) {
                  continue;
               }

               SpiritsFX.Spirit o = this.spirits.get(j);
               if (o.spawnDelay > 0.0F) {
                  continue;
               }

               double dx = s.x - o.x;
               double dy = s.y - o.y;
               double dz = s.z - o.z;
               double d2 = dx * dx + dy * dy + dz * dz;
               if (d2 >= sepSq || d2 < 1.0E-8) {
                  continue;
               }

               double d = Math.sqrt(d2);
               double f = (separation - d) / separation * 14.0 / d;
               ax += dx * f;
               ay += dy * f;
               az += dz * f;
            }

            s.vx += ax * h;
            s.vy += ay * h;
            s.vz += az * h;
            double v = s.speed();
            if (v > MAX_SPIRIT_SPEED) {
               double scale = MAX_SPIRIT_SPEED / v;
               s.vx *= scale;
               s.vy *= scale;
               s.vz *= scale;
            }

            s.x += s.vx * h;
            s.y += s.vy * h;
            s.z += s.vz * h;

            if (s.dashTime > 0.0F && !s.dashHit && this.hasHuntAnchor) {
               double hitR = Math.max(0.45, this.huntRadius * 0.45);
               if (sq(s.x - this.hx, s.y - this.hy, s.z - this.hz) < hitR * hitR) {
                  s.dashHit = true;
                  s.flash = 1.0F;
                  this.dashImpact(s, i, n);
               }
            }
         }
      }

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit s = this.spirits.get(i);
         if (s.spawnDelay > 0.0F) {
            s.spawnDelay -= dt;
            this.placeAtChest(s);
            if (s.spawnDelay <= 0.0F) {
               double[] dir = this.randomDirection(0.5);
               s.vx = dir[0] * 4.0;
               s.vy = dir[1] * 4.0;
               s.vz = dir[2] * 4.0;
               s.flash = 1.0F;
               this.burst(s.x, s.y, s.z, 6, 1.8F, this.spiritColor(i, n), COLOR_WHITE, 0.3F, false, 0.6F);
            }

            continue;
         }

         s.spawn = Math.min(1.0F, s.spawn + dt * 2.2F);
         s.dashTime = Math.max(0.0F, s.dashTime - dt);
         if (s.stun > 0.0F) {
            s.stun -= dt;
         } else if (s.recover < 1.0F) {
            s.recover = Math.min(1.0F, s.recover + dt / 0.9F);
         }

         s.flash = Math.max(0.0F, s.flash - dt * 2.2F);
         s.flareRot += dt * (s.flareSpin + (float)s.speed() * 0.25F);
         s.trail.push(s.x, s.y, s.z, this.time);
         s.trail.trim(this.time, this.config.trailLength);
         this.emitEmbers(s, i, n, dt);
      }
   }

   private void formation(SpiritsFX.Spirit s, int i, int n) {
      float sp = this.config.speed;
      float radius = this.config.radius;
      float t = this.time;
      float base = TWO_PI * i / n;
      double cx = this.px;
      double cy = this.py + this.bodyHeight * 0.55;
      double cz = this.pz;

      s.tvx = this.pvx;
      s.tvy = this.pvy;
      s.tvz = this.pvz;
      s.kMul = 1.0F;

      switch (this.mood) {
         case HALO -> {
            float a = t * 0.85F * sp + base;
            float r = 0.34F + 0.025F * n;
            s.tx = this.px + Mth.cos(a) * r;
            s.ty = this.py + this.bodyHeight + 0.3F + Mth.sin(t * 2.4F + base * 2.0F) * 0.035F;
            s.tz = this.pz + Mth.sin(a) * r;
            s.kMul = 0.9F;
         }
         case STREAM -> {
            double dx;
            double dy;
            double dz;
            double horizontal = Math.sqrt(this.pvx * this.pvx + this.pvz * this.pvz);
            if (this.gliding) {
               double len = Math.sqrt(this.pvx * this.pvx + this.pvy * this.pvy + this.pvz * this.pvz);
               if (len < 0.1) {
                  dx = -Mth.sin(this.yawRad);
                  dy = 0.0;
                  dz = Mth.cos(this.yawRad);
               } else {
                  dx = this.pvx / len;
                  dy = this.pvy / len;
                  dz = this.pvz / len;
               }
            } else if (horizontal > 0.1) {
               dx = this.pvx / horizontal;
               dy = 0.0;
               dz = this.pvz / horizontal;
            } else {
               dx = -Mth.sin(this.yawRad);
               dy = 0.0;
               dz = Mth.cos(this.yawRad);
            }

            double rx = -dz;
            double ry = 0.0;
            double rz = dx;
            double rl = Math.sqrt(rx * rx + rz * rz);
            if (rl < 1.0E-4) {
               rx = 1.0;
               rz = 0.0;
               rl = 1.0;
            }

            rx /= rl;
            rz /= rl;
            double ux = dy * rz - dz * ry;
            double uy = dz * rx - dx * rz;
            double uz = dx * ry - dy * rx;
            int k = i + 1;
            double back = 0.45 + k * 0.3 * (0.65 + radius * 0.3);
            float ang = t * 7.5F * sp + i * 1.7F;
            float rad = 0.1F + 0.045F * k;
            float c = Mth.cos(ang) * rad;
            float si = Mth.sin(ang) * rad;
            s.tx = cx - dx * back + rx * c + ux * si;
            s.ty = cy - 0.05 - dy * back + ry * c + uy * si;
            s.tz = cz - dz * back + rz * c + uz * si;
            s.kMul = 1.6F;
         }
         case HUNT -> {
            float dir = (i & 1) == 0 ? 1.0F : -1.0F;
            float a = dir * t * 3.4F * sp * s.speedMul + base;
            orbit(s, this.hx, this.hy, this.hz, a, this.huntRadius * s.radiusMul, 0.35F + s.tilt * 1.2F, s.azimuth + t * 0.9F);
            s.tvx = this.hvx;
            s.tvy = this.hvy;
            s.tvz = this.hvz;
            s.kMul = 1.7F;
         }
         case CHARGE -> {
            float c = this.charge;
            float a = t * sp * (1.4F + c * 8.0F) + base;
            float r = radius * (1.0F - c * 0.7F) * (0.9F + 0.1F * Mth.sin(t * 5.0F + s.phase));
            s.tx = this.px + Mth.cos(a) * r;
            s.ty = this.py + 0.2F + c * this.bodyHeight * 0.42F + Mth.sin(a * 3.0F) * 0.04F * (1.0F - c);
            s.tz = this.pz + Mth.sin(a) * r;
            s.kMul = 2.2F;
         }
         case NOVA, ORBIT -> {
            float a = t * 1.35F * sp * s.speedMul + base;
            orbit(s, cx, cy, cz, a, radius * s.radiusMul, s.tilt, s.azimuth + t * 0.25F * sp);
            s.ty += Mth.sin(t * 1.6F + s.phase) * 0.12F;
            s.kMul = this.mood == SpiritsFX.Mood.NOVA ? 0.6F : 1.0F;
         }
      }

      float w = s.wander * (this.mood == SpiritsFX.Mood.HALO ? 0.4F : 1.0F);
      s.tx += Mth.sin(t * 1.9F + s.phase * 5.0F) * 0.05F * w;
      s.ty += Mth.sin(t * 2.3F + s.phase * 3.0F) * 0.04F * w;
      s.tz += Mth.cos(t * 1.7F + s.phase * 4.0F) * 0.05F * w;
   }

   private static void orbit(SpiritsFX.Spirit s, double cx, double cy, double cz, float angle, float r, float tilt, float azimuth) {
      double lx = Mth.cos(angle) * r;
      double lz = Mth.sin(angle) * r;
      double y1 = lz * Mth.sin(tilt);
      double z1 = lz * Mth.cos(tilt);
      float ca = Mth.cos(azimuth);
      float sa = Mth.sin(azimuth);
      s.tx = cx + lx * ca - z1 * sa;
      s.ty = cy + y1;
      s.tz = cz + lx * sa + z1 * ca;
   }

   private float computeLinkRange(int n) {
      return switch (this.mood) {
         case HALO -> 2.0F * (0.34F + 0.025F * n) * Mth.sin((float)Math.PI / n) * 1.45F + 0.05F;
         case CHARGE -> 2.0F * this.config.radius * (1.0F - this.charge * 0.7F) * Mth.sin((float)Math.PI / n) * 1.6F + 0.1F;
         default -> this.linkRange;
      };
   }

   private void dashImpact(SpiritsFX.Spirit s, int i, int n) {
      double v = Math.max(0.1, s.speed());
      int count = (int)(16.0F * this.config.sparkDensity);

      for (int k = 0; k < count; k++) {
         SpiritsFX.Spark p = this.spark(s.x, s.y, s.z);
         if (p == null) {
            break;
         }

         double[] r = this.randomDirection(0.0);
         p.vx = s.vx / v * 3.0 + r[0] * 3.0;
         p.vy = s.vy / v * 3.0 + r[1] * 3.0 + 1.0;
         p.vz = s.vz / v * 3.0 + r[2] * 3.0;
         p.life = 0.35F + this.random.nextFloat() * 0.35F;
         p.size = 0.04F + this.random.nextFloat() * 0.05F;
         p.gravity = 5.0F;
         p.drag = 2.5F;
         p.star = this.random.nextFloat() < 0.3F;
         p.color = lerpColor(this.spiritColor(i, n), COLOR_WHITE, this.random.nextFloat() * 0.6F);
      }
   }

   private void emitEmbers(SpiritsFX.Spirit s, int i, int n, float dt) {
      if (s.spawn < 0.5F) {
         return;
      }

      float rate = (1.5F + (float)s.speed() * 0.9F) * this.config.sparkDensity;
      s.sparkAccumulator += rate * dt;

      while (s.sparkAccumulator >= 1.0F) {
         s.sparkAccumulator -= 1.0F;
         SpiritsFX.Spark p = this.spark(
            s.x + (this.random.nextDouble() - 0.5) * 0.08,
            s.y + (this.random.nextDouble() - 0.5) * 0.08,
            s.z + (this.random.nextDouble() - 0.5) * 0.08
         );
         if (p == null) {
            return;
         }

         p.vx = -s.vx * 0.04 + (this.random.nextDouble() - 0.5) * 0.35;
         p.vy = -s.vy * 0.04 + (this.random.nextDouble() - 0.5) * 0.35 + 0.25;
         p.vz = -s.vz * 0.04 + (this.random.nextDouble() - 0.5) * 0.35;
         p.life = 0.45F + this.random.nextFloat() * 0.45F;
         p.size = (0.03F + this.random.nextFloat() * 0.03F) * this.config.size;
         p.gravity = -0.35F;
         p.drag = 2.2F;
         p.star = this.random.nextFloat() < 0.1F;
         p.color = lerpColor(this.spiritColor(i, n), COLOR_WHITE, this.random.nextFloat() * 0.35F);
      }
   }

   private void updateSparks(float dt) {
      Iterator<SpiritsFX.Spark> it = this.sparks.iterator();

      while (it.hasNext()) {
         SpiritsFX.Spark p = it.next();
         p.age += dt;
         if (p.age >= p.life) {
            it.remove();
         } else {
            double damp = Math.exp(-p.drag * dt);
            p.vx *= damp;
            p.vy = p.vy * damp - p.gravity * dt;
            p.vz *= damp;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            p.rot += p.spin * dt;
         }
      }
   }

   private void burst(double x, double y, double z, int count, float speed, int colorA, int colorB, float upBias, boolean stars, float life) {
      count = (int)(count * this.config.sparkDensity);

      for (int i = 0; i < count; i++) {
         SpiritsFX.Spark p = this.spark(x, y, z);
         if (p == null) {
            return;
         }

         double[] dir = this.randomDirection(upBias);
         double v = speed * (0.35 + this.random.nextDouble() * 0.65);
         p.vx = dir[0] * v;
         p.vy = dir[1] * v;
         p.vz = dir[2] * v;
         p.life = life * (0.6F + this.random.nextFloat() * 0.6F);
         p.size = 0.04F + this.random.nextFloat() * 0.06F;
         p.gravity = 2.5F;
         p.drag = 1.8F;
         p.star = stars && this.random.nextFloat() < 0.4F;
         p.color = lerpColor(colorA, colorB, this.random.nextFloat() * 0.6F);
      }
   }

   private SpiritsFX.Spark spark(double x, double y, double z) {
      if (this.sparks.size() >= MAX_SPARKS) {
         return null;
      } else {
         SpiritsFX.Spark p = new SpiritsFX.Spark();
         p.x = x;
         p.y = y;
         p.z = z;
         p.life = 0.5F;
         p.rot = this.random.nextFloat() * TWO_PI;
         p.spin = (this.random.nextFloat() - 0.5F) * 8.0F;
         this.sparks.add(p);
         return p;
      }
   }

   private void spawnRing(double x, double y, double z, float power) {
      this.ringX = x;
      this.ringY = y;
      this.ringZ = z;
      this.ringAge = 0.0F;
      this.ringPower = power;
   }

   private double[] randomDirection(double upBias) {
      double u = this.random.nextDouble() * TWO_PI;
      double v = this.random.nextDouble() * 2.0 - 1.0;
      double r = Math.sqrt(1.0 - v * v);
      double x = r * Math.cos(u);
      double y = v + upBias;
      double z = r * Math.sin(u);
      double len = Math.sqrt(x * x + y * y + z * z);
      return new double[]{x / len, y / len, z / len};
   }

   private void playSound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null) {
         mc.level.playSound(mc.player, this.px, this.py, this.pz, sound, SoundSource.PLAYERS, volume, pitch);
      }
   }

   private int spiritColor(int i, int n) {
      float pos = n <= 1 ? 0.0F : (float)i / n;
      int c = this.paletteColor(pos);
      if (this.novaGlow > 0.001F) {
         c = lerpColor(c, COLOR_NOVA, this.novaGlow * 0.8F);
      }

      return c;
   }

   private int tailColor(int i, int n) {
      float pos = (n <= 1 ? 0.0F : (float)i / n) + 0.35F;
      int c = this.paletteColor(pos);
      if (this.novaGlow > 0.001F) {
         c = lerpColor(c, COLOR_LIFE, this.novaGlow * 0.6F);
      }

      return c;
   }

   private int paletteColor(float pos) {
      String mode = this.config.palette == null ? "" : this.config.palette;
      return switch (mode) {
         case "Радуга" -> hsv(fract(pos + this.time * 0.12F), 0.62F, 1.0F);
         case "Пламя" -> gradient(PALETTE_FLAME, pingPong(pos + this.time * 0.2F + Mth.sin(this.time * 3.1F + pos * 9.0F) * 0.08F));
         case "Призрак" -> gradient(PALETTE_PHANTOM, fract(pos * 0.7F + this.time * 0.08F));
         case "Бездна" -> gradient(PALETTE_VOID, fract(pos + this.time * 0.1F));
         case "Тема" -> lerpColor(Theme.ACCENT, Theme.GRADIENT_END, pingPong(pos + this.time * 0.15F));
         default -> lerpColor(this.config.color1 & 0xFFFFFF, this.config.color2 & 0xFFFFFF, pingPong(pos + this.time * 0.15F));
      };
   }

   private static int lerpColor(int a, int b, float t) {
      t = Mth.clamp(t, 0.0F, 1.0F);
      int r = (int)(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
      int g = (int)(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
      int bl = (int)((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return (r << 16) | (g << 8) | bl;
   }

   private static int gradient(int[] stops, float t) {
      t = Mth.clamp(t, 0.0F, 1.0F) * (stops.length - 1);
      int i = Math.min((int)t, stops.length - 2);
      return lerpColor(stops[i], stops[i + 1], t - i);
   }

   private static int hsv(float h, float s, float v) {
      float c = v * s;
      float hp = h * 6.0F;
      float x = c * (1.0F - Math.abs(hp % 2.0F - 1.0F));
      float r;
      float g;
      float b;
      if (hp < 1.0F) {
         r = c;
         g = x;
         b = 0.0F;
      } else if (hp < 2.0F) {
         r = x;
         g = c;
         b = 0.0F;
      } else if (hp < 3.0F) {
         r = 0.0F;
         g = c;
         b = x;
      } else if (hp < 4.0F) {
         r = 0.0F;
         g = x;
         b = c;
      } else if (hp < 5.0F) {
         r = x;
         g = 0.0F;
         b = c;
      } else {
         r = c;
         g = 0.0F;
         b = x;
      }

      float m = v - c;
      return (int)((r + m) * 255.0F) << 16 | (int)((g + m) * 255.0F) << 8 | (int)((b + m) * 255.0F);
   }

   private void draw(PoseStack matrices, SubmitNodeCollector collector) {
      Minecraft mc = Minecraft.getInstance();
      Camera camera = mc.gameRenderer.mainCamera();
      Vec3 cam = camera.position();
      this.camX = cam.x;
      this.camY = cam.y;
      this.camZ = cam.z;
      this.mat = matrices.last().pose();

      Quaternionf q = camera.rotation();
      Vector3f rightVec = q.transform(new Vector3f(1.0F, 0.0F, 0.0F));
      Vector3f upVec = q.transform(new Vector3f(0.0F, 1.0F, 0.0F));
      this.rightX = rightVec.x();
      this.rightY = rightVec.y();
      this.rightZ = rightVec.z();
      this.upX = upVec.x();
      this.upY = upVec.y();
      this.upZ = upVec.z();

      float bright = this.config.brightness;

      collector.submitCustomGeometry(matrices, LAYER_GLOW, (pose, consumer) -> {
         this.mat = pose.pose();
         this.drawGroundGlow(consumer, bright);
         this.drawGroundRings(consumer, bright);
      });

      collector.submitCustomGeometry(matrices, LAYER_BLOOM, (pose, consumer) -> {
         this.mat = pose.pose();
         this.drawTrails(consumer, bright);
         this.drawLinks(consumer, bright);
         this.drawBodies(consumer, bright);
         this.drawSparks(consumer, bright, false);
      });

      collector.submitCustomGeometry(matrices, LAYER_SPARKLE, (pose, consumer) -> {
         this.mat = pose.pose();
         this.drawFlares(consumer, bright);
         this.drawSparks(consumer, bright, true);
      });
   }

   private void drawGroundGlow(VertexConsumer buf, float bright) {
      int n = Math.max(1, this.spirits.size());
      if (this.charge > 0.01F) {
         float x = (float)(this.px - this.camX);
         float y = (float)(this.py + 0.02 - this.camY);
         float z = (float)(this.pz - this.camZ);
         this.flat(buf, x, y, z, 0.8F + this.charge * 1.6F, 0.0F, this.spiritColor(0, n), this.charge * 0.45F * bright);
      }

      if (this.ringAge >= 0.0F) {
         float t = this.ringAge / RING_DURATION;
         float x = (float)(this.ringX - this.camX);
         float y = (float)(this.ringY - this.camY);
         float z = (float)(this.ringZ - this.camZ);
         float a = (1.0F - t) * (1.0F - t) * Math.min(1.0F, this.ringPower) * 0.55F * bright;
         this.flat(buf, x, y, z, (0.8F + easeOut(t) * 3.0F) * this.ringPower, 0.0F, this.spiritColor(0, n), a);
      }
   }

   private void drawGroundRings(VertexConsumer buf, float bright) {
      int n = Math.max(1, this.spirits.size());
      if (this.charge > 0.01F) {
         float x = (float)(this.px - this.camX);
         float y = (float)(this.py + 0.025 - this.camY);
         float z = (float)(this.pz - this.camZ);
         float spin = this.time * (0.6F + this.charge * 4.0F);
         float size = 0.6F + this.charge * 1.2F;
         int colA = this.spiritColor(0, n);
         int colB = this.tailColor(n / 2, n);
         this.flat(buf, x, y, z, size, spin, colA, this.charge * 0.85F * bright);
         this.flat(buf, x, y + 0.003F, z, size * 0.62F, -spin * 1.7F, colB, this.charge * 0.7F * bright);
         this.flat(
            buf,
            x,
            y + 0.006F,
            z,
            size * 1.25F * (0.97F + 0.03F * Mth.sin(this.time * 9.0F)),
            spin * 0.4F,
            lerpColor(colA, COLOR_WHITE, 0.5F),
            this.charge * this.charge * 0.35F * bright
         );
      }

      if (this.ringAge >= 0.0F) {
         float t = this.ringAge / RING_DURATION;
         float x = (float)(this.ringX - this.camX);
         float y = (float)(this.ringY + 0.01 - this.camY);
         float z = (float)(this.ringZ - this.camZ);
         float size = (0.5F + easeOut(t) * 4.2F) * this.ringPower;
         float a = (1.0F - t) * (1.0F - t) * Math.min(1.2F, this.ringPower) * 0.9F * bright;
         this.flat(buf, x, y, z, size, t * 2.0F, this.spiritColor(0, n), a);
         this.flat(buf, x, y + 0.004F, z, size * 0.7F, -t * 3.0F, COLOR_WHITE, a * 0.5F);
      }
   }

   private void drawTrails(VertexConsumer buf, float bright) {
      float maxAge = this.config.trailLength;
      if (maxAge <= 0.01F) {
         return;
      }

      float width = 0.11F * this.config.trailWidth * this.config.size;
      int n = this.spirits.size();

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit s = this.spirits.get(i);
         if (s.spawnDelay > 0.0F || s.spawn <= 0.01F) {
            continue;
         }

         int count = this.collectRibbon(s, maxAge);
         if (count < 2) {
            continue;
         }

         int head = this.spiritColor(i, n);
         int tail = this.tailColor(i, n);
         float w = width * s.sizeMul * s.spawn * (1.0F + s.flash * 0.6F) * (1.0F + this.charge * 0.3F);
         this.ribbon(buf, count, w, head, tail, 0.5F * bright);
         this.ribbon(buf, count, w * 0.32F, lerpColor(head, COLOR_WHITE, 0.65F), lerpColor(tail, COLOR_WHITE, 0.3F), 0.85F * bright);
      }
   }

   private int collectRibbon(SpiritsFX.Spirit s, float maxAge) {
      int count = 0;
      this.ptX[0] = (float)(s.x - this.camX);
      this.ptY[0] = (float)(s.y - this.camY);
      this.ptZ[0] = (float)(s.z - this.camZ);
      this.ptT[0] = 0.0F;
      count++;
      SpiritsFX.Trail trail = s.trail;

      for (int k = 0; k < trail.size() && count < MAX_RIBBON_POINTS; k++) {
         float x = (float)(trail.x(k) - this.camX);
         float y = (float)(trail.y(k) - this.camY);
         float z = (float)(trail.z(k) - this.camZ);
         float dx = x - this.ptX[count - 1];
         float dy = y - this.ptY[count - 1];
         float dz = z - this.ptZ[count - 1];
         if (dx * dx + dy * dy + dz * dz < 1.0E-4F) {
            continue;
         }

         float t = Mth.clamp(trail.age(k, this.time) / maxAge, 0.0F, 1.0F);
         this.ptX[count] = x;
         this.ptY[count] = y;
         this.ptZ[count] = z;
         this.ptT[count] = t;
         count++;
         if (t >= 1.0F) {
            break;
         }
      }

      return count;
   }

   private void ribbon(VertexConsumer buf, int count, float width, int headColor, int tailColor, float alpha) {
      float lastX = 0.0F;
      float lastY = 1.0F;
      float lastZ = 0.0F;

      for (int k = 0; k < count; k++) {
         int a = Math.max(0, k - 1);
         int b = Math.min(count - 1, k + 1);
         float tx = this.ptX[a] - this.ptX[b];
         float ty = this.ptY[a] - this.ptY[b];
         float tz = this.ptZ[a] - this.ptZ[b];
         float cx = ty * this.ptZ[k] - tz * this.ptY[k];
         float cy = tz * this.ptX[k] - tx * this.ptZ[k];
         float cz = tx * this.ptY[k] - ty * this.ptX[k];
         float len = (float)Math.sqrt(cx * cx + cy * cy + cz * cz);
         if (len > 1.0E-6F) {
            lastX = cx / len;
            lastY = cy / len;
            lastZ = cz / len;
         }

         float w = width * (float)Math.pow(1.0F - this.ptT[k], 0.7);
         this.sideX[k] = lastX * w;
         this.sideY[k] = lastY * w;
         this.sideZ[k] = lastZ * w;
      }

      for (int k = 0; k < count - 1; k++) {
         float t0 = this.ptT[k];
         float t1 = this.ptT[k + 1];
         int c0 = lerpColor(headColor, tailColor, t0);
         int c1 = lerpColor(headColor, tailColor, t1);
         float a0 = alpha * (float)Math.pow(1.0F - t0, 1.6) * nearFade(this.ptX[k], this.ptY[k], this.ptZ[k]);
         float a1 = alpha * (float)Math.pow(1.0F - t1, 1.6) * nearFade(this.ptX[k + 1], this.ptY[k + 1], this.ptZ[k + 1]);
         if (a0 <= 0.004F && a1 <= 0.004F) {
            continue;
         }

         this.vertex(buf, this.ptX[k] - this.sideX[k], this.ptY[k] - this.sideY[k], this.ptZ[k] - this.sideZ[k], 0.0F, 0.5F, c0, a0);
         this.vertex(buf, this.ptX[k] + this.sideX[k], this.ptY[k] + this.sideY[k], this.ptZ[k] + this.sideZ[k], 1.0F, 0.5F, c0, a0);
         this.vertex(buf, this.ptX[k + 1] + this.sideX[k + 1], this.ptY[k + 1] + this.sideY[k + 1], this.ptZ[k + 1] + this.sideZ[k + 1], 1.0F, 0.5F, c1, a1);
         this.vertex(buf, this.ptX[k + 1] - this.sideX[k + 1], this.ptY[k + 1] - this.sideY[k + 1], this.ptZ[k + 1] - this.sideZ[k + 1], 0.0F, 0.5F, c1, a1);
      }
   }

   private void drawLinks(VertexConsumer buf, float bright) {
      if (this.linkAlpha <= 0.01F || this.linkRange <= 0.01F) {
         return;
      }

      int n = this.spirits.size();

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit a = this.spirits.get(i);
         if (a.spawn < 0.5F) {
            continue;
         }

         for (int j = i + 1; j < n; j++) {
            SpiritsFX.Spirit b = this.spirits.get(j);
            if (b.spawn < 0.5F) {
               continue;
            }

            double dx = b.x - a.x;
            double dy = b.y - a.y;
            double dz = b.z - a.z;
            float d = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d > this.linkRange || d < 0.01F) {
               continue;
            }

            float strength = (float)Math.sqrt(1.0F - d / this.linkRange) * this.linkAlpha * Math.min(a.spawn, b.spawn);
            float alpha = strength * 0.45F * bright;
            int ca = this.spiritColor(i, n);
            int cb = this.spiritColor(j, n);
            float ax = (float)(a.x - this.camX);
            float ay = (float)(a.y - this.camY);
            float az = (float)(a.z - this.camZ);
            float bx = (float)(b.x - this.camX);
            float by = (float)(b.y - this.camY);
            float bz = (float)(b.z - this.camZ);
            this.line(buf, ax, ay, az, bx, by, bz, 0.022F, ca, cb, alpha);
            float f = fract(this.time * 0.7F + (i * 7 + j * 13) * 0.137F);
            float fx = ax + (bx - ax) * f;
            float fy = ay + (by - ay) * f;
            float fz = az + (bz - az) * f;
            float pulse = Mth.sin(f * (float)Math.PI);
            this.billboard(
               buf, fx, fy, fz, 0.09F, 0.0F, lerpColor(lerpColor(ca, cb, f), COLOR_WHITE, 0.5F), alpha * 1.6F * pulse
            );
         }
      }
   }

   private void line(VertexConsumer buf, float ax, float ay, float az, float bx, float by, float bz, float width, int ca, int cb, float alpha) {
      float tx = bx - ax;
      float ty = by - ay;
      float tz = bz - az;
      float mx = (ax + bx) * 0.5F;
      float my = (ay + by) * 0.5F;
      float mz = (az + bz) * 0.5F;
      float sx = ty * mz - tz * my;
      float sy = tz * mx - tx * mz;
      float sz = tx * my - ty * mx;
      float len = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (len < 1.0E-6F) {
         return;
      }

      sx = sx / len * width;
      sy = sy / len * width;
      sz = sz / len * width;
      float fa = alpha * nearFade(ax, ay, az);
      float fb = alpha * nearFade(bx, by, bz);
      this.vertex(buf, ax - sx, ay - sy, az - sz, 0.0F, 0.5F, ca, fa);
      this.vertex(buf, ax + sx, ay + sy, az + sz, 1.0F, 0.5F, ca, fa);
      this.vertex(buf, bx + sx, by + sy, bz + sz, 1.0F, 0.5F, cb, fb);
      this.vertex(buf, bx - sx, by - sy, bz - sz, 0.0F, 0.5F, cb, fb);
   }

   private void drawBodies(VertexConsumer buf, float bright) {
      int n = this.spirits.size();
      float chargeBoost = 1.0F + this.charge * 0.35F;

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit s = this.spirits.get(i);
         if (s.spawnDelay > 0.0F || s.spawn <= 0.01F) {
            continue;
         }

         float x = (float)(s.x - this.camX);
         float y = (float)(s.y - this.camY);
         float z = (float)(s.z - this.camZ);
         float fade = nearFade(x, y, z);
         if (fade <= 0.01F) {
            continue;
         }

         int col = this.spiritColor(i, n);
         float flicker = 0.88F + 0.12F * Mth.sin(this.time * 13.0F + s.phase * 7.0F) * Mth.sin(this.time * 7.3F + s.phase);
         float scale = this.config.size * s.sizeMul * popScale(s.spawn) * chargeBoost;
         float a = bright * fade * Math.min(1.0F, s.spawn * 1.5F) * (1.0F + this.charge * 0.4F);
         this.billboard(buf, x, y, z, 1.3F * scale, 0.0F, col, 0.11F * a);
         this.billboard(buf, x, y, z, 0.58F * scale * (1.0F + s.flash * 0.9F) * flicker, 0.0F, col, 0.5F * a);
         this.billboard(buf, x, y, z, 0.18F * scale * (1.0F + s.flash * 0.5F), 0.0F, lerpColor(col, COLOR_WHITE, 0.75F), Math.min(1.0F, 0.95F * a));
      }
   }

   private void drawFlares(VertexConsumer buf, float bright) {
      int n = this.spirits.size();

      for (int i = 0; i < n; i++) {
         SpiritsFX.Spirit s = this.spirits.get(i);
         if (s.spawnDelay > 0.0F || s.spawn <= 0.01F) {
            continue;
         }

         float x = (float)(s.x - this.camX);
         float y = (float)(s.y - this.camY);
         float z = (float)(s.z - this.camZ);
         float fade = nearFade(x, y, z);
         if (fade <= 0.01F) {
            continue;
         }

         int col = lerpColor(this.spiritColor(i, n), COLOR_WHITE, 0.5F);
         float scale = this.config.size * s.sizeMul * popScale(s.spawn) * (1.0F + this.charge * 0.5F);
         float twinkle = 0.6F + 0.4F * Mth.sin(this.time * 5.0F + s.phase * 3.0F);
         float a = bright * fade * s.spawn;
         this.billboard(buf, x, y, z, 0.5F * scale * (1.0F + s.flash * 1.3F), s.flareRot, col, 0.55F * a * twinkle + s.flash * 0.4F * a);
         this.billboard(buf, x, y, z, 0.3F * scale * (1.0F + s.flash), -s.flareRot * 1.6F + 0.785F, col, 0.35F * a);
      }
   }

   private void drawSparks(VertexConsumer buf, float bright, boolean stars) {
      for (SpiritsFX.Spark p : this.sparks) {
         if (p.star != stars) {
            continue;
         }

         float t = p.age / p.life;
         float a = (t < 0.1F ? t / 0.1F : (float)Math.pow(1.0F - t, 1.3)) * bright;
         if (a <= 0.01F) {
            continue;
         }

         float x = (float)(p.x - this.camX);
         float y = (float)(p.y - this.camY);
         float z = (float)(p.z - this.camZ);
         a *= nearFade(x, y, z);
         float size = p.size * (stars ? 3.2F : 2.0F) * (0.6F + 0.4F * (1.0F - t));
         this.billboard(buf, x, y, z, size, stars ? p.rot : 0.0F, p.color, a * (stars ? 0.9F : 0.8F));
      }
   }

   private void billboard(VertexConsumer buf, float x, float y, float z, float size, float roll, int color, float alpha) {
      if (alpha <= 0.004F || size <= 0.001F) {
         return;
      }

      float half = size * 0.5F;
      float rx;
      float ry;
      float rz;
      float ux;
      float uy;
      float uz;
      if (roll != 0.0F) {
         float c = Mth.cos(roll);
         float s = Mth.sin(roll);
         rx = (this.rightX * c + this.upX * s) * half;
         ry = (this.rightY * c + this.upY * s) * half;
         rz = (this.rightZ * c + this.upZ * s) * half;
         ux = (-this.rightX * s + this.upX * c) * half;
         uy = (-this.rightY * s + this.upY * c) * half;
         uz = (-this.rightZ * s + this.upZ * c) * half;
      } else {
         rx = this.rightX * half;
         ry = this.rightY * half;
         rz = this.rightZ * half;
         ux = this.upX * half;
         uy = this.upY * half;
         uz = this.upZ * half;
      }

      this.vertex(buf, x - rx - ux, y - ry - uy, z - rz - uz, 0.0F, 1.0F, color, alpha);
      this.vertex(buf, x - rx + ux, y - ry + uy, z - rz + uz, 0.0F, 0.0F, color, alpha);
      this.vertex(buf, x + rx + ux, y + ry + uy, z + rz + uz, 1.0F, 0.0F, color, alpha);
      this.vertex(buf, x + rx - ux, y + ry - uy, z + rz - uz, 1.0F, 1.0F, color, alpha);
   }

   private void flat(VertexConsumer buf, float x, float y, float z, float size, float rotation, int color, float alpha) {
      if (alpha <= 0.004F || size <= 0.001F) {
         return;
      }

      float c = Mth.cos(rotation) * size;
      float s = Mth.sin(rotation) * size;
      this.vertex(buf, x - c + s, y, z - s - c, 0.0F, 0.0F, color, alpha);
      this.vertex(buf, x - c - s, y, z - s + c, 0.0F, 1.0F, color, alpha);
      this.vertex(buf, x + c - s, y, z + s + c, 1.0F, 1.0F, color, alpha);
      this.vertex(buf, x + c + s, y, z + s - c, 1.0F, 0.0F, color, alpha);
   }

   private void vertex(VertexConsumer buf, float x, float y, float z, float u, float v, int color, float alpha) {
      int a = Mth.clamp((int)(alpha * 255.0F), 0, 255);
      buf.addVertex(this.mat, x, y, z)
         .setColor((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, a)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setUv2(240, 240)
         .setNormal(0.0F, 1.0F, 0.0F);
   }

   private static float nearFade(float x, float y, float z) {
      float d = (float)Math.sqrt(x * x + y * y + z * z);
      float t = Mth.clamp((d - 0.3F) / 0.8F, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float popScale(float spawn) {
      float t = Mth.clamp(spawn, 0.0F, 1.0F);
      float c = 1.70158F * 1.4F;
      return 1.0F + (c + 1.0F) * (float)Math.pow(t - 1.0F, 3.0) + c * (float)Math.pow(t - 1.0F, 2.0);
   }

   private static float smoothstep(float edge0, float edge1, float x) {
      float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float fract(float x) {
      return x - Mth.floor(x);
   }

   private static float pingPong(float x) {
      x = fract(x);
      return x < 0.5F ? x * 2.0F : 2.0F - x * 2.0F;
   }

   private static float approach(float value, float target, float step) {
      return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
   }

   private static float smooth(float x) {
      return x * x * (3.0F - 2.0F * x);
   }

   private static float easeOut(float t) {
      float r = 1.0F - t;
      return 1.0F - r * r * r;
   }

   private static double sq(double x, double y, double z) {
      return x * x + y * y + z * z;
   }

   private static final class Spirit {
      final float phase;
      final float tilt;
      final float azimuth;
      final float radiusMul;
      final float speedMul;
      final float flareSpin;
      final float wander;
      final float sizeMul;
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      double tx;
      double ty;
      double tz;
      double tvx;
      double tvy;
      double tvz;
      float kMul = 1.0F;
      float spawn;
      float spawnDelay;
      float flash;
      float dashTime;
      double dashX;
      double dashY;
      double dashZ;
      boolean dashHit;
      float stun;
      float recover = 1.0F;
      float flareRot;
      float sparkAccumulator;
      final SpiritsFX.Trail trail = new SpiritsFX.Trail();

      Spirit(Random random) {
         this.phase = random.nextFloat() * TWO_PI;
         this.tilt = 0.25F + random.nextFloat() * 0.55F;
         this.azimuth = random.nextFloat() * TWO_PI;
         this.radiusMul = 0.85F + random.nextFloat() * 0.3F;
         this.speedMul = 0.8F + random.nextFloat() * 0.45F;
         this.flareSpin = (random.nextBoolean() ? 1.0F : -1.0F) * (0.6F + random.nextFloat() * 1.4F);
         this.wander = 0.6F + random.nextFloat() * 0.8F;
         this.sizeMul = 0.85F + random.nextFloat() * 0.3F;
         this.flareRot = random.nextFloat() * TWO_PI;
      }

      double speed() {
         return Math.sqrt(this.vx * this.vx + this.vy * this.vy + this.vz * this.vz);
      }
   }

   private static final class Spark {
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      float age;
      float life;
      float size;
      float gravity;
      float drag;
      float rot;
      float spin;
      int color;
      boolean star;
   }

   private static final class Trail {
      private static final int CAPACITY = 160;
      private static final double MIN_SPACING_SQ = 0.025 * 0.025;
      private final double[] xs = new double[CAPACITY];
      private final double[] ys = new double[CAPACITY];
      private final double[] zs = new double[CAPACITY];
      private final float[] times = new float[CAPACITY];
      private int head = -1;
      private int size;

      void clear() {
         this.head = -1;
         this.size = 0;
      }

      void push(double x, double y, double z, float time) {
         if (this.size > 0) {
            double dx = x - this.xs[this.head];
            double dy = y - this.ys[this.head];
            double dz = z - this.zs[this.head];
            if (dx * dx + dy * dy + dz * dz < MIN_SPACING_SQ) {
               return;
            }
         }

         this.head = (this.head + 1) % CAPACITY;
         this.xs[this.head] = x;
         this.ys[this.head] = y;
         this.zs[this.head] = z;
         this.times[this.head] = time;
         if (this.size < CAPACITY) {
            this.size++;
         }
      }

      void trim(float now, float maxAge) {
         while (this.size > 0 && now - this.times[this.index(this.size - 1)] > maxAge) {
            this.size--;
         }
      }

      int size() {
         return this.size;
      }

      double x(int i) {
         return this.xs[this.index(i)];
      }

      double y(int i) {
         return this.ys[this.index(i)];
      }

      double z(int i) {
         return this.zs[this.index(i)];
      }

      float age(int i, float now) {
         return now - this.times[this.index(i)];
      }

      private int index(int i) {
         return Math.floorMod(this.head - i, CAPACITY);
      }
   }
}
