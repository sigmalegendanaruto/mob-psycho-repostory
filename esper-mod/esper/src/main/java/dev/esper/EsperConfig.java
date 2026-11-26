package dev.esper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Config file: .minecraft/config/esper_breakpoint.json */
public class EsperConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static EsperConfig I = new EsperConfig();

    /** 0.0 = no screen effects (HUD only), 1.0 = full. Also: /esperfx <0-100> */
    public float screenEffectIntensity = 1.0f;
    public boolean screenFlashes = true;
    public boolean cameraShake = true;
    public boolean worldDoubling = true;
    /** Multiplier for emotion gain. Tuned for dynamic but not instant 100%. */
    public float accumulationMultiplier = 1.1f;
    /** Master switch for psychic terrain damage (block breaking). */
    public boolean blockDamage = true;
    /** Upper bound for any single destruction event radius. */
    public float maxBreakRadius = 8.0f;
    /** Chance (0-1) that a destroyed block drops its item. */
    public float blockDropChance = 0.35f;
    /** Blocks lifted into the air by ??? telekinesis per event (0 = off). */
    public int maxLevitatedBlocks = 24;
    public int explosionSeconds = 8;
    public int overloadSeconds = 45;
    /** Chance to enter ??? when dying while wearing implant. */
    public float deathOverloadChance = 0.35f;
    public int lockoutMinutes = 12;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("esper_breakpoint.json"); }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                EsperConfig c = GSON.fromJson(Files.readString(p), EsperConfig.class);
                if (c != null) I = c;
            }
        } catch (Exception e) { I = new EsperConfig(); }
        save();
    }

    public static void save() {
        try { Files.writeString(path(), GSON.toJson(I)); } catch (Exception ignored) { }
    }
}
