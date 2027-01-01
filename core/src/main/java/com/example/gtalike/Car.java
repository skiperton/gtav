package com.example.gtalike;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

public class Car {
    public final ModelInstance instance;
    // поворотники: 0 — лев. передний, 1 — лев. задний, 2 — прав. передний, 3 — прав. задний
    public ModelInstance[] sigs = new ModelInstance[4];
    public final boolean[] sigOn = new boolean[4];
    // фары: две пластины-«луча», видны вечером и ночью
    public ModelInstance[] glows;
    // водитель-ИИ на мотоцикле или самокате
    public ModelInstance rider;

    public final Vector3 pos = new Vector3();
    public float heading, speed;
    public boolean police, occupied;
    public float w = 2.2f, len = 4.6f;   // габариты кузова
    public boolean truck, moto;
    // свой предел скорости у каждой машины — на дороге разнобой
    public float maxSpeed = 24f;
    // наклон носа вверх/вниз на неровностях, радианы (считает GtaLikeGame.update)
    public float pitch;
    // стоит в заторе или на красном — нельзя угнать
    public boolean jammed;

    // куда едет ИИ: 0 = +Z, 1 = +X, 2 = -Z, 3 = -X
    public int dir;
    public int signal;                   // -1 левый, 1 правый, 0 нет
    private boolean turning;
    private float targetHeading;
    private float signalTimer;
    private float stuckT;                // сколько секунд упирается
    private float revT;                  // сколько секунд сдаёт назад
    private final Vector3 prev = new Vector3();

    public Car(ModelInstance instance, boolean police) {
        this.instance = instance;
        this.police = police;
    }

    // ручное вождение (игрок): тротуары не запрещены — как в GTA, паркуйся где хочешь.
    // Схема управления: steer > 0 — поворот вправо (heading уменьшается),
    // steer < 0 — влево. Лампы следуют за реальным направлением поворота.
    public void drive(float dt, float steer, float throttle, GtaLikeGame g) {
        jammed = false; // под управлением игрока машина не «в пробке»
        // мото разгоняется вдвое резче
        if (throttle > 0.05f) speed += (moto ? 28f : 14f) * throttle * dt;
        else if (throttle < -0.05f) speed -= (moto ? 28f : 14f) * dt;
        else speed -= Math.signum(speed) * Math.min(Math.abs(speed), 8 * dt);
        speed = MathUtils.clamp(speed, -8, maxSpeed);

        // поворотник включается, пока руль повёрнут, и держится ещё полсекунды
        if (Math.abs(steer) > 0.15f) signalTimer = 0.6f;
        if (signalTimer > 0) {
            signalTimer -= dt;
            signal = steer > 0 ? 1 : -1;  // steer>0 — вправо, steer<0 — влево
        } else signal = 0;

        heading -= steer * 1.7f * dt * MathUtils.clamp(speed / 10f, -1f, 1f);

        prev.set(pos);
        pos.x += MathUtils.sin(heading) * speed * dt;
        pos.z += MathUtils.cos(heading) * speed * dt;
        if (g.collides(pos.x, pos.z, 1.6f)) {
            pos.set(prev);
            speed *= -0.35f;
        }
        g.clampToWorld(pos);
        sync();
    }

    // толчок при столкновении: сдаём назад, чтобы разъехаться
    public void bump() {
        revT = Math.max(revT, 0.8f);
        if (speed > -4f) speed = -4f;
    }

    public static float angleFor(int d) {
        switch (d) {
            case 1: return MathUtils.PI / 2;   // +X
            case 2: return MathUtils.PI;       // -Z
            case 3: return -MathUtils.PI / 2;  // -X
            default: return 0;                 // +Z
        }
    }

    // ближайшая осевая линия дороги: дороги через каждые ROAD_STEP клеток
    private static float nearestRoad(float v) {
        float step = GtaLikeGame.CELL * GtaLikeGame.ROAD_STEP;
        float base = GtaLikeGame.cellCenter(0);
        return base + Math.round((v - base) / step) * step;
    }

    // плавное удержание в своей полосе: машина сама подруливает к осевой линии
    private void laneKeep(float dt) {
        if (turning) return; // в повороте едем по targetHeading
        float lane = 6;
        if (dir == 0 || dir == 2) {
            float targetX = nearestRoad(pos.x) + (dir == 0 ? -lane : lane);
            pos.x += (targetX - pos.x) * Math.min(1, 3f * dt);
        } else {
            float targetZ = nearestRoad(pos.z) + (dir == 1 ? lane : -lane);
            pos.z += (targetZ - pos.z) * Math.min(1, 3f * dt);
        }
    }

    // ИИ-движение по дорогам: полосы, перекрёстки с поворотами, светофоры, пешеходы
    public void traffic(float dt, GtaLikeGame g) {
        jammed = false;
        // застряли — сдаём назад пару секунд и едем дальше
        if (revT > 0) {
            revT -= dt;
            float bx = pos.x - MathUtils.sin(heading) * 4 * dt;
            float bz = pos.z - MathUtils.cos(heading) * 4 * dt;
            if (!g.collides(bx, bz, 1.5f) && g.groundY(bx, bz) < 0.05f) {
                pos.set(bx, 0, bz);
            }
            g.clampToWorld(pos);
            sync();
            return;
        }

        // крейсерская скорость: мото вдвое шустрее, минимум поднят против прежнего
        float cruise = (truck ? 10f : (moto ? 20f : 12f)) * (0.75f + 0.35f * maxSpeed / 24f);

        // сигнал ИИ гаснет после поворота: таймер — потом тишина
        if (signalTimer > 0) signalTimer -= dt;
        else if (!turning) signal = 0;

        // у края мира разворачиваемся: не упираемся в невидимую стену
        float lim = GtaLikeGame.WORLD / 2 - 16;
        boolean edge = (dir == 0 && pos.z > lim) || (dir == 2 && pos.z < -lim)
                || (dir == 1 && pos.x > lim) || (dir == 3 && pos.x < -lim);
        if (edge && !turning) {
            dir = (dir + 2) % 4;
            targetHeading = angleFor(dir);
            signal = -1;
            signalTimer = 1.2f;
            turning = true;
            speed = Math.min(speed, 5);
        }

        // точка перед машиной — проверяем, не стоит ли там человек
        float look = len / 2 + 3.5f;
        float fx = pos.x + MathUtils.sin(heading) * look;
        float fz = pos.z + MathUtils.cos(heading) * look;
        boolean blocked = false;

        if (!g.driving && g.player.pos.dst(fx, 0, fz) < 3f) blocked = true;
        if (!blocked) {
            for (int i = 0; i < g.npcs.size; i++) {
                Npc n = g.npcs.get(i);
                if (n.alive && n.pos.dst(fx, 0, fz) < 2.6f) { blocked = true; break; }
            }
        }
        // и не едет ли впереди другая машина
        if (!blocked) {
            for (int i = 0; i < g.cars.size; i++) {
                Car c = g.cars.get(i);
                if (c == this) continue;
                if (c.pos.dst(fx, 0, fz) < 4.5f) { blocked = true; break; }
            }
        }

        // расчёт перекрёстка: центр, направление, расстояние до него
        int cxi = (int) Math.floor((pos.x + GtaLikeGame.WORLD / 2) / GtaLikeGame.CELL);
        int czi = (int) Math.floor((pos.z + GtaLikeGame.WORLD / 2) / GtaLikeGame.CELL);
        boolean crossCell = cxi % GtaLikeGame.ROAD_STEP == 0 && czi % GtaLikeGame.ROAD_STEP == 0;
        float cx = (cxi - GtaLikeGame.GRID / 2) * GtaLikeGame.CELL + GtaLikeGame.CELL / 2f;
        float cz = (czi - GtaLikeGame.GRID / 2) * GtaLikeGame.CELL + GtaLikeGame.CELL / 2f;
        float along = (dir == 0 || dir == 2) ? (cz - pos.z) : (cx - pos.x);

        // светофор: на красный и жёлтый тормозим у стоп-линии
        boolean green = g.lightPhase() >= 6f;
        boolean redStop = false;
        if (crossCell && !turning && !green) {
            float dLine = 99f;
            if (dir == 0) dLine = cz - pos.z;
            else if (dir == 2) dLine = pos.z - cz;
            else if (dir == 1) dLine = cx - pos.x;
            else dLine = pos.x - cx;
            if (dLine > 0f && dLine < 12f) redStop = true; // ещё до перекрёстка
        }

        if (blocked || redStop) speed = Math.max(0, speed - 20 * dt);
        else speed = Math.min(cruise, speed + 10 * dt);
        // стоит у стоп-линии или в заторе — такую машину нельзя угнать
        if ((blocked || redStop) && Math.abs(speed) < 0.6f) jammed = true;

        if (crossCell && !turning) {
            if (Math.abs(along) < 6) cruise = Math.min(cruise, 6);
            if (Math.abs(along) < 2.5f) {
                float r = MathUtils.random();
                if (r > 0.7f) {
                    int left = (dir + 1) % 4, right = (dir + 3) % 4;
                    int nd = MathUtils.random(0, 1) == 0 ? left : right;
                    signal = nd == left ? -1 : 1;
                    dir = nd;
                    targetHeading = angleFor(dir);
                    turning = true;
                    speed = Math.min(speed, 5);
                }
            }
        }

        if (turning) {
            float diff = targetHeading - heading;
            while (diff > MathUtils.PI) diff -= MathUtils.PI2;
            while (diff < -MathUtils.PI) diff += MathUtils.PI2;
            float step = Math.signum(diff) * Math.min(Math.abs(diff), 2.2f * dt);
            heading += step;
            if (Math.abs(diff) < 0.04f) {
                heading = targetHeading;
                turning = false;
                signalTimer = 0.8f; // сигнал гаснет не сразу
            }
        }

        laneKeep(dt);

        prev.set(pos);
        pos.x += MathUtils.sin(heading) * speed * dt;
        pos.z += MathUtils.cos(heading) * speed * dt;
        // тротуары для ИИ закрыты: заехал — откат назад и стоп
        boolean reverted = false;
        if (g.groundY(pos.x, pos.z) > 0.05f || g.collides(pos.x, pos.z, 1.5f)) {
            pos.set(prev);
            speed *= -0.3f;
            reverted = true;
        }
        // упираемся дольше полутора секунд — сдаем назад и пробуем снова
        if (reverted) {
            stuckT += dt;
            if (stuckT > 1.5f) {
                revT = 1.2f;
                stuckT = 0;
            }
        } else {
            stuckT = 0;
        }
        g.clampToWorld(pos);
        sync();
    }

    // погоня полиции: доворачиваем ровно настолько, чтобы сократить угол до цели
    public void chase(float dt, GtaLikeGame g) {
        Vector3 t = g.driving ? g.currentCar.pos : g.player.pos;
        float dx = t.x - pos.x, dz = t.z - pos.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        float target = MathUtils.atan2(dx, dz);
        float diff = target - heading;
        while (diff > Math.PI) diff -= Math.PI * 2;
        while (diff < -Math.PI) diff += Math.PI * 2;
        // heading -= steer: чтобы heading догнал target, steer должен быть -diff
        float steer = MathUtils.clamp(-diff * 1.2f, -1, 1);
        float throttle = dist > 8 ? 1 : (Math.abs(speed) > 6 ? -1 : 0.2f);
        drive(dt, steer, throttle, g);
        if (dist < 3.5f) g.busted();
    }

    public void update(float dt, GtaLikeGame g) {
        if (occupied) drive(dt, g.turn, g.move, g);
        else if (police && g.wanted > 0) chase(dt, g);
        else traffic(dt, g);
    }

    // 0 = +Z, 1 = +X, 2 = -Z, 3 = -X — стартовая ориентация ИИ
    public void setDir(int d) {
        dir = d;
        heading = angleFor(d);
    }

    public void sync() {
        // пересобираем трансформацию с нуля — иначе поворот накапливается каждый кадр
        instance.transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees);
        // наклон носа на неровностях: подъём/спуск, а не прыжок колёс
        if (pitch != 0) instance.transform.rotate(Vector3.X, pitch * MathUtils.radiansToDegrees);
        instance.transform.setTranslation(pos.x, pos.y, pos.z);
    }

    // мигание поворотников; blinkOn присылает игра (общий таймер)
    public void syncSignals(boolean blinkOn) {
        sigOn[0] = sigOn[1] = signal == -1 && blinkOn;
        sigOn[2] = sigOn[3] = signal == 1 && blinkOn;
        if (signal == 0) sigOn[0] = sigOn[1] = sigOn[2] = sigOn[3] = false;
        // лампы торчат наружу за габарит кузова — иначе их не видно;
        // по вертикали поднимаем на высоту машины, чтобы не висели под ней на тротуаре
        float sx = w / 2 + 0.06f, fz = len / 2 - 0.1f, rz = -len / 2 + 0.1f, y = 0.95f + pos.y;
        float fx = MathUtils.sin(heading), fz2 = MathUtils.cos(heading);
        float rx = fz2, rz2 = -fx;
        if (sigs[0] != null) {
            sigs[0].transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees)
                    .setTranslation(pos.x + fx * fz - rx * sx, y, pos.z + fz2 * fz - rz2 * sx);
            sigs[1].transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees)
                    .setTranslation(pos.x + fx * rz - rx * sx, y, pos.z + fz2 * rz - rz2 * sx);
            sigs[2].transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees)
                    .setTranslation(pos.x + fx * fz + rx * sx, y, pos.z + fz2 * fz + rz2 * sx);
            sigs[3].transform.setToRotation(Vector3.Y, heading * MathUtils.radiansToDegrees)
                    .setTranslation(pos.x + fx * rz + rx * sx, y, pos.z + fz2 * rz + rz2 * sx);
        }
    }
}
