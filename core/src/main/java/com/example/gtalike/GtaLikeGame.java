package com.example.gtalike;

import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.utils.Align;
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
import com.badlogic.gdx.utils.ObjectMap;

import java.util.ArrayList;
import java.util.List;

public class GtaLikeGame implements ApplicationListener {

    // мир втрое больше: 39 клеток по 28 метров
    public static final int GRID = 39;
    public static final int CELL = 28;
    public static final int ROAD_STEP = 4;
    public static final float WORLD = GRID * CELL;

    public final Array<ModelInstance> statics = new Array<>();
    public final Array<Car> cars = new Array<>();
    public final Array<Npc> npcs = new Array<>();
    public final Array<Prop> props = new Array<>();
    public final Array<ModelInstance> bloods = new Array<>();
    private Model bloodModel;
    public final Array<Vector3> pickups = new Array<>();
    public final Array<ModelInstance> pickupInstances = new Array<>();
    // дома: cx, cz, halfWidth, halfDepth, height
    public final Array<float[]> buildingRects = new Array<>();
    // зебры: x, z, axis (0 — через вертикальную дорогу, 1 — через горизонтальную)
    public final Array<float[]> zebras = new Array<>();
    // парки и скверы: x, z, half
    public final Array<float[]> parkRects = new Array<>();
    // фонтаны: x, z, half — по ним можно ходить
    public final Array<float[]> fountainRects = new Array<>();
    private final boolean[][] parkGrid = new boolean[GRID][GRID];

    private ModelBatch modelBatch;
    private Environment environment;
    private PerspectiveCamera cam;
    private final Array<Model> markingModels = new Array<>();
    private Model[] carModels;
    private Model[] humanoidModels;
    private Model policeModel, truckModel, motoModel, scooterModel, sigModel, pickupModel;
    private Model treeModel, poleModel, lightModel, signModel;
    // сменные линзы светофоров
    private Model lensR, lensY, lensG;
    private final Array<ModelInstance[]> lightLens = new Array<>();
    public final Player player = new Player();

    public boolean driving;
    public Car currentCar;
    public boolean firstPerson;
    private boolean fHeld, cornerHeld;

    private SpriteBatch hudBatch;
    private ShapeRenderer shapes;
    private BitmapFont font;

    private int money;
    public int wanted;
    private float wantedTimer;
    private float blinkT; // общий таймер мигания поворотников
    private String crashText;
    private Node pLegL, pLegR, pArmL, pArmR;
    private boolean playerNodesSearched;
    private float walkPhase;
    private final Vector3 lastPos = new Vector3();
    private String message = "Подойди к машине и нажми E или EXIT";
    private float messageTimer = 6;
    private String bigMessage;
    private float bigMessageTimer;
    private final ObjectMap<Npc, Node[]> npcNodes = new ObjectMap<>();

    private Sound citySound, engineSound;
    private long cityId = -1, engineId = -1;
    private Sound sirenSound, clickSound, brakeSound;
    private long sirenId = -1;
    private boolean prevBlink;
    private float brakeCd;

    // карта мира на весь экран: открыта — игра на паузе
    private boolean mapOpen, mapTapHeld;
    // кнопка E видна только когда рядом есть машина
    private boolean eVisible;

    // заставка: 0 проявление, 1 персонаж машет, 2 заголовок, 3 кнопка, 4 старт
    private boolean intro = true;
    private int introPhase;
    private float introT, goT;
    private boolean goHeld;
    private final Rectangle goBtn = new Rectangle();
    private final Rectangle zoomBtn = new Rectangle();
    private int zoomStep;      // шаги зума карты: +20% за тап
    private boolean[] lensOn;  // какие светофоры ещё живы
    private int lightCount;

    public final Array<Animal> animals = new Array<>();
    private Model dogModel, catModel;
    public final Array<float[]> policeStations = new Array<>(); // x, z, half
    private float mapPanX, mapPanY;          // сдвиг карты пальцем
    private float mapTouchStartX, mapTouchStartY;
    private boolean mapDragging;
    private float overspeedT;                // сколько секунд превышаем на мото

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
        try {
            safeCreate();
        } catch (Throwable t) {
            crashText = trace(t);
        }
    }

    private static String trace(Throwable t) {
        StringBuilder sb = new StringBuilder(t.toString());
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < st.length && i < 18; i++) sb.append('\n').append(st[i]);
        return sb.toString();
    }

    private void safeCreate() {
        modelBatch = new ModelBatch();
        environment = new Environment();
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight, 0.65f, 0.65f, 0.7f, 1f));
        environment.add(new DirectionalLight().set(0.7f, 0.7f, 0.65f, -0.4f, -1f, -0.3f));

        cam = new PerspectiveCamera(60, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        cam.near = 0.5f;
        cam.far = 400f;

        buildWorld();
        placeProps();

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
        // точка заставки: тротуар перед ближайшим домом
        float[] nb = buildingRects.size > 0 ? buildingRects.get(0) : null;
        float bd2 = Float.MAX_VALUE;
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            float d2 = (b[0] - player.pos.x) * (b[0] - player.pos.x)
                    + (b[1] - player.pos.z) * (b[1] - player.pos.z);
            if (d2 < bd2) { bd2 = d2; nb = b; }
        }
        if (nb != null) player.pos.set(nb[0], 0, nb[1] + nb[3] + 2.5f);
        player.pos.y = groundY(player.pos.x, player.pos.z);
        player.instance.transform.setTranslation(player.pos);

        pickupModel = box(new Color(0.2f, 0.95f, 0.3f, 1), 1f, 1f, 1f);
        dogModel = buildAnimal(new Color(0.75f, 0.6f, 0.4f, 1), 1.0f);
        catModel = buildAnimal(new Color(0.8f, 0.8f, 0.85f, 1), 0.6f);
        for (int i = 0; i < 18; i++) spawnAnimal(MathUtils.random() < 0.5f);

        // мир большой — транспорта и людей много, плюс дежурные патрули
        for (int i = 0; i < 95; i++) spawnCar(false);
        for (int i = 0; i < 2; i++) spawnCar(true);
        for (int i = 0; i < 150; i++) spawnNpc();
        for (int i = 0; i < 20; i++) spawnPickup();

        hudBatch = new SpriteBatch();
        shapes = new ShapeRenderer();
        font = makeFont(48);
        font.getData().setScale(1.5f);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        // звук: генерируем при первом запуске, дальше играем готовый
        citySound = null; engineSound = null;
        sirenSound = null; clickSound = null; brakeSound = null;
        try {
            SoundGen.ensureSounds();
            citySound = Gdx.audio.newSound(Gdx.files.local("city.wav"));
            engineSound = Gdx.audio.newSound(Gdx.files.local("engine.wav"));
            sirenSound = Gdx.audio.newSound(Gdx.files.local("siren.wav"));
            clickSound = Gdx.audio.newSound(Gdx.files.local("click.wav"));
            brakeSound = Gdx.audio.newSound(Gdx.files.local("brake.wav"));
        } catch (Throwable t) {
            // играем без звука
        }
        if (citySound != null) {
            cityId = citySound.loop();
            citySound.setVolume(cityId, 0.5f);
        }
    }

    // шрифт с кириллицей: без него вместо русских букв — пустые квадраты
    private BitmapFont makeFont(int size) {
        try {
            com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator gen =
                    new com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator(
                            Gdx.files.absolute("/system/fonts/Roboto-Regular.ttf"));
            com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter p =
                    new com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = size;
            p.characters = com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.DEFAULT_CHARS
                    + "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя";
            BitmapFont f = gen.generateFont(p);
            gen.dispose();
            return f;
        } catch (Throwable t) {
            return new BitmapFont(); // запасной вариант без кириллицы
        }
    }

    private float spawnX() {
        return (4 - GRID / 2) * CELL + CELL / 2f;
    }

    public static float cellCenter(int i) {
        return (i - GRID / 2) * CELL + CELL / 2f;
    }

    // ближайшая дорога: они идут через каждые ROAD_STEP клеток
    private static float nearestRoad(float v) {
        float step = CELL * ROAD_STEP;
        float base = cellCenter(0);
        return base + Math.round((v - base) / step) * step;
    }

    // высота земли: фонтан 0.22, газон парка 0.3, тротуар 0.35, дорога 0
    public float groundY(float x, float z) {
        float off = (GRID / 2f) * CELL - CELL / 2f;
        int ix = MathUtils.clamp((int) Math.floor((x + off) / CELL), 0, GRID - 1);
        int iz = MathUtils.clamp((int) Math.floor((z + off) / CELL), 0, GRID - 1);
        for (int i = 0; i < fountainRects.size; i++) {
            float[] f = fountainRects.get(i);
            if (Math.abs(x - f[0]) < f[2] && Math.abs(z - f[1]) < f[2]) return 0.22f;
        }
        if (parkGrid[ix][iz]) return 0.3f;
        if (ix % ROAD_STEP == 0 || iz % ROAD_STEP == 0) return 0;
        float lx = x - cellCenter(ix), lz = z - cellCenter(iz);
        if (Math.abs(lx) < (CELL - 8) / 2f && Math.abs(lz) < (CELL - 8) / 2f) return 0.35f;
        return 0;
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

    // человечек: туловище, голова с волосами, лицо с глазами и ртом, качающиеся руки и ноги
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

        // лицо: белки глаз и тёмный рот, смотрят вперёд (+z)
        Color white = new Color(1, 1, 1, 1);
        Color dark = new Color(0.05f, 0.05f, 0.05f, 1);
        mb.node().translation.set(-0.08f, 1.71f, 0.15f);
        mb.part("eye", GL20.GL_TRIANGLES, ATTR, mat(white)).box(0.07f, 0.07f, 0.02f);
        mb.node().translation.set(0.08f, 1.71f, 0.15f);
        mb.part("eye", GL20.GL_TRIANGLES, ATTR, mat(white)).box(0.07f, 0.07f, 0.02f);
        mb.node().translation.set(0, 1.6f, 0.15f);
        mb.part("mouth", GL20.GL_TRIANGLES, ATTR, mat(dark)).box(0.12f, 0.04f, 0.02f);

        for (int s = -1; s <= 1; s += 2) {
            Node leg = mb.node();
            leg.id = s < 0 ? "legL" : "legR";
            leg.translation.set(s * 0.14f, 0.85f, 0);
            MeshPartBuilder lp = mb.part("leg", GL20.GL_TRIANGLES, ATTR, mat(pants));
            lp.setVertexTransform(new Matrix4().translate(0, -0.43f, 0));
            lp.box(0.2f, 0.86f, 0.24f);
            lp.setVertexTransform(new Matrix4());

            Node arm = mb.node();
            arm.id = s < 0 ? "armL" : "armR";
            arm.translation.set(s * 0.33f, 1.42f, 0);
            MeshPartBuilder ap = mb.part("arm", GL20.GL_TRIANGLES, ATTR, mat(shirt));
            ap.setVertexTransform(new Matrix4().translate(0, -0.32f, 0));
            ap.box(0.14f, 0.64f, 0.18f);
            ap.setVertexTransform(new Matrix4());
        }
        return mb.end();
    }
    // легковая машина: кузов, кабина, окна, колёса, фары, стопы; у полиции — мигалки
    private Model carModel(Color body, float w, float h, float d, boolean police) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float y0 = 0.55f;

        mb.node().translation.set(0, y0 + h / 2, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(body)).box(w, h, d);

        Color glass = new Color(0.15f, 0.2f, 0.28f, 1);
        mb.node().translation.set(0, y0 + h + 0.28f, -d * 0.06f);
        mb.part("cabin", GL20.GL_TRIANGLES, ATTR, mat(glass)).box(w - 0.45f, 0.55f, d * 0.42f);

        // боковые окна: вплотную к кабине, чуть выступают из кузова, чтобы было видно
        Color sideGlass = new Color(0.6f, 0.75f, 0.9f, 1);
        float wy = y0 + h + 0.28f;
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.03f), wy, -d * 0.06f);
            mb.part("cwin", GL20.GL_TRIANGLES, ATTR, mat(sideGlass))
                    .box(0.1f, 0.42f, d * 0.36f);
        }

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

    // грузовик: кабина со стеклом и окнами, высокий кузов, шесть колёс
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

        // боковые окна кабины: чуть выступают из кабины, чтобы их было видно
        Color sideGlass = new Color(0.6f, 0.75f, 0.9f, 1);
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.03f), 2.0f, len / 2 - 1.4f);
            mb.part("cwin", GL20.GL_TRIANGLES, ATTR, mat(sideGlass))
                    .box(0.1f, 0.9f, 1.9f);
        }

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

    // мотоцикл или самокат: колёса, руль, сиденье, фара — без всадника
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

        mb.node().translation.set(0, scooter ? 0.8f : 0.9f, len / 2 - 0.05f);
        mb.part("hl", GL20.GL_TRIANGLES, ATTR, mat(new Color(1f, 0.95f, 0.75f, 1)))
                .box(0.2f, 0.12f, 0.1f);
        return mb.end();
    }

    // дерево: ствол и две кроны
    private Model buildTree() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().translation.set(0, 1.1f, 0);
        mb.part("trunk", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.4f, 0.26f, 0.14f, 1)))
                .box(0.35f, 2.2f, 0.35f);
        mb.node().translation.set(0, 2.8f, 0);
        mb.part("leaf1", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.2f, 0.55f, 0.2f, 1)))
                .box(1.9f, 1.6f, 1.9f);
        mb.node().translation.set(0, 4.0f, 0);
        mb.part("leaf2", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.25f, 0.6f, 0.22f, 1)))
                .box(1.4f, 1.3f, 1.4f);
        return mb.end();
    }

    // фонарный столб: стойка, кронштейн, светильник
    private Model buildPole() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().translation.set(0, 3f, 0);
        mb.part("pole", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.45f, 0.47f, 0.5f, 1)))
                .box(0.18f, 6f, 0.18f);
        mb.node().translation.set(0.7f, 5.85f, 0);
        mb.part("arm", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.45f, 0.47f, 0.5f, 1)))
                .box(1.6f, 0.14f, 0.14f);
        mb.node().translation.set(1.4f, 5.72f, 0);
        mb.part("lamp", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.95f, 0.9f, 0.6f, 1)))
                .box(0.7f, 0.14f, 0.3f);
        return mb.end();
    }

    // светофор: столб и корпус; линзы отдельно — они светятся по очереди
    private Model buildLight() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().translation.set(0, 2.2f, 0);
        mb.part("pole", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.35f, 0.37f, 0.4f, 1)))
                .box(0.2f, 4.4f, 0.2f);
        mb.node().translation.set(0, 5.05f, 0);
        mb.part("head", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.12f, 0.12f, 0.14f, 1)))
                .box(0.5f, 1.3f, 0.45f);
        return mb.end();
    }

    // дорожный знак: стойка и синяя табличка
    private Model buildSign() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().translation.set(0, 1.3f, 0);
        mb.part("pole", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.6f, 0.6f, 0.62f, 1)))
                .box(0.12f, 2.6f, 0.12f);
        mb.node().translation.set(0, 2.7f, 0);
        mb.part("plate", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.15f, 0.35f, 0.85f, 1)))
                .box(0.75f, 0.95f, 0.08f);
        return mb.end();
    }

    private void buildWorld() {
        Color[] palette = {
                new Color(0.75f, 0.72f, 0.65f, 1), new Color(0.55f, 0.58f, 0.62f, 1),
                new Color(0.45f, 0.50f, 0.55f, 1), new Color(0.70f, 0.55f, 0.45f, 1),
                new Color(0.35f, 0.40f, 0.45f, 1)};

        // земля — одна плита асфальта на весь мир, верхняя грань на y=0
        java.util.ArrayList<float[]> ground = new java.util.ArrayList<>();
        ground.add(new float[]{0, -0.5f, 0, WORLD, 1, WORLD});
        buildMarking(ground, mat(new Color(0.25f, 0.25f, 0.27f, 1)));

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

        // разметка списком: жёлтая осевая, белые края и полосы зебр
        java.util.ArrayList<float[]> marksY = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> marksW = new java.util.ArrayList<>();

        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            float rx = cellCenter(gx);
            for (int gz = 0; gz < GRID; gz++) {
                if (gz % ROAD_STEP == 0) continue; // перекрёсток — без разметки
                float cz2 = cellCenter(gz);
                marksY.add(new float[]{rx, 0.03f, cz2, 0.4f, 0.06f, CELL});
                for (int s = -1; s <= 1; s += 2)
                    marksW.add(new float[]{rx + s * 12.5f, 0.035f, cz2, 0.3f, 0.05f, CELL});
            }
        }
        for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
            float rz = cellCenter(gz);
            for (int gx = 0; gx < GRID; gx++) {
                if (gx % ROAD_STEP == 0) continue;
                float cx2 = cellCenter(gx);
                marksY.add(new float[]{cx2, 0.03f, rz, CELL, 0.06f, 0.4f});
                for (int s = -1; s <= 1; s += 2)
                    marksW.add(new float[]{cx2, 0.035f, rz + s * 12.5f, CELL, 0.05f, 0.3f});
            }
        }
        // зебры шириной 26 метров: в два раза шире прежних 20
        for (float[] z : zebras) {
            if (z[2] == 0) {
                for (float x = z[0] - 13; x <= z[0] + 13.01f; x += 2f)
                    marksW.add(new float[]{x, 0.035f, z[1], 0.8f, 0.05f, 2.6f});
            } else {
                for (float zo = z[1] - 13; zo <= z[1] + 13.01f; zo += 2f)
                    marksW.add(new float[]{z[0], 0.035f, zo, 2.6f, 0.05f, 0.8f});
            }
        }

        buildMarking(marksY, mat(new Color(0.9f, 0.75f, 0.15f, 1)));
        buildMarking(marksW, mat(new Color(0.85f, 0.85f, 0.85f, 1)));

        // город: каждая поверхность и каждый цвет домов — своя модель
        java.util.ArrayList<float[]> sidewalks = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> grass = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> fountains = new java.util.ArrayList<>();
        java.util.ArrayList<float[]>[] blds = new java.util.ArrayList[palette.length];
        for (int i = 0; i < palette.length; i++) blds[i] = new java.util.ArrayList<>();

        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (gx % ROAD_STEP == 0 || gz % ROAD_STEP == 0) continue;
                float x = cellCenter(gx);
                float z = cellCenter(gz);

                // примерно каждый девятый блок — парк или сквер: газон вместо дома
                if (MathUtils.random() < 0.11f) {
                    grass.add(new float[]{x, 0.15f, z, CELL - 8, 0.3f, CELL - 8});
                    parkGrid[gx][gz] = true;
                    parkRects.add(new float[]{x, z, (CELL - 8) / 2f});
                    // в трети парков — фонтан: вода вровень с газоном, по ней можно ходить
                    if (MathUtils.random() < 0.35f) {
                        fountains.add(new float[]{x, 0.15f, z, 4f, 0.3f, 4f});
                        fountainRects.add(new float[]{x, z, 2f});
                    }
                    continue;
                }

                sidewalks.add(new float[]{x, 0.17f, z, CELL - 8, 0.35f, CELL - 8});

                float bw = MathUtils.random(10, CELL - 12);
                float bd = MathUtils.random(10, CELL - 12);
                float bh = MathUtils.random(8, 42);
                blds[MathUtils.random(palette.length - 1)].add(new float[]{x, bh / 2f, z, bw, bh, bd});
                buildingRects.add(new float[]{x, z, bw / 2f, bd / 2f, bh});
            }
        }

        buildMarking(sidewalks, mat(new Color(0.62f, 0.62f, 0.6f, 1)));
        buildMarking(grass, mat(new Color(0.3f, 0.55f, 0.25f, 1)));
        buildMarking(fountains, mat(new Color(0.25f, 0.55f, 0.9f, 1)));
        for (int i = 0; i < palette.length; i++) buildMarking(blds[i], mat(palette[i]));

        // полицейские участки: три дома получают синюю вывеску-полосу
        for (int i = 0; i < 3 && buildingRects.size > 0; i++) {
            float[] b = buildingRects.get(MathUtils.random(buildingRects.size - 1));
            boolean dup = false;
            for (int k = 0; k < policeStations.size; k++)
                if (policeStations.get(k)[0] == b[0] && policeStations.get(k)[1] == b[1]) dup = true;
            if (dup) continue;
            policeStations.add(new float[]{b[0], b[1], Math.max(b[2], b[3]) + 0.5f});
            java.util.ArrayList<float[]> band = new java.util.ArrayList<>();
            band.add(new float[]{b[0], 3.0f, b[1] + b[3] + 0.06f, b[2] * 1.4f, 0.9f, 0.12f});
            buildMarking(band, mat(new Color(0.15f, 0.3f, 0.85f, 1)));
        }

        buildWindows();
    }

    // строит боксы несколькими моделями: в один меш влезает около 2700 боксов
    private void buildMarking(java.util.ArrayList<float[]> boxes, Material m) {
        int CHUNK = 2000;
        for (int start = 0; start < boxes.size(); start += CHUNK) {
            int end = Math.min(boxes.size(), start + CHUNK);
            ModelBuilder b = new ModelBuilder();
            b.begin();
            MeshPartBuilder p = b.part("mark", GL20.GL_TRIANGLES, ATTR, m);
            for (int i = start; i < end; i++) {
                float[] r = boxes.get(i);
                p.setVertexTransform(new Matrix4().translate(r[0], r[1], r[2]));
                p.box(r[3], r[4], r[5]);
            }
            Model mm = b.end();
            markingModels.add(mm);
            statics.add(new ModelInstance(mm));
        }
    }

    // окна и двери города: собираем списком и строим кусками, как разметку
    private void buildWindows() {
        java.util.ArrayList<float[]> wins = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> doors = new java.util.ArrayList<>();
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (b[4] <= 2) continue; // фонтаны без окон
            float cx = b[0], cz = b[1], hw = b[2], hd = b[3], bh = b[4];
            int cols = MathUtils.clamp((int) (hw * 2 / 5f), 1, 3);
            int floors = MathUtils.clamp((int) ((bh - 4.5f) / 3.5f), 1, 10);
            float sx = hw * 2 / (cols + 1);
            float sz = hd * 2 / (cols + 1);
            for (int f = 0; f < floors; f++) {
                float y = 3.6f + f * 3.5f; // первый ряд выше двери — без наложений
                if (y + 1.2f > bh - 0.5f) break;
                for (int j = 0; j < cols; j++) {
                    float ox = (j - (cols - 1) / 2f) * sx;
                    float oz = (j - (cols - 1) / 2f) * sz;
                    wins.add(new float[]{cx + ox, y, cz + hd + 0.08f, 1.5f, 2.0f, 0.15f});
                    wins.add(new float[]{cx + ox, y, cz - hd - 0.08f, 1.5f, 2.0f, 0.15f});
                    wins.add(new float[]{cx + hw + 0.08f, y, cz + oz, 0.15f, 2.0f, 1.5f});
                    wins.add(new float[]{cx - hw - 0.08f, y, cz + oz, 0.15f, 2.0f, 1.5f});
                }
            }
            // дверь в полный рост: от тротуара (0.35) до 2.55 м
            doors.add(new float[]{cx, 1.45f, cz + hd + 0.06f, 1.4f, 2.2f, 0.12f});
        }
        buildMarking(wins, mat(new Color(0.55f, 0.78f, 0.95f, 1)));
        buildMarking(doors, mat(new Color(0.25f, 0.18f, 0.12f, 1)));
    }

    // расстановка разрушаемых объектов: светофоры, столбы, деревья, знаки
    private void placeProps() {
        treeModel = buildTree();
        poleModel = buildPole();
        lightModel = buildLight();
        signModel = buildSign();
        bloodModel = box(new Color(0.55f, 0.03f, 0.03f, 1), 1.6f, 0.03f, 1.6f);

        // сменные линзы светофоров
        lensR = box(new Color(0.9f, 0.12f, 0.1f, 1), 0.3f, 0.3f, 0.08f);
        lensY = box(new Color(0.95f, 0.8f, 0.1f, 1), 0.3f, 0.3f, 0.08f);
        lensG = box(new Color(0.15f, 0.85f, 0.2f, 1), 0.3f, 0.3f, 0.08f);

        // светофоры на перекрёстках — по два на диагональных углах
        lightCount = 0;
        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
                float cx = cellCenter(gx), cz = cellCenter(gz);
                for (int s = -1; s <= 1; s += 2) {
                    float lx = cx + s * 12f, lz = cz + s * 12f;
                    props.add(new Prop(new ModelInstance(lightModel), Prop.LIGHT, lx, lz, 0.45f));
                    lightCount++;
                    ModelInstance lr = new ModelInstance(lensR);
                    ModelInstance ly = new ModelInstance(lensY);
                    ModelInstance lg = new ModelInstance(lensG);
                    lr.transform.setTranslation(lx, 5.35f, lz + 0.25f);
                    ly.transform.setTranslation(lx, 5.05f, lz + 0.25f);
                    lg.transform.setTranslation(lx, 4.75f, lz + 0.25f);
                    lightLens.add(new ModelInstance[]{lr, ly, lg});
                }
            }
        }
        lensOn = new boolean[lightCount];
        java.util.Arrays.fill(lensOn, true);

        // фонарные столбы вдоль дорог, на обеих обочинах
        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            for (int gz = 2; gz < GRID; gz += 6) {
                float x = cellCenter(gx), z = cellCenter(gz);
                for (int s = -1; s <= 1; s += 2) {
                    props.add(new Prop(new ModelInstance(poleModel), Prop.LAMP,
                            x + s * 15f, z, 0.4f));
                }
            }
        }
        for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
            for (int gx = 2; gx < GRID; gx += 6) {
                float x = cellCenter(gx), z = cellCenter(gz);
                for (int s = -1; s <= 1; s += 2) {
                    props.add(new Prop(new ModelInstance(poleModel), Prop.LAMP,
                            x, z + s * 15f, 0.4f));
                }
            }
        }

        // деревья в парках и скверах
        for (int i = 0; i < parkRects.size; i++) {
            float[] p = parkRects.get(i);
            int cnt = 3 + MathUtils.random(3);
            for (int k = 0; k < cnt; k++) {
                float half = p[2] - 3f;
                float tx = p[0] + MathUtils.random(-half, half);
                float tz = p[1] + MathUtils.random(-half, half);
                if (Math.abs(tx - p[0]) < 3.5f && Math.abs(tz - p[1]) < 3.5f) continue;
                props.add(new Prop(new ModelInstance(treeModel), Prop.TREE, tx, tz, 0.9f));
            }
        }

        // дорожные знаки вдоль дорог
        int placed = 0, tries = 0;
        while (placed < 45 && tries++ < 500) {
            int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
            if (gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0) continue;
            if (gx % ROAD_STEP == 0 && gz % ROAD_STEP == 0) continue;
            float x, z;
            if (gx % ROAD_STEP == 0) {
                x = cellCenter(gx) + (MathUtils.random(0, 1) == 0 ? -15.5f : 15.5f);
                z = cellCenter(gz) + MathUtils.random(-8, 8);
            } else {
                x = cellCenter(gx) + MathUtils.random(-8, 8);
                z = cellCenter(gz) + (MathUtils.random(0, 1) == 0 ? -15.5f : 15.5f);
            }
            props.add(new Prop(new ModelInstance(signModel), Prop.SIGN, x, z, 0.35f));
            placed++;
        }
    }
    // кнопка «E» рисуется прямо у машины, а не в углу экрана
    private final Rectangle eBtn = new Rectangle();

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

    // камера не должна нырять в стены: точка внутри дома — признак «заблокирована»
    private boolean camBlocked(float x, float z) {
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (Math.abs(x - b[0]) < b[2] + 0.5f && Math.abs(z - b[1]) < b[3] + 0.5f) return true;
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
            if (r < 6) {
                Model m = carModels[r];
                c = new Car(new ModelInstance(m), false);
                switch (r) {
                    case 1: c.w = 2.0f; c.len = 4.0f; break;
                    case 2: c.w = 2.3f; c.len = 5.2f; break;
                    case 3: c.w = 2.1f; c.len = 4.4f; break;
                    case 4: c.w = 2.3f; c.len = 5.0f; break;
                    default: c.w = 2.2f; c.len = 4.6f;
                }
            } else if (r == 6) {
                c = new Car(new ModelInstance(truckModel), false);
                c.truck = true;
                c.w = 2.6f;
                c.len = 8.5f;
            } else if (r == 7) {
                c = new Car(new ModelInstance(motoModel), false);
                c.moto = true;
                c.w = 0.9f;
                c.len = 2.3f;
            } else {
                c = new Car(new ModelInstance(scooterModel), false);
                c.moto = true;
                c.w = 0.9f;
                c.len = 1.8f;
            }
        }

        // машина гарантированно встаёт на дорогу
        int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
        boolean vertical = MathUtils.randomBoolean();
        if (vertical) gx = Math.round(gx / (float) ROAD_STEP) * ROAD_STEP;
        else gz = Math.round(gz / (float) ROAD_STEP) * ROAD_STEP;
        float x = cellCenter(gx), z = cellCenter(gz);
        c.setDir(vertical ? (MathUtils.randomBoolean() ? 0 : 2)
                : (MathUtils.randomBoolean() ? 1 : 3));
        if (c.dir == 0) { x += -6; }
        else if (c.dir == 2) { x += 6; }
        else if (c.dir == 1) { z += 6; }
        else { z += -6; }
        c.pos.set(x, 0, z);
        c.sync();

        // свой предел скорости: полиция 20, грузовики 12-16, мото 16-24, легковые 14-24
        if (police) c.maxSpeed = 20f;
        else if (c.truck) c.maxSpeed = MathUtils.random(12f, 16f);
        else if (c.moto) c.maxSpeed = MathUtils.random(16f, 24f);
        else c.maxSpeed = MathUtils.random(14f, 24f);

        // 4 огонька поворотников
        c.sigs = new ModelInstance[4];
        for (int i = 0; i < 4; i++) {
            c.sigs[i] = new ModelInstance(sigModel);
        }
        // у мотоциклов и самокатов есть водитель-ИИ
        if (c.moto) {
            c.rider = new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]);
        }
        cars.add(c);
    }

    private void spawnNpc() {
        Npc n = new Npc(new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]));
        n.speedMul = MathUtils.random(1.1f, 2.3f);
        n.spinner = MathUtils.random() < 0.06f; // каждый шестнадцатый крутится на месте
        for (int t = 0; t < 40; t++) {
            int cx = MathUtils.random(GRID - 1), cz = MathUtils.random(GRID - 1);
            if (cx % ROAD_STEP == 0 || cz % ROAD_STEP == 0) continue;
            float px = cellCenter(cx) + MathUtils.random(-10, 10);
            float pz = cellCenter(cz) + MathUtils.random(-10, 10);
            if (groundY(px, pz) < 0.2f) continue;
            if (collides(px, pz, 0.4f)) continue;
            n.pos.set(px, 0, pz);
            break;
        }
        npcs.add(n);
    }

    private void spawnPickup() {
        Vector3 p = randomRoadPoint();
        pickups.add(p);
        pickupInstances.add(new ModelInstance(pickupModel));
    }

    private void spawnAnimal(boolean dog) {
        Model m = dog ? dogModel : catModel;
        Animal a = new Animal(new ModelInstance(m), dog ? 2.5f : 3.2f);
        for (int t = 0; t < 40; t++) {
            int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
            float px = cellCenter(gx) + MathUtils.random(-10, 10);
            float pz = cellCenter(gz) + MathUtils.random(-10, 10);
            if (collides(px, pz, 0.5f)) continue;
            a.pos.set(px, groundY(px, pz), pz);
            break;
        }
        animals.add(a);
    }

    // животное: тело, голова, хвост, четыре лапы
    private Model buildAnimal(Color c, float s) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        mb.node().translation.set(0, s * 0.6f, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(c)).box(s * 0.9f, s * 0.45f, s * 1.6f);
        mb.node().translation.set(0, s * 0.85f, s * 0.9f);
        mb.part("head", GL20.GL_TRIANGLES, ATTR, mat(c)).box(s * 0.4f, s * 0.4f, s * 0.45f);
        Color dark = new Color(0.15f, 0.12f, 0.1f, 1);
        mb.node().translation.set(0, s * 0.7f, -s * 0.75f);
        mb.part("tail", GL20.GL_TRIANGLES, ATTR, mat(dark)).box(s * 0.12f, s * 0.12f, s * 0.4f);
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2) {
                mb.node().translation.set(sx * s * 0.3f, s * 0.2f, sz * s * 0.55f);
                mb.part("leg", GL20.GL_TRIANGLES, ATTR, mat(dark)).box(s * 0.12f, s * 0.4f, s * 0.12f);
            }
        return mb.end();
    }

    public void hitPedestrian() {
        money = Math.max(0, money - 50);
        wanted = Math.min(3, wanted + 1);
        wantedTimer = 15;
        say("Полиция в розыске!");
    }

    private void say(String s) {
        message = s;
        messageTimer = 3;
    }

    // столкновения машин и игрока с разрушаемыми объектами
    private void hitProps() {
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            if (Math.abs(c.speed) < 0.6f) continue;
            // у мотоциклов габарит невидимый, но большой — как у машины
            float cr = c.moto ? 1.6f : 1.4f;
            for (int j = 0; j < props.size; j++) {
                Prop p = props.get(j);
                if (!p.alive) continue;
                float dx = p.pos.x - c.pos.x, dz = p.pos.z - c.pos.z;
                float rr = p.r + cr;
                if (dx * dx + dz * dz < rr * rr) {
                    float impact = Math.abs(c.speed);
                    p.knockDown(dx, dz);
                    // сбитый светофор больше не мигает линзами
                    if (p.type == Prop.LIGHT && j < lightCount) lensOn[j] = false;
                    c.speed *= impact > 8f ? 0.15f : 0.5f;
                    c.pos.x -= dx / Math.max(rr, 0.01f) * 0.3f;
                    c.pos.z -= dz / Math.max(rr, 0.01f) * 0.3f;
                    c.sync();
                    if (c == currentCar && driving) say("Хрусть!");
                }
            }
        }
        for (int i = 0; i < npcs.size; i++) {
            Npc n = npcs.get(i);
            if (!n.alive || n.down) continue;
            for (int j = 0; j < cars.size; j++) {
                Car c = cars.get(j);
                if (Math.abs(c.speed) < 1.5f) continue;
                float dx = n.pos.x - c.pos.x, dz = n.pos.z - c.pos.z;
                float rr = (c.moto ? 1.7f : 1.7f) + 0.35f;
                if (dx * dx + dz * dz < rr * rr) {
                    float impact = Math.abs(c.speed);
                    n.knockDown(dx, dz, impact);
                    c.speed *= 0.7f;
                    addBlood(n.pos, impact > 6f ? 2.2f : 1.4f);
                    if (c == currentCar && driving) {
                        hitPedestrian();
                        say(impact > 6f ? "Он не встанет..." : "Прости!");
                    }
                    break;
                }
            }
        }
    }

    private void addBlood(Vector3 at, float s) {
        if (bloods.size > 80) bloods.removeIndex(0);
        ModelInstance b = new ModelInstance(bloodModel);
        b.transform.setTranslation(at.x, groundY(at.x, at.z) + 0.04f, at.z).scale(s, 1, s);
        bloods.add(b);
    }

    private void handleInput() {
        // карта мира открыта: тап по «+» — зум, перетаскивание — двигаем карту,
        // короткий тап по карте — закрыть
        if (mapOpen) {
            boolean touched = false;
            float tx = 0, ty = 0;
            for (int i = 0; i < 5; i++)
                if (Gdx.input.isTouched(i)) { touched = true; tx = Gdx.input.getX(i); ty = Gdx.input.getY(i); }
            if (touched) {
                if (zoomBtn.contains(tx, Gdx.graphics.getHeight() - ty)) {
                    if (!mapTapHeld) zoomStep = (zoomStep + 1) % 6;
                } else if (!mapTapHeld) {
                    mapDragging = true;
                    mapTouchStartX = tx;
                    mapTouchStartY = ty;
                } else if (mapDragging) {
                    float size = Math.max(Gdx.graphics.getWidth(), Gdx.graphics.getHeight()) - 40;
                    float scale = 1f + zoomStep * 0.2f;
                    float span = WORLD / scale;
                    mapPanX -= (tx - mapTouchStartX) * span / size;
                    mapPanY += (ty - mapTouchStartY) * span / size;
                    mapTouchStartX = tx;
                    mapTouchStartY = ty;
                    float lim = WORLD / 2;
                    mapPanX = MathUtils.clamp(mapPanX, -lim, lim);
                    mapPanY = MathUtils.clamp(mapPanY, -lim, lim);
                }
            } else {
                if (mapDragging) mapDragging = false; // отпустили после перетаскивания
                else if (mapTapHeld) mapOpen = false;  // короткий тап — закрыть
            }
            mapTapHeld = touched;
            return;
        }
        turn = 0; move = 0;
        if (Gdx.input.isKeyPressed(Input.Keys.A)) turn -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.D)) turn += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.W)) move += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.S)) move -= 1;
        boolean keyE = Gdx.input.isKeyPressed(Input.Keys.E);
        if (keyE && !eHeld) toggleCar();
        if (Gdx.input.isKeyPressed(Input.Keys.F) && !fHeld) {
            firstPerson = !firstPerson;
            say(firstPerson ? "От первого лица" : "От третьего лица");
        }
        fHeld = Gdx.input.isKeyPressed(Input.Keys.F);

        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        boolean anyExit = false;
        boolean anyCorner = false;
        boolean anyE = false;

        for (int i = 0; i < 5; i++) {
            if (!Gdx.input.isTouched(i)) continue;
            float x = Gdx.input.getX(i), y = Gdx.input.getY(i);

            if (driving && exitBtn.contains(x, y)) {
                if (!exitHeld) toggleCar();
                exitHeld = true;
                anyExit = true;
                continue;
            }
            // тап по «E» возле машины — садимся
            if (!driving && eVisible && eBtn.contains(x, y)) {
                if (!eHeld) toggleCar();
                eHeld = true;
                anyE = true;
                continue;
            }
            // тап по миникарте (вверху справа) — карта мира на весь экран, игра на паузе
            if (x > w - 400 && y < 400) {
                if (!cornerHeld) mapOpen = true;
                cornerHeld = true;
                anyCorner = true;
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
                    turn = MathUtils.clamp(joyVec.x / JOY_R, -1, 1);
                    move = MathUtils.clamp(joyVec.y / JOY_R, -1, 1);
                }
            }
        }
        if (!anyExit) exitHeld = false;
        if (!anyCorner) cornerHeld = false;
        eHeld = keyE || anyE;
        if (joyPointer != -1 && !Gdx.input.isTouched(joyPointer)) {
            joyPointer = -1;
            joyVec.set(0, 0);
        }
    }

    public void toggleCar() {
        if (driving) {
            currentCar.occupied = false;
            currentCar.speed = 0;
            float hx = MathUtils.cos(currentCar.heading);
            float hz = -MathUtils.sin(currentCar.heading);
            float[][] outs = {
                    {-hx * 2.2f, -hz * 2.2f},
                    {hx * 2.2f, hz * 2.2f},
                    {MathUtils.sin(currentCar.heading) * 3f, MathUtils.cos(currentCar.heading) * 3f}};
            Vector3 spot = tmp.set(currentCar.pos);
            for (float[] o : outs) {
                spot.set(currentCar.pos.x + o[0], 0, currentCar.pos.z + o[1]);
                if (!collides(spot.x, spot.z, 0.6f)) break;
            }
            player.pos.set(spot.x, 0, spot.z);
            player.pos.y = groundY(player.pos.x, player.pos.z);
            driving = false;
            currentCar = null;
            say("Ты вышел из машины");
        } else {
            Car best = null;
            float bd = 6;
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                if (c.police || c.occupied) continue;
                float d = c.pos.dst(player.pos);
                if (d < bd) { bd = d; best = c; }
            }
            if (best != null) {
                boolean fast = Math.abs(best.speed) > 3f;
                best.occupied = true;
                if (fast) best.speed *= 0.3f;
                currentCar = best;
                driving = true;
                best.rider = null; // всадник пересаживается в игрока
                // хозяин мото/самоката испуганно убегает
                if (best.instance.model == motoModel || best.instance.model == scooterModel) {
                    ModelInstance mi = new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]);
                    Npc owner = new Npc(mi);
                    owner.pos.set(best.pos.x, 0, best.pos.z);
                    owner.scareFrom(best.pos);
                    npcs.add(owner);
                }
                say(fast ? "Выхватил машину на ходу!" : "Едем! Джойстик — газ и руль, назад — тормоз");
            } else {
                say("Рядом нет машины");
            }
        }
    }

    public void busted() {
        bigMessage = "Поймали";
        bigMessageTimer = 3;
        say("Розыск сброшен");
        wanted = 0;
        money = Math.max(0, money - 200);
        if (driving) { driving = false; currentCar.occupied = false; currentCar = null; }
        player.pos.set(spawnX(), 0, spawnX());
        for (int i = 0; i < cars.size; i++) cars.get(i).speed = 0;
    }

    private void update(float dt) {
        if (intro || mapOpen) return; // заставка и карта — мир заморожен
        blinkT += dt;

        if (driving) {
            currentCar.drive(dt, turn, move, this);
            // падаем, только если долго держим предельную скорость, а не на секунду
            if (currentCar.moto && Math.abs(currentCar.speed) > 22.5f) {
                overspeedT += dt;
                if (overspeedT > 1.3f) {
                    Car bike = currentCar;
                    bike.occupied = false;
                    bike.rider = null;
                    bike.speed *= 0.4f;
                    driving = false;
                    currentCar = null;
                    overspeedT = 0;
                    player.pos.set(bike.pos.x + 1.3f, 0, bike.pos.z);
                    player.pos.y = groundY(player.pos.x, player.pos.z);
                    player.instance.transform.setTranslation(player.pos);
                    say("Слишком долго гнал — упал с мотоцикла!");
                } else {
                    player.pos.set(currentCar.pos);
                }
            } else {
                overspeedT = 0;
                player.pos.set(currentCar.pos);
            }
        } else {
            player.walk(dt, turn, move, this);
        }

        for (int i = 0; i < cars.size; i++) cars.get(i).update(dt, this);
        // страховка: машины не проезжают друг сквозь друга
        for (int i = 0; i < cars.size; i++) {
            Car a = cars.get(i);
            for (int j = i + 1; j < cars.size; j++) {
                Car b = cars.get(j);
                float dx = b.pos.x - a.pos.x, dz = b.pos.z - a.pos.z;
                float d2 = dx * dx + dz * dz;
                if (d2 < 3.2f * 3.2f && d2 > 0.0001f) {
                    float dist = (float) Math.sqrt(d2);
                    float push = (3.2f - dist) * 0.5f;
                    float nx = dx / dist, nz = dz / dist;
                    a.pos.x -= nx * push; a.pos.z -= nz * push;
                    b.pos.x += nx * push; b.pos.z += nz * push;
                    a.speed *= -0.3f;
                    b.speed *= -0.3f;
                    a.sync();
                    b.sync();
                }
            }
        }

        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            if (driving && c == currentCar) continue;
            if (c.dir == 0 || c.dir == 2) {
                float near = nearestRoad(c.pos.x);
                c.pos.x = MathUtils.clamp(c.pos.x, near - 6.5f, near + 6.5f);
            } else {
                float near = nearestRoad(c.pos.z);
                c.pos.z = MathUtils.clamp(c.pos.z, near - 6.5f, near + 6.5f);
            }
            c.sync();
        }

        // водители мотоциклов сидят сверху и двигаются вместе с байком
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            if (c.rider == null) continue;
            float fx = MathUtils.sin(c.heading), fz = MathUtils.cos(c.heading);
            c.rider.transform.setToRotation(Vector3.Y, c.heading * MathUtils.radiansToDegrees);
            c.rider.transform.setTranslation(c.pos.x - fx * 0.25f, 0.62f, c.pos.z - fz * 0.25f);
        }

        hitProps();

        if (!driving) {
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                float dx = player.pos.x - c.pos.x, dz = player.pos.z - c.pos.z;
                // невидимый габарит мото — как у легковой
                float rr = (c.moto ? 1.5f : c.len * 0.45f) + 0.4f;
                float d2 = dx * dx + dz * dz;
                if (d2 < rr * rr && d2 > 0.0001f) {
                    float d = (float) Math.sqrt(d2);
                    player.pos.x += dx / d * (rr - d);
                    player.pos.z += dz / d * (rr - d);
                }
            }
            for (int i = 0; i < npcs.size; i++) {
                Npc n = npcs.get(i);
                if (!n.alive || n.down) continue;
                float dx = player.pos.x - n.pos.x, dz = player.pos.z - n.pos.z;
                float d2 = dx * dx + dz * dz;
                if (d2 < 0.72f && d2 > 0.0001f) {
                    float d = (float) Math.sqrt(d2);
                    player.pos.x += dx / d * (0.85f - d);
                    player.pos.z += dz / d * (0.85f - d);
                }
            }
            for (int i = 0; i < props.size; i++) {
                Prop p = props.get(i);
                if (!p.alive) continue;
                float dx = player.pos.x - p.pos.x, dz = player.pos.z - p.pos.z;
                float rr = p.r + 0.35f;
                float d2 = dx * dx + dz * dz;
                if (d2 < rr * rr && d2 > 0.0001f) {
                    float d = (float) Math.sqrt(d2);
                    player.pos.x += dx / d * (rr - d);
                    player.pos.z += dz / d * (rr - d);
                }
            }
            // вход на тротуар плавный: высота догоняет рельеф, а не прыгает
            float gy = groundY(player.pos.x, player.pos.z);
            player.pos.y += (gy - player.pos.y) * Math.min(1, 12f * dt);
            player.instance.transform.setTranslation(player.pos);
        }

        for (int i = 0; i < npcs.size; i++) {
            Npc n = npcs.get(i);
            n.update(dt, this);
            animateNpc(n);
        }
        for (int i = 0; i < animals.size; i++) animals.get(i).update(dt, this);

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

        wantedTimer -= dt;
        if (wantedTimer <= 0 && wanted > 0) { wanted--; wantedTimer = 12; }
        int policeCount = 0;
        for (int i = 0; i < cars.size; i++) if (cars.get(i).police) policeCount++;
        while (policeCount < wanted) { spawnCar(true); policeCount++; }

        boolean blinkOn = (blinkT % 0.8f) < 0.4f;
        for (int i = 0; i < cars.size; i++) cars.get(i).syncSignals(blinkOn);

        if (firstPerson) {
            float h = driving ? currentCar.heading : player.heading;
            Vector3 t = driving ? currentCar.pos : player.pos;
            float eyeY = driving ? 1.6f : 1.7f;
            float fx = MathUtils.sin(h), fz = MathUtils.cos(h);
            cam.position.set(t.x + fx * 0.4f, eyeY, t.z + fz * 0.4f);
            cam.lookAt(t.x + fx * 10, eyeY, t.z + fz * 10);
        } else {
            float h = driving ? currentCar.heading : player.heading;
            Vector3 target = driving ? currentCar.pos : player.pos;
            float height = driving ? 3.6f : 2.4f;
            float fx = MathUtils.sin(h), fz = MathUtils.cos(h);
            // камера подъезжает ближе, если за спиной дом — не прячется в текстуры
            float dist = driving ? 7f : 4f;
            while (dist > 1.2f && camBlocked(target.x - fx * dist, target.z - fz * dist)) {
                dist *= 0.7f;
            }
            tmp.set(target.x - fx * dist, height, target.z - fz * dist);
            cam.position.lerp(tmp, Math.min(1, dt * 6));
            cam.lookAt(target.x, 1.5f, target.z);
        }
        cam.up.set(0, 1, 0);
        cam.update();

        // кнопка «E» — у ближайшей машины, проецируем её позицию на экран
        eVisible = false;
        if (!driving) {
            Car best = null;
            float bd = 6;
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                if (c.police || c.occupied) continue;
                float d = c.pos.dst(player.pos);
                if (d < bd) { bd = d; best = c; }
            }
            if (best != null) {
                tmp.set(best.pos.x, 1.6f, best.pos.z);
                cam.project(tmp);
                eBtn.set(tmp.x - 45, Gdx.graphics.getHeight() - tmp.y - 45, 90, 90);
                eVisible = true;
            }
        }
    }
    @Override
    public void render() {
        if (crashText != null) { drawCrash(); return; }
        try {
            if (intro) { drawIntro(); return; }
            float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
            handleInput();
            if (!mapOpen) update(dt);
            if (mapOpen) { drawMapFullscreen(); return; }
            drawScene(dt);
        } catch (Throwable t) {
            crashText = trace(t);
        }
    }

    private void drawScene(float dt) {
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        Gdx.gl.glClearColor(0.5f, 0.7f, 0.95f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        modelBatch.begin(cam);
        modelBatch.render(statics, environment);
        if (driving) {
            if (currentCar.instance.model == motoModel || currentCar.instance.model == scooterModel) {
                player.instance.transform.set(currentCar.instance.transform);
                player.instance.transform.translate(0, 0.55f, -0.35f);
                if (!firstPerson) modelBatch.render(player.instance, environment);
            }
        } else if (!firstPerson) {
            modelBatch.render(player.instance, environment);
        }
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            modelBatch.render(c.instance, environment);
            // водитель мотоцикла рисуется, пока байк не занял игрок
            if (c.rider != null && !c.occupied) modelBatch.render(c.rider, environment);
            if (c.sigs != null) {
                for (int k = 0; k < c.sigs.length; k++) {
                    if (k < c.sigOn.length && c.sigOn[k]) modelBatch.render(c.sigs[k], environment);
                }
            }
        }
        for (int i = 0; i < props.size; i++) modelBatch.render(props.get(i).instance, environment);
        // сбитые светофоры линз не показывают
        for (int i = 0; i < lightLens.size; i++) {
            if (lensOn != null && !lensOn[i]) continue;
            ModelInstance[] ls = lightLens.get(i);
            float t = (blinkT + i * 0.3f) % 12f;
            modelBatch.render(t < 5 ? ls[0] : t < 6 ? ls[1] : ls[2], environment);
        }
        for (int i = 0; i < bloods.size; i++) modelBatch.render(bloods.get(i), environment);
        for (int i = 0; i < npcs.size; i++)
            if (npcs.get(i).alive) modelBatch.render(npcs.get(i).instance, environment);
        for (int i = 0; i < animals.size; i++)
            modelBatch.render(animals.get(i).instance, environment);
        for (int i = 0; i < pickupInstances.size; i++)
            modelBatch.render(pickupInstances.get(i), environment);
        modelBatch.end();

        animatePlayer(dt);
        if (citySound != null && engineSound != null) {
            if (driving) {
                if (engineId == -1) engineId = engineSound.loop();
                float sp = Math.abs(currentCar.speed);
                engineSound.setPitch(engineId, 0.7f + Math.min(sp / 40f, 0.8f));
                engineSound.setVolume(engineId, 0.45f + Math.min(sp / 30f, 0.8f));
            } else if (engineId != -1) {
                engineSound.stop(engineId);
                engineId = -1;
            }
        }

        boolean blinkOn = (blinkT % 0.8f) < 0.4f;
        if (driving && currentCar.signal != 0 && blinkOn != prevBlink && clickSound != null) {
            clickSound.play(0.25f); // щелчок вдвое тише
        }
        prevBlink = blinkOn;

        brakeCd -= dt;
        if (driving && move < -0.4f && currentCar.speed > 6
                && brakeCd <= 0 && brakeSound != null) {
            brakeSound.play();
            brakeCd = 1.4f;
        }

        if (sirenSound != null) {
            if (wanted > 0) {
                if (sirenId == -1) sirenId = sirenSound.loop();
                float pd = Float.MAX_VALUE;
                for (int i = 0; i < cars.size; i++)
                    if (cars.get(i).police)
                        pd = Math.min(pd, cars.get(i).pos.dst(player.pos));
                float vol = MathUtils.clamp(1 - pd / 90f, 0.05f, 1f) * 0.7f;
                sirenSound.setVolume(sirenId, vol);
            } else if (sirenId != -1) {
                sirenSound.stop(sirenId);
                sirenId = -1;
            }
        }

        drawHud();
    }

    private void animatePlayer(float dt) {
        if (!playerNodesSearched) {
            playerNodesSearched = true;
            pLegL = player.instance.getNode("legL", true);
            pLegR = player.instance.getNode("legR", true);
            pArmL = player.instance.getNode("armL", true);
            pArmR = player.instance.getNode("armR", true);
        }
        float dx = player.pos.x - lastPos.x, dz = player.pos.z - lastPos.z;
        lastPos.set(player.pos);
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.001f && !driving) walkPhase += moved * 2.2f;
        if (pLegL == null) return;
        float swing = MathUtils.sin(walkPhase) * (moved > 0.001f ? 0.55f : 0f) * MathUtils.radiansToDegrees;
        pLegL.rotation.setFromAxis(Vector3.X, swing);
        pLegR.rotation.setFromAxis(Vector3.X, -swing);
        pArmL.rotation.setFromAxis(Vector3.X, -swing);
        pArmR.rotation.setFromAxis(Vector3.X, swing);
        player.instance.calculateTransforms();
    }

    private void animateNpc(Npc n) {
        if (!n.alive || n.down) return;
        Node[] ns = npcNodes.get(n);
        if (ns == null) {
            ns = new Node[]{
                    n.instance.getNode("legL", true),
                    n.instance.getNode("legR", true),
                    n.instance.getNode("armL", true),
                    n.instance.getNode("armR", true)};
            npcNodes.put(n, ns);
        }
        if (ns[0] == null) return;
        float dx = n.pos.x - n.lastPos.x, dz = n.pos.z - n.lastPos.z;
        n.lastPos.set(n.pos);
        float moved = (float) Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.001f) n.walkPhase += moved * 2.2f;
        float swing = MathUtils.sin(n.walkPhase) * (moved > 0.001f ? 0.55f : 0f) * MathUtils.radiansToDegrees;
        ns[0].rotation.setFromAxis(Vector3.X, swing);
        ns[1].rotation.setFromAxis(Vector3.X, -swing);
        ns[2].rotation.setFromAxis(Vector3.X, -swing);
        ns[3].rotation.setFromAxis(Vector3.X, swing);
        n.instance.transform.setTranslation(n.pos);
        n.instance.calculateTransforms();
    }

    private void drawCrash() {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if (font == null) {
            hudBatch = new SpriteBatch();
            font = makeFont(30);
            font.getData().setScale(0.9f);
        }
        hudBatch.begin();
        font.draw(hudBatch, crashText, 15, Gdx.graphics.getHeight() - 15,
                Gdx.graphics.getWidth() - 30, Align.left, true);
        hudBatch.end();
    }

    private void drawHud() {
        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();

        // панель кошелька: размер под текст, полупрозрачная
        font.getData().setScale(2.2f);
        com.badlogic.gdx.graphics.g2d.GlyphLayout mg = new com.badlogic.gdx.graphics.g2d.GlyphLayout();
        mg.setText(font, "$ " + money);
        float moneyW = Math.max(mg.width + 60, 220), moneyH = mg.height + 60;

        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(0, 0, 0, 0.5f);
        shapes.rect(20, h - 240, moneyW, moneyH);
        if (driving) {
            // спидометр: цифры в круге
            shapes.setColor(0, 0, 0, 0.5f);
            shapes.circle(w / 2f, 120, 115);
        }

        if (joyPointer != -1) {
            shapes.setColor(1, 1, 1, 0.25f);
            shapes.circle(joyCenter.x, h - joyCenter.y, JOY_R);
            shapes.setColor(1, 1, 1, 0.6f);
            shapes.circle(joyCenter.x + joyVec.x, h - joyCenter.y + joyVec.y, 45);
        }

        shapes.setColor(driving ? 0.9f : 0.4f, driving ? 0.3f : 0.7f, 0.3f, 0.6f);
        shapes.rect(exitBtn.x, h - exitBtn.y - exitBtn.height, exitBtn.width, exitBtn.height);

        if (eVisible && !driving) {
            shapes.setColor(1f, 0.85f, 0.15f, 0.85f);
            shapes.circle(eBtn.x + eBtn.width / 2f, h - eBtn.y - eBtn.height / 2f, eBtn.width / 2f);
        }

        // миникарта: справа вверху
        int size = 340;
        float mx = w - size - 30, my = h - size - 30;
        shapes.setColor(0, 0, 0, 0.45f);
        shapes.rect(mx, my, size, size);
        shapes.setColor(0.2f, 0.6f, 0.25f, 0.9f);
        for (int i = 0; i < parkRects.size; i++) {
            float[] p = parkRects.get(i);
            float u1 = (p[0] - p[2] + WORLD / 2) / WORLD;
            float u2 = (p[0] + p[2] + WORLD / 2) / WORLD;
            float v1 = (p[1] - p[2] + WORLD / 2) / WORLD;
            float v2 = (p[1] + p[2] + WORLD / 2) / WORLD;
            shapes.rect(mx + u1 * size, my + (1 - v2) * size, (u2 - u1) * size, (v2 - v1) * size);
        }
        shapes.setColor(0.35f, 0.35f, 0.42f, 0.9f);
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            float u1 = (b[0] - b[2] + WORLD / 2) / WORLD;
            float u2 = (b[0] + b[2] + WORLD / 2) / WORLD;
            float v1 = (b[1] - b[3] + WORLD / 2) / WORLD;
            float v2 = (b[1] + b[3] + WORLD / 2) / WORLD;
            shapes.rect(mx + u1 * size, my + (1 - v2) * size, (u2 - u1) * size, (v2 - v1) * size);
        }
        shapes.setColor(0.25f, 0.45f, 1f, 0.95f);
        for (int i = 0; i < policeStations.size; i++) {
            float[] s = policeStations.get(i);
            float u1 = (s[0] - s[2] + WORLD / 2) / WORLD;
            float u2 = (s[0] + s[2] + WORLD / 2) / WORLD;
            float v1 = (s[1] - s[2] + WORLD / 2) / WORLD;
            float v2 = (s[1] + s[2] + WORLD / 2) / WORLD;
            shapes.rect(mx + u1 * size, my + (1 - v2) * size, (u2 - u1) * size, (v2 - v1) * size);
        }
        shapes.setColor(1, 1, 0.2f, 0.9f);
        dot(player.pos, mx, my, size, 6);
        shapes.setColor(0.5f, 0.5f, 0.5f, 0.9f);
        for (int i = 0; i < cars.size; i++) if (!cars.get(i).police) dot(cars.get(i).pos, mx, my, size, 4);
        shapes.setColor(1, 0.2f, 0.2f, 0.9f);
        for (int i = 0; i < cars.size; i++) if (cars.get(i).police) dot(cars.get(i).pos, mx, my, size, 5);
        shapes.setColor(1, 1, 1, 0.9f);
        for (int i = 0; i < npcs.size; i++) if (npcs.get(i).alive) dot(npcs.get(i).pos, mx, my, size, 3);
        shapes.setColor(0.2f, 1, 0.3f, 1);
        for (int i = 0; i < pickups.size; i++) dot(pickups.get(i), mx, my, size, 5);

        // звёзды розыска: по центру сверху, в ряд с кошельком, в полтора раза крупнее
        shapes.setColor(1f, 0.85f, 0.1f, 1);
        float starR = 48, step = starR * 2.4f;
        float sx0 = w / 2f - (wanted - 1) * step / 2f;
        for (int i = 0; i < wanted; i++) drawStar(sx0 + i * step, h - 145, starR);
        shapes.end();

        hudBatch.begin();

        font.getData().setScale(2.2f);
        font.setColor(0.15f, 0.85f, 0.35f, 1);
        font.draw(hudBatch, "$ " + money, 50, h - 240 + moneyH - 30);
        font.setColor(1, 1, 1, 1);

        if (eVisible && !driving) {
            font.getData().setScale(2.6f);
            font.setColor(0.1f, 0.2f, 0.5f, 1);
            font.draw(hudBatch, "E", eBtn.x, h - eBtn.y - eBtn.height / 2f + 18,
                    eBtn.width, Align.center, false);
            font.setColor(1, 1, 1, 1);
        }

        if (driving) {
            // цифры по центру круга
            String spd = Math.abs((int) (currentCar.speed * 3.6f)) + " км/ч";
            com.badlogic.gdx.graphics.g2d.GlyphLayout sg = new com.badlogic.gdx.graphics.g2d.GlyphLayout();
            sg.setText(font, spd);
            font.draw(hudBatch, spd, w / 2f - 260, 120 + sg.height / 2f, 520, Align.center, false);
        }

        font.getData().setScale(1.2f);
        if (messageTimer > 0) {
            font.draw(hudBatch, message, 35, 220);
            messageTimer -= Gdx.graphics.getDeltaTime();
        }
        if (bigMessageTimer > 0) {
            font.getData().setScale(6f);
            font.setColor(1f, 0.15f, 0.15f, 1);
            font.draw(hudBatch, bigMessage, w / 2f, h / 2f + 60, 0, Align.center, false);
            font.setColor(1, 1, 1, 1);
            bigMessageTimer -= Gdx.graphics.getDeltaTime();
        }
        if (driving) {
            font.getData().setScale(1.6f);
            font.draw(hudBatch, "EXIT", exitBtn.x + 42,
                    h - exitBtn.y - exitBtn.height / 2f + 20);
        }
        hudBatch.end();
    }

    // пятиконечная звезда треугольниками — работает в режиме Filled
    private void drawStar(float cx, float cy, float r) {
        for (int i = 0; i < 10; i++) {
            float a1 = MathUtils.PI / 2 + i * MathUtils.PI / 5;
            float a2 = MathUtils.PI / 2 + (i + 1) * MathUtils.PI / 5;
            float r1 = i % 2 == 0 ? r : r * 0.45f;
            float r2 = (i + 1) % 2 == 0 ? r : r * 0.45f;
            shapes.triangle(cx, cy,
                    cx + MathUtils.cos(a1) * r1, cy + MathUtils.sin(a1) * r1,
                    cx + MathUtils.cos(a2) * r2, cy + MathUtils.sin(a2) * r2);
        }
    }

    // заставка: 2 с проявление, 5 с персонаж машет, 2 с заголовок, кнопка, 2 с затемнение
    private void drawIntro() {
        if (introPhase == 0 && introT >= 2) { introPhase = 1; introT = 0; }
        if (introPhase == 1 && introT >= 5) { introPhase = 2; introT = 0; }
        if (introPhase == 2 && introT >= 2) { introPhase = 3; introT = 0; }

        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();

        // персонаж у дома: камера со стороны улицы
        cam.position.set(player.pos.x + 2.2f, 2.0f, player.pos.z + 5.2f);
        cam.lookAt(player.pos.x, 1.5f, player.pos.z - 4f);
        cam.up.set(0, 1, 0);
        cam.update();

        Gdx.gl.glViewport(0, 0, (int) w, (int) h);
        Gdx.gl.glClearColor(0.5f, 0.7f, 0.95f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        modelBatch.begin(cam);
        modelBatch.render(statics, environment);
        modelBatch.render(player.instance, environment);
        modelBatch.end();

        // машет рукой: правая поднята и качается
        if (!playerNodesSearched) {
            playerNodesSearched = true;
            pLegL = player.instance.getNode("legL", true);
            pLegR = player.instance.getNode("legR", true);
            pArmL = player.instance.getNode("armL", true);
            pArmR = player.instance.getNode("armR", true);
        }
        if (pArmR != null) {
            float wave = MathUtils.sin(introT * 6) * 25f;
            pArmR.rotation.setFromAxis(Vector3.X, 140f + wave);
            pArmL.rotation.setFromAxis(Vector3.X, 0);
            pLegL.rotation.setFromAxis(Vector3.X, 0);
            pLegR.rotation.setFromAxis(Vector3.X, 0);
            player.instance.calculateTransforms();
        }

        shapes.begin(ShapeRenderer.ShapeType.Filled);
        if (introPhase == 0) {
            shapes.setColor(0, 0, 0, MathUtils.clamp(1 - introT / 2f, 0, 1));
            shapes.rect(0, 0, w, h);
        } else if (introPhase == 4) {
            shapes.setColor(0, 0, 0, MathUtils.clamp(goT / 2f, 0, 1));
            shapes.rect(0, 0, w, h);
        } else if (introPhase >= 3) {
            // жёлтая кнопка, прозрачность 65%
            shapes.setColor(1f, 0.9f, 0.1f, 0.65f);
            shapes.rect(goBtn.x, h - goBtn.y - goBtn.height, goBtn.width, goBtn.height);
        }
        shapes.end();

        hudBatch.begin();
        if (introPhase >= 2) {
            float alpha = introPhase == 2 ? MathUtils.clamp(introT / 2f, 0, 1) : 1;
            com.badlogic.gdx.graphics.g2d.GlyphLayout gl =
                    new com.badlogic.gdx.graphics.g2d.GlyphLayout();
            // «GOOGLE City» — вполовину уже прежнего: 80% / 1,5 ≈ 53% ширины экрана
            font.getData().setScale(1f);
            gl.setText(font, "GOOGLE City");
            float big = (w * 0.53f) / gl.width;
            font.getData().setScale(big * 0.45f);
            font.setColor(1, 1, 1, alpha);
            font.draw(hudBatch, "Добро пожаловать в", 0, h / 2f + 140, w, Align.center, false);
            font.getData().setScale(big);
            font.setColor(0.85f, 0.05f, 0.05f, alpha);
            font.draw(hudBatch, "GOOGLE City", 0, h / 2f + 20, w, Align.center, false);
            font.setColor(1, 1, 1, 1);
        }
        if (introPhase >= 3 && introPhase < 4) {
            font.getData().setScale(2.2f);
            font.setColor(0.1f, 0.6f, 0.15f, 1);
            font.draw(hudBatch, "Погнали", goBtn.x, h - goBtn.y - goBtn.height / 2f + 24,
                    goBtn.width, Align.center, false);
            font.setColor(1, 1, 1, 1);
        }
        hudBatch.end();

        if (introPhase == 4) {
            goT += Gdx.graphics.getDeltaTime();
            if (goT >= 2) { intro = false; introT = 0; }
            return;
        }
        introT += Gdx.graphics.getDeltaTime();

        if (introPhase >= 3) {
            boolean touched = false;
            for (int i = 0; i < 5; i++) if (Gdx.input.isTouched(i)) touched = true;
            if (touched && goBtn.contains(Gdx.input.getX(), Gdx.input.getY()) && !goHeld) {
                introPhase = 4;
                goT = 0;
            }
            goHeld = touched;
        }
    }

    // карта мира на весь экран: зум по 20%, перетаскивание пальцем
    private void drawMapFullscreen() {
        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        Gdx.gl.glClearColor(0.08f, 0.08f, 0.1f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        float scale = 1f + zoomStep * 0.2f;
        float span = WORLD / scale;
        float size = Math.max(w, h) - 40;
        float cxp = MathUtils.clamp(player.pos.x + mapPanX, -WORLD / 2, WORLD / 2);
        float czp = MathUtils.clamp(player.pos.z + mapPanY, -WORLD / 2, WORLD / 2);
        float mx = (w - size) / 2f, my = (h - size) / 2f;

        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.2f, 0.6f, 0.25f, 1);
        for (int i = 0; i < parkRects.size; i++) {
            float[] p = parkRects.get(i);
            if (Math.abs(p[0] - cxp) > span / 2 + p[2] || Math.abs(p[1] - czp) > span / 2 + p[2]) continue;
            float x1 = mx + ((p[0] - p[2] - cxp) / span + 0.5f) * size;
            float x2 = mx + ((p[0] + p[2] - cxp) / span + 0.5f) * size;
            float y1 = my + (0.5f - (p[1] + p[2] - czp) / span) * size;
            float y2 = my + (0.5f - (p[1] - p[2] - czp) / span) * size;
            shapes.rect(x1, y1, x2 - x1, y2 - y1);
        }
        shapes.setColor(0.45f, 0.45f, 0.55f, 1);
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (Math.abs(b[0] - cxp) > span / 2 + b[2] || Math.abs(b[1] - czp) > span / 2 + b[3]) continue;
            float x1 = mx + ((b[0] - b[2] - cxp) / span + 0.5f) * size;
            float x2 = mx + ((b[0] + b[2] - cxp) / span + 0.5f) * size;
            float y1 = my + (0.5f - (b[1] + b[3] - czp) / span) * size;
            float y2 = my + (0.5f - (b[1] - b[3] - czp) / span) * size;
            shapes.rect(x1, y1, x2 - x1, y2 - y1);
        }
        shapes.setColor(0.25f, 0.45f, 1f, 1);
        for (int i = 0; i < policeStations.size; i++) {
            float[] s = policeStations.get(i);
            float x1 = mx + ((s[0] - s[2] - cxp) / span + 0.5f) * size;
            float x2 = mx + ((s[0] + s[2] - cxp) / span + 0.5f) * size;
            float y1 = my + (0.5f - (s[1] + s[2] - czp) / span) * size;
            float y2 = my + (0.5f - (s[1] - s[2] - czp) / span) * size;
            shapes.rect(x1, y1, x2 - x1, y2 - y1);
        }
        shapes.setColor(0.5f, 0.5f, 0.5f, 1);
        for (int i = 0; i < cars.size; i++)
            if (!cars.get(i).police) dotZoom(cars.get(i).pos, mx, my, size, 8, cxp, czp, span);
        shapes.setColor(1, 0.2f, 0.2f, 1);
        for (int i = 0; i < cars.size; i++)
            if (cars.get(i).police) dotZoom(cars.get(i).pos, mx, my, size, 11, cxp, czp, span);
        shapes.setColor(0.2f, 1, 0.3f, 1);
        for (int i = 0; i < pickups.size; i++) dotZoom(pickups.get(i), mx, my, size, 11, cxp, czp, span);
        // герой — крупная синяя точка
        shapes.setColor(0.2f, 0.45f, 1f, 1);
        dotZoom(player.pos, mx, my, size, 18, cxp, czp, span);
        shapes.setColor(1f, 0.9f, 0.1f, 0.85f);
        shapes.rect(zoomBtn.x, zoomBtn.y, zoomBtn.width, zoomBtn.height);
        shapes.end();

        hudBatch.begin();
        font.getData().setScale(1.6f);
        font.draw(hudBatch, "Карта: " + (int) (scale * 100) + "% — тяни пальцем, тап закрывает",
                w / 2f, h - 40, 0, Align.center, false);
        font.getData().setScale(2f);
        font.setColor(0.1f, 0.2f, 0.5f, 1);
        font.draw(hudBatch, "+", zoomBtn.x, zoomBtn.y + zoomBtn.height / 2f + 26,
                zoomBtn.width, Align.center, false);
        font.setColor(1, 1, 1, 1);
        hudBatch.end();
    }

    // точка на карте с зумом: координаты относительно центра-героя
    private void dotZoom(Vector3 p, float mx, float my, float size,
                         float r, float cx, float cz, float span) {
        float dx = p.x - cx, dz = p.z - cz;
        if (Math.abs(dx) > span / 2 + r || Math.abs(dz) > span / 2 + r) return;
        float u = dx / span + 0.5f, v = dz / span + 0.5f;
        shapes.circle(mx + u * size, my + (1 - v) * size, r);
    }

    private void dot(Vector3 p, float mx, float my, int size, float r) {
        float u = (p.x + WORLD / 2) / WORLD;
        float v = (p.z + WORLD / 2) / WORLD;
        shapes.circle(mx + u * size, my + (1 - v) * size, r);
    }

    @Override
    public void resize(int width, int height) {
        if (crashText != null || cam == null) return;
        cam.viewportWidth = width;
        cam.viewportHeight = height;
        cam.update();
        // EXIT внизу справа, «Погнали» уже в 1,5 раза прежней широкой версии
        exitBtn.set(width - 170, 170, 140, 140);
        goBtn.set((width - 430) / 2f, height * 0.72f, 430, 115);
        zoomBtn.set(width - 320, 40, 260, 120);
    }

    @Override public void pause() { }
    @Override public void resume() { }

    @Override
    public void dispose() {
        if (citySound != null) citySound.dispose();
        if (engineSound != null) engineSound.dispose();
        if (sirenSound != null) sirenSound.dispose();
        if (clickSound != null) clickSound.dispose();
        if (brakeSound != null) brakeSound.dispose();
        modelBatch.dispose();
        hudBatch.dispose();
        shapes.dispose();
        font.dispose();
        for (Model m : markingModels) m.dispose();
        if (carModels != null) for (Model m : carModels) m.dispose();
        if (humanoidModels != null) for (Model m : humanoidModels) m.dispose();
        policeModel.dispose();
        truckModel.dispose();
        motoModel.dispose();
        scooterModel.dispose();
        sigModel.dispose();
        pickupModel.dispose();
        if (treeModel != null) treeModel.dispose();
        if (poleModel != null) poleModel.dispose();
        if (lightModel != null) lightModel.dispose();
        if (signModel != null) signModel.dispose();
        if (lensR != null) lensR.dispose();
        if (lensY != null) lensY.dispose();
        if (lensG != null) lensG.dispose();
        if (bloodModel != null) bloodModel.dispose();
        if (dogModel != null) dogModel.dispose();
        if (catModel != null) catModel.dispose();
    }

}
