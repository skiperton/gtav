package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Car {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public float heading, speed;
    public boolean police, occupied;
    private final Vector3 prev = new Vector3();

    public Car(ModelInstance instance, boolean police) {
        this.instance = instance;
        this.police = police;
    }

    public void drive(float dt, float steer, float throttle, GtaLikeGame g) {
        if (throttle > 0.05f) speed += 14 * throttle * dt;
        else if (throttle < -0.05f) speed -= 14 * dt;
        else speed -= Math.signum(speed) * Math.min(Math.abs(speed), 8 * dt);
        speed = MathUtils.clamp(speed, -8, police ? 20 : 24);

        heading += steer * 1.7f * dt * MathUtils.clamp(speed / 10f, -1f, 1f);

        prev.set(pos);
        pos.x += MathUtils.sin(heading) * speed * dt;
        pos.z += MathUtils.cos(heading) * speed * dt;
        if (g.collides(pos.x, pos.z, 1.6f)) {
            pos.set(prev);
            speed *= -0.35f;
        }
        g.clampToWorld(pos);
        sync();
    }

    public void update(float dt, GtaLikeGame g) {
        if (police && g.wanted > 0) {
            Vector3 t = g.driving ? g.currentCar.pos : g.player.pos;
            float dx = t.x - pos.x, dz = t.z - pos.z;
            float dist = (float) Math.sqrt(dx * dx + dz * dz);
            float target = MathUtils.atan2(dx, dz);
            float diff = target - heading;
            while (diff > MathUtils.PI) diff -= MathUtils.PI2;
            while (diff < -MathUtils.PI) diff += MathUtils.PI2;
            float steer = MathUtils.clamp(diff * 1.2f, -1, 1);
            float throttle = dist > 8 ? 1 : (Math.abs(speed) > 6 ? -1 : 0.2f);
            drive(dt, steer, throttle, g);
            if (dist < 3.5f) g.busted();
        } else if (occupied) {
            drive(dt, g.turn, g.move, g);
        }
    }

    public void sync() {
        instance.transform.setTranslation(pos.x, 0, pos.z)
                .rotate(Vector3.Y, heading * MathUtils.radiansToDegrees);
    }
}
