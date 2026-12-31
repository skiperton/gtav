package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Player {
    public final Vector3 pos = new Vector3();
    public float heading;
    public ModelInstance instance;

    public void walk(float dt, float turn, float move, GtaLikeGame g) {
        if (Math.abs(turn) > 0.05f) heading += turn * 2.8f * dt;
        if (Math.abs(move) > 0.05f) {
            float sp = move > 0 ? 7 : 3.5f;
            float ox = pos.x, oz = pos.z;
            pos.x += MathUtils.sin(heading) * move * sp * dt;
            pos.z += MathUtils.cos(heading) * move * sp * dt;
            if (g.collides(pos.x, pos.z, 0.6f)) { pos.x = ox; pos.z = oz; }
        }
        g.clampToWorld(pos);
        instance.transform.setTranslation(pos.x, 0, pos.z)
                .rotate(Vector3.Y, heading * MathUtils.radiansToDegrees);
    }
}
