package dev.voltage.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EditBox.class)
public interface EditBoxAccessor {
   @Accessor("displayPos")
   int voltage$getDisplayPos();

   @Accessor("highlightPos")
   int voltage$getHighlightPos();

   @Accessor("suggestion")
   String voltage$getSuggestion();
}
