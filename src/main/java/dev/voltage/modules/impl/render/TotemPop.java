package dev.voltage.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.voltage.gui.ClientSettings;
import dev.voltage.gui.theme.Theme;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.render.WorldGlow;
import dev.voltage.render.color.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class TotemPop extends Module {
   private final SliderSetting lifetime = this.setting(new SliderSetting("Время эффекта (мс)", "Основное", 1500.0, 200.0, 4000.0, 50.0));
   private final SliderSetting rise = this.setting(new SliderSetting("Высота подъёма", "Основное", 1.0, 0.2, 6.0, 0.1));
   private final List<TotemPop.Pop> pops = new ArrayList<>();

   public TotemPop() {
      super("TotemPop", "Эффект срабатывания тотема.", Category.VISUALS, "Эффекты");
   }

   @Override
   protected void onDisable() {
      synchronized (this.pops) {
         this.pops.clear();
      }
   }

   @Override
   public void onReceivePacket(Packet<?> p, CallbackInfo ci) {
      if (p instanceof ClientboundEntityEventPacket event && event.getEventId() == 35) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            if (event.getEntity(mc.level) instanceof LivingEntity living) {
               synchronized (this.pops) {
                  this.pops.add(new TotemPop.Pop(living.getX(), living.getY(), living.getZ(), living.getBbHeight(), System.currentTimeMillis()));
               }
            }
         }
      }
   }

   @Override
   public void onWorldRender(PoseStack stack, SubmitNodeCollector collector) {
      if (!ClientSettings.fpsBoost()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null) {
            synchronized (this.pops) {
               this.pops.clear();
            }
         } else {
            long now = System.currentTimeMillis();
            Vec3 cam = mc.gameRenderer.mainCamera().position();
            float lifeMs = this.lifetime.get().floatValue();
            float riseVal = this.rise.get().floatValue();
            synchronized (this.pops) {
               this.pops.removeIf(popx -> (float)(now - popx.time) >= lifeMs);

               for (TotemPop.Pop pop : this.pops) {
                  float p = (float)(now - pop.time) / lifeMs;
                  if (!(p >= 1.0F)) {
                     float eased = p * p * (3.0F - 2.0F * p);
                     float y = pop.height * 0.45F + riseVal * eased;
                     int col = ColorUtil.withAlpha(Theme.ACCENT, (int)(220.0F * (1.0F - eased)));
                     stack.pushPose();
                     stack.translate(pop.x - cam.x, pop.y + y - cam.y, pop.z - cam.z);
                     collector.submitCustomGeometry(
                        stack,
                        EffectRender.GLOW,
                        (pose, c) -> {
                           EffectRender.pentagram(pose.pose(), c, 0.0F, 0.35F + 0.65F * eased, (float)(-now) * 0.07F, 0.022F, col);
                           EffectRender.pentagram(
                              pose.pose(), c, 0.025F, 0.16F + 0.3F * eased, (float)now * 0.11F, 0.012F, ColorUtil.withAlpha(-1, (int)(180.0F * (1.0F - eased)))
                           );
                        }
                     );
                     stack.popPose();
                     stack.pushPose();
                     stack.translate(-cam.x, -cam.y, -cam.z);
                     collector.submitCustomGeometry(
                        stack,
                        WorldGlow.SURFACE_TYPE,
                        (pose, c) -> WorldGlow.emitSurfaceGlow(
                           pose.pose(), c, mc.level, new Vec3(pop.x, pop.y + y, pop.z), 1.8F + 2.2F * eased, col, (1.0F - eased) * 1.1F
                        )
                     );
                     stack.popPose();
                  }
               }
            }
         }
      }
   }

   private record Pop(double x, double y, double z, float height, long time) {
      private Pop {
      }
   }
}
