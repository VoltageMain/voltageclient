package dev.voltage.render.font;

import dev.voltage.render.Renderer2D;

public interface FontRenderer {
   float draw(Renderer2D var1, CharSequence var2, float var3, float var4, float var5, int var6);

   float drawGradient(Renderer2D var1, CharSequence var2, float var3, float var4, float var5, int var6, int var7);

   float drawCentered(Renderer2D var1, CharSequence var2, float var3, float var4, float var5, int var6);

   float width(CharSequence var1, float var2);

   float lineHeight(float var1);

   float ascent(float var1);
}
