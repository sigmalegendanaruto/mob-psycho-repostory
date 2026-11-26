package dev.esper;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

/** Per-player server state of the psychic implant. */
public class EsperState {
    public static final int NORMAL = 0, EXPLOSION = 1, TRANSITION = 2, OVERLOAD = 3, EXHAUST = 4;
    public static final int EMOTIONS = Emotion.values().length;

    public float percent;
    public float hidden;
    public int state, stateTicks, stateMax;
    public float[] emo = new float[EMOTIONS];
    public float[] fatigue = new float[EMOTIONS];
    public Emotion locked = Emotion.ANGER;
    public float instability;
    public int instabilityTimer;
    public int lockout;
    /** Cooldowns: 0-3 emotion abilities (25/50/75/100), 4-8 ??? abilities */
    public int[] cd = new int[9];
    public int blackout, gravity, unbound, surge = 100;
    public Vec3d gravityPos = Vec3d.ZERO;
    public boolean grantedFlight;
    public int lastEvent, combatTicks, fightLen, killStreak, lastKill;
    public float lastHealth = -1;
    public boolean safe = true, nearCamp;
    public Set<String> biomes = new HashSet<>();
    /** Prevents double-trigger of death ??? */
    public boolean deathHandled;

    public Emotion dominant() {
        if (state != NORMAL && state != EXHAUST) return locked;
        int best = 0;
        for (int i = 1; i < EMOTIONS; i++) if (emo[i] > emo[best]) best = i;
        return Emotion.byId(best);
    }

    public NbtCompound write() {
        NbtCompound n = new NbtCompound();
        n.putFloat("percent", state == NORMAL ? percent : 0);
        n.putFloat("instability", instability);
        n.putInt("lockout", lockout);
        n.putBoolean("flight", grantedFlight);
        long[] e = new long[EMOTIONS];
        for (int i = 0; i < EMOTIONS; i++) e[i] = Float.floatToIntBits(emo[i]);
        n.putLongArray("emo", e);
        NbtList l = new NbtList();
        for (String b : biomes) l.add(NbtString.of(b));
        n.put("biomes", l);
        return n;
    }

    public static EsperState read(NbtCompound n) {
        EsperState s = new EsperState();
        s.percent = n.getFloat("percent");
        s.instability = n.getFloat("instability");
        s.lockout = n.getInt("lockout");
        s.grantedFlight = n.getBoolean("flight");
        long[] e = n.getLongArray("emo");
        for (int i = 0; i < Math.min(e.length, EMOTIONS); i++) s.emo[i] = Float.intBitsToFloat((int) e[i]);
        NbtList l = n.getList("biomes", NbtElement.STRING_TYPE);
        for (int i = 0; i < l.size(); i++) s.biomes.add(l.getString(i));
        return s;
    }
}
