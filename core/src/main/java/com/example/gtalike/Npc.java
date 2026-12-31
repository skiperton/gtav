package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Npc {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public float heading, timer;
    public boolean alive = true;

    public Npc(ModelInstance instance) {
        this.instance = instance;
        timer = MathUtils.random(2, 5);
    }

    public void update(float dt, GtaLikeGame g) {
        if (!alive) return;
        timer -= dt;
        if (timer <= 0) {
            timer = MathUtils.random(2, 5);
            heading = MathUtils.random(0, MathUtils.PI2);
        }
        float ox = pos.x, oz = pos.z;
        pos.x += MathUtils.sin(heading) * 1.4f * dt;
        pos.z += MathUtils.cos(heading) * 1.4f * dt;
        if (g.collides(pos.x, pos.z, 0.4f)) { pos.x = ox; pos.z = oz; timer = 0; }
        g.clampToWorld(pos);
        instance.transform.setTranslation(pos.x, 0, pos.z)
                .rotate(Vector3.Y, heading * MathUtils.radiansToDegrees);

        for (Car c : g.cars) {
            if (Math.abs(c.speed) > 2 && c.pos.dst(pos) < 2.2f) {
                alive = false;
                if (!c.police) g.hitPedestrian();
                break;
            }
        }
    }
}
