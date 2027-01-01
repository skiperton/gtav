package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

// собаки и кошки: бродят где угодно — по дорогам, тротуарам, газонам
public class Animal {
    public final ModelInstance instance;
    public final Vector3 pos = new Vector3();
    private float heading, speed, changeTimer;

    public Animal(ModelInstance instance, float speed) {
        this.instance = instance;
        this.speed = speed;
        heading = MathUtils.random(MathUtils.PI2);
        changeTimer = MathUtils.random(1, 4);
    }

    public void update(float dt, GtaLikeGame g) {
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
        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, pos.y, pos.z);
    }
}
