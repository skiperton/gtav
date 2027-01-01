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

    public void walk(float dt, float turn, float move, GtaLikeGame g) {
        // джойстик вправо (turn > 0) — поворот вправо на экране: heading уменьшается,
        // знак тот же, что у руля машины (heading -= steer)
        if (Math.abs(turn) > 0.05f) heading -= turn * 2.8f * dt;

        float sp = 0;
        if (move > 0.05f) sp = move > 0.85f ? 10f : 7f;
        else if (move < -0.05f) sp = 3.5f;

        if (Math.abs(sp) > 0.01f) {
            float ox = pos.x, oz = pos.z;
            pos.x += MathUtils.sin(heading) * move * sp * dt;
            pos.z += MathUtils.cos(heading) * move * sp * dt;
            if (g.collides(pos.x, pos.z, 0.5f)) { pos.x = ox; pos.z = oz; }
        }
        g.clampToWorld(pos);

        // трансформация строится с нуля каждый кадр — вращение больше не накапливается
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
