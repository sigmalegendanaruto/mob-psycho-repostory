package dev.esper;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public class EsperNet {
    public static final Identifier SYNC = new Identifier("esper", "sync");
    public static final Identifier FX = new Identifier("esper", "fx");
    public static final Identifier ABILITY = new Identifier("esper", "ability");

    /** Sends one player's visible state to everyone (used for HUD of self and aura/model of others). */
    public static void broadcast(MinecraftServer server, ServerPlayerEntity p, EsperState s, boolean worn) {
        for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
            PacketByteBuf b = PacketByteBufs.create();
            b.writeUuid(p.getUuid());
            b.writeBoolean(worn);
            b.writeFloat(s.percent);
            b.writeByte(s.dominant().ordinal());
            b.writeByte(s.state);
            b.writeInt(s.stateTicks);
            b.writeInt(Math.max(1, s.stateMax));
            // 0-3 emotion tiers, 4-8 overload abilities
            for (int i = 0; i < 9; i++) b.writeInt(i < s.cd.length ? s.cd[i] : 0);
            b.writeInt(s.blackout);
            b.writeInt(s.lockout);
            ServerPlayNetworking.send(o, SYNC, b);
        }
    }

    /** kind: 0 explosion, 1 transition, 2 overload end, 3..7 ability 0..4, 8 surge, 9 overload start, 10-13 emotion ability */
    public static void fx(ServerPlayerEntity p, int kind, int arg) {
        PacketByteBuf b = PacketByteBufs.create();
        b.writeByte(kind);
        b.writeByte(arg);
        ServerPlayNetworking.send(p, FX, b);
    }
}
