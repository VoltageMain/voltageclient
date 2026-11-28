package dev.voltage.mixin;

import com.mojang.brigadier.suggestion.Suggestion;
import java.util.List;
import net.minecraft.client.gui.components.CommandSuggestions.SuggestionsList;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SuggestionsList.class)
public interface SuggestionsListAccessor {
   @Accessor("rect")
   Rect2i voltage$getRect();

   @Accessor("suggestionList")
   List<Suggestion> voltage$getSuggestionList();

   @Accessor("offset")
   int voltage$getOffset();

   @Accessor("current")
   int voltage$getCurrent();
}
