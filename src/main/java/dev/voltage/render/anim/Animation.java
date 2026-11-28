package dev.voltage.render.anim;

public final class Animation {
   private float value;
   private float velocity;
   private long lastTimeNanos = System.nanoTime();
   private static float motionScale = 1.0F;

   public static void setMotionScale(float value) {
      motionScale = Math.max(0.0F, Math.min(2.0F, value));
   }

   public static float motionScale() {
      return motionScale;
   }

   public Animation(float value) {
      this.value = value;
      this.velocity = 0.0F;
   }

   private float getDeltaTime() {
      long now = System.nanoTime();
      float dt = (float)(now - this.lastTimeNanos) / 1.0E9F;
      this.lastTimeNanos = now;
      return Math.min(0.1F, Math.max(1.0E-4F, dt));
   }

   public float update(float target, float speed) {
      return this.update(target, speed, this.getDeltaTime());
   }

   public float update(float target, float speed, float dt) {
      if (dt <= 0.0F) {
         return this.value;
      }

      float factor = 1.0F - (float)Math.exp(-speed * motionScale * dt * 2.5F);
      this.value = this.value + (target - this.value) * factor;
      if (Math.abs(target - this.value) < 1.0E-4F) {
         this.value = target;
      }

      return this.value;
   }

   public float spring(float target, float stiffness, float damping) {
      return this.spring(target, stiffness, damping, this.getDeltaTime());
   }

   public float spring(float target, float stiffness, float damping, float dt) {
      if (dt <= 0.0F) {
         return this.value;
      }

      float force = (target - this.value) * stiffness * motionScale;
      this.velocity += force * dt;
      this.velocity = this.velocity * (float)Math.exp(-damping * dt);
      this.value = this.value + this.velocity * dt;
      if (Math.abs(target - this.value) < 1.0E-4F && Math.abs(this.velocity) < 1.0E-4F) {
         this.value = target;
         this.velocity = 0.0F;
      }

      return this.value;
   }

   public float approach(float target, float rate) {
      return this.approach(target, rate, this.getDeltaTime());
   }

   public float approach(float target, float rate, float dt) {
      float step = Math.max(0.0F, rate) * motionScale * dt;
      if (this.value < target) {
         this.value = Math.min(target, this.value + step);
      } else if (this.value > target) {
         this.value = Math.max(target, this.value - step);
      }

      return this.value;
   }

   public float value() {
      return this.value;
   }

   public float getVelocity() {
      return this.velocity;
   }

   public void set(float value) {
      this.value = value;
      this.velocity = 0.0F;
   }
}
