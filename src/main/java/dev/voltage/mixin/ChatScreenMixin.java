package dev.voltage.mixin;

import dev.voltage.api.storages.ConfigStorage;

import dev.voltage.core.ClientCore;
import dev.voltage.gui.hud.util.HudDragHelper;
import dev.voltage.modules.impl.render.Armor;
import dev.voltage.modules.impl.render.ClawdPet;
import dev.voltage.modules.impl.render.Cooldowns;
import dev.voltage.modules.impl.render.CustomChat;
import dev.voltage.modules.impl.render.KeyBinds;
import dev.voltage.modules.impl.render.MusicHud;
import dev.voltage.modules.impl.render.Notifications;
import dev.voltage.modules.impl.render.Potions;
import dev.voltage.modules.impl.render.ServerBinds;
import dev.voltage.modules.impl.render.TargetHud;
import dev.voltage.modules.impl.render.ViewModel;
import dev.voltage.modules.impl.render.Watermark;
import dev.voltage.render.Renderer2D;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
   protected ChatScreenMixin(Component title) {
      super(title);
   }

   @Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
   private void voltage$skipVanillaChatBar(GuiGraphicsExtractor extractor, int x1, int y1, int x2, int y2, int color) {
      if (!CustomChat.shouldUseCustomInput()) {
         extractor.fill(x1, y1, x2, y2, color);
      }
   }

   @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
   private void voltage$scaleViewModel(double mouseX, double mouseY, double amountX, double amountY, CallbackInfoReturnable<Boolean> cir) {
      ViewModel viewModel = ViewModel.INSTANCE;
      if (viewModel != null && viewModel.shouldApplyOffsets() && isControlHeld() && amountY != 0.0) {
         viewModel.editFromChatWheel(isShiftHeld(), amountY);
         saveAutocfg();
         cir.setReturnValue(true);
      }
   }

   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void voltage$mouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
      double mouseX = event.x();
      double mouseY = event.y();
      Watermark watermark = Watermark.INSTANCE;
      if (event.button() == 0 && watermark != null && watermark.isEnabled()) {
         if (watermark.beginElementDrag((float)mouseX, (float)mouseY)) {
            cir.setReturnValue(true);
            return;
         }

         float wx = watermark.x();
         float wy = watermark.y();
         float ww = watermark.width();
         float wh = watermark.height();
         if (mouseX >= wx && mouseX <= wx + ww && mouseY >= wy && mouseY <= wy + wh) {
            watermark.setDragging(true);
            watermark.setDragOffsetX((float)(mouseX - wx));
            watermark.setDragOffsetY((float)(mouseY - wy));
            cir.setReturnValue(true);
            return;
         }
      }

      Armor armor = Armor.INSTANCE;
      if (event.button() == 0 && armor != null && armor.isEnabled()) {
         float ax = armor.x();
         float ay = armor.y();
         float aw = armor.width();
         float ah = armor.height();
         if (mouseX >= ax && mouseX <= ax + aw && mouseY >= ay && mouseY <= ay + ah) {
            armor.setDragging(true);
            armor.setDragOffsetX((float)(mouseX - ax));
            armor.setDragOffsetY((float)(mouseY - ay));
            cir.setReturnValue(true);
            return;
         }
      }

      KeyBinds keybinds = KeyBinds.INSTANCE;
      if (event.button() == 0 && keybinds != null && keybinds.isEnabled()) {
         float kx = keybinds.x();
         float ky = keybinds.y();
         float kw = keybinds.width();
         float kh = keybinds.height();
         if (mouseX >= kx && mouseX <= kx + kw && mouseY >= ky && mouseY <= ky + kh) {
            keybinds.setDragging(true);
            keybinds.setDragOffsetX((float)(mouseX - kx));
            keybinds.setDragOffsetY((float)(mouseY - ky));
            cir.setReturnValue(true);
            return;
         }
      }

      ClawdPet pet = ClawdPet.INSTANCE;
      if (event.button() == 0 && pet != null && pet.isEnabled()) {
         float px = pet.x();
         float py = pet.y();
         float pw = pet.width();
         float ph = pet.height();
         if (pw > 1.0F && ph > 1.0F && mouseX >= px && mouseX <= px + pw && mouseY >= py && mouseY <= py + ph) {
            pet.setDragging(true);
            pet.setDragOffsetX((float)(mouseX - px));
            pet.setDragOffsetY((float)(mouseY - py));
            cir.setReturnValue(true);
            return;
         }
      }

      Notifications notifications = Notifications.INSTANCE;
      if (event.button() == 0 && notifications != null && notifications.isEnabled()) {
         float nx = notifications.x();
         float ny = notifications.y();
         float nw = notifications.width();
         float nh = notifications.height();
         if (nw > 1.0F && nh > 1.0F && mouseX >= nx && mouseX <= nx + nw && mouseY >= ny && mouseY <= ny + nh) {
            notifications.setDragging(true);
            notifications.setDragOffsetX((float)(mouseX - nx));
            notifications.setDragOffsetY((float)(mouseY - ny));
            cir.setReturnValue(true);
            return;
         }
      }

      ServerBinds serverBinds = ServerBinds.INSTANCE;
      if (event.button() == 0 && serverBinds != null && serverBinds.isEnabled()) {
         float sx = serverBinds.x();
         float sy = serverBinds.y();
         float sw = serverBinds.width();
         float sh = serverBinds.height();
         if (sw > 1.0F && sh > 1.0F && mouseX >= sx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + sh) {
            serverBinds.setDragging(true);
            serverBinds.setDragOffsetX((float)(mouseX - sx));
            serverBinds.setDragOffsetY((float)(mouseY - sy));
            cir.setReturnValue(true);
            return;
         }
      }

      TargetHud targethud = TargetHud.INSTANCE;
      if (targethud != null && targethud.isEnabled()) {
         float tx = targethud.x();
         float ty = targethud.y();
         float tw = targethud.width();
         float th = targethud.height();
         boolean insideHud = mouseX >= tx && mouseX <= tx + tw && mouseY >= ty && mouseY <= ty + th;
         boolean insidePopup = targethud.isInsideSettings(mouseX, mouseY);
         if (event.button() == 1) {
            if (insideHud || insidePopup) {
               targethud.toggleSettings();
               cir.setReturnValue(true);
               return;
            }
         } else if (event.button() == 0) {
            if (targethud.isSettingsOpen()) {
               if (insidePopup) {
                  targethud.handleSettingsClick(mouseX, mouseY, 0);
                  cir.setReturnValue(true);
                  return;
               }

               if (!insideHud) {
                  targethud.closeSettings();
               }
            }

            if (targethud.beginElementDrag((float)mouseX, (float)mouseY)) {
               cir.setReturnValue(true);
               return;
            }

            if (insideHud) {
               targethud.setDragging(true);
               targethud.setDragOffsetX((float)(mouseX - tx));
               targethud.setDragOffsetY((float)(mouseY - ty));
               cir.setReturnValue(true);
               return;
            }
         }
      }

      Potions potions = Potions.INSTANCE;
      if (event.button() == 0 && potions != null && potions.isEnabled()) {
         float px = potions.x();
         float py = potions.y();
         float pw = potions.width();
         float ph = potions.height();
         if (pw > 1.0F && ph > 1.0F && mouseX >= px && mouseX <= px + pw && mouseY >= py && mouseY <= py + ph) {
            potions.setDragging(true);
            potions.setDragOffsetX((float)(mouseX - px));
            potions.setDragOffsetY((float)(mouseY - py));
            cir.setReturnValue(true);
            return;
         }
      }

      Cooldowns cooldowns = Cooldowns.INSTANCE;
      if (event.button() == 0 && cooldowns != null && cooldowns.isEnabled()) {
         float cx = cooldowns.x();
         float cy = cooldowns.y();
         float cw = cooldowns.width();
         float ch = cooldowns.height();
         if (cw > 1.0F && ch > 1.0F && mouseX >= cx && mouseX <= cx + cw && mouseY >= cy && mouseY <= cy + ch) {
            cooldowns.setDragging(true);
            cooldowns.setDragOffsetX((float)(mouseX - cx));
            cooldowns.setDragOffsetY((float)(mouseY - cy));
            cir.setReturnValue(true);
            return;
         }
      }

      MusicHud musicHud = MusicHud.INSTANCE;
      if (event.button() == 0 && musicHud != null && musicHud.isEnabled()) {
         float mx = musicHud.x();
         float my = musicHud.y();
         float mw = musicHud.width();
         float mh = musicHud.height();
         if (musicHud.handleClick(mouseX, mouseY)) {
            cir.setReturnValue(true);
            return;
         }

         if (mw > 1.0F && mh > 1.0F && mouseX >= mx && mouseX <= mx + mw && mouseY >= my && mouseY <= my + mh) {
            musicHud.setDragging(true);
            musicHud.setDragOffsetX((float)(mouseX - mx));
            musicHud.setDragOffsetY((float)(mouseY - my));
            cir.setReturnValue(true);
            return;
         }
      }
   }

   @Inject(method = "extractRenderState", at = @At("HEAD"))
   private void voltage$extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      long handle = mc.getWindow().handle();
      HudDragHelper.beginFrame();
      Watermark watermark = Watermark.INSTANCE;
      if (watermark != null && watermark.isElementDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            watermark.endElementDrag();
            saveAutocfg();
         } else {
            watermark.updateElementDrag(mouseX);
         }
      }

      if (watermark != null && watermark.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            watermark.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               watermark.getDragOffsetX(),
               watermark.getDragOffsetY(),
               watermark.width(),
               watermark.height(),
               watermark,
               watermark::setX,
               watermark::setY
            );
         }
      }

      Armor armor = Armor.INSTANCE;
      if (armor != null && armor.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            armor.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(mouseX, mouseY, armor.getDragOffsetX(), armor.getDragOffsetY(), armor.width(), armor.height(), armor, armor::setX, armor::setY);
         }
      }

      KeyBinds keybinds = KeyBinds.INSTANCE;
      if (keybinds != null && keybinds.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            keybinds.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               keybinds.getDragOffsetX(),
               keybinds.getDragOffsetY(),
               keybinds.width(),
               keybinds.height(),
               keybinds,
               keybinds::setX,
               keybinds::setY
            );
         }
      }

      ClawdPet pet = ClawdPet.INSTANCE;
      if (pet != null && pet.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            pet.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(mouseX, mouseY, pet.getDragOffsetX(), pet.getDragOffsetY(), pet.width(), pet.height(), pet, pet::setX, pet::setY);
         }
      }

      Notifications notifications = Notifications.INSTANCE;
      if (notifications != null && notifications.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            notifications.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               notifications.getDragOffsetX(),
               notifications.getDragOffsetY(),
               notifications.width(),
               notifications.height(),
               notifications,
               notifications::setX,
               notifications::setY
            );
         }
      }

      ServerBinds serverBinds = ServerBinds.INSTANCE;
      if (serverBinds != null && serverBinds.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            serverBinds.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               serverBinds.getDragOffsetX(),
               serverBinds.getDragOffsetY(),
               serverBinds.width(),
               serverBinds.height(),
               serverBinds,
               serverBinds::setX,
               serverBinds::setY
            );
         }
      }

      TargetHud targethud = TargetHud.INSTANCE;
      if (targethud != null && targethud.isElementDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            targethud.endElementDrag();
            saveAutocfg();
         } else {
            targethud.updateElementDrag(mouseX);
         }
      }

      if (targethud != null && targethud.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            targethud.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               targethud.getDragOffsetX(),
               targethud.getDragOffsetY(),
               targethud.width(),
               targethud.height(),
               targethud,
               targethud::setX,
               targethud::setY
            );
         }
      }

      Potions potions = Potions.INSTANCE;
      if (potions != null && potions.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            potions.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX, mouseY, potions.getDragOffsetX(), potions.getDragOffsetY(), potions.width(), potions.height(), potions, potions::setX, potions::setY
            );
         }
      }

      Cooldowns cooldowns = Cooldowns.INSTANCE;
      if (cooldowns != null && cooldowns.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            cooldowns.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               cooldowns.getDragOffsetX(),
               cooldowns.getDragOffsetY(),
               cooldowns.width(),
               cooldowns.height(),
               cooldowns,
               cooldowns::setX,
               cooldowns::setY
            );
         }
      }

      MusicHud musicHud = MusicHud.INSTANCE;
      if (musicHud != null && musicHud.isDragging()) {
         if (GLFW.glfwGetMouseButton(handle, 0) == 0) {
            musicHud.setDragging(false);
            HudDragHelper.clear();
            saveAutocfg();
         } else {
            applyDrag(
               mouseX,
               mouseY,
               musicHud.getDragOffsetX(),
               musicHud.getDragOffsetY(),
               musicHud.width(),
               musicHud.height(),
               musicHud,
               musicHud::setX,
               musicHud::setY
            );
         }
      }

      if (HudDragHelper.hasActiveGuides()) {
         HudDragHelper.renderGuides(new Renderer2D(extractor, 1.0F));
      }
   }

   private static void applyDrag(
      int mouseX, int mouseY, float dragOffsetX, float dragOffsetY, float width, float height, Object self, Consumer<Float> setX, Consumer<Float> setY
   ) {
      float nx = mouseX - dragOffsetX;
      float ny = mouseY - dragOffsetY;
      HudDragHelper.Pos pos = HudDragHelper.constrain(nx, ny, width, height, self);
      setX.accept(pos.x());
      setY.accept(pos.y());
   }

   private static boolean isControlHeld() {
      long handle = Minecraft.getInstance().getWindow().handle();
      return GLFW.glfwGetKey(handle, 341) == 1 || GLFW.glfwGetKey(handle, 345) == 1;
   }

   private static boolean isShiftHeld() {
      long handle = Minecraft.getInstance().getWindow().handle();
      return GLFW.glfwGetKey(handle, 340) == 1 || GLFW.glfwGetKey(handle, 344) == 1;
   }

   private static void saveAutocfg() {
      try {
         ConfigStorage.saveActive();
      } catch (Exception e) {
         e.printStackTrace();
      }
   }
}
