package dev.voltage.modules.impl.render;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.jump.JumpCircleRenderer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class JumpCircle extends Module {
   private static final int MAX_CIRCLES = 32;
   public static final String MODE_DISTORTION = "Искажение";
   public static final String MODE_FIRE = "Огонь";
   public static final String MODE_SHADER = "Шейдер";
   public static JumpCircle INSTANCE;
   private final ModeSetting mode = this.setting(new ModeSetting("Режим", "Основное", "Искажение", "Искажение", "Огонь", "Шейдер"));
   private final BooleanSetting targetSelf = this.setting(new BooleanSetting("Себя", "Цели", true));
   private final BooleanSetting targetFriends = this.setting(new BooleanSetting("Друзья", "Цели", true));
   private final BooleanSetting targetPlayers = this.setting(new BooleanSetting("Игроки", "Цели", false));
   private final SliderSetting radius = this.setting(new SliderSetting("Радиус", "Основное", 1.5, 0.5, 5.0, 0.1));
   private final SliderSetting shockwaveWidth = this.setting(
      new SliderSetting("Ширина искажения", "Основное", 1.0, 0.05, 1.5, 0.05).visibleWhen(this::isDistortionMode)
   );
   private final SliderSetting shockwaveStrength = this.setting(new SliderSetting("Сила", "Основное", 2.0, 0.1, 3.0, 0.1).visibleWhen(this::isDistortionMode));
   private final SliderSetting expandTime = this.setting(
      new SliderSetting("Расширение", "Основное", 800.0, 100.0, 1500.0, 25.0).visibleWhen(this::isDistortionMode)
   );
   private final SliderSetting fadeTime = this.setting(
      new SliderSetting("Затухание", "Основное", 1500.0, 200.0, 2500.0, 25.0).visibleWhen(this::isDistortionMode)
   );
   private final SliderSetting speed = this.setting(new SliderSetting("Скорость", "Основное", 1.2, 0.5, 5.0, 0.1).visibleWhen(() -> !this.isDistortionMode()));
   private final SliderSetting fadeSpeed = this.setting(
      new SliderSetting("Скорость исчезновения", "Основное", 1.5, 0.5, 5.0, 0.1).visibleWhen(() -> !this.isDistortionMode())
   );
   private final SliderSetting lifetime = this.setting(
      new SliderSetting("Длительность", "Основное", 1200.0, 200.0, 3000.0, 50.0).visibleWhen(() -> !this.isDistortionMode())
   );
   private final BooleanSetting theme = this.setting(new BooleanSetting("В цвет темы", "Цвет", true));
   private final ColorSetting color = this.setting(new ColorSetting("Цвет", "Цвет", ColorUtil.rgb(119, 101, 255)).visibleWhen(() -> !this.theme.get()));
   private final List<JumpCircle.ShockwaveCircle> shockwaveCircles = new CopyOnWriteArrayList<>();
   private final List<JumpCircle.CircleData> circles = new CopyOnWriteArrayList<>();
   private final Map<UUID, JumpCircle.PlayerTrack> playerTracks = new HashMap<>();
   private final JumpCircleRenderer renderer = new JumpCircleRenderer();

   public JumpCircle() {
      super("JumpCircles", "Шейдерные 3D кольца-линзы с эффектом преломления, ряби и свечения.", Category.VISUALS, "Эффекты");
      INSTANCE = this;
   }

   public static JumpCircle get() {
      if (INSTANCE != null) {
         return INSTANCE;
      }

      for (Module module : ClientCore.INSTANCE.modules().modules()) {
         if (module instanceof JumpCircle jc) {
            return jc;
         }
      }

      return null;
   }

   @Override
   protected void onEnable() {
      this.playerTracks.clear();
      this.shockwaveCircles.clear();
      this.circles.clear();
   }

   @Override
   protected void onDisable() {
      this.shockwaveCircles.clear();
      this.circles.clear();
      this.playerTracks.clear();
      this.renderer.cleanup();
   }

   public boolean isDistortionMode() {
      return this.mode.is("Искажение");
   }

   public boolean isFireMode() {
      return this.mode.is("Огонь");
   }

   public boolean isShaderMode() {
      return this.mode.is("Шейдер");
   }

   public static double findGroundY(BlockGetter level, double x, double y, double z) {
      if (level == null) {
         return y + 0.01;
      }

      BlockPos blockPos = BlockPos.containing(x, y, z);
      double relX = x - blockPos.getX();
      double relZ = z - blockPos.getZ();
      double bestY = Double.NEGATIVE_INFINITY;

      for (int checkY = blockPos.getY() + 1; checkY >= blockPos.getY() - 2; checkY--) {
         BlockPos checkPos = new BlockPos(blockPos.getX(), checkY, blockPos.getZ());
         BlockState blockState = level.getBlockState(checkPos);
         VoxelShape voxelShape = blockState.getShape(level, checkPos);

         for (AABB box : voxelShape.toAabbs()) {
            if (!(relX < box.minX) && !(relX > box.maxX) && !(relZ < box.minZ) && !(relZ > box.maxZ)) {
               double topY = checkPos.getY() + box.maxY;
               boolean isClose = Math.abs(topY - y) <= 0.01;
               boolean isSnow = blockState.is(Blocks.SNOW) && topY >= y - 0.01 && topY <= y + 0.13;
               if ((isClose || isSnow) && topY > bestY) {
                  bestY = topY;
               }
            }
         }
      }

      return (bestY == Double.NEGATIVE_INFINITY ? y : bestY) + 0.01;
   }

   private void spawnCircle(double x, double y, double z) {
      int colorRgba;
      if (this.theme.get()) {
         colorRgba = Theme.ACCENT;
      } else {
         colorRgba = this.color.get();
      }

      float r = (colorRgba >> 16 & 0xFF) / 255.0F;
      float g = (colorRgba >> 8 & 0xFF) / 255.0F;
      float b = (colorRgba & 0xFF) / 255.0F;
      float a = (colorRgba >>> 24 & 0xFF) / 255.0F;
      if (a <= 0.01F) {
         a = 1.0F;
      }

      if (this.isDistortionMode()) {
         this.shockwaveCircles
            .add(
               new JumpCircle.ShockwaveCircle(
                  x,
                  y,
                  z,
                  (float)this.radius.get().doubleValue(),
                  (float)this.shockwaveWidth.get().doubleValue(),
                  (long)this.expandTime.get().doubleValue(),
                  (long)this.fadeTime.get().doubleValue(),
                  (float)this.shockwaveStrength.get().doubleValue(),
                  r,
                  g,
                  b,
                  a
               )
            );

         while (this.shockwaveCircles.size() > 32) {
            this.shockwaveCircles.remove(0);
         }
      } else {
         long now = System.currentTimeMillis();
         this.circles.add(new JumpCircle.CircleData(new Vec3(x, y, z), now, this.getLifeTimeMs()));

         while (this.circles.size() > 32) {
            this.circles.remove(0);
         }
      }
   }

   @Override
   public void onClientTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         Set<UUID> activeUuids = new HashSet<>();
         if (this.targetSelf.get()) {
            this.trackAndCheckJump(player, activeUuids);
         }

         boolean checkFriends = this.targetFriends.get();
         boolean checkPlayers = this.targetPlayers.get();
         if (checkFriends || checkPlayers) {
            for (Player other : mc.level.players()) {
               if (other != player) {
                  String name = other.getName().getString();
                  boolean isFriend = ClientCore.INSTANCE.friendStorage().isFriend(name);
                  if ((!isFriend || checkFriends) && (isFriend || checkPlayers)) {
                     this.trackAndCheckJump(other, activeUuids);
                  }
               }
            }
         }

         this.playerTracks.keySet().retainAll(activeUuids);
         long now = System.currentTimeMillis();
         this.shockwaveCircles.removeIf(c -> now - c.createdAt > c.expandMs + c.fadeMs);
         this.circles.removeIf(c -> c.finished(now));
      } else {
         this.shockwaveCircles.clear();
         this.circles.clear();
         this.playerTracks.clear();
      }
   }

   private void trackAndCheckJump(Player player, Set<UUID> activeUuids) {
      UUID uuid = player.getUUID();
      activeUuids.add(uuid);
      boolean onGround = player.onGround();
      double d = player.getY();
      JumpCircle.PlayerTrack track = this.playerTracks.get(uuid);
      if (track == null) {
         this.playerTracks.put(uuid, new JumpCircle.PlayerTrack(onGround, player.getX(), d, player.getZ(), d));
      } else {
         if (onGround) {
            track.lastGroundX = player.getX();
            track.lastGroundY = d;
            track.lastGroundZ = player.getZ();
         }

         boolean jumped = d - track.lastY > 0.02 || player.getDeltaMovement().y > 0.0;
         if (track.wasOnGround && !onGround && jumped) {
            double groundY = findGroundY(Minecraft.getInstance().level, track.lastGroundX, track.lastGroundY, track.lastGroundZ);
            this.spawnCircle(track.lastGroundX, groundY, track.lastGroundZ);
         }

         track.wasOnGround = onGround;
         track.lastY = d;
      }
   }

   public void renderShader() {
      Minecraft mc = Minecraft.getInstance();
      if (this.isEnabled() && mc.player != null && mc.level != null) {
         long now = System.currentTimeMillis();
         if (this.isDistortionMode()) {
            this.shockwaveCircles.removeIf(c -> now - c.createdAt > c.expandMs + c.fadeMs);
            if (this.shockwaveCircles.isEmpty()) {
               return;
            }

            Vec3 camPos = mc.gameRenderer.mainCamera().position();
            List<JumpCircleRenderer.ShockwaveRenderData> list = new ArrayList<>();

            for (JumpCircle.ShockwaveCircle c : this.shockwaveCircles) {
               if (list.size() >= 12) {
                  break;
               }

               long elapsed = now - c.createdAt;
               long total = c.expandMs + c.fadeMs;
               if (total > 0L) {
                  float worldRadius;
                  float intensity;
                  if (elapsed < c.expandMs) {
                     float f4 = (float)elapsed / (float)c.expandMs;
                     float f3 = 1.0F - (1.0F - f4) * (1.0F - f4) * (1.0F - f4);
                     worldRadius = c.radius * f3;
                     intensity = f3;
                  } else {
                     float f4 = Math.clamp((float)(elapsed - c.expandMs) / (float)c.fadeMs, 0.0F, 1.0F);
                     worldRadius = c.radius * (1.0F + f4 * 0.18F);
                     float f3 = 1.0F - f4;
                     intensity = f3 * f3;
                  }

                  if (!(worldRadius <= 0.001F) && !(intensity <= 0.001F)) {
                     float f4 = Math.clamp((float)elapsed / (float)total, 0.0F, 1.0F);
                     float thickness = c.width * (1.0F - 0.5F * f4);
                     float alpha = c.a * intensity;
                     float str = c.strength * intensity;
                     list.add(
                        new JumpCircleRenderer.ShockwaveRenderData(
                           (float)(c.x - camPos.x), (float)(c.y - camPos.y), (float)(c.z - camPos.z), worldRadius, thickness, c.r, c.g, c.b, alpha, str
                        )
                     );
                  }
               }
            }

            if (!list.isEmpty()) {
               this.renderer.renderShockwaves(list);
            }
         } else {
            this.circles.removeIf(c -> c.finished(now));
            if (this.circles.isEmpty()) {
               return;
            }

            float shaderTime = (float)(now % 1000000L) / 1000.0F;
            int tintA;
            int tintB;
            if (this.theme.get()) {
               tintA = Theme.GRADIENT_START;
               tintB = Theme.GRADIENT_END;
            } else {
               tintA = this.color.get();
               tintB = this.color.get();
            }

            tintA = 0xFF000000 | tintA & 16777215;
            tintB = 0xFF000000 | tintB & 16777215;
            float maxRadius = (float)this.radius.get().doubleValue();
            boolean fire = this.isFireMode();

            for (JumpCircle.CircleData circle : this.circles) {
               float raw = circle.progress(now);
               this.renderer.renderMeshPass(circle.position, maxRadius * growCurve(raw), this.fadeCurve(raw), shaderTime, tintA, tintB, fire);
            }
         }
      }
   }

   private float getLifeTimeMs() {
      return (float)this.lifetime.get().doubleValue() / Math.max(0.25F, (float)this.speed.get().doubleValue());
   }

   private static float growCurve(float raw) {
      return 0.3F + 0.7F * easeOutCubic(raw);
   }

   private float fadeCurve(float raw) {
      float appear = Math.clamp(raw / 0.1F, 0.0F, 1.0F);
      float fadeRate = Math.max(0.1F, (float)this.fadeSpeed.get().doubleValue());
      float fadeProgress = Math.clamp((raw - 0.1F) * fadeRate / 0.9F, 0.0F, 1.0F);
      float out = 1.0F - fadeProgress;
      return appear * out * out;
   }

   private static float easeOutCubic(float value) {
      float inverse = 1.0F - Math.clamp(value, 0.0F, 1.0F);
      return 1.0F - inverse * inverse * inverse;
   }

   private record CircleData(Vec3 position, long createdAt, float lifetimeMs) {
      private CircleData {
      }

      float progress(long now) {
         return Math.clamp((float)(now - this.createdAt) / this.lifetimeMs, 0.0F, 1.0F);
      }

      boolean finished(long now) {
         return (float)(now - this.createdAt) >= this.lifetimeMs;
      }
   }

   private static final class PlayerTrack {
      boolean wasOnGround;
      double lastGroundX;
      double lastGroundY;
      double lastGroundZ;
      double lastY;

      PlayerTrack(boolean wasOnGround, double x, double y, double z, double lastY) {
         this.wasOnGround = wasOnGround;
         this.lastGroundX = x;
         this.lastGroundY = y;
         this.lastGroundZ = z;
         this.lastY = lastY;
      }
   }

   private static final class ShockwaveCircle {
      final double x;
      final double y;
      final double z;
      final float radius;
      final float width;
      final long expandMs;
      final long fadeMs;
      final float strength;
      final float r;
      final float g;
      final float b;
      final float a;
      final long createdAt;

      ShockwaveCircle(double x, double y, double z, float radius, float width, long expandMs, long fadeMs, float strength, float r, float g, float b, float a) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.radius = radius;
         this.width = width;
         this.expandMs = expandMs;
         this.fadeMs = fadeMs;
         this.strength = strength;
         this.r = r;
         this.g = g;
         this.b = b;
         this.a = a;
         this.createdAt = System.currentTimeMillis();
      }
   }
}
