package dev.voltage.modules.impl.render.cosmetics;

import java.util.ArrayList;
import java.util.List;

public final class BedrockModel {
   public final List<BedrockModel.Bone> roots = new ArrayList<>();

   public static final class Bone {
      public String name;
      public float pivotX;
      public float pivotY;
      public float pivotZ;
      public float rotationX;
      public float rotationY;
      public float rotationZ;
      public final List<BedrockModel.Cube> cubes = new ArrayList<>();
      public final List<BedrockModel.Bone> children = new ArrayList<>();
   }

   public static final class Cube {
      public float x0;
      public float x1;
      public float y0;
      public float y1;
      public float z0;
      public float z1;
      public float pivotX;
      public float pivotY;
      public float pivotZ;
      public float rotationX;
      public float rotationY;
      public float rotationZ;
      public final BedrockModel.Quad[] quads = new BedrockModel.Quad[6];
   }

   public static final class Quad {
      public final BedrockModel.Vertex[] vertices = new BedrockModel.Vertex[4];
      public float nx;
      public float ny;
      public float nz;
   }

   public static final class Vertex {
      public float x;
      public float y;
      public float z;
      public float u;
      public float v;

      public Vertex(float x, float y, float z, float u, float v) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.u = u;
         this.v = v;
      }
   }
}
