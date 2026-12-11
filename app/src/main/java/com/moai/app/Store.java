package com.moai.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Persistence for moai 1.0: profile + the trained model (plain JSON). */
public class Store {

    private static final String PREFS = "moai_prefs";
    private static final String KEY_NAME = "name";
    private static final String KEY_AGE = "age";
    private static final String KEY_MODEL = "model_json";
    private static final String KEY_VOICE = "voice_on";
    private static final String KEY_EFFECTS = "effects_on";

    private final Context ctx;

    public Store(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    private SharedPreferences prefs() {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public Brain loadBrain() {
        Brain b = null;
        String saved = prefs().getString(KEY_MODEL, "");
        if (saved != null && !saved.isEmpty()) {
            try {
                b = Brain.fromJson(new JSONObject(saved));
            } catch (Exception e) {
                b = null;
            }
        }
        if (b == null) {
            try {
                b = Brain.fromJson(new JSONObject(readAsset("moai_base.json")));
            } catch (Exception e) {
                b = new Brain();
            }
        }
        b.name = prefs().getString(KEY_NAME, "");
        b.age = prefs().getString(KEY_AGE, "");
        b.voiceOn = prefs().getBoolean(KEY_VOICE, true);
        b.effectsOn = prefs().getBoolean(KEY_EFFECTS, true);
        return b;
    }

    public void saveBrain(Brain b) {
        prefs().edit().putString(KEY_MODEL, b.toJson().toString()).apply();
    }

    public void saveProfile(String name, String age) {
        prefs().edit().putString(KEY_NAME, name).putString(KEY_AGE, age).apply();
    }

    public void saveFlags(boolean voice, boolean effects) {
        prefs().edit().putBoolean(KEY_VOICE, voice).putBoolean(KEY_EFFECTS, effects).apply();
    }

    public boolean hasProfile() {
        String n = prefs().getString(KEY_NAME, "");
        return n != null && !n.isEmpty();
    }

    /** Import a retrained model file (JSON) produced by scripts/train.py. */
    public Brain importFromFile(File f) throws Exception {
        FileInputStream fis = new FileInputStream(f);
        BufferedReader r = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        Brain b = Brain.fromJson(new JSONObject(sb.toString()));
        b.name = prefs().getString(KEY_NAME, "");
        b.age = prefs().getString(KEY_AGE, "");
        saveBrain(b);
        return b;
    }

    public String readAsset(String name) {
        try {
            InputStream is = ctx.getAssets().open(name);
            BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            r.close();
            return sb.toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
