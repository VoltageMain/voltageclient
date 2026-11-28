package dev.voltage.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage.Line;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
   @Accessor("trimmedMessages")
   List<Line> voltage$getTrimmedMessages();

   @Accessor("chatScrollbarPos")
   int voltage$getChatScrollbarPos();

   @Invoker("getWidth")
   int voltage$invokeGetWidth();

   @Invoker("getHeight")
   int voltage$invokeGetHeight();

   @Invoker("getScale")
   double voltage$invokeGetScale();

   @Invoker("getLineHeight")
   int voltage$invokeGetLineHeight();
}
