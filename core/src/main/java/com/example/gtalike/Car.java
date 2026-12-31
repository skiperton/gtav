package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Car {
    public final ModelInstance instance;
    // поворотники: [0] лев. передний, [1] лев. задний, [2] прав. передний, [3] прав. задний
    public ModelInstance[] inds;
    public final Vector3 pos = new Vector3();
    public float heading, speed;
    public boolean police, occupied;
    public float w = 2.2f, len = 4.6f;   // габариты (нужны для грузовиков и мото)
    public boolean truck, moto;
    public int dir;                      // куда едет ИИ: 0=+Z 1=+X 2=-Z 3
