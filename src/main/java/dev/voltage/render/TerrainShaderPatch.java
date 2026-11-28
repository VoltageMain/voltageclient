package dev.voltage.render;

import com.mojang.blaze3d.shaders.ShaderType;
import net.minecraft.resources.Identifier;

public final class TerrainShaderPatch {
   private static final String MARKER = "vertexColor = Color * sample_lightmap(Sampler2, UV2);";
   private static final String REPLACEMENT = "ivec2 lightUV = UV2;\nfloat localBoost = 0.0;\nif (MenuBlurRadius > 0) {\n    float factor = float(MenuBlurRadius & 0xFF) / 255.0;\n    float inten = float((MenuBlurRadius >> 8) & 0xFF) / 10.0;\n    float r = float((MenuBlurRadius >> 16) & 0xFF);\n    if (factor > 0.001 && r > 0.5) {\n        float dist = length(pos);\n        if (dist < r) {\n            float ratio = dist / r;\n            float smoothFactor = 0.5 * (1.0 + cos(3.1415926535 * ratio));\n            float extra = 240.0 * min(1.0, inten / 15.0) * smoothFactor * factor;\n            lightUV.x = int(clamp(float(UV2.x) + extra, 0.0, 240.0));\n            lightUV.y = int(clamp(float(UV2.y) + extra, 0.0, 240.0));\n            localBoost = (extra / 240.0) * 0.35;\n        }\n    }\n}\nvec4 lightSample = sample_lightmap(Sampler2, lightUV);\nlightSample.rgb = max(lightSample.rgb, vec3(localBoost));\nvertexColor = Color * lightSample;\n";

   private TerrainShaderPatch() {
   }

   public static String patch(Identifier id, ShaderType type, String source) {
      if (source == null || type != ShaderType.VERTEX || !id.getPath().equals("core/terrain")) {
         return null;
      } else {
         return !source.contains("vertexColor = Color * sample_lightmap(Sampler2, UV2);")
            ? null
            : source.replace(
               "vertexColor = Color * sample_lightmap(Sampler2, UV2);",
               "ivec2 lightUV = UV2;\nfloat localBoost = 0.0;\nif (MenuBlurRadius > 0) {\n    float factor = float(MenuBlurRadius & 0xFF) / 255.0;\n    float inten = float((MenuBlurRadius >> 8) & 0xFF) / 10.0;\n    float r = float((MenuBlurRadius >> 16) & 0xFF);\n    if (factor > 0.001 && r > 0.5) {\n        float dist = length(pos);\n        if (dist < r) {\n            float ratio = dist / r;\n            float smoothFactor = 0.5 * (1.0 + cos(3.1415926535 * ratio));\n            float extra = 240.0 * min(1.0, inten / 15.0) * smoothFactor * factor;\n            lightUV.x = int(clamp(float(UV2.x) + extra, 0.0, 240.0));\n            lightUV.y = int(clamp(float(UV2.y) + extra, 0.0, 240.0));\n            localBoost = (extra / 240.0) * 0.35;\n        }\n    }\n}\nvec4 lightSample = sample_lightmap(Sampler2, lightUV);\nlightSample.rgb = max(lightSample.rgb, vec3(localBoost));\nvertexColor = Color * lightSample;\n"
            );
      }
   }
}
