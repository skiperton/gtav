package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Npc {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    public float heading;
    public boolean alive = true;

    private final Node legL, legR, armL, armR;
    private float speed = 1.4f;
    private boolean fleeing;
    private float phase;
    private float stuck;
    private float fleeTimer;

    // 0 — гуляет по тротуару, 1 — идёт к зебре, 2 — переходит дорогу
    private int state;
    private final Vector3 target = new Vector3();
    private final Vector3 approach = new Vector3();
    private int gcx = -1, gcz = -1;
    private float[] zebra;
    private float crossTimer;

    public Npc(ModelInstance instance) {
        this.instance = instance;
        legL = instance.getNode("legL", true);
        legR = instance.getNode("legR", true);
        armL = instance.getNode("armL", true);
        armR = instance.getNode("armR", true);
        pickWanderTarget();
    }

    private void pickWanderTarget() {
        state = 0;
        for (int t = 0; t < 30; t++) {
            int cx = MathUtils.random(GtaLikeGame.GRID - 1);
            int cz = MathUtils.random(GtaLikeGame.GRID - 1);
            if (cx % GtaLikeGame.ROAD_STEP == 0 || cz % GtaLikeGame.ROAD_STEP == 0) continue;
            // чаще остаёмся гулять в своём квартале
            if (gcx != -1 && (cx != gcx || cz != gcz) && MathUtils.random() > 0.3f) continue;
            float half = GtaLikeGame.CELL / 2f - 4f;
            target.set(GtaLikeGame.cellCenter(cx) + MathUtils.random(-half, half), 0,
                    GtaLikeGame.cellCenter(cz) + MathUtils.random(-half, half));
            gcx = cx;
            gcz = cz;
            return;
        }
    }

    // переход через дорогу: только по зебре, строго поперёк
    private void tryCross(GtaLikeGame g) {
        float best = 70 * 70;
        zebra = null;
        for (int i = 0; i < g.zebras.size; i++) {
            float[] z = g.zebras.get(i);
            float d2 = (z[0] - pos.x) * (z[0] - pos.x) + (z[1] - pos.z) * (z[1] - pos.z);
            if (d2 < best) { best = d2; zebra = z; }
        }
        if (zebra == null) return;
        state = 1;
        crossTimer = 25;
        float side;
        if (zebra[2] == 0) {
            side = pos.x < zebra[0] ? -1f : 1f;
            approach.set(zebra[0] + side * 16, 0, zebra[1]);
            target.set(zebra[0] - side * 16, 0, zebra[1]);
        } else {
            side = pos.z < zebra[1] ? -1f : 1f;
            approach.set(zebra[0], 0, zebra[1] + side * 16);
            target.set(zebra[0], 0, zebra[1] - side * 16);
        }
    }

    // испугать пешехода: он побежит в противоположную сторону
    public void scareFrom(Vector3 away) {
        fleeTimer = 6f;
        speed = 4.5f;
        heading = MathUtils.atan2(pos.x - away.x, pos.z - away.z);
    }

    public void update(float dt, GtaLikeGame g) {
        if (!alive) return;

        // паника: рядом несётся машина — бежим от неё
        fleeing = false;
        for (int i = 0; i < g.cars.size; i++) {
            Car c = g.cars.get(i);
            if (Math.abs(c.speed) > 4 && c.pos.dst2(pos) < 81) {
                heading = MathUtils.atan2(pos.x - c.pos.x, pos.z - c.pos.z);
                speed = 4.5f;
                fleeing = true;
                break;
            }
        }

        if (fleeTimer > 0) {
            fleeTimer -= dt;
            fleeing = true;
        }

        if (!fleeing) {
            speed = state == 2 ? 2.2f : 1.4f;
            crossTimer -= dt;
            if (crossTimer <= 0 && state != 0) pickWanderTarget();

            Vector3 dest = state == 1 ? approach : target;
            float dx = dest.x - pos.x, dz = dest.z - pos.z;
            float d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d < 0.6f) {
                if (state == 0) {
                    if (MathUtils.random() < 0.3f) tryCross(g);
                    if (state == 0) pickWanderTarget();
                } else if (state == 1) {
                    state = 2;
                } else {
                    pickWanderTarget();
                }
            } else {
                heading = MathUtils.atan2(dx, dz);
                float step = Math.min(speed * dt, d);
                float ox = pos.x, oz = pos.z;
                pos.x += dx / d * step;
                pos.z += dz / d * step;
                if (g.collides(pos.x, pos.z, 0.4f)) {
                    pos.x = ox;
                    pos.z = oz;
                    stuck += dt;
                    if (stuck > 1.2f) { stuck = 0; pickWanderTarget(); }
                } else stuck = 0;
            }
        } else {
            // убегаем в сторону, куда смотрим
            float step = speed * dt;
            float nx = pos.x + MathUtils.sin(heading) * step;
            float nz = pos.z + MathUtils.cos(heading) * step;
            if (!g.collides(nx, nz, 0.4f)) { pos.x = nx; pos.z = nz; }
        }
        g.clampToWorld(pos);

        // трансформация с нуля каждый кадр — вращение вокруг оси больше не накапливается
        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, 0, pos.z);

        phase += speed * dt * 2.2f;
        float swing = MathUtils.sin(phase) * (fleeing ? 0.9f : 0.55f);
        legL.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);
        legR.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
        armL.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
        armR.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);
        instance.calculateTransforms();

        for (int i = 0; i < g.cars.size; i++) {
            Car c = g.cars.get(i);
            if (Math.abs(c.speed) > 2 && c.pos.dst(pos) < 2.2f) {
                alive = false;
                if (!c.police) g.hitPedestrian();
                break;
            }
        }
    }
}
