package dev.esper;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** World-saved storage for all players' implant states. */
public class EsperData extends PersistentState {
    public final Map<UUID, EsperState> map = new HashMap<>();

    public static EsperData get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
                .getOrCreate(EsperData::fromNbt, EsperData::new, "esper_breakpoint");
    }

    public static EsperData fromNbt(NbtCompound nbt) {
        EsperData d = new EsperData();
        for (String k : nbt.getKeys()) {
            try { d.map.put(UUID.fromString(k), EsperState.read(nbt.getCompound(k))); } catch (Exception ignored) { }
        }
        return d;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        for (Map.Entry<UUID, EsperState> e : map.entrySet()) nbt.put(e.getKey().toString(), e.getValue().write());
        return nbt;
    }

    public EsperState of(UUID id) { return map.computeIfAbsent(id, k -> new EsperState()); }
}
