package dev.voltage.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface InventoryScreenGeometryAccessor {
   @Accessor("leftPos")
   int voltage$getLeftPos();

   @Accessor("topPos")
   int voltage$getTopPos();

   @Accessor("imageWidth")
   int voltage$getImageWidth();

   @Accessor("imageHeight")
   int voltage$getImageHeight();
}
