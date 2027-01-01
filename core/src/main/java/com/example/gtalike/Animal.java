package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Animal {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public boolean down;
    private boolean dead;
    private float downT;
    private float heading, speed, changeTimer;

    // лапы, собирает GtaLikeGame при создании зверя (может быть null — тогда без анимации)
    public ModelInstance[] legs;
    private float legPhase;

    public Animal(ModelInstance instance, float speed) {
        this.instance = instance;
        this.speed = speed;
        heading = MathUtils.random(MathUtils.PI2);
        changeTimer = Math.random() < 0.5 ? MathUtils.random(1, 4) : MathUtils.random(1, 4);
        sync();
    }

    // сбита машиной: impact — сила удара
    public void knockDown(float dx, float dz, float impact) {
        if (down) return;
        down = true;
        dead = impact > 6f;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 0.001f) { dx = 1; d = 1; }
        float fx = dx / d, fz = dz / d;
        instance.transform.setToRotation(new Vector3(fz, 0, -fx),
                90f + MathUtils.random(-10, 10));
        instance.transform.setTranslation(pos.x, pos.y + 0.15f, pos.z);
        downT = dead ? -1 : 2.5f + MathUtils.random(2f);
    }

    public void update(float dt, GtaLikeGame g) {
        if (down) {
            // лежит: лапы замирают вместе с телом
            if (!dead) {
                downT -= dt;
                if (downT <= 0) { down = false; sync(); }
            }
            return;
        }
        changeTimer -= dt;
        if (changeTimer <= 0) {
            heading = MathUtils.random(MathUtils.PI2);
            changeTimer = MathUtils.random(1, 4);
        }
        float nx = pos.x + MathUtils.sin(heading) * speed * dt;
        float nz = pos.z + MathUtils.cos(heading) * speed * dt;
        if (g.collides(nx, nz, 0.4f)) heading += MathUtils.PI / 2;
        else pos.set(nx, 0, nz);
        g.clampToWorld(pos);
        pos.y = g.groundY(pos.x, pos.z);
        sync();
        animateLegs();
    }

    // лапы: диагональные пары шагают в противофазе, частота от скорости
    private void animateLegs() {
        if (legs == null) return;
        legPhase += speed * 2.6f * 0.016f; // частота шага от скорости бега
        float fx = MathUtils.sin(heading), fz = MathUtils.cos(heading);
        float rx = fz, rz = -fx;
        for (int i = 0; i < legs.length; i++) {
            if (legs[i] == null) continue;
            float swing = MathUtils.sin(legPhase + (i % 2 == 0 ? 0 : MathUtils.PI)) * 0.55f;
            float cs = MathUtils.cos(swing), sn = MathUtils.sin(swing);
            // смещения должны совпадать с теми, которыми лапы ставились при сборке модели
            float lx = (i == 0 || i == 2) ? -0.12f : 0.12f;
            float lz = (i < 2) ? 0.22f : -0.22f;
            float x = pos.x + rx * lx + fx * lz;
            float z = pos.z + rz * lx + fz * lz;
            float y = pos.y + 0.4f - 0.2f * cs;
            legs[i].transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees)
                    .rotate(Vector3.X, swing * MathUtils.radiansToDegrees)
                    .setTranslation(x, y, z);
        }
    }

    private void sync() {
        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, pos.y, pos.z);
    }
}
