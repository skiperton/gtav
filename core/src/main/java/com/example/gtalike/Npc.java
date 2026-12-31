package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Npc {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public float heading, timer, phase;
    public boolean alive = true;

    private float speed = 1.4f;
    private boolean fleeing;
    private final Node legL, legR, armL, armR;

    public Npc(ModelInstance instance) {
        this.instance = instance;
        legL = instance.getNode("legL", true);
        legR = instance.getNode("legR", true);
        armL = instance.getNode("armL", true);
        armR = instance.getNode("armR", true);
        timer = MathUtils.random(2, 5);
    }

    public void update(float dt, GtaLikeGame g) {
        if (!alive) return;

        // паника: рядом несётся машина — бежим от неё
        fleeing = false;
        for (Car c : g.cars) {
            if (Math.abs(c.speed) > 4 && c.pos.dst2(pos) < 81) {
                heading = MathUtils.atan2(pos.x - c.pos.x, pos.z - c.pos.z);
                speed = 4.5f;
                fleeing = true;
                break;
            }
        }
        if (!fleeing) {
            timer -= dt;
            if (timer <= 0) {
                timer = MathUtils.random(2, 5);
                heading = MathUtils.random(0, MathUtils.PI2);
                speed = 1.4f;
            }
        }

        float ox = pos.x, oz = pos.z;
        pos.x += MathUtils.sin(heading) * speed * dt;
        pos.z += MathUtils.cos(heading) * speed * dt;
        if (g.collides(pos.x, pos.z, 0.4f)) { pos.x = ox; pos.z = oz; if (!fleeing) timer = 0; }
        g.clampToWorld(pos);

        instance.transform.setTranslation(pos.x, 0, pos.z)
                .rotate(Vector3.Y, heading * MathUtils.radiansToDegrees);

        // шаг: при беге машет активнее
        phase += speed * dt * 2.2f;
        float swing = MathUtils.sin(phase) * (fleeing ? 0.9f : 0.55f);
        legL.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);
        legR.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
        armL.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
        armR.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);

        for (Car c : g.cars) {
            if (Math.abs(c.speed) > 2 && c.pos.dst(pos) < 2.2f) {
                alive = false;
                if (!c.police) g.hitPedestrian();
                break;
            }
        }
    }
}
