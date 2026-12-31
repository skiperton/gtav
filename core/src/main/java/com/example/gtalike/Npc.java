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
