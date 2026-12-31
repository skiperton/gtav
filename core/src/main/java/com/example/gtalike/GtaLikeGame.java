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
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.util.ArrayList;
import java.util.List;

public class GtaLikeGame implements ApplicationListener {

    public static final int GRID = 13;
    public static final int CELL = 28;
    public static final int ROAD_STEP = 4;
    public static final float WORLD = GRID * CELL;

    public final Array<ModelInstance> statics = new Array<>();
    public final Array<Car> cars = new Array<>();
    public final Array<Npc> npcs = new Array<>();
    public final Array<Vector3> pickups = new Array<>();
    public final Array<ModelInstance> pickupInstances = new Array<>();
    // дома: cx, cz, halfWidth, halfDepth, height
    public final Array<float[]> buildingRects = new Array<>();
    // зебры: x, z, axis (0 — через вертикальную дорогу, 1 — через горизонтальную)
    public final Array<float[]> zebras = new Array<>();

    private ModelBatch modelBatch;
    private Environment environment;
    private PerspectiveCamera cam;

    private Model worldModel, windowsModel, markingModel;
    private Model[] carModels;
    private Model[] humanoidModels;
    private Model policeModel, truckModel, motoModel, scooterModel, sigModel, pickupModel;
    public final Player player = new Player();

    public boolean driving;
    public Car currentCar;

    private SpriteBatch hudBatch;
    private ShapeRenderer shapes;
    private BitmapFont font;

    private int money;
    public int wanted;
    private float wantedTimer;
    private float blinkT; // общий таймер мигания поворотников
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

        // легковые: седан, хэтчбек, фургон, спорткар, внедорожник, такси
        carModels = new Model[]{
                carModel(new Color(0.85f, 0.15f, 0.12f, 1), 2.2f, 1.2f, 4.6f, false),
                carModel(new Color(0.12f, 0.5f, 0.9f, 1), 2.0f, 1.35f, 4.0f, false),
                carModel(new Color(0.95f, 0.95f, 0.95f, 1), 2.3f, 1.7f, 5.2f, false),
                carModel(new Color(0.13f, 0.13f, 0.16f, 1), 2.1f, 1.0f, 4.4f, false),
                carModel(new Color(0.3f, 0.62f, 0.3f, 1), 2.3f, 1.7f, 5.0f, false),
                carModel(new Color(0.95f, 0.8f, 0.1f, 1), 2.2f, 1.25f, 4.5f, false)
        };
        policeModel = carModel(new Color(0.12f, 0.12f, 0.6f, 1), 2.2f, 1.2f, 4.6f, true);
        truckModel = buildTruck();
        motoModel = buildMoto(new Color(0.8f, 0.15f, 0.15f, 1), false);
        scooterModel = buildMoto(new Color(0.2f, 0.75f, 0.9f, 1), true);
        sigModel = box(new Color(1f, 0.55f, 0.05f, 1), 0.26f, 0.14f, 0.14f);

        // варианты пешеходов: разные рубашки и брюки
        humanoidModels = new Model[8];
        for (int i = 0; i < humanoidModels.length; i++) {
            Color shirt = new Color(MathUtils.random(0.2f, 0.95f),
                    MathUtils.random(0.2f, 0.95f), MathUtils.random(0.2f, 0.95f), 1);
            Color pants = new Color(MathUtils.random(0.05f, 0.4f),
                    MathUtils.random(0.05f, 0.4f), MathUtils.random(0.15f, 0.5f), 1);
            humanoidModels[i] = humanoid(shirt, pants);
        }

        // игрок: синяя рубашка, джинсы
        player.instance = new ModelInstance(humanoid(new Color(0.25f, 0.45f, 1f, 1),
                new Color(0.2f, 0.25f, 0.45f, 1)));
        player.bind();
        player.pos.set(spawnX(), 0, spawnX());

        pickupModel = box(new Color(0.2f, 0.95f, 0.3f, 1), 1f, 1f, 1f);

        for (int i = 0; i < 18; i++) spawnCar(false);
        for (int i = 0; i < 60; i++) spawnNpc();
        for (int i = 0; i < 10; i++) spawnPickup();

        hudBatch = new SpriteBatch();
        shapes = new ShapeRenderer();
        font = new BitmapFont();
        font.getData().setScale(1.5f);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    private float spawnX() {
        return (4 - GRID / 2) * CELL + CELL / 2f;
    }

    public static float cellCenter(int i) {
        return (i - GRID / 2) * CELL + CELL / 2f;
    }

    private Model box(Color c, float w, float h, float d) {
        return new ModelBuilder().createBox(w, h, d,
                new Material(ColorAttribute.createDiffuse(c)),
                VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal);
    }

    private Material mat(Color c) {
        return new Material(ColorAttribute.createDiffuse(c));
    }

    private static final short ATTR =
            VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;

    // человечек: туловище, голова с волосами, качающиеся руки и ноги
    private Model humanoid(Color shirt, Color pants) {
        Color skin = new Color(0.85f, 0.65f, 0.5f, 1);
        Color hair = new Color(0.15f, 0.1f, 0.08f, 1);
        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        mb.node().translation.set(0, 1.17f, 0);
        mb.part("torso", GL20.GL_TRIANGLES, ATTR, mat(shirt)).box(0.5f, 0.66f, 0.28f);

        mb.node().translation.set(0, 1.68f, 0);
        mb.part("head", GL20.GL_TRIANGLES, ATTR, mat(skin)).box(0.32f, 0.32f, 0.28f);

        mb.node().translation.set(0, 1.84f, -0.02f);
        mb.part("hair", GL20.GL_TRIANGLES, ATTR, mat(hair)).box(0.34f, 0.12f, 0.3f);

        for (int s = -1; s <= 1; s += 2) {
            mb.node().id = s < 0 ? "legL" : "legR";
            mb.node().translation.set(s * 0.14f, 0.85f, 0);
            MeshPartBuilder lp = mb.part("leg", GL20.GL_TRIANGLES, ATTR, mat(pants));
            lp.setVertexTransform(new Matrix4().translate(0, -0.43f, 0));
            lp.box(0.2f, 0.86f, 0.24f);
            lp.setVertexTransform(new Matrix4());

            mb.node().id = s < 0 ? "armL" : "armR";
            mb.node().translation.set(s * 0.33f, 1.42f, 0);
            MeshPartBuilder ap = mb.part("arm", GL20.GL_TRIANGLES, ATTR, mat(shirt));
            ap.setVertexTransform(new Matrix4().translate(0, -0.32f, 0));
            ap.box(0.14f, 0.64f, 0.18f);
            ap.setVertexTransform(new Matrix4());
        }
        return mb.end();
    }

    // легковая машина: кузов, кабина, колёса, фары, стопы; у полиции — мигалки
    private Model carModel(Color body, float w, float h, float d, boolean police) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float y0 = 0.55f;

        mb.node().translation.set(0, y0 + h / 2, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(body)).box(w, h, d);

        Color glass = new Color(0.15f, 0.2f, 0.28f, 1);
        mb.node().translation.set(0, y0 + h + 0.28f, -d * 0.06f);
        mb.part("cabin", GL20.GL_TRIANGLES, ATTR, mat(glass)).box(w - 0.45f, 0.55f, d * 0.42f);

        Color wheel = new Color(0.07f, 0.07f, 0.07f, 1);
        float wx = w / 2 - 0.1f, wz = d / 2 - 0.7f;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                mb.node().translation.set(sx * wx, 0.35f, sz * wz);
                mb.part("wheel", GL20.GL_TRIANGLES, ATTR, mat(wheel)).box(0.3f, 0.7f, 0.7f);
            }
        }

        Color headlight = new Color(1f, 0.95f, 0.75f, 1);
        Color taillight = new Color(0.9f, 0.1f, 0.1f, 1);
        float ly = y0 + h * 0.55f;
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.45f), ly, d / 2 + 0.05f);
            mb.part("hl", GL20.GL_TRIANGLES, ATTR, mat(headlight)).box(0.32f, 0.18f, 0.12f);
            mb.node().translation.set(s * (w / 2 - 0.45f), ly, -d / 2 - 0.05f);
            mb.part("tl", GL20.GL_TRIANGLES, ATTR, mat(taillight)).box(0.32f, 0.18f, 0.12f);
        }

        if (police) {
            mb.node().translation.set(-0.32f, y0 + h + 0.68f, 0);
            mb.part("pl1", GL20.GL_TRIANGLES, ATTR,
                    mat(new Color(0.95f, 0.1f, 0.1f, 1))).box(0.55f, 0.2f, 0.45f);
            mb.node().translation.set(0.32f, y0 + h + 0.68f, 0);
            mb.part("pl2", GL20.GL_TRIANGLES, ATTR,
                    mat(new Color(0.1f, 0.2f, 0.95f, 1))).box(0.55f, 0.2f, 0.45f);
        }
        return mb.end();
    }

    // грузовик: кабина со стеклом, высокий кузов, шесть колёс
    private Model buildTruck() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float w = 2.6f, len = 8.5f;

        mb.node().translation.set(0, 1.6f, len / 2 - 1.4f);
        mb.part("cab", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.15f, 0.35f, 0.65f, 1)))
                .box(w, 2.2f, 2.6f);

        mb.node().translation.set(0, 2.2f, len / 2 - 0.2f);
        mb.part("glass", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.15f, 0.2f, 0.28f, 1)))
                .box(w - 0.5f, 1.0f, 0.2f);

        mb.node().translation.set(0, 1.9f, -1.2f);
        mb.part("cargo", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.85f, 0.85f, 0.88f, 1)))
                .box(w, 2.6f, 5.6f);

        Color wheel = new Color(0.07f, 0.07f, 0.07f, 1);
        float wx = w / 2 - 0.15f;
        float[] wz = {len / 2 - 1.3f, -len / 2 + 1.0f, -len / 2 + 2.4f};
        for (float z : wz) {
            for (int s = -1; s <= 1; s += 2) {
                mb.node().translation.set(s * wx, 0.55f, z);
                mb.part("wheel", GL20.GL_TRIANGLES, ATTR, mat(wheel)).box(0.4f, 1.1f, 1.1f);
            }
        }

        Color headlight = new Color(1f, 0.95f, 0.75f, 1);
        Color taillight = new Color(0.9f, 0.1f, 0.1f, 1);
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.5f), 1.2f, len / 2 + 0.05f);
            mb.part("hl", GL20.GL_TRIANGLES, ATTR, mat(headlight)).box(0.4f, 0.25f, 0.12f);
            mb.node().translation.set(s * (w / 2 - 0.5f), 1.2f, -len / 2 - 0.05f);
            mb.part("tl", GL20.GL_TRIANGLES, ATTR, mat(taillight)).box(0.4f, 0.25f, 0.12f);
        }
        return mb.end();
    }

    // мотоцикл или самокат: колёса, руль, сиденье, всадник, фара
    private Model buildMoto(Color c, boolean scooter) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float len = scooter ? 1.8f : 2.3f;

        mb.node().translation.set(0, scooter ? 0.55f : 0.7f, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(c))
                .box(0.4f, scooter ? 0.5f : 0.55f, len * 0.7f);

        mb.node().translation.set(0, scooter ? 0.85f : 0.95f, -0.3f);
        mb.part("seat", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.12f, 0.12f, 0.12f, 1)))
                .box(0.36f, 0.16f, scooter ? 0.5f : 0.8f);

        mb.node().translation.set(0, scooter ? 1.0f : 1.05f, len * 0.32f);
        mb.part("bar", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.25f, 0.25f, 0.28f, 1)))
                .box(0.65f, 0.08f, 0.1f);

        Color wheel = new Color(0.07f, 0.07f, 0.07f, 1);
        float wr = scooter ? 0.28f : 0.34f;
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(0, wr, s * (len / 2 - 0.15f));
            mb.part("wheel", GL20.GL_TRIANGLES, ATTR, mat(wheel)).box(0.16f, wr * 2, wr * 2);
        }

        mb.node().translation.set(0, scooter ? 1.35f : 1.5f, -0.25f);
        mb.part("rider", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.85f, 0.65f, 0.5f, 1)))
                .box(0.4f, 0.6f, 0.25f);
        mb.node().translation.set(0, scooter ? 1.8f : 1.95f, -0.25f);
        mb.part("riderHead", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.2f, 0.55f, 0.9f, 1)))
                .box(0.26f, 0.28f, 0.26f);

        mb.node().translation.set(0, scooter ? 0.8f : 0.9f, len / 2 - 0.05f);
        mb.part("hl", GL20.GL_TRIANGLES, ATTR, mat(new Color(1f, 0.95f, 0.75f, 1)))
                .box(0.2f, 0.12f, 0.1f);
        return mb.end();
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
        Color asphalt = new Color(0.25f, 0.25f, 0.27f, 1);
        Color lineYellow = new Color(0.9f, 0.75f, 0.15f, 1);
        Color lineWhite = new Color(0.85f, 0.85f, 0.85f, 1);

        mb.node().id = "ground";
        mb.part("groundP", GL20.GL_TRIANGLES, ATTR, mat(asphalt)).box(WORLD, 1, WORLD);
        ids.add("ground");
        positions.add(new Vector3(0, -0.5f, 0));

        // зебры у перекрёстков: данные для пешеходов и для отрисовки
        zebras.clear();
        for (int ix = 0; ix < GRID; ix += ROAD_STEP) {
            for (int iz = 0; iz < GRID; iz += ROAD_STEP) {
                if (iz + 1 < GRID) zebras.add(new float[]{cellCenter(ix), cellCenter(iz + 1), 0});
                if (iz >= ROAD_STEP) zebras.add(new float[]{cellCenter(ix), cellCenter(iz - 1), 0});
                if (ix + 1 < GRID) zebras.add(new float[]{cellCenter(ix + 1), cellCenter(iz), 1});
                if (ix >= ROAD_STEP) zebras.add(new float[]{cellCenter(ix - 1), cellCenter(iz), 1});
            }
        }

        // разметка сегментами между перекрёстками: на перекрёстках линий нет.
        // Вся разметка — две модели (жёлтая и белая), по одному draw call на цвет
        ModelBuilder mk = new ModelBuilder();
        mk.begin();
        MeshPartBuilder yb = mk.part("markY", GL20.GL_TRIANGLES, ATTR, mat(lineYellow));
        MeshPartBuilder markW = mk.part("markW", GL20.GL_TRIANGLES, ATTR, mat(lineWhite));

        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            float rx = cellCenter(gx);
            for (int gz = 0; gz < GRID; gz++) {
                if (gz % ROAD_STEP == 0) continue; // перекрёсток — без разметки
                float cz2 = cellCenter(gz);
                yb.setVertexTransform(new Matrix4().translate(rx, 0.03f, cz2));
                yb.box(0.4f, 0.06f, CELL);
                for (int s = -1; s <= 1; s += 2) {
                    markW.setVertexTransform(new Matrix4().translate(rx + s * 12.5f, 0.035f, cz2));
                    markW.box(0.3f, 0.05f, CELL);
                }
            }
        }
        for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
            float rz = cellCenter(gz);
            for (int gx = 0; gx < GRID; gx++) {
                if (gx % ROAD_STEP == 0) continue;
                float cx2 = cellCenter(gx);
                yb.setVertexTransform(new Matrix4().translate(cx2, 0.03f, rz));
                yb.box(CELL, 0.06f, 0.4f);
                for (int s = -1; s <= 1; s += 2) {
                    markW.setVertexTransform(new Matrix4().translate(cx2, 0.035f, rz + s * 12.5f));
                    markW.box(CELL, 0.05f, 0.3f);
                }
            }
        }
        // зебры: белые полосы поперёк проезжей части
        for (float[] z : zebras) {
            if (z[2] == 0) {
                for (float x = z[0] - 10; x <= z[0] + 10.01f; x += 2f) {
                    markW.setVertexTransform(new Matrix4().translate(x, 0.035f, z[1]));
                    markW.box(0.8f, 0.05f, 2.6f);
                }
            } else {
                for (float zo = z[1] - 10; zo <= z[1] + 10.01f; zo += 2f) {
                    markW.setVertexTransform(new Matrix4().translate(z[0], 0.035f, zo));
                    markW.box(2.6f, 0.05f, 0.8f);
                }
            }
        }
        markingModel = mk.end();
        statics.add(new ModelInstance(markingModel));

        int n = 0;
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (gx % ROAD_STEP == 0 || gz % ROAD_STEP == 0) continue;
                float x = cellCenter(gx);
                float z = cellCenter(gz);

                mb.node().id = "sw" + n;
                mb.part("swP" + n, GL20.GL_TRIANGLES, ATTR,
                        mat(new Color(0.62f, 0.62f, 0.6f, 1))).box(CELL - 8, 0.35f, CELL - 8);
                ids.add("sw" + n);
                positions.add(new Vector3(x, 0.17f, z));

                float bw = MathUtils.random(10, CELL - 12);
                float bd = MathUtils.random(10, CELL - 12);
                float bh = MathUtils.random(8, 42);
                Color col = palette[MathUtils.random(palette.length - 1)];
                mb.node().id = "b" + n;
                mb.part("bP" + n, GL20.GL_TRIANGLES, ATTR, mat(col)).box(bw, bh, bd);
                ids.add("b" + n);
                positions.add(new Vector3(x, bh / 2f, z));

                buildingRects.add(new float[]{x, z, bw / 2f, bd / 2f, bh});
                n++;
            }
        }

        worldModel = mb.end();
        for (int i = 0; i < ids.size(); i++) {
            ModelInstance inst = new ModelInstance(worldModel, ids.get(i));
            inst.transform.setTranslation(positions.get(i));
            statics.add(inst);
        }

        buildWindows();
    }

    // все окна города — в одну модель, один draw call
    private void buildWindows() {
        ModelBuilder wb = new ModelBuilder();
        wb.begin();
        Material winMat = mat(new Color(0.55f, 0.78f, 0.95f, 1));
        int wi = 0;
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            float cx = b[0], cz = b[1], hw = b[2], hd = b[3], bh = b[4];
            int cols = MathUtils.clamp((int) (hw * 2 / 5f), 1, 3);
            int floors = MathUtils.clamp((int) (bh / 7f), 1, 5);
            float sx = hw * 2 / (cols + 1);
            float sz = hd * 2 / (cols + 1);
            for (int f = 0; f < floors; f++) {
                float y = 2.4f + f * 4f;
                if (y + 1.2f > bh - 0.5f) break;
                for (int j = 0; j < cols; j++) {
                    float ox = (j - (cols - 1) / 2f) * sx;
                    float oz = (j - (cols - 1) / 2f) * sz;
                    wb.node().translation.set(cx + ox, y, cz + hd + 0.08f);
                    wb.part("wP" + wi++, GL20.GL_TRIANGLES, ATTR, winMat).box(1.5f, 2.0f, 0.15f);
                    wb.node().translation.set(cx + ox, y, cz - hd - 0.08f);
                    wb.part("wP" + wi++, GL20.GL_TRIANGLES, ATTR, winMat).box(1.5f, 2.0f, 0.15f);
                    wb.node().translation.set(cx + hw + 0.08f, y, cz + oz);
                    wb.part("wP" + wi++, GL20.GL_TRIANGLES, ATTR, winMat).box(0.15f, 2.0f, 1.5f);
                    wb.node().translation.set(cx - hw - 0.08f, y, cz + oz);
                    wb.part("wP" + wi++, GL20.GL_TRIANGLES, ATTR, winMat).box(0.15f, 2.0f, 1.5f);
                }
            }
        }
        windowsModel = wb.end();
        statics.add(new ModelInstance(windowsModel));
    }

    private Vector3 randomRoadPoint() {
        for (int tries = 0; tries < 50; tries++) {
            int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
            if (gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0) continue;
            return new Vector3(cellCenter(gx) + MathUtils.random(-8, 8), 0,
                    cellCenter(gz) + MathUtils.random(-8, 8));
        }
        return new Vector3(0, 0, 0);
    }
    // столкновение с домами: точка + радиус против прямоугольников домов
    public boolean collides(float x, float z, float r) {
        if (Math.abs(x) > WORLD / 2 - 2 || Math.abs(z) > WORLD / 2 - 2) return true;
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (Math.abs(x - b[0]) < b[2] + r && Math.abs(z - b[1]) < b[3] + r) return true;
        }
        return false;
    }

    public void clampToWorld(Vector3 p) {
        float half = WORLD / 2 - 6;
        p.x = MathUtils.clamp(p.x, -half, half);
        p.z = MathUtils.clamp(p.z, -half, half);
    }

    // спавн случайной машины: легковая, грузовик, мотоцикл или самокат
    private void spawnCar(boolean police) {
        Car c;
        if (police) {
            c = new Car(new ModelInstance(policeModel), true);
            c.w = 2.2f;
            c.len = 4.6f;
        } else {
            int r = MathUtils.random(9);
            if (r < 6) {                       // легковые
                Model m = carModels[r];
                c = new Car(new ModelInstance(m), false);
                switch (r) {
                    case 1: c.w = 2.0f; c.len = 4.0f; break;
                    case 2: c.w = 2.3f; c.len = 5.2f; break;
                    case 3: c.w = 2.1f; c.len = 4.4f; break;
                    case 4: c.w = 2.3f; c.len = 5.0f; break;
                    default: c.w = 2.2f; c.len = 4.6f;
                }
            } else if (r == 6) {               // грузовик
                c = new Car(new ModelInstance(truckModel), false);
                c.truck = true;
                c.w = 2.6f;
                c.len = 8.5f;
            } else if (r == 7) {               // мотоцикл
                c = new Car(new ModelInstance(motoModel), false);
                c.moto = true;
                c.w = 0.9f;
                c.len = 2.3f;
            } else {                           // самокат
                c = new Car(new ModelInstance(scooterModel), false);
                c.moto = true;
                c.w = 0.9f;
                c.len = 1.8f;
            }
        }

        // ставим на дорогу в свою полосу и выбираем направление
        int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
        if (gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0) gz = (gz / ROAD_STEP) * ROAD_STEP;
        float x = cellCenter(gx), z = cellCenter(gz);
        c.setDir(MathUtils.random(3));
        if (c.dir == 0) { x += -6; }
        else if (c.dir == 2) { x += 6; }
        else if (c.dir == 1) { z += 6; }
        else { z += -6; }
        c.pos.set(x, 0, z);
        c.sync();

        // 4 огонька поворотников
        c.sigs = new ModelInstance[4];
        for (int i = 0; i < 4; i++) {
            c.sigs[i] = new ModelInstance(sigModel);
        }
        cars.add(c);
    }
