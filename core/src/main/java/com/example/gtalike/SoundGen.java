package com.example.gtalike;

import com.badlogic.gdx.Gdx;

import java.util.Random;

public final class SoundGen {

    private static final int RATE = 22050;

    // создаёт файлы, если их ещё нет — при первом запуске
    public static void ensureSounds() {
        if (!Gdx.files.local("city.wav").exists()) write("city.wav", city());
        if (!Gdx.files.local("engine.wav").exists()) write("engine.wav", engine());
        if (!Gdx.files.local("siren.wav").exists()) write("siren.wav", siren());
        if (!Gdx.files.local("click.wav").exists()) write("click.wav", click());
        if (!Gdx.files.local("brake.wav").exists()) write("brake.wav", brake());
    }

    private static void write(String name, byte[] pcm) {
        byte[] data = new byte[44 + pcm.length];
        put(data, 0, "RIFF");
        intLen(data, 4, 36 + pcm.length);
        put(data, 8, "WAVE");
        put(data, 12, "fmt ");
        intLen(data, 16, 16);
        data[20] = 1; data[21] = 0;          // формат PCM
        data[22] = 1; data[23] = 0;          // моно
        intLen(data, 24, RATE);
        intLen(data, 28, RATE * 2);          // байт в секунду
        data[32] = 2; data[33] = 0;          // байт на фрейм
        data[34] = 16; data[35] = 0;         // бит на сэмпл
        put(data, 36, "data");
        intLen(data, 40, pcm.length);
        System.arraycopy(pcm, 0, data, 44, pcm.length);
        Gdx.files.local(name).writeBytes(data, false);
    }

    private static void intLen(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
        b[off + 2] = (byte) (v >> 16);
        b[off + 3] = (byte) (v >> 24);
    }

    private static void put(byte[] b, int off, String s) {
        for (int i = 0; i < s.length(); i++) b[off + i] = (byte) s.charAt(i);
    }

    // 20 секунд: гул трафика (низкочастотный шум) + редкие гудки
    private static byte[] city() {
        int n = RATE * 20;
        short[] s = new short[n];
        Random r = new Random(7);
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            float white = r.nextFloat() * 2 - 1;
            lp += (white - lp) * 0.05f;
            float v = lp * 0.9f + (float) Math.sin(t * 2 * Math.PI * 33) * 0.05f;
            s[i] = (short) (v * 8000);
        }
        for (int k = 0; k < 9; k++) {
            int start = (int) (r.nextFloat() * (n - 1.5f * RATE));
            int len = (int) ((0.25f + r.nextFloat() * 0.5f) * RATE);
            float f = 320 + r.nextFloat() * 260;
            float env = 0;
            for (int i = 0; i < len && start + i < n; i++) {
                float tt = i / (float) RATE;
                env = Math.min(1, env + 0.02f);
                float tail = Math.min(1, (len - i) / (0.05f * RATE));
                float amp = env * tail * (k % 3 == 0 ? 0.35f : 0.22f);
                float v = (float) Math.sin(tt * 2 * Math.PI * f)
                        + 0.4f * (float) Math.sin(tt * 2 * Math.PI * f * 2);
                int nv = s[start + i] + (int) (v * amp * 9000);
                if (nv > 32767) nv = 32767;
                if (nv < -32768) nv = -32768;
                s[start + i] = (short) nv;
            }
        }
        return toBytes(s);
    }

    // 2 секунды холостого мотора: низкий тон + пульсы зажигания, стык цикла бесшовный
    private static byte[] engine() {
        int n = RATE * 2;
        short[] s = new short[n];
        Random r = new Random(3);
        float base = 48, fire = 96; // 96 и 192 цикла за 2 с — без обрыва на стыке
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            float ph = t * base * 2 * (float) Math.PI * 2;
            float fp = t * fire * 2 * (float) Math.PI * 2;
            float pulse = 0.6f + 0.4f * (float) Math.max(0, Math.sin(fp));
            float v = (float) Math.sin(ph) * 0.7f
                    + 0.25f * (float) Math.sin(ph * 2)
                    + 0.15f * (float) Math.sin(ph * 3);
            v = v * pulse + (r.nextFloat() * 2 - 1) * 0.05f;
            s[i] = (short) (v * 9000);
        }
        return toBytes(s);
    }

    // 4 секунды сирены: вой с плавным подъёмом и спадом частоты, стык цикла бесшовный
    private static byte[] siren() {
        int n = RATE * 4;
        short[] s = new short[n];
        float phase = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            // частота ходит 600–1100 Гц с периодом 2 с; за период набирается
            // целое число циклов, поэтому на стыке нет щелчка
            float f = 850 + 250 * (float) Math.sin(t * 2 * Math.PI * 0.5f);
            phase += f * 2 * (float) Math.PI / RATE;
            float v = (float) Math.sin(phase) * 0.8f
                    + 0.2f * (float) Math.sin(phase * 2)
                    + (RN.nextFloat() * 2 - 1) * 0.03f;
            s[i] = (short) (v * 9000);
        }
        return toBytes(s);
    }

    private static final Random RN = new Random(5);

    // 0,12 секунды: щелчок поворотника
    private static byte[] click() {
        int n = (int) (RATE * 0.12f);
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            float env = (float) Math.exp(-t * 40);
            float v = (float) Math.sin(t * 2 * Math.PI * 1100) * env
                    + 0.4f * (float) Math.sin(t * 2 * Math.PI * 2200) * env;
            s[i] = (short) (v * 12000);
        }
        return toBytes(s);
    }

    // 1,2 секунды: визг тормозов — скрежет с дрожащей частотой
    private static byte[] brake() {
        int n = (int) (RATE * 1.2f);
        short[] s = new short[n];
        Random r = new Random(11);
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            float env = Math.min(1, t * 20) * Math.min(1, (n - i) / (0.15f * RATE));
            float wob = 900 + 500 * (float) Math.sin(t * 2 * Math.PI * 9);
            float white = r.nextFloat() * 2 - 1;
            lp += (white - lp) * 0.4f;
            float v = (float) Math.sin(t * 2 * Math.PI * wob) * 0.6f + lp * 0.7f;
            s[i] = (short) (v * env * 11000);
        }
        return toBytes(s);
    }

    private static byte[] toBytes(short[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            out[i * 2] = (byte) s[i];
            out[i * 2 + 1] = (byte) (s[i] >> 8);
        }
        return out;
    }
}
