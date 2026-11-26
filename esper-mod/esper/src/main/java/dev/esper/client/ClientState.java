package dev.esper.client;

import net.minecraft.client.MinecraftClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client-side mirror of every visible player's implant state. */
public class ClientState {
    public static final Map<UUID, ClientState> MAP = new HashMap<>();
    public boolean worn;
    public float percent, shown;
    public int emotion, state, stateTicks, stateMax = 1, blackout, lockout;
    public int[] cd = new int[9];

    public static ClientState self() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? null : MAP.get(mc.player.getUuid());
    }
}
