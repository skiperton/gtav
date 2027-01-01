package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

// разрушаемый объект города: дерево, столб, светофор, знак
public class Prop {
    public static final int TREE = 0, LAMP = 1, LIGHT = 2, SIGN = 3;

    public final ModelInstance instance;
    public final int type;
    public final Vector3 pos = new Vector3();
    public float r;          // радиус столкновения
    public boolean alive = true;

    public Prop(ModelInstance instance, int type, float x, float z, float r) {
        this.instance = instance;
        this.type = type;
        this.pos.set(x, 0, z);
        this.r = r;
        instance.transform.setTranslation(x, 0, z);
    }

    // уронить: падает в сторону от того, кто врезался (dx, dz — от бьющего к объекту)
    public void knockDown(float dx, float dz) {
        if (!alive) return;
        alive = false;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 0.001f) { dx = 1; d = 1; }
        float fx = dx / d, fz = dz / d;
        instance.transform.setToRotation(new Vector3(fz, 0, -fx), 90f + MathUtils.random(-12, 12));
        instance.transform.setTranslation(pos.x, 0, pos.z);
    }
}
