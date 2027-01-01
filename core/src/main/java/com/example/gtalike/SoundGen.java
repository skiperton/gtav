package com.example.gtalike;

import com.badlogic.gdx.Gdx;

import java.util.Random;

public final class SoundGen {

    private static final int RATE = 22050;

    // создаёт файлы, если их ещё нет — при первом запуске
    public static void ensureSounds() {
        if (!Gdx.files.local("city.wav").exists()) write("city.wav", city());
        if (!Gdx.files.local("engine.wav").exists()) write("engine.wav", engine());
        if (!Gdx.files.local("siren.wav").exists()) write("siren.wav",
