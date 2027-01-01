package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Player {
    public final Vector3 pos = new Vector3();
    public float heading;
    public ModelInstance instance;

    private Node legL, legR, armL, armR;
    private float phase;

    // вызвать один раз после создания instance
    public void bind() {
        legL = instance.getNode("legL", true);
        legR = instance.getNode("legR", true);
        armL = instance.getNode("armL", true);
        armR = instance.getNode("armR", true);
    }

    // движение относительно камеры: dirX/dirZ — направление в мире,
    // power 0..1 — сила тяги джойстика. Персонаж сам разворачивается в сторону движения
    public void walk(float dt, float dirX, float dirZ, float power, GtaLikeGame g) {
        float len = (float) Math.sqrt(dirX * dirX + dirZ * dirZ);
        float sp = 0;
        float dx = 0, dz = 0;
        if (len > 0.08f && power > 0.04f) {
            dx = dirX / len;
            dz = dirZ / len;
            sp = 4.5f + 5.5f * Math.min(1f, power); // от 4,5 до 10 м/с по силе тяги
            // плавный разворот в сторону движения
            float target = MathUtils.atan2(dx, dz);
            float diff = target - heading;
            while (diff > MathUtils.PI) diff -= MathUtils.PI2;
            while (diff < -MathUtils.PI) diff += MathUtils.PI2;
            heading += Math.signum(diff) * Math.min(Math.abs(diff), 9f * dt);
        }

        if (sp > 0.01f) {
            float nx = pos.x + dx * sp * dt;
            float nz = pos.z + dz * sp * dt;
            if (g.collides(nx, nz, 0.5f)) {
                // скольжение вдоль стены: шаг по одной оси всё равно разрешаем
                if (!g.collides(nx, pos.z, 0.5f)) pos.x = nx;
                else if (!g.collides(pos.x, nz, 0.5f)) pos.z = nz;
            } else {
                pos.x = nx;
                pos.z = nz;
            }
        }
        g.clampToWorld(pos);

        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, 0, pos.z);

        phase += sp * dt * 2.0f;
        float swing = MathUtils.sin(phase) * 0.55f;
        if (legL != null) {
            legL.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);
            legR.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
            armL.rotation.setFromAxis(Vector3.X, -swing * MathUtils.radiansToDegrees);
            armR.rotation.setFromAxis(Vector3.X, swing * MathUtils.radiansToDegrees);
        }
    }
}
