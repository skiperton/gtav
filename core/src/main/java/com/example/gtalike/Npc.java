package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Npc {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public boolean alive = true;

    // некоторые прохожие просто стоят и крутятся вокруг себя
    public boolean spinner;

    // у каждого прохожего своя скорость ходьбы
    public float speedMul = 1f;

    // данные для качания конечностей (использует GtaLikeGame.animateNpc)
    public float walkPhase;
    public final Vector3 lastPos = new Vector3();

    // сбитие: лежит, потом встаёт (если удар несильный) и убегает
    public boolean down;
    private boolean dead;              // сбит насмерть — лежит и не встаёт
    private float downTimer;
    private final Vector3 fearFrom = new Vector3();
    private float fearTimer;
    private float heading, speed;
    private float changeTimer;

    public Npc(ModelInstance instance) {
        this.instance = instance;
        heading = MathUtils.random(MathUtils.PI2);
        changeTimer = MathUtils.random(2, 6);
        sync();
    }

    // испуг: убегает от точки
    public void scareFrom(Vector3 from) {
        fearFrom.set(from.x, 0, from.z);
        fearTimer = 5;
    }

    // сбит машиной: impact — сила удара (модуль скорости)
    public void knockDown(float dx, float dz, float impact) {
        if (down) return;
        down = true;
        dead = impact > 6f;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 0.001f) { dx = 1; d = 1; }
        float fx = dx / d, fz = dz / d;
        // падает в сторону от удара, с лёгким случайным наклоном
        instance.transform.setToRotation(new Vector3(fz, 0, -fx),
                90f + MathUtils.random(-10, 10));
        instance.transform.setTranslation(pos.x, 0.25f, pos.z);
        // откуда прилетел удар — оттуда же убежит, когда встанет
        fearFrom.set(pos.x - dx, 0, pos.z - dz);
        fearTimer = 6;
        downTimer = dead ? -1 : 1.6f + MathUtils.random(1.5f);
    }

    public void update(float dt, GtaLikeGame g) {
        if (down) {
            if (!dead) {
                downTimer -= dt;
                if (downTimer <= 0) {
                    down = false;
                    sync(); // встаёт
                }
            }
            return; // лежит — никуда не идёт
        }

        // вертуны: стоят на месте и крутятся вокруг своей оси
        if (spinner) {
            heading += 5f * dt;
            sync();
            return;
        }

        // паника: рядом быстрая машина — бежим от неё
        if (fearTimer <= 0) {
            for (int i = 0; i < g.cars.size; i++) {
                Car c = g.cars.get(i);
                if (Math.abs(c.speed) > 4 && c.pos.dst(pos) < 9) {
                    scareFrom(c.pos);
                    break;
                }
            }
        }
        if (fearTimer > 0) {
            fearTimer -= dt;
            float dx = pos.x - fearFrom.x, dz = pos.z - fearFrom.z;
            heading = MathUtils.atan2(dx, dz);
            speed = 4.5f;
        } else {
            speed = 1.6f * speedMul; // обычная ходьба побыстрее
            changeTimer -= dt;
            if (changeTimer <= 0) {
                heading = MathUtils.random(MathUtils.PI2);
                changeTimer = MathUtils.random(2, 6);
                // держимся пешеходных зон: тротуары и парки, не дороги
                for (int t = 0; t < 4; t++) {
                    float px = pos.x + MathUtils.sin(heading) * 3f;
                    float pz = pos.z + MathUtils.cos(heading) * 3f;
                    if (g.groundY(px, pz) > 0.2f) break;
                    heading = MathUtils.random(MathUtils.PI2);
                }
            }
        }

        float nx = pos.x + MathUtils.sin(heading) * speed * dt;
        float nz = pos.z + MathUtils.cos(heading) * speed * dt;
        // в панике бегут где угодно (перебегают дороги), в спокойствии — по тротуарам
        boolean freeRun = fearTimer > 0;
        // обход игрока: заранее сворачиваем в сторону, свободную от него
        if (!g.driving) {
            float pdx = nx - g.player.pos.x, pdz = nz - g.player.pos.z;
            if (pdx * pdx + pdz * pdz < 4.8f) { // ближе ~2,2 м — объезжаем
                float cross = MathUtils.sin(heading) * pdz - MathUtils.cos(heading) * pdx;
                heading += (cross > 0 ? 1 : -1) * MathUtils.PI / 2;
            } else if (g.collides(nx, nz, 0.35f) || (!freeRun && g.groundY(nx, nz) < 0.2f)) {
                heading += MathUtils.PI / 2; // упёрся или сходишь с пешеходной зоны
            } else {
                pos.set(nx, 0, nz);
            }
        } else if (g.collides(nx, nz, 0.35f) || (!freeRun && g.groundY(nx, nz) < 0.2f)) {
            heading += MathUtils.PI / 2;
        } else {
            pos.set(nx, 0, nz);
        }
        g.clampToWorld(pos);
        pos.y = g.groundY(pos.x, pos.z);
        sync();
    }

    private void sync() {
        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, pos.y, pos.z);
    }
}
