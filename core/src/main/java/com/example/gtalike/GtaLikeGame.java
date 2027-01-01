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

    // сутки: утро 3 мин, день 8 мин, вечер 3 мин, ночь 7 мин
    public static final float MORN = 180f, DAYL = 480f, EVE = 180f, NIGHT = 420f;
    public static final float CYCLE = MORN + DAYL + EVE + NIGHT;
    private float dayT;          // текущее время суток, секунды
    private float dayLight = 1f; // освещённость 0..1 для смены суток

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
    private Model palmModel, gullModel;
    private final Array<ModelInstance> gulls = new Array<>();
    private final Array<float[]> gullData = new Array<>(); // cx,cz,r,скорость,фаза,высота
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
    private Sound sirenSound, clickSound, brakeSound, stepSound;
    private long sirenId = -1;
    private boolean prevBlink;
    private float brakeCd;
    private float stepDist; // сколько метров прошли с последнего шага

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
    private Model dogLegModel, catLegModel;
    public final Array<float[]> policeStations = new Array<>(); // x, z, half
    private float mapPanX, mapPanY;          // сдвиг карты пальцем
    private float mapTouchStartX, mapTouchStartY;
    private boolean mapDragging;
    private float overspeedT;                // сколько секунд превышаем на мото

    private final Rectangle exitBtn = new Rectangle();
    // кнопки вождения справа: газ, тормоз, лево, право, ручник
    private final Rectangle btnGas = new Rectangle();
    private final Rectangle btnBrake = new Rectangle();
    private final Rectangle btnLeft = new Rectangle();
    private final Rectangle btnRight = new Rectangle();
    private final Rectangle btnHand = new Rectangle();
    private boolean handHeld;
    private boolean gasHeld, brakeHeld, leftHeld, rightHeld;

    private int joyPointer = -1;
    private int lookPointer = -1;   // палец, который крутит камеру
    private float lastLookX;        // прошлый X этого пальца
    private float lastLookY;        // прошлый Y — наклон камеры
    private float lookPitch;        // наклон камеры вверх/вниз, радианы
    private final Vector3 playerPrev = new Vector3(); // где игрок был кадр назад
    private boolean prevInit;
    private final Vector2 joyCenter = new Vector2();
    private final Vector2 joyVec = new Vector2();
    private boolean exitHeld, eHeld;
    public float turn, move;
    private float spin;
    private static final float JOY_R = 120;
    private final Vector3 tmp = new Vector3();
    private float camOrbit; // угол облёта камеры, радианы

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
        buildNature(); // море, пляж, лес, пальмы, чайки — вокруг города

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
        headGlowModel = box(new Color(1f, 0.95f, 0.55f, 1), 0.4f, 0.24f, 0.55f);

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
             if (nb != null) {
            float px = nb[0], pz = nb[1] + nb[3] + 2.5f;
            // точка может попасть внутрь соседнего дома: ищем свободное место по кругу
            if (collides(px, pz, 0.6f)) {
                boolean found = false;
                for (int rr = 2; rr <= 20 && !found; rr += 2) {
                    for (int a = 0; a < 16; a++) {
                        float ang = a * MathUtils.PI2 / 16f;
                        float cx = nb[0] + MathUtils.cos(ang) * (Math.max(nb[2], nb[3]) + rr);
                        float cz = nb[1] + MathUtils.sin(ang) * (Math.max(nb[2], nb[3]) + rr);
                        if (!collides(cx, cz, 0.6f)) { px = cx; pz = cz; found = true; break; }
                    }
                }
            }
            player.pos.set(px, 0, pz);
        }
        player.pos.y = groundY(player.pos.x, player.pos.z);
        player.instance.transform.setTranslation(player.pos);

        pickupModel = box(new Color(0.2f, 0.95f, 0.3f, 1), 1f, 1f, 1f);
        dogModel = buildAnimal(new Color(0.75f, 0.6f, 0.4f, 1), 1.0f);
        catModel = buildAnimal(new Color(0.8f, 0.8f, 0.85f, 1), 0.6f);
        dogLegModel = buildAnimalLeg(1.0f);
        catLegModel = buildAnimalLeg(0.6f);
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
        sirenSound = null; clickSound = null; brakeSound = null; stepSound = null;
        try {
            SoundGen.ensureSounds();
            citySound = Gdx.audio.newSound(Gdx.files.local("city.wav"));
            engineSound = Gdx.audio.newSound(Gdx.files.local("engine.wav"));
            sirenSound = Gdx.audio.newSound(Gdx.files.local("siren.wav"));
            clickSound = Gdx.audio.newSound(Gdx.files.local("click.wav"));
            brakeSound = Gdx.audio.newSound(Gdx.files.local("brake.wav"));
            try {
                stepSound = Gdx.audio.newSound(Gdx.files.local("step.wav"));
            } catch (Throwable ignored) {
                stepSound = null; // нет файла — шаги озвучим щелчком
            }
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
        if (Math.abs(x) > WORLD / 2 || Math.abs(z) > WORLD / 2) return 0.05f; // пляж
        int ix = MathUtils.clamp((int) Math.floor((x + off) / CELL), 0, GRID - 1);
        int iz = MathUtils.clamp((int) Math.floor((z + off) / CELL), 0, GRID - 1);
        for (int i = 0; i < fountainRects.size; i++) {
            float[] f = fountainRects.get(i);
            if (Math.abs(x - f[0]) < f[2] && Math.abs(z - f[1]) < f[2]) return 0.22f;
        }
        float lx = x - cellCenter(ix), lz = z - cellCenter(iz);
        boolean inside = Math.abs(lx) < (CELL - 8) / 2f && Math.abs(lz) < (CELL - 8) / 2f;
        if (parkGrid[ix][iz]) return inside ? 0.3f : 0f; // рампа до газона — земля 0
        if (ix % ROAD_STEP == 0 || iz % ROAD_STEP == 0) return 0;
        return inside ? 0.35f : 0f;
    }

    private Model box(Color c, float w, float h, float d) {
        return new ModelBuilder().createBox(w, h, d,
                new Material(ColorAttribute.createDiffuse(c)),
                VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal);
    }

    private Model cyl(Color c, float dia, float h, float len) {
        return new ModelBuilder().createCylinder(dia, len, dia, 12,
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

    // колесо: круглый цилиндр, ось вдоль X машины
    private void addWheel(ModelBuilder mb, Color wheel, float x, float y, float z,
                          float dia, float thick) {
        Node wn = mb.node();
        wn.translation.set(x, y, z);
        wn.rotation.setFromAxis(Vector3.Z, 90f);
        mb.part("wheel", GL20.GL_TRIANGLES, ATTR, mat(wheel))
                .cylinder(dia, thick, dia, 12);
    }

    // легковая машина: кузов, кабина, окна, круглые колёса, фары, стопы; у полиции — мигалки
    private Model carModel(Color body, float w, float h, float d, boolean police) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float y0 = 0.55f;

        mb.node().translation.set(0, y0 + h / 2, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(body)).box(w, h, d);

        Color glass = new Color(0.15f, 0.2f, 0.28f, 1);
        mb.node().translation.set(0, y0 + h + 0.28f, -d * 0.06f);
        mb.part("cabin", GL20.GL_TRIANGLES, ATTR, mat(glass)).box(w - 0.45f, 0.55f, d * 0.42f);

        // боковые окна: вплотную к кабине, чуть выступают из кузова
        Color sideGlass = new Color(0.6f, 0.75f, 0.9f, 1);
        float wy = y0 + h + 0.28f;
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.03f), wy, -d * 0.06f);
            mb.part("cwin", GL20.GL_TRIANGLES, ATTR, mat(sideGlass))
                    .box(0.1f, 0.42f, d * 0.36f);
        }

        Color wheel = new Color(0.07f, 0.07f, 0.07f, 1);
        float wx = w / 2 - 0.1f, wz = d / 2 - 0.7f;
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2)
                addWheel(mb, wheel, sx * wx, 0.35f, sz * wz, 0.7f, 0.3f);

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

    // грузовик: кабина с лобовым и боковыми стёклами, задним окном, кузов, шесть колёс
    private Model buildTruck() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float w = 2.6f, len = 8.5f;

        mb.node().translation.set(0, 1.6f, len / 2 - 1.4f);
        mb.part("cab", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.15f, 0.35f, 0.65f, 1)))
                .box(w, 2.2f, 2.6f);

        // лобовое стекло: наклонная панель во всю кабину
        Node wsn = mb.node();
        wsn.translation.set(0, 2.2f, len / 2 - 0.05f);
        wsn.rotation.setFromAxis(Vector3.X, -12f);
        mb.part("glass", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.15f, 0.2f, 0.28f, 1)))
                .box(w - 0.4f, 1.3f, 0.25f);

        Color sideGlass = new Color(0.6f, 0.75f, 0.9f, 1);
        for (int s = -1; s <= 1; s += 2) {
            mb.node().translation.set(s * (w / 2 - 0.03f), 2.0f, len / 2 - 1.4f);
            mb.part("cwin", GL20.GL_TRIANGLES, ATTR, mat(sideGlass))
                    .box(0.1f, 0.9f, 1.9f);
        }

        // заднее окно кабины
        mb.node().translation.set(0, 2.0f, len / 2 - 2.8f);
        mb.part("rwin", GL20.GL_TRIANGLES, ATTR, mat(sideGlass))
                .box(w - 0.5f, 0.8f, 0.2f);

        mb.node().translation.set(0, 1.9f, -1.2f);
        mb.part("cargo", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.85f, 0.85f, 0.88f, 1)))
                .box(w, 2.6f, 5.6f);

        Color wheel = new Color(0.07f, 0.07f, 0.07f, 1);
        float wx = w / 2 - 0.15f;
        float[] wz = {len / 2 - 1.3f, -len / 2 + 1.0f, -len / 2 + 2.4f};
        for (float z : wz)
            for (int s = -1; s <= 1; s += 2)
                addWheel(mb, wheel, s * wx, 0.55f, z, 1.1f, 0.4f);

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

    // мотоцикл или самокат: круглые колёса, руль, сиденье, фара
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
        for (int s = -1; s <= 1; s += 2)
            addWheel(mb, wheel, 0, wr, s * (len / 2 - 0.15f), wr * 2, 0.16f);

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

    // пальма: тонкий ствол и четыре отклонённых листа
    private Model buildPalm() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Node tn = mb.node();
        tn.translation.set(0, 3.2f, 0);
        tn.rotation.setFromAxis(Vector3.Z, 6f);
        mb.part("trunk", GL20.GL_TRIANGLES, ATTR, mat(new Color(0.55f, 0.4f, 0.2f, 1)))
                .cylinder(0.35f, 6.4f, 0.35f, 8);

        Color frond = new Color(0.25f, 0.65f, 0.2f, 1);
        for (int k = 0; k < 4; k++) {
            int dx = (k == 0 ? 1 : k == 1 ? -1 : 0);
            int dz = (k == 2 ? 1 : k == 3 ? -1 : 0);
            Node fn = mb.node();
            fn.translation.set(dx * 1.7f, 6.35f, dz * 1.7f);
            if (dx != 0) fn.rotation.setFromAxis(Vector3.Z, dx * 38f);
            else fn.rotation.setFromAxis(Vector3.X, -dz * 38f);
            mb.part("frond", GL20.GL_TRIANGLES, ATTR, mat(frond)).box(3.4f, 0.12f, 1.1f);
        }
        return mb.end();
    }

    // чайка: тельце и два крыла
    private Model buildGull() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Color white = new Color(0.95f, 0.95f, 0.98f, 1);
        mb.node().translation.set(0, 0, 0);
        mb.part("body", GL20.GL_TRIANGLES, ATTR, mat(white)).box(0.2f, 0.12f, 0.7f);
        mb.node().translation.set(-0.75f, 0.08f, 0);
        mb.part("wing", GL20.GL_TRIANGLES, ATTR, mat(white)).box(1.3f, 0.06f, 0.32f);
        mb.node().translation.set(0.75f, 0.08f, 0);
        mb.part("wing", GL20.GL_TRIANGLES, ATTR, mat(white)).box(1.3f, 0.06f, 0.32f);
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
        // палитра кварталов: бетон, серый, тёмный, песочный, графит + два кирпичных
        Color[] palette = {
                new Color(0.75f, 0.72f, 0.65f, 1), new Color(0.55f, 0.58f, 0.62f, 1),
                new Color(0.45f, 0.50f, 0.55f, 1), new Color(0.70f, 0.55f, 0.45f, 1),
                new Color(0.35f, 0.40f, 0.45f, 1),
                new Color(0.62f, 0.35f, 0.22f, 1), // кирпич тёмный
                new Color(0.72f, 0.48f, 0.33f, 1)  // кирпич светлый
        };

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

        // разметка: жёлтая осевая, белые края, полосы зебр и стоп-линии
        java.util.ArrayList<float[]> marksY = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> marksW = new java.util.ArrayList<>();

        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            float rx = cellCenter(gx);
            for (int gz = 0; gz < GRID; gz++) {
                if (gz % ROAD_STEP == 0) continue;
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
        // зебры: полосы вдвое длиннее прежних (5,2 м), ширина перехода 26 м
        for (float[] z : zebras) {
            if (z[2] == 0) {
                for (float x = z[0] - 13; x <= z[0] + 13.01f; x += 2f)
                    marksW.add(new float[]{x, 0.035f, z[1], 0.8f, 0.05f, 5.2f});
            } else {
                for (float zo = z[1] - 13; zo <= z[1] + 13.01f; zo += 2f)
                    marksW.add(new float[]{z[0], 0.035f, zo, 5.2f, 0.05f, 0.8f});
            }
        }
        // стоп-линии перед перекрёстками — со стороны правой полосы по ходу движения
        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            float rx = cellCenter(gx);
            for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
                float cx2 = cellCenter(gx), cz2 = cellCenter(gz);
                if (gz + ROAD_STEP < GRID) // едем +Z по левой полосе — стоп перед перекрёстком
                    marksW.add(new float[]{rx - 6, 0.035f, cz2 - 9, 12f, 0.05f, 0.7f});
                if (gz - ROAD_STEP >= 0)   // едем -Z
                    marksW.add(new float[]{rx + 6, 0.035f, cz2 + 9, 12f, 0.05f, 0.7f});
                if (gx + ROAD_STEP < GRID) // едем +X
                    marksW.add(new float[]{cx2 - 9, 0.035f, rz(gz) + 6, 0.7f, 0.05f, 12f});
                if (gx - ROAD_STEP >= 0)   // едем -X
                    marksW.add(new float[]{cx2 + 9, 0.035f, rz(gz) - 6, 0.7f, 0.05f, 12f});
            }
        }

        buildMarking(marksY, mat(new Color(0.9f, 0.75f, 0.15f, 1)));
        buildMarking(marksW, mat(new Color(0.85f, 0.85f, 0.85f, 1)));

        // выбор блоков под полицейские участки: ровно три, не на дорогах
        boolean[][] policeBlock = new boolean[GRID][GRID];
        for (int i = 0; i < 3; i++) {
            int pgi = MathUtils.random(GRID - 1), pgz = MathUtils.random(GRID - 1);
            if (pgi % ROAD_STEP == 0 || pgz % ROAD_STEP == 0) { i--; continue; }
            policeBlock[pgi][pgz] = true;
        }

        // город: каждая поверхность и каждый цвет домов — своя модель
        java.util.ArrayList<float[]> sidewalks = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> grass = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> fountains = new java.util.ArrayList<>();
        java.util.ArrayList<float[]> policeBlds = new java.util.ArrayList<>();
        java.util.ArrayList<float[]>[] blds = new java.util.ArrayList[palette.length];
        for (int i = 0; i < palette.length; i++) blds[i] = new java.util.ArrayList<>();

        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (gx % ROAD_STEP == 0 || gz % ROAD_STEP == 0) continue;
                float x = cellCenter(gx);
                float z = cellCenter(gz);

                // примерно каждый девятый блок — парк или сквер
                if (MathUtils.random() < 0.11f) {
                    grass.add(new float[]{x, 0.15f, z, CELL - 8, 0.3f, CELL - 8});
                    parkGrid[gx][gz] = true;
                    parkRects.add(new float[]{x, z, (CELL - 8) / 2f});
                    if (MathUtils.random() < 0.35f) {
                        fountains.add(new float[]{x, 0.15f, z, 4f, 0.3f, 4f});
                        fountainRects.add(new float[]{x, z, 2f});
                    }
                    continue;
                }

                sidewalks.add(new float[]{x, 0.17f, z, CELL - 8, 0.35f, CELL - 8});

                // полицейский участок: синее здание не выше трёх этажей (9 м)
                if (policeBlock[gx][gz]) {
                    float bh = 9f;
                    policeBlds.add(new float[]{x, bh / 2f, z, 16f, bh, 12f});
                    buildingRects.add(new float[]{x, z, 8f, 6f, bh});
                    policeStations.add(new float[]{x, z, Math.max(8f, 6f) + 0.5f});
                    continue;
                }

                // разные кварталы: треть блоков — два дома поменьше вместо одного
                if (MathUtils.random() < 0.35f) {
                    boolean alongX = MathUtils.randomBoolean();
                    for (int s = -1; s <= 1; s += 2) {
                        float bw2 = MathUtils.random(7, 9);
                        float bd2 = MathUtils.random(10, 16);
                        float bh2 = MathUtils.random(7, 26);
                        float bx = alongX ? x + s * 5f : x;
                        float bz = alongX ? z : z + s * 5f;
                        blds[MathUtils.random(palette.length - 1)]
                                .add(new float[]{bx, bh2 / 2f, bz, bw2, bh2, bd2});
                        buildingRects.add(new float[]{bx, bz, bw2 / 2f, bd2 / 2f, bh2});
                    }
                    continue;
                }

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
        buildMarking(policeBlds, mat(new Color(0.2f, 0.35f, 0.85f, 1)));

        buildWindows();
    }

    // rz-хелпер для стоп-линий горизонтальных дорог
    private static float rz(int gz) {
        return (gz - GRID / 2) * CELL + CELL / 2f;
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
        java.util.ArrayList<float[]> litWins = new java.util.ArrayList<>();
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (b[4] <= 2) continue;
            float cx = b[0], cz = b[1], hw = b[2], hd = b[3], bh = b[4];
            int cols = MathUtils.clamp((int) (hw * 2 / 5f), 1, 3);
            int floors = MathUtils.clamp((int) ((bh - 4.5f) / 3.5f), 1, 10);
            float sx = hw * 2 / (cols + 1);
            float sz = hd * 2 / (cols + 1);
            for (int f = 0; f < floors; f++) {
                float y = 3.6f + f * 3.5f;
                if (y + 1.2f > bh - 0.5f) break;
                for (int j = 0; j < cols; j++) {
                    float ox = (j - (cols - 1) / 2f) * sx;
                    float oz = (j - (cols - 1) / 2f) * sz;
                    boolean lit = MathUtils.random() < 0.35f;
                    float ws = lit ? 1.7f : 1.5f, hs = lit ? 2.2f : 2.0f;
                    wins.add(new float[]{cx + ox, y, cz + hd + 0.08f, ws, hs, 0.15f});
                    wins.add(new float[]{cx + ox, y, cz - hd - 0.08f, ws, hs, 0.15f});
                    wins.add(new float[]{cx + hw + 0.08f, y, cz + oz, 0.15f, hs, ws});
                    wins.add(new float[]{cx - hw - 0.08f, y, cz + oz, 0.15f, hs, ws});
                    if (lit) {
                        litWins.add(new float[]{cx + ox, y, cz + hd + 0.09f, ws, hs, 0.14f});
                        litWins.add(new float[]{cx + ox, y, cz - hd - 0.09f, ws, hs, 0.14f});
                        litWins.add(new float[]{cx + hw + 0.09f, y, cz + oz, 0.14f, hs, ws});
                        litWins.add(new float[]{cx - hw - 0.09f, y, cz + oz, 0.14f, hs, ws});
                    }
                }
            }
            doors.add(new float[]{cx, 1.45f, cz + hd + 0.06f, 1.4f, 2.2f, 0.12f});
        }
        buildMarking(wins, mat(new Color(0.55f, 0.78f, 0.95f, 1)));
        buildMarking(doors, mat(new Color(0.25f, 0.18f, 0.12f, 1)));
        buildLitWindows(litWins, mat(new Color(1f, 0.85f, 0.35f, 1)));
    }

    // светящиеся окна строим отдельными моделями — они рисуются только ночью
    private void buildLitWindows(java.util.ArrayList<float[]> boxes, Material m) {
        int CHUNK = 2000;
        for (int start = 0; start < boxes.size(); start += CHUNK) {
            int end = Math.min(boxes.size(), start + CHUNK);
            ModelBuilder b = new ModelBuilder();
            b.begin();
            MeshPartBuilder p = b.part("litwin", GL20.GL_TRIANGLES, ATTR, m);
            for (int i = start; i < end; i++) {
                float[] r = boxes.get(i);
                p.setVertexTransform(new Matrix4().translate(r[0], r[1], r[2]));
                p.box(r[3], r[4], r[5]);
            }
            Model mm = b.end();
            litWinModels.add(mm);
            litWinInstances.add(new ModelInstance(mm));
        }
    }

    // природа вокруг города: море, пляж, лес, пальмы, чайки
    private void buildNature() {
        // море: огромная плита под всем миром, верх на -1
        java.util.ArrayList<float[]> sea = new java.util.ArrayList<>();
        sea.add(new float[]{0, -2f, 0, WORLD * 4, 2, WORLD * 4});
        buildMarking(sea, mat(new Color(0.1f, 0.35f, 0.75f, 1)));

        // пляж: четыре полосы песка вокруг города, верх на 0.05
        java.util.ArrayList<float[]> sand = new java.util.ArrayList<>();
        sand.add(new float[]{0, -0.45f, WORLD / 2f + 40, WORLD + 80, 1, 80});
        sand.add(new float[]{0, -0.45f, -WORLD / 2f - 40, WORLD + 80, 1, 80});
        sand.add(new float[]{WORLD / 2f + 40, -0.45f, 0, 80, 1, WORLD});
        sand.add(new float[]{-WORLD / 2f - 40, -0.45f, 0, 80, 1, WORLD});
        buildMarking(sand, mat(new Color(0.9f, 0.8f, 0.55f, 1)));

        // лес и пальмы на песке: дерево и пальма вперемешку
        for (int i = 0; i < 60; i++) {
            float ang = MathUtils.random(MathUtils.PI2);
            float rr = WORLD / 2f + 14 + MathUtils.random(55);
            float tx = MathUtils.cos(ang) * rr, tz = MathUtils.sin(ang) * rr;
            ModelInstance mi = new ModelInstance(MathUtils.randomBoolean() ? treeModel : palmModel);
            float s = MathUtils.random(0.8f, 1.3f);
            mi.transform.setTranslation(tx, 0.05f, tz).scale(s, s, s);
            statics.add(mi);
        }

        // чайки кружат над городом и пляжем
        gullModel = buildGull();
        for (int i = 0; i < 10; i++) {
            gulls.add(new ModelInstance(gullModel));
            gullData.add(new float[]{
                    MathUtils.random(-WORLD / 3f, WORLD / 3f),
                    MathUtils.random(-WORLD / 3f, WORLD / 3f),
                    MathUtils.random(30, 90),
                    MathUtils.random(0.15f, 0.35f),
                    MathUtils.random(MathUtils.PI2),
                    MathUtils.random(15, 35)});
        }
    }

    // расстановка разрушаемых объектов: светофоры, столбы, деревья, знаки
    private void placeProps() {
        treeModel = buildTree();
        palmModel = buildPalm();
        poleModel = buildPole();
        lightModel = buildLight();
        signModel = buildSign();
        bloodModel = box(new Color(0.55f, 0.03f, 0.03f, 1), 1.6f, 0.03f, 1.6f);

        lensR = box(new Color(0.9f, 0.12f, 0.1f, 1), 0.3f, 0.3f, 0.08f);
        lensY = box(new Color(0.95f, 0.8f, 0.1f, 1), 0.3f, 0.3f, 0.08f);
        lensG = box(new Color(0.15f, 0.85f, 0.2f, 1), 0.3f, 0.3f, 0.08f);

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

        for (int gx = 0; gx < GRID; gx += ROAD_STEP) {
            for (int gz = 2; gz < GRID; gz += 6) {
                float x = cellCenter(gx), z = cellCenter(gz);
                for (int s = -1; s <= 1; s += 2)
                    props.add(new Prop(new ModelInstance(poleModel), Prop.LAMP,
                            x + s * 15f, z, 0.4f));
            }
        }
        for (int gz = 0; gz < GRID; gz += ROAD_STEP) {
            for (int gx = 2; gx < GRID; gx += 6) {
                float x = cellCenter(gx), z = cellCenter(gz);
                for (int s = -1; s <= 1; s += 2)
                    props.add(new Prop(new ModelInstance(poleModel), Prop.LAMP,
                            x, z + s * 15f, 0.4f));
            }
        }

        for (int i = 0; i < parkRects.size; i++) {
            float[] p = parkRects.get(i);
            int cnt = 3 + MathUtils.random(3);
            for (int k = 0; k < cnt; k++) {
                float half = p[2] - 4.5f;
                float tx = p[0] + MathUtils.random(-half, half);
                float tz = p[1] + MathUtils.random(-half, half);
                if (Math.abs(tx - p[0]) < 3.5f && Math.abs(tz - p[1]) < 3.5f) continue;
                if (groundY(tx, tz) < 0.25f) continue; // не ставим на дорогу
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

    // солнце и луна: круглые, едут с запада (-X) на восток (+X)
    private Model sunModel, moonModel;
    private Model headGlowModel;           // «луч» фар — ярко-жёлтая пластина перед машиной
    // светящиеся окна: отдельные модели, рисуем только в темноте
    private final Array<Model> litWinModels = new Array<>();
    private final Array<ModelInstance> litWinInstances = new Array<>();
    private ModelInstance sunInst, moonInst;
    private DirectionalLight sunLight;
    private float gullT; // таймер кружения чаек

    private Vector3 randomRoadPoint() {
        for (int tries = 0; tries < 50; tries++) {
            int gx = MathUtils.random(GRID - 1), gz = MathUtils.random(GRID - 1);
            if (gx % ROAD_STEP != 0 && gz % ROAD_STEP != 0) continue;
            return new Vector3(cellCenter(gx) + MathUtils.random(-8, 8), 0,
                    cellCenter(gz) + MathUtils.random(-8, 8));
        }
        return new Vector3(0, 0, 0);
    }

    // столкновение с домами; граница мира отодвинута, чтобы заезжать на пляж
    public boolean collides(float x, float z, float r) {
        if (Math.abs(x) > WORLD / 2 + 70 || Math.abs(z) > WORLD / 2 + 70) return true;
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (Math.abs(x - b[0]) < b[2] + r && Math.abs(z - b[1]) < b[3] + r) return true;
        }
        return false;
    }

    // камера не должна нырять в стены
    private boolean camBlocked(float x, float z) {
        for (int i = 0; i < buildingRects.size; i++) {
            float[] b = buildingRects.get(i);
            if (Math.abs(x - b[0]) < b[2] + 0.5f && Math.abs(z - b[1]) < b[3] + 0.5f) return true;
        }
        return false;
    }

    public void clampToWorld(Vector3 p) {
        float half = WORLD / 2 + 70; // до пляжа можно доехать, до моря — нет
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

        if (police) c.maxSpeed = 20f;
        else if (c.truck) c.maxSpeed = MathUtils.random(12f, 16f);
        else if (c.moto) c.maxSpeed = MathUtils.random(32f, 48f); // мото вдвое шустрее
        else c.maxSpeed = MathUtils.random(14f, 24f);

        c.sigs = new ModelInstance[4];
        for (int i = 0; i < 4; i++) c.sigs[i] = new ModelInstance(sigModel);

        // фары: две пластины-«луча», видны вечером и ночью
        c.glows = new ModelInstance[2];
        for (int i = 0; i < 2; i++) c.glows[i] = new ModelInstance(headGlowModel);

        if (c.moto) {
            c.rider = new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]);
        }
        cars.add(c);
    }

    private void spawnNpc() {
        Npc n = new Npc(new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]));
        n.speedMul = MathUtils.random(1.1f, 2.3f);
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
        float s = dog ? 1.0f : 0.6f;
        Animal a = new Animal(new ModelInstance(dog ? dogModel : catModel), dog ? 2.5f : 3.2f);
        a.size = s;
        Model lm = dog ? dogLegModel : catLegModel;
        a.legs = new ModelInstance[4];
        int k = 0;
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2)
                a.legs[k++] = new ModelInstance(lm);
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

    // зверь: тело, голова, хвост — лапы отдельно, чтобы их можно было анимировать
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
        return mb.end();
    }

    // лапа — отдельная модель
    private Model buildAnimalLeg(float s) {
        return new ModelBuilder().createBox(s * 0.12f, s * 0.4f, s * 0.12f,
                new Material(ColorAttribute.createDiffuse(new Color(0.15f, 0.12f, 0.1f, 1))), ATTR);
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

    // фаза светофоров: 0..5 красный, 5..6 жёлтый, 6..12 зелёный — весь город в одной фазе
    public float lightPhase() { return blinkT % 12f; }

    // столкновения машин с пропсами, пешеходами и животными
    private void hitProps() {
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            if (Math.abs(c.speed) < 0.6f) continue;
            float cr = c.moto ? 1.6f : 1.4f;
            for (int j = 0; j < props.size; j++) {
                Prop p = props.get(j);
                if (!p.alive) continue;
                float dx = p.pos.x - c.pos.x, dz = p.pos.z - c.pos.z;
                float rr = p.r + cr;
                if (dx * dx + dz * dz < rr * rr) {
                    float impact = Math.abs(c.speed);
                    p.knockDown(dx, dz);
                    if (p.type == Prop.LIGHT && j < lightCount) lensOn[j] = false;
                    // сбитое дерево, уехавшее на дорогу, убираем совсем
                    if (p.type == Prop.TREE && groundY(p.pos.x, p.pos.z) < 0.25f) p.alive = false;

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
                float rr = 1.7f + 0.35f;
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
        // животные сбиваются так же, как прохожие
        for (int i = 0; i < animals.size; i++) {
            Animal a = animals.get(i);
            if (a.down) continue;
            for (int j = 0; j < cars.size; j++) {
                Car c = cars.get(j);
                if (Math.abs(c.speed) < 1.5f) continue;
                float dx = a.pos.x - c.pos.x, dz = a.pos.z - c.pos.z;
                float rr = 1.7f + 0.4f;
                if (dx * dx + dz * dz < rr * rr) {
                    float impact = Math.abs(c.speed);
                    a.knockDown(dx, dz, impact);
                    c.speed *= 0.85f;
                    addBlood(a.pos, impact > 6f ? 1.6f : 1.0f);
                    if (c == currentCar && driving) say("Бедное животное!");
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
                if (mapDragging) mapDragging = false;
                else if (mapTapHeld) mapOpen = false;
            }
            mapTapHeld = touched;
            return;
        }
        turn = 0; move = 0; handHeld = false;
        gasHeld = brakeHeld = leftHeld = rightHeld = false;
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
            float gy = h - y; // кнопочные прямоугольники в координатах OpenGL

            if (driving && btnGas.contains(x, gy)) { gasHeld = true; continue; }
            if (driving && btnBrake.contains(x, gy)) { brakeHeld = true; continue; }
            if (driving && btnLeft.contains(x, gy)) { leftHeld = true; continue; }
            if (driving && btnRight.contains(x, gy)) { rightHeld = true; continue; }
            if (driving && btnHand.contains(x, gy)) { handHeld = true; continue; }

            if (driving && exitBtn.contains(x, gy)) {
                if (!exitHeld) toggleCar();
                exitHeld = true;
                anyExit = true;
                continue;
            }
            if (!driving && eVisible && eBtn.contains(x, gy)) {
                if (!eHeld) toggleCar();
                eHeld = true;
                anyE = true;
                continue;
            }
            if (x > w - 400 && y < 400 && !driving) {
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
            // правая половина — обзор: тянешь пальцем, камера поворачивается и наклоняется
            else if (!driving) {
                if (lookPointer == -1) {
                    lookPointer = i;
                    lastLookX = x;
                    lastLookY = y;
                }
                if (lookPointer == i) {
                    camOrbit -= (x - lastLookX) * 0.006f;
                    lookPitch = MathUtils.clamp(lookPitch - (y - lastLookY) * 0.004f, -0.35f, 0.7f);
                    lastLookX = x;
                    lastLookY = y;
                }
            }
        }
        if (!anyExit) exitHeld = false;
        // кнопки вождения важнее джойстика: применяем их последними
        if (driving) {
            if (gasHeld) move = 1;
            else if (brakeHeld) move = -1;
            if (leftHeld) turn = -1;
            else if (rightHeld) turn = 1;
        }

        if (!anyCorner) cornerHeld = false;
        eHeld = keyE || anyE;
        // отпустил палец обзора — камера замирает на месте
        if (lookPointer != -1 && !Gdx.input.isTouched(lookPointer)) lookPointer = -1;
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
            Car stuck = null;
            float bd = 6;
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                if (c.police || c.occupied) continue;
                float d = c.pos.dst(player.pos);
                if (d < bd) {
                    if (c.jammed) { if (stuck == null) stuck = c; }
                    else { bd = d; best = c; }
                }
            }
            if (best != null) {
                boolean fast = Math.abs(best.speed) > 3f;
                best.occupied = true;
                if (fast) best.speed *= 0.3f;
                currentCar = best;
                driving = true;
                best.rider = null;
                if (best.instance.model == motoModel || best.instance.model == scooterModel) {
                    ModelInstance mi = new ModelInstance(humanoidModels[MathUtils.random(humanoidModels.length - 1)]);
                    Npc owner = new Npc(mi);
                    owner.pos.set(best.pos.x, 0, best.pos.z);
                    owner.scareFrom(best.pos);
                    npcs.add(owner);
                }
                say(fast ? "Выхватил машину на ходу!" : "Едем! Слева руль, справа газ и тормоз, ручник по центру");
            } else if (stuck != null) {
                say("Машина стоит в пробке — не угнать");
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
        float bx = spawnX(), bz = spawnX();
        if (collides(bx, bz, 0.6f)) {
            boolean found = false;
            for (int rr = 2; rr <= 20 && !found; rr += 2) {
                for (int a = 0; a < 16; a++) {
                    float ang = a * MathUtils.PI2 / 16f;
                    float cx = bx + MathUtils.cos(ang) * rr;
                    float cz = bz + MathUtils.sin(ang) * rr;
                    if (!collides(cx, cz, 0.6f)) { bx = cx; bz = cz; found = true; break; }
                }
            }
        }
        player.pos.set(bx, 0, bz);
        player.pos.y = groundY(bx, bz);

        for (int i = 0; i < cars.size; i++) cars.get(i).speed = 0;
    }

    private void update(float dt) {
        if (intro || mapOpen) return;
        blinkT += dt;

        // сутки: утро 3 мин, день 8 мин, вечер 3 мин, ночь 7 мин — плавная смена
        dayT += dt;
        if (dayT >= CYCLE) dayT -= CYCLE;
        float daySpan = MORN + DAYL + EVE;
        if (dayT < MORN) dayLight = dayT / MORN;
        else if (dayT < MORN + DAYL) dayLight = 1f;
        else if (dayT < daySpan) dayLight = 1f - (dayT - MORN - DAYL) / EVE;
        else dayLight = 0f;

        // солнце и луна создаются при первом кадре
        if (sunInst == null) {
            sunModel = new ModelBuilder().createSphere(90, 90, 90, 16, 16,
                    mat(new Color(1f, 0.85f, 0.3f, 1)), ATTR);
            moonModel = new ModelBuilder().createSphere(45, 45, 45, 16, 16,
                    mat(new Color(0.92f, 0.92f, 0.97f, 1)), ATTR);
            sunInst = new ModelInstance(sunModel);
            moonInst = new ModelInstance(moonModel);
        }
        if (sunLight == null) {
            sunLight = new DirectionalLight().set(0.7f, 0.7f, 0.65f, -0.4f, -1f, -0.3f);
            environment.add(sunLight);
        }

        // свет: амбиент и направление от солнца зависят от времени суток
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight,
                0.15f + 0.5f * dayLight, 0.15f + 0.5f * dayLight, 0.2f + 0.5f * dayLight, 1f));
        float sxr = 0, syr = 1, szr = 0;
        if (dayT < daySpan && dayLight > 0.02f) {
            float p = dayT / daySpan;
            float sunX = -MathUtils.cos(MathUtils.PI * p) * 320f; // запад → восток
            float sunY = 60f + MathUtils.sin(MathUtils.PI * p) * 200f;
            sunInst.transform.setTranslation(player.pos.x + sunX, sunY, player.pos.z - 260f);
            sxr = -sunX; syr = -sunY; szr = 260f;
        }
        if (dayT >= daySpan) {
            float p = (dayT - daySpan) / NIGHT;
            float moonX = -MathUtils.cos(MathUtils.PI * p) * 320f;
            float moonY = 50f + MathUtils.sin(MathUtils.PI * p) * 180f;
            moonInst.transform.setTranslation(player.pos.x + moonX, moonY, player.pos.z - 260f);
            sxr = -moonX; syr = -moonY; szr = 260f;
        }
        float sl = (float) Math.sqrt(sxr * sxr + syr * syr + szr * szr);
        if (sl > 0.001f)
            sunLight.set(0.75f * dayLight, 0.72f * dayLight, 0.65f * dayLight,
                    sxr / sl, syr / sl, szr / sl);

        // чайки кружат
        gullT += dt;
        for (int i = 0; i < gulls.size; i++) {
            float[] d = gullData.get(i);
            float ang = d[4] + gullT * d[3];
            float gx2 = d[0] + MathUtils.cos(ang) * d[2];
            float gz2 = d[1] + MathUtils.sin(ang) * d[2];
            float gy = d[5] + MathUtils.sin(ang * 3f) * 2f;
            gulls.get(i).transform.setToRotation(Vector3.Y,
                    (ang + MathUtils.PI / 2) * MathUtils.radiansToDegrees);
            gulls.get(i).transform.setTranslation(gx2, gy, gz2);
        }

        if (driving) {
            currentCar.drive(dt, turn, move, this);
            // ручник: быстро гасим скорость
            if (handHeld && Math.abs(currentCar.speed) > 0.1f) {
                currentCar.speed -= Math.signum(currentCar.speed)
                        * Math.min(Math.abs(currentCar.speed), 30f * dt);
                currentCar.sync();
            }
            if (currentCar.moto && Math.abs(currentCar.speed) > 45f) { // мото теперь вдвое быстрее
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
            // движение относительно камеры: тянешь вверх — идёшь от камеры,
            // вбок — вбок на экране. Персонаж сам разворачивается в сторону движения
            float cfx = MathUtils.sin(camOrbit), cfz = MathUtils.cos(camOrbit);
            float dxw = cfx * move - cfz * turn;
            float dzw = cfz * move + cfx * turn;
            float mag = (float) Math.sqrt(dxw * dxw + dzw * dzw);
            player.walk(dt, dxw, dzw, Math.min(mag, 1f), this);
        }

        for (int i = 0; i < cars.size; i++) cars.get(i).update(dt, this);

        // столкновения: разъезд вдоль своих полос, а не толкание бортами
        for (int i = 0; i < cars.size; i++) {
            Car a = cars.get(i);
            for (int j = i + 1; j < cars.size; j++) {
                Car b = cars.get(j);
                float dx = b.pos.x - a.pos.x, dz = b.pos.z - a.pos.z;
                float d2 = dx * dx + dz * dz;
                float minD = 3.2f;
                if (d2 < minD * minD && d2 > 0.0001f) {
                    float dist = (float) Math.sqrt(d2);
                    float push = minD - dist;
                    float nx = dx / dist, nz = dz / dist;
                    float axf = MathUtils.sin(a.heading), azf = MathUtils.cos(a.heading);
                    float bxf = MathUtils.sin(b.heading), bzf = MathUtils.cos(b.heading);
                    float aDot = axf * nx + azf * nz;  // насколько a едет в сторону b
                    float bDot = -(bxf * nx + bzf * nz);
                    a.pos.x += axf * (aDot >= 0 ? -push * 0.5f : push * 0.5f);
                    a.pos.z += azf * (aDot >= 0 ? -push * 0.5f : push * 0.5f);
                    b.pos.x += bxf * (bDot >= 0 ? -push * 0.5f : push * 0.5f);
                    b.pos.z += bzf * (bDot >= 0 ? -push * 0.5f : push * 0.5f);
                    if (Math.abs(aDot) < 0.3f && Math.abs(bDot) < 0.3f) {
                        // борт в бок: расталкиваем поперёк — каждый на свою полосу
                        a.pos.x -= nx * push * 0.3f; a.pos.z -= nz * push * 0.3f;
                        b.pos.x += nx * push * 0.3f; b.pos.z += nz * push * 0.3f;
                    }
                    a.speed *= 0.5f;
                    b.speed *= 0.5f;
                    if (!a.occupied) a.bump();
                    if (!b.occupied) b.bump();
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

        // наклон на неровностях: перед и зад считаем высоту земли, машина наклоняется,
        // колёса стоят на поверхности, а не проваливаются и не взлетают
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            float fx = MathUtils.sin(c.heading), fz = MathUtils.cos(c.heading);
            float yf = groundY(c.pos.x + fx * c.len * 0.5f, c.pos.z + fz * c.len * 0.5f);
            float yb = groundY(c.pos.x - fx * c.len * 0.5f, c.pos.z - fz * c.len * 0.5f);
            c.pitch = MathUtils.atan2(yb - yf, Math.max(c.len, 0.5f));
            float gy2 = Math.max(yf, yb);
            c.pos.y += (gy2 - c.pos.y) * Math.min(1, 10f * dt);
            c.sync();
        }

        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            if (c.rider == null) continue;
            float fx = MathUtils.sin(c.heading), fz = MathUtils.cos(c.heading);
            c.rider.transform.setToRotation(Vector3.Y, c.heading * MathUtils.radiansToDegrees);
            c.rider.transform.setTranslation(c.pos.x - fx * 0.25f,
                    0.62f + c.pos.y, c.pos.z - fz * 0.25f);
        }

        hitProps();

        if (!driving) {
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                float dx = player.pos.x - c.pos.x, dz = player.pos.z - c.pos.z;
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
        for (int i = 0; i < cars.size; i++) {
            Car c = cars.get(i);
            c.syncSignals(blinkOn);
            // фары: пластины-«лучи» ставим перед машиной, видны при потемнении
            if (c.glows != null) {
                float fx = MathUtils.sin(c.heading), fz = MathUtils.cos(c.heading);
                float rx = fz, rz2 = -fx;
                float lx = c.w / 2 - 0.45f, lz = c.len / 2 + 0.35f, ly = 0.9f;
                for (int k = 0; k < 2; k++) {
                    float side = (k == 0) ? -1 : 1;
                    c.glows[k].transform.setToRotation(Vector3.Y,
                            c.heading * MathUtils.radiansToDegrees);
                    c.glows[k].transform.setTranslation(
                            c.pos.x + fx * lz + rx * side * lx,
                            ly + c.pos.y,
                            c.pos.z + fz * lz + rz2 * side * lx);
                }
            }
        }

        // камера мягко встаёт по ходу движения (только вперёд; палец обзора главнее)
        if (!driving) {
            if (!prevInit) { playerPrev.set(player.pos); prevInit = true; }
            float mdx = player.pos.x - playerPrev.x, mdz = player.pos.z - playerPrev.z;
            if (lookPointer == -1 && move > 0.25f && mdx * mdx + mdz * mdz > 1e-6f) {
                float m = MathUtils.atan2(mdx, mdz);
                float d = m - camOrbit;
                while (d > MathUtils.PI) d -= MathUtils.PI2;
                while (d < -MathUtils.PI) d += MathUtils.PI2;
                camOrbit += d * Math.min(1, 2.5f * dt);
            }
            playerPrev.set(player.pos);
        }

        if (firstPerson) {
            if (driving) {
                float h = currentCar.heading;
                Vector3 t = currentCar.pos;
                float eyeY = 1.6f + t.y;
                float fx = MathUtils.sin(h), fz = MathUtils.cos(h);
                cam.position.set(t.x + fx * 0.4f, eyeY, t.z + fz * 0.4f);
                cam.lookAt(t.x + fx * 10, eyeY, t.z + fz * 10);
            } else {
                // пешком от первого лица: взгляд туда, куда повернул камеру пальцем
                float fx = MathUtils.sin(camOrbit), fz = MathUtils.cos(camOrbit);
                float eyeY = 1.7f + player.pos.y;
                cam.position.set(player.pos.x, eyeY, player.pos.z);
                cam.lookAt(player.pos.x + fx * 10, eyeY + lookPitch * 10f, player.pos.z + fz * 10);
            }
        } else {
            Vector3 target = driving ? currentCar.pos : player.pos;
            float height = (driving ? 3.6f : 2.4f) + target.y + lookPitch * 4f;
            float dist = driving ? 7f : 4.5f;
            // за рулём камера держится за спиной, пешком — крутишь её пальцем
            float fx = driving ? MathUtils.sin(currentCar.heading) : MathUtils.sin(camOrbit);
            float fz = driving ? MathUtils.cos(currentCar.heading) : MathUtils.cos(camOrbit);
            while (dist > 1.2f && camBlocked(target.x - fx * dist, target.z - fz * dist)) {
                dist *= 0.7f;
            }
            tmp.set(target.x - fx * dist, height, target.z - fz * dist);
            cam.position.lerp(tmp, Math.min(1, dt * 6));
            cam.lookAt(target.x, 1.5f + target.y + lookPitch * 1.5f, target.z);
        }
        cam.up.set(0, 1, 0);
        cam.update();

        eVisible = false;
        if (!driving) {
            Car best = null;
            float bd = 6;
            for (int i = 0; i < cars.size; i++) {
                Car c = cars.get(i);
                if (c.police || c.occupied || c.jammed) continue;
                float d = c.pos.dst(player.pos);
                if (d < bd) { bd = d; best = c; }
            }
            if (best != null) {
                tmp.set(best.pos.x, 1.6f + best.pos.y, best.pos.z);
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
        // небо меняется с сутками: от ночного к дневному, на закате — тёплый оттенок
        Color sky = new Color(0.02f, 0.03f, 0.08f, 1).lerp(new Color(0.5f, 0.7f, 0.95f, 1), dayLight);
        float eveP = (dayT - MORN - DAYL) / EVE;
        if (eveP >= 0 && eveP <= 1)
            sky.lerp(new Color(0.9f, 0.5f, 0.3f, 1), 0.35f * (1 - Math.abs(eveP - 0.5f) * 2));
        float mornP = dayT / MORN;
        if (dayT < MORN)
            sky.lerp(new Color(0.85f, 0.6f, 0.4f, 1), 0.3f * (1 - Math.abs(mornP - 0.5f) * 2));
        Gdx.gl.glClearColor(sky.r, sky.g, sky.b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        modelBatch.begin(cam);
        modelBatch.render(statics, environment);
        // ночью часть окон домов светится
        if (dayLight < 0.45f && litWinInstances.size > 0)
            modelBatch.render(litWinInstances, environment);

        // солнце днём, луна ночью — круглые, высоко в небе
        if (sunInst != null && dayT < MORN + DAYL + EVE && dayLight > 0.02f)
            modelBatch.render(sunInst, environment);
        if (moonInst != null && dayT >= MORN + DAYL + EVE)
            modelBatch.render(moonInst, environment);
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
            if (c.rider != null && !c.occupied) modelBatch.render(c.rider, environment);
            if (c.sigs != null) {
                for (int k = 0; k < c.sigs.length; k++) {
                    if (k < c.sigOn.length && c.sigOn[k]) modelBatch.render(c.sigs[k], environment);
                }
            }
        }
        // в темноте рисуем свет фар: тёплый жёлтый
        if (dayLight < 0.45f) {
            for (int i = 0; i < cars.size; i++)
                if (cars.get(i).glows != null)
                    for (int k = 0; k < 2; k++)
                        modelBatch.render(cars.get(i).glows[k], environment);
        }
        for (int i = 0; i < props.size; i++) modelBatch.render(props.get(i).instance, environment);
        for (int i = 0; i < lightLens.size; i++) {
            if (lensOn != null && !lensOn[i]) continue;
            ModelInstance[] ls = lightLens.get(i);
            float t = blinkT % 12f; // вся фаза общая — цвет совпадает с логикой машин
            modelBatch.render(t < 5 ? ls[0] : t < 6 ? ls[1] : ls[2], environment);
        }
        for (int i = 0; i < gulls.size; i++) modelBatch.render(gulls.get(i), environment);
        for (int i = 0; i < bloods.size; i++) modelBatch.render(bloods.get(i), environment);
        for (int i = 0; i < npcs.size; i++)
            if (npcs.get(i).alive) modelBatch.render(npcs.get(i).instance, environment);
        for (int i = 0; i < animals.size; i++) {
            Animal a = animals.get(i);
            modelBatch.render(a.instance, environment);
            if (a.legs != null)
                for (int k = 0; k < a.legs.length; k++)
                    modelBatch.render(a.legs[k], environment);
        }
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
            clickSound.play(0.25f);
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
        // бег: чем быстрее идём (джойстик до края), тем шире размах
        float speedNow = moved / Math.max(dt, 0.001f);
        float amp = moved > 0.001f ? Math.min(0.85f, 0.55f + speedNow / 40f) : 0f;
        float swing = MathUtils.sin(walkPhase) * amp * MathUtils.radiansToDegrees;
        pLegL.rotation.setFromAxis(Vector3.X, swing);
        pLegR.rotation.setFromAxis(Vector3.X, -swing);
        pArmL.rotation.setFromAxis(Vector3.X, -swing);
        pArmR.rotation.setFromAxis(Vector3.X, swing);
        player.instance.calculateTransforms();

        // звук шагов: каждые 1,6 метра
        if (!driving && moved > 0.001f) {
            stepDist += moved;
            if (stepDist > 1.6f) {
                stepDist = 0;
                if (stepSound != null) stepSound.play(0.4f);
                else if (clickSound != null) clickSound.play(0.1f);
            }
        }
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

        // кошелёк: размер под текст, равные отступы 20 сверху и 20 справа от текста
        font.getData().setScale(2.2f);
        com.badlogic.gdx.graphics.g2d.GlyphLayout mg = new com.badlogic.gdx.graphics.g2d.GlyphLayout();
        mg.setText(font, "$ " + money);
        float moneyW = mg.width + 60, moneyH = mg.height + 40;
        float walletTop = h - 20;

        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(0, 0, 0, 0.5f);
        shapes.rect(20, walletTop - moneyH, moneyW, moneyH);

        // спидометр: компактный круг внизу по центру, цифры в его центре
        if (driving) {
            shapes.setColor(0, 0, 0, 0.5f);
            shapes.circle(w / 2f, 150, 120);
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

        // кнопки вождения: газ и тормоз справа снизу, лево/право слева снизу, ручник по центру
        if (driving) {
            shapes.setColor(0.2f, 0.75f, 0.25f, 0.65f);
            shapes.rect(btnGas.x, h - btnGas.y - btnGas.height, btnGas.width, btnGas.height);
            shapes.setColor(0.85f, 0.2f, 0.15f, 0.65f);
            shapes.rect(btnBrake.x, h - btnBrake.y - btnBrake.height, btnBrake.width, btnBrake.height);
            shapes.setColor(0.3f, 0.45f, 0.85f, 0.65f);
            shapes.rect(btnLeft.x, h - btnLeft.y - btnLeft.height, btnLeft.width, btnLeft.height);
            shapes.rect(btnRight.x, h - btnRight.y - btnRight.height, btnRight.width, btnRight.height);
            shapes.setColor(0.95f, 0.6f, 0.1f, 0.65f);
            shapes.rect(btnHand.x, h - btnHand.y - btnHand.height, btnHand.width, btnHand.height);
        }

        // миникарта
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

        // звёзды: по центру сверху, на одной вертикальной линии центра с кошельком
        shapes.setColor(1f, 0.85f, 0.1f, 1);
        float starCy = walletTop - moneyH / 2f;
        float starR = 48, step = starR * 2.4f;
        float sx0 = w / 2f - (wanted - 1) * step / 2f;
        for (int i = 0; i < wanted; i++) drawStar(sx0 + i * step, starCy, starR);
        shapes.end();

        hudBatch.begin();

        // текст кошелька: точно по центру прямоугольника
        font.getData().setScale(2.2f);
        font.setColor(0.15f, 0.85f, 0.35f, 1);
        float rectCx = 20 + moneyW / 2f;
        float rectCy = walletTop - moneyH / 2f;
        font.draw(hudBatch, "$ " + money,
                rectCx - mg.width / 2f,
                rectCy + (font.getDescent() - font.getCapHeight()) / 2f);
        font.setColor(1, 1, 1, 1);

        if (eVisible && !driving) {
            font.getData().setScale(2.6f);
            font.setColor(0.1f, 0.2f, 0.5f, 1);
            font.draw(hudBatch, "E", eBtn.x, h - eBtn.y - eBtn.height / 2f + 18,
                    eBtn.width, Align.center, false);
            font.setColor(1, 1, 1, 1);
        }
        if (driving) {
            // цифры строго в центр круга: круг на высоте 150, шрифт подгоняем под круг
            font.getData().setScale(1.6f);
            String spd = Math.abs((int) (currentCar.speed * 3.6f)) + " км/ч";
            com.badlogic.gdx.graphics.g2d.GlyphLayout sg = new com.badlogic.gdx.graphics.g2d.GlyphLayout();
            sg.setText(font, spd);
            font.draw(hudBatch, spd, w / 2f - 260, 150 + sg.height / 2f, 520, Align.center, false);

            font.getData().setScale(1.5f);
            font.setColor(1, 1, 1, 1);
            font.draw(hudBatch, "Газ", btnGas.x, h - btnGas.y - btnGas.height / 2f + 14,
                    btnGas.width, Align.center, false);
            font.draw(hudBatch, "Тормоз", btnBrake.x, h - btnBrake.y - btnBrake.height / 2f + 14,
                    btnBrake.width, Align.center, false);
            font.draw(hudBatch, "Лево", btnLeft.x, h - btnLeft.y - btnLeft.height / 2f + 14,
                    btnLeft.width, Align.center, false);
            font.draw(hudBatch, "Право", btnRight.x, h - btnRight.y - btnRight.height / 2f + 14,
                    btnRight.width, Align.center, false);
            font.draw(hudBatch, "Ручник", btnHand.x, h - btnHand.y - btnHand.height / 2f + 14,
                    btnHand.width, Align.center, false);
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
        // отладка: показывает, что реально отдаёт джойстик. Уберём после проверки
        font.getData().setScale(1f);
        font.setColor(1f, 0.6f, 0.2f, 1f);
        font.draw(hudBatch, "move=" + move + " turn=" + turn, 20, h / 2f);
        font.setColor(1, 1, 1, 1);
        hudBatch.end();
    }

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

    // заставка: 2 с проявление, 2 с персонаж машет, 2 с заголовок, кнопка, 2 с затемнение
    private void drawIntro() {
        if (introPhase == 0 && introT >= 2) { introPhase = 1; introT = 0; }
        if (introPhase == 1 && introT >= 2) { introPhase = 2; introT = 0; }
        if (introPhase == 2 && introT >= 2) { introPhase = 3; introT = 0; }

        float w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();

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
            shapes.setColor(1f, 0.9f, 0.1f, 0.65f);
            shapes.rect(goBtn.x, h - goBtn.y - goBtn.height, goBtn.width, goBtn.height);
        }
        shapes.end();

        hudBatch.begin();
        if (introPhase >= 2) {
            float alpha = introPhase == 2 ? MathUtils.clamp(introT / 2f, 0, 1) : 1;
            com.badlogic.gdx.graphics.g2d.GlyphLayout gl =
                    new com.badlogic.gdx.graphics.g2d.GlyphLayout();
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
            float tx = 0, ty = 0;
            for (int i = 0; i < 5; i++)
                if (Gdx.input.isTouched(i)) {
                    touched = true;
                    tx = Gdx.input.getX(i);
                    ty = Gdx.input.getY(i);
                }
            float gy = h - ty; // goBtn в координатах OpenGL — тап надо перевернуть
            if (touched && goBtn.contains(tx, gy) && !goHeld) {
                introPhase = 4;
                goT = 0;
            }
            goHeld = touched;
        }
    }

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
        exitBtn.set(width - 170, 460, 140, 140);
        goBtn.set((width - 430) / 2f, height * 0.72f, 430, 115);
        zoomBtn.set(width - 320, 40, 260, 120);
        // газ и тормоз — правый нижний угол, лево/право — левый нижний, ручник по центру
        btnGas.set(width - 170, 40, 150, 150);
        btnBrake.set(width - 340, 40, 150, 150);
        btnRight.set(360, 40, 150, 150);
        btnLeft.set(190, 40, 150, 150);
        btnHand.set(width / 2f - 75, 40, 150, 150);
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
        if (stepSound != null) stepSound.dispose();
        if (modelBatch != null) modelBatch.dispose();
        if (hudBatch != null) hudBatch.dispose();
        if (shapes != null) shapes.dispose();
        if (font != null) font.dispose();
        for (Model m : markingModels) m.dispose();
        if (carModels != null) for (Model m : carModels) m.dispose();
        if (humanoidModels != null) for (Model m : humanoidModels) m.dispose();
        if (policeModel != null) policeModel.dispose();
        if (truckModel != null) truckModel.dispose();
        if (motoModel != null) motoModel.dispose();
        if (scooterModel != null) scooterModel.dispose();
        if (sigModel != null) sigModel.dispose();
        if (pickupModel != null) pickupModel.dispose();
        if (treeModel != null) treeModel.dispose();
        if (palmModel != null) palmModel.dispose();
        if (gullModel != null) gullModel.dispose();
        if (poleModel != null) poleModel.dispose();
        if (lightModel != null) lightModel.dispose();
        if (signModel != null) signModel.dispose();
        if (lensR != null) lensR.dispose();
        if (lensY != null) lensY.dispose();
        if (lensG != null) lensG.dispose();
        for (Model m : litWinModels) m.dispose();
        if (bloodModel != null) bloodModel.dispose();
        if (dogModel != null) dogModel.dispose();
        if (catModel != null) catModel.dispose();
        if (sunModel != null) sunModel.dispose();
        if (moonModel != null) moonModel.dispose();
        if (headGlowModel != null) headGlowModel.dispose();
    }
}
