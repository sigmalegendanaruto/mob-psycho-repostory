package dev.esper.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.esper.Emotion;
import dev.esper.EsperConfig;
import dev.esper.EsperItems;
import dev.esper.EsperNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.text.Text;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.Random;
import java.util.UUID;

public class EsperClient implements ClientModInitializer {
    public static final KeyBinding[] KEYS = new KeyBinding[5];
    static final int[] DEFAULT_KEYS = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B};
    static final Random R = new Random();

    @Override
    public void onInitializeClient() {
        EsperConfig.load();
        for (int i = 0; i < 5; i++)
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.esper.ability" + (i + 1), InputUtil.Type.KEYSYM, DEFAULT_KEYS[i], "category.esper"));

        EntityModelLayerRegistry.registerModelLayer(ImplantModel.LAYER, ImplantModel::data);
        ArmorRenderer.register(ImplantModel::renderWorn, EsperItems.IMPLANT);

        ClientPlayNetworking.registerGlobalReceiver(EsperNet.SYNC, (client, handler, buf, sender) -> {
            UUID id = buf.readUuid();
            boolean worn = buf.readBoolean();
            float pct = buf.readFloat();
            int em = buf.readByte(), st = buf.readByte(), ticks = buf.readInt(), max = buf.readInt();
            int[] cd = new int[9];
            for (int i = 0; i < 9; i++) cd[i] = buf.readInt();
            int blackout = buf.readInt(), lockout = buf.readInt();
            client.execute(() -> {
                ClientState c = ClientState.MAP.computeIfAbsent(id, k -> new ClientState());
                c.worn = worn; c.percent = pct; c.emotion = em; c.state = st; c.stateTicks = ticks; c.stateMax = max;
                c.cd = cd; c.blackout = blackout; c.lockout = lockout;
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(EsperNet.FX, (client, handler, buf, sender) -> {
            int kind = buf.readByte(), arg = buf.readByte();
            client.execute(() -> {
                ScreenFx.trigger(kind, arg);
                PsychicWorldFx.onFx(kind, arg);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(EsperClient::tick);
        HudRenderCallback.EVENT.register(EsperHud::render);
        PsychicWorldFx.register();
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> ClientState.MAP.clear());

        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(
                ClientCommandManager.literal("esperfx").then(ClientCommandManager.argument("percent", IntegerArgumentType.integer(0, 100)).executes(c -> {
                    EsperConfig.I.screenEffectIntensity = IntegerArgumentType.getInteger(c, "percent") / 100f;
                    EsperConfig.save();
                    c.getSource().sendFeedback(Text.literal("ESPER screen effects: " + (int) (EsperConfig.I.screenEffectIntensity * 100) + "%"));
                    return 1;
                }))));
    }

    static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        ClientState self = ClientState.self();
        for (int i = 0; i < 5; i++) {
            while (KEYS[i].wasPressed()) {
                if (self != null && self.worn) {
                    // Always send; server decides if emotion ability or overload ability
                    PacketByteBuf b = PacketByteBufs.create();
                    b.writeByte(i);
                    ClientPlayNetworking.send(EsperNet.ABILITY, b);
                }
            }
        }
        ScreenFx.tick(mc, self);
        PsychicWorldFx.tick();
        aura(mc);
    }

    /** Psychic energy aura around players with high charge or active states. */
    static void aura(MinecraftClient mc) {
        float intensity = EsperConfig.I.screenEffectIntensity;
        if (intensity <= 0.05f) return;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            ClientState s = ClientState.MAP.get(p.getUuid());
            if (s == null || !s.worn) continue;
            boolean active = s.state == 1 || s.state == 2 || s.state == 3 || s.percent >= 25f;
            if (!active) continue;
            Emotion em = Emotion.byId(s.emotion);
            float size = 0.8f + s.percent / 100f * 1.2f;
            if (s.state == 3) size = 2.2f;
            int count = (s.state == 2 || s.state == 3) ? 0 : (s.percent >= 90f || s.state == 1 ? 1 : 0);
            for (int i = 0; i < count; i++) {
                double ox = (R.nextDouble() - 0.5) * 1.4;
                double oy = R.nextDouble() * 1.8;
                double oz = (R.nextDouble() - 0.5) * 1.4;
                int rgb = s.state == 3 ? (R.nextBoolean() ? 0xE8D4FF : 0xB88CFF) : em.rgb;
                mc.world.addParticle(new DustParticleEffect(new Vector3f(
                        ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size),
                        p.getX() + ox, p.getY() + oy, p.getZ() + oz, 0, 0.02, 0);
            }
        }
    }
}
