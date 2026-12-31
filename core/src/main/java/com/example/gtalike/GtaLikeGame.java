package com.example.gtalike;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.util.ArrayList;
import java.util.List;

public class GtaLikeGame implements ApplicationListener {

    public static final int GRID = 13;        // кварталов по стороне
    public static final int CELL = 28;        // метров на квартал
    public static final int ROAD_STEP = 4;    // дорога каждый 4-й ряд
    public static final float WORLD = GRID * CELL;

    public final Array<ModelInstance> statics = new Array<>();
    public final Array<Car> cars = new Array<>();
    public final Array<Npc> npcs = new Array<>();
    public final Array<Vector3> pickups = new Array<>();
    public final Array<ModelInstance> pickupInstances = new Array<>();

    private ModelBatch modelBatch;
    private Environment environment;
    private PerspectiveCamera cam;

    private Model worldModel, playerModel, carModel, policeModel, npcModel, pickupModel;
    public final Player player = new Player();

    public boolean driving;
    public Car currentCar;

    private SpriteBatch hudBatch;
    private ShapeRenderer shapes;
    private BitmapFont font;

    private int money;
    public int wanted;
    private float wantedTimer;
    private String message = "Подойди к машине и нажми E или EXIT";
    private float messageTimer = 6;

    private final Rectangle exitBtn = new Rectangle();
    private int joyPointer = -1;
    private final Vector2 joyCenter = new Vector2();
    private final Vector2 joyVec = new Vector2();
    private boolean exitHeld, eHeld;
    public float turn, move;
    private float spin;
    private static final float JOY_R = 120;
    private final Vector3 tmp = new Vector3();

    @Override
    public void create() {
        modelBatch = new ModelBatch();
        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.65f, 0.65f, 0.7f, 1f));
        environment.add(new DirectionalLight().set(0.7f, 0.7f, 0.65f, -0.4f, -1f, -0.3f));

        cam = new PerspectiveCamera(60, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        cam.near = 0.5f;
        cam.far = 800f;

        buildWorld();

        playerModel = box(new Color(0.25f, 0.45f, 1f, 1f), 1f, 1.8f, 0.8f);
        player.instance = new ModelInstance(playerModel);
        player.pos.set(spawnX(), 0, spawnX());

        carModel = box(new Color(0.9f, 0.75f, 0.1f, 1f), 2.2f, 1.2f, 4.6f);
        policeModel = box(new Color(0.15f, 0.15f, 0.65f, 1f), 2.2f, 1.2f, 4.6f);
        npcModel = box(new Color(0.9f, 0.35f, 0.25f, 1f), 0.8f, 1.7f, 0.7f);
        pickupModel = box(new Color(0.2f, 0.95f, 0.3f, 1f), 1f, 1f, 1f);

        for (int i = 0; i < 14; i++) spawnCar(false);
        for (int i = 0; i < 28; i++) spawnNpc();
        for (int i = 0; i < 10; i++) spawnPickup();

        hudBatch = new SpriteBatch();
        shapes = new ShapeRenderer();
        font = new BitmapFont();
        font.getData().setScale(1.5f);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    private float spawnX() {
        return (4 - GRID / 2) * CELL + CELL / 2f; // центр перекрёстка дорог
    }

    private Model box(Color c, float w, float h, float d) {
        return new ModelBuilder().createBox(w, h, d,
                new Material(ColorAttribute.createDiffuse(c)),
                VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal);
    }

    private void buildWorld() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        List<String> ids = new ArrayList<>();
        List<Vector3> positions = new ArrayList<>();
        Color[] palette = {
                new Color(0.75f, 0.72f, 0.65f, 1), new Color(0.55f, 0.58f, 0.62f, 1),
                new Color(0.45f, 0.50f, 0.55f, 1), new Color(0.70f, 0.55f, 0.45f, 1),
                new Color(0.35f, 0.40f, 0.45f, 1)};

        mb.node().id = "ground";
        mb.part("groundP", GL20.GL_TRIANGLES,
                VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal,
                new Material(ColorAttribute.createDiffuse(new Color(0.16f, 0.16f, 0.18f, 1))))
                .box(WORLD, 1, WORLD);
        ids.add("ground");
        positions.add(new Vector3(0, -0.5f, 0));

        int n = 0;
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (gx % ROAD_STEP == 0 || gz % ROAD_STEP == 0) continue; // дорога
                float x = (gx - GRID / 2) * CELL + CELL / 2f;
                float z = (gz - GRID / 2) * CELL + CELL / 2f;

                mb.node().id = "sw" + n;
                mb.part("swP" + n, GL20.GL_TRIANGLES,
                        VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal,
                        new Material(ColorAttribute.createDiffuse(new Color(0.55f, 0.55f, 0.55f, 1))))
                        .box(CELL - 8, 0.35f, CELL - 8);
                ids.add("sw" + n);
                positions.add(new Vector3(x, 0.17f, z));

                float bh = MathUtils.random(8, 42);
                Color col = palette[MathUtils.random(palette.length - 1)];
                mb.node().id = "b" + n;
                mb.part("bP" + n, GL20.GL_TRIANGLES,
                        VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal,
                        new Material(ColorAttribute.createDiffuse(col)))
                        .box(MathUtils.random(10, CELL - 12), bh, MathUtils.random(10, CELL - 12));
                ids.add("b" + n);
                positions.add(new Vector3(x, bh / 2f, z));
                n++;
            }
        }

        worldModel = mb.end();
        for (int i = 0; i < ids.size(); i++) {
            ModelInstance inst = new ModelInstance(worldModel, ids.get(i));
            inst.transform.setTranslation(positions.get(i));
            statics.add(inst);
        }
    }

    public boolean isBuildingAt(float x, float z) {
        if (Math.abs(x) > WORLD / 2 || Math.abs(z) > WORLD / 2) return true;
        int gx = (int) ((x + WORLD / 2) / CELL);
        int gz = (int) ((z + WORLD / 2) / CELL);
        return gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0;
    }

    public void clampToWorld(Vector3 p) {
        float half = WORLD / 2 - 6;
        p.x = MathUtils.clamp(p.x, -half, half);
        p.z = MathUtils.clamp(p.z, -half, half);
    }

    private Vector3 randomRoadPoint() {
        for (int tries = 0; tries < 50; tries++) {
            int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
            if (gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0) continue;
            float x = (gx - GRID / 2) * CELL + CELL / 2f;
            float z = (gz - GRID / 2) * CELL + CELL / 2f;
            return new Vector3(x + MathUtils.random(-8, 8), 0, z + MathUtils.random(-8, 8));
        }
        return new Vector3(0, 0, 0);
    }

    private void spawnCar(boolean police) {
        Car c = new Car(new ModelInstance(police ? policeModel : carModel), police);
        c.pos.set(randomRoadPoint());
        c.heading = MathUtils.random(0, MathUtils.PI2);
        c.sync();
        cars.add(c);
    }

    private void spawnNpc() {
        Npc n = new Npc(new ModelInstance(npcModel));
        n.pos.set(randomRoadPoint());
        npcs.add(n);
    }

    private void spawnPickup() {
        Vector3 p = randomRoadPoint();
        pickups.add(p);
        pickupInstances.add(new ModelInstance(pickupModel));
    }

    private void handleInput() {
        turn = 0; move = 0;
        if (Gdx.input.isKeyPressed(Input.Keys.A)) turn += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.D)) turn -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.W)) move += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.S)) move -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.E) && !eHeld) toggleCar();
        eHeld = Gdx.input.isKeyPressed(Input.Keys.E);

        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        boolean anyExit = false;

        for (int i = 0; i < 5; i++) {
            if (!Gdx.input.isTouched(i)) continue;
            float x = Gdx.input.getX(i), y = Gdx.input.getY(i);

            if (exitBtn.contains(x, y)) {
                if (!exitHeld) toggleCar();
                exitHeld = true;
                anyExit = true;
                continue;
            }
            if (x < w * 0.55f) {
                if (joyPointer == -1) {
                    joyPointer = i;
                    joyCenter.set(x, y);
                    joyVec.set(0, 0);
                }
                if (joyPointer == i) {
                    joyVec.set(x - joyCenter.x, -(y - joyCenter.y));
                    float len = joyVec.len();
                    if (len > JOY_R) joyVec.scl(JOY_R / len);
                    turn = MathUtils.clamp(-joyVec.x / JOY_R, -1, 1);
                    move = MathUtils.clamp(joyVec.y / JOY_R, -1, 1);
                }
            }
        }
        if (!anyExit) exitHeld = false;
        if (joyPointer != -1 && !Gdx.input.isTouched(joyPointer)) {
            joyPointer = -1;
            joyVec.set(0, 0);
        }
    }

    public void toggleCar() {
        if (driving) {
            currentCar.occupied = false;
            tmp.set(-MathUtils.cos(currentCar.heading), 0, MathUtils.sin(currentCar.heading)).scl(2.5f);
            player.pos.set(currentCar.pos).add(tmp);
            if (isBuildingAt(player.pos.x, player.pos.z)) player.pos.set(currentCar.pos);
            player.pos.y = 0;
            driving = false;
            currentCar = null;
            say("Ты вышел из машины");
        } else {
            Car best = null;
            float bd = 6;
            for (Car c : cars) {
                if (c.police || c.occupied) continue;
                float d = c.pos.dst(player.pos);
                if (d < bd) { bd = d; best = c; }
            }
            if (best != null) {
                best.occupied = true;
                currentCar = best;
                driving = true;
                say("Едем! W — газ, A/D — руль");
            } else {
                say("Рядом нет машины");
            }
        }
    }

    public void hitPedestrian() {
        money = Math.max(0, money - 50);
        wanted = Math.min(3, wanted + 1);
        wantedTimer = 15;
        say("Полиция в розыске!");
    }

    public void busted() {
        say("ПОЙМАЛИ! Розыск сброшен");
        wanted = 0;
        money = Math.max(0, money - 200);
        if (driving) { driving = false; currentCar.occupied = false; currentCar = null; }
        player.pos.set(spawnX(), 0, spawnX());
        for (Car c : cars) c.speed = 0;
    }

    private void say(String s) {
        message = s;
        messageTimer = 3;
    }

    private void update(float dt) {
        if (driving) {
            currentCar.drive(dt, turn, move, this);
            player.pos.set(currentCar.pos);
        } else {
            player.walk(dt, turn, move, this);
        }

        for (Car c : cars) c.update(dt, this);
        for (Npc n : npcs) n.update(dt, this);

        spin += dt * 120;
        for (int i = 0; i < pickups.size; i++) {
            Vector3 p = pickups.get(i);
            if (p.dst2(player.pos) < 9) {
                money += 100;
                say("+100$");
                p.set(randomRoadPoint());
            }
            pickupInstances.get(i).transform.setTranslation(p).rotate(Vector3.Y, spin);
        }

        // розыск: спад и полиция
        wantedTimer -= dt;
        if (wantedTimer <= 0 && wanted > 0) { wanted--; wantedTimer = 12; }
        int policeCount = 0;
        for (Car c : cars) if (c.police) policeCount++;
        while (policeCount < wanted) { spawnCar(true); policeCount++; }
        for (int i = cars.size - 1; i >= 0; i--) {
            Car c = cars.get(i);
            if (c.police && wanted == 0) cars.removeIndex(i);
        }

        // камера за спиной
        float h = driving ? currentCar.heading : player.heading;
        Vector3 target = driving ? currentCar.pos : player.pos;
        float dist = driving ? 9f : 5f, height = driving ? 4.5f : 3f;
        tmp.set(target.x - MathUtils.sin(h) * dist, height, target.z - MathUtils.cos(h) * dist);
        cam.position.lerp(tmp, Math.min(1, dt * 6));
        cam.lookAt(target.x, 1.5f, target.z);
        cam.up.set(0, 1, 0);
        cam.update();
    }

    @Override
    public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        handleInput();
        update(dt);

        Gdx.gl.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        Gdx.gl.glClearColor(0.5f, 0.7f, 0.95f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        modelBatch.begin(cam);
        modelBatch.render(statics, environment);
        modelBatch.render(player.instance, environment);
        for (Car c : cars) modelBatch.render(c.instance, environment);
        for (Npc n : npcs) if (n.alive) modelBatch.render(n.instance, environment);
        for (ModelInstance m : pickupInstances) modelBatch.render(m, environment);
        modelBatch.end();

        drawHud();
    }

    private void drawHud() {
        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        if (joyPointer != -1) {
            shapes.setColor(1, 1, 1, 0.25f);
            shapes.circle(joyCenter.x, h - joyCenter.y, JOY_R);
            shapes.setColor(1, 1, 1, 0.6f);
            shapes.circle(joyCenter.x + joyVec.x, h - joyCenter.y + joyVec.y, 45);
        }

        shapes.setColor(driving ? 0.9f : 0.4f, driving ? 0.3f : 0.7f, 0.3f, 0.6f);
        shapes.rect(exitBtn.x, h - exitBtn.y - exitBtn.height, exitBtn.width, exitBtn.height);

        int size = 200;
        float mx = w - size - 30, my = 30;
        shapes.setColor(0, 0, 0, 0.45f);
        shapes.rect(mx, my, size, size);
        shapes.setColor(1, 1, 0.2f, 0.9f);
        dot(player.pos, mx, my, size, 4);
        shapes.setColor(0.5f, 0.5f, 0.5f, 0.9f);
        for (Car c : cars) if (!c.police) dot(c.pos, mx, my, size, 2.5f);
        shapes.setColor(1, 0.2f, 0.2f, 0.9f);
        for (Car c : cars) if (c.police) dot(c.pos, mx, my, size, 3);
        shapes.setColor(1, 1, 1, 0.9f);
        for (Npc n : npcs) if (n.alive) dot(n.pos, mx, my, size, 2);
        shapes.setColor(0.2f, 1, 0.3f, 1);
        for (Vector3 p : pickups) dot(p, mx, my, size, 3);
        shapes.end();

        hudBatch.begin();
        font.draw(hudBatch, "$ " + money, 35, h - 35);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < wanted; i++) sb.append("* ");
        font.draw(hudBatch, sb.toString(), 35, h - 80);
        if (driving)
            font.draw(hudBatch, Math.abs((int) (currentCar.speed * 3.6f)) + " км/ч", w / 2f - 60, 60);
        if (messageTimer > 0) {
            font.draw(hudBatch, message, 35, 180);
            messageTimer -= Gdx.graphics.getDeltaTime();
        }
        font.draw(hudBatch, driving ? "EXIT" : "E", exitBtn.x + 48, 115);
        hudBatch.end();
    }

    private void dot(Vector3 p, float mx, float my, int size, float r) {
        float u = (p.x + WORLD / 2) / WORLD;
        float v = (p.z + WORLD / 2) / WORLD;
        shapes.circle(mx + u * size, my + (1 - v) * size, r);
    }

    @Override
    public void resize(int width, int height) {
        cam.viewportWidth = width;
        cam.viewportHeight = height;
        cam.update();
        exitBtn.set(width - 170, height - 170, 140, 140);
    }

    @Override public void pause() { }
    @Override public void resume() { }

    @Override
    public void dispose() {
        modelBatch.dispose();
        hudBatch.dispose();
        shapes.dispose();
        font.dispose();
        worldModel.dispose();
        playerModel.dispose();
        carModel.dispose();
        policeModel.dispose();
        npcModel.dispose();
        pickupModel.dispose();
    }
}
