package dev.esper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.esper.Emotion;
import dev.esper.EsperConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * World-space psychic geometry drawn with raw quads — not vanilla particles.
 * Death into ??? plays a three-phase collapse / pillar / shatter.
 */
public final class PsychicWorldFx {
    /** 0 emotion burst, 1 death/transition, 2 overload start, 3 ability pulse */
    static final List<Pulse> PULSES = new ArrayList<>();

    static final class Pulse {
        double x, y, z;
        int age, max, rgb, kind;
        Pulse(double x, double y, double z, int max, int rgb, int kind) {
            this.x = x; this.y = y; this.z = z; this.max = max; this.rgb = rgb; this.kind = kind;
        }
    }

    private PsychicWorldFx() {}

    public static void register() {
        WorldRenderEvents.LAST.register(PsychicWorldFx::render);
    }

    public static void onFx(int kind, int arg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        int rgb = switch (kind) {
            case 0, 10, 11, 12, 13 -> Emotion.byId(arg).rgb;
            default -> 0xC9A6FF;
        };
        int k = switch (kind) {
            case 1 -> 1;
            case 9 -> 2;
            case 0 -> 0;
            default -> 3;
        };
        int life = kind == 1 ? 50 : kind == 9 ? 36 : 22;
        PULSES.add(new Pulse(x, y, z, life, rgb, k));
    }

    public static void tick() {
        for (Iterator<Pulse> it = PULSES.iterator(); it.hasNext(); ) {
            Pulse p = it.next();
            if (++p.age >= p.max) it.remove();
        }
    }

    static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || EsperConfig.I.screenEffectIntensity <= 0.02f) return;
        float I = EsperConfig.I.screenEffectIntensity;
        MatrixStack ms = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        Matrix4f m = ms.peek().getPositionMatrix();
        long time = mc.world.getTime();
        float td = ctx.tickDelta();

        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            ClientState s = ClientState.MAP.get(p.getUuid());
            if (s == null || !s.worn) continue;
            Emotion em = Emotion.byId(s.emotion);
            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (s.state == 2) deathAnim(m, x, y, z, s, time, td, I);
            else if (s.state == 3) overloadAura(m, x, y, z, time, td, I);
            else if (s.state == 1 || s.percent >= 25f) idleAura(m, x, y, z, em.rgb, s.percent, s.state == 1, time, td, I);
        }
        for (Pulse pulse : PULSES) drawPulse(m, pulse, I);

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        ms.pop();
    }

    /** Collapse inward, then a pillar, then shards flying out. ~2.5s while TRANSITION. */
    static void deathAnim(Matrix4f m, double x, double y, double z, ClientState s, long time, float td, float I) {
        float prog = 1f - Math.min(1f, s.stateTicks / (float) Math.max(1, s.stateMax));
        int core = 0xF4E8FF;
        if (prog < 0.38f) {
            float u = prog / 0.38f;
            float r = 6.5f * (1f - u) + 0.4f;
            ring(m, x, y + 0.08, z, r, 0.18f, withA(0x7A4DFF, (int) (180 * I * (0.4f + u))), 48);
            ring(m, x, y + 0.9, z, r * 0.65f, 0.1f, withA(core, (int) (140 * I)), 32);
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10.0 + time * 0.08;
                float h = 0.3f + u * 2.2f;
                column(m, x + Math.cos(a) * r * 0.85, y, z + Math.sin(a) * r * 0.85, 0.045f, h, withA(0xB88CFF, (int) (160 * I)));
            }
        } else if (prog < 0.72f) {
            float u = (prog - 0.38f) / 0.34f;
            float h = 1.2f + u * 9f;
            column(m, x, y, z, 0.22f + u * 0.15f, h, withA(core, (int) (210 * I)));
            column(m, x, y, z, 0.55f, h * 0.72f, withA(0x8B5CFF, (int) (90 * I)));
            ring(m, x, y + 0.05, z, 1.2f + u * 3.5f, 0.22f, withA(0xE8D4FF, (int) (200 * I)), 40);
            ring(m, x, y + h * 0.55, z, 0.8f + (float) Math.sin(time * 0.4) * 0.3f, 0.12f, withA(core, (int) (170 * I)), 28);
        } else {
            float u = (prog - 0.72f) / 0.28f;
            ring(m, x, y + 0.2, z, 2f + u * 14f, 0.35f, withA(0xF4E8FF, (int) (220 * I * (1f - u))), 64);
            ring(m, x, y + 1.2 + u * 2f, z, 1f + u * 9f, 0.18f, withA(0xC9A6FF, (int) (160 * I * (1f - u))), 48);
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16.0;
                double dist = 0.6 + u * (4.5 + (i % 5));
                double yy = y + 0.4 + u * (2.2 + (i % 4) * 0.7);
                shard(m, x + Math.cos(a) * dist, yy, z + Math.sin(a) * dist, 0.18f + u * 0.25f, a + u * 2, withA(i % 2 == 0 ? core : 0x9B6BFF, (int) (200 * I * (1f - u * 0.5f))));
            }
        }
    }

    static void overloadAura(Matrix4f m, double x, double y, double z, long time, float td, float I) {
        float spin = (time + td) * 0.12f;
        ring(m, x, y + 0.15, z, 3.2f, 0.12f, withA(0xE8D4FF, (int) (120 * I)), 40);
        ring(m, x, y + 1.1, z, 2.1f + (float) Math.sin(spin) * 0.25f, 0.08f, withA(0xB88CFF, (int) (150 * I)), 32);
        column(m, x, y, z, 0.08f, 3.4f, withA(0xF4E8FF, (int) (70 * I)));
        for (int i = 0; i < 6; i++) {
            double a = spin + Math.PI * 2 * i / 6.0;
            column(m, x + Math.cos(a) * 1.6, y, z + Math.sin(a) * 1.6, 0.035f, 1.8f + (i % 3) * 0.4f, withA(0xC9A6FF, (int) (110 * I)));
        }
    }

    static void idleAura(Matrix4f m, double x, double y, double z, int rgb, float pct, boolean boom, long time, float td, float I) {
        float k = Math.min(1f, pct / 100f);
        float r = 0.7f + k * (boom ? 2.4f : 1.3f);
        float spin = (time + td) * (0.05f + k * 0.08f);
        ring(m, x, y + 0.12 + (float) Math.sin(spin) * 0.05f, z, r, 0.06f + k * 0.06f, withA(rgb, (int) ((boom ? 170 : 90) * I * (0.45f + k))), boom ? 40 : 28);
        if (k > 0.5f) {
            ring(m, x, y + 1.05, z, r * 0.55f, 0.04f, withA(rgb, (int) (70 * I)), 20);
        }
    }

    static void drawPulse(Matrix4f m, Pulse p, float I) {
        float u = p.age / (float) p.max;
        float fade = 1f - u;
        if (p.kind == 1) return; // death sequence is driven by state
        float radius = (p.kind == 2 ? 2f : 1f) + u * (p.kind == 2 ? 16f : p.kind == 0 ? 10f : 6f);
        ring(m, p.x, p.y + 0.15, p.z, radius, 0.16f + u * 0.2f, withA(p.rgb, (int) (200 * I * fade)), 48);
        if (p.kind == 0 || p.kind == 2) {
            ring(m, p.x, p.y + 0.8 + u * 1.5, p.z, radius * 0.65f, 0.1f, withA(0xFFFFFF, (int) (120 * I * fade)), 32);
            column(m, p.x, p.y, p.z, 0.12f * fade + 0.05f, 1.5f + u * (p.kind == 2 ? 8f : 4f), withA(p.rgb, (int) (160 * I * fade)));
        }
    }

    static int withA(int rgb, int a) {
        a = Math.max(0, Math.min(255, a));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    static void ring(Matrix4f mat, double x, double y, double z, float radius, float width, int argb, int segs) {
        float a = ((argb >>> 24) & 255) / 255f;
        float r = ((argb >> 16) & 255) / 255f;
        float g = ((argb >> 8) & 255) / 255f;
        float b = (argb & 255) / 255f;
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= segs; i++) {
            double ang = Math.PI * 2 * i / segs;
            float cx = (float) (Math.cos(ang) * radius);
            float cz = (float) (Math.sin(ang) * radius);
            float ox = (float) (Math.cos(ang) * width);
            float oz = (float) (Math.sin(ang) * width);
            buf.vertex(mat, (float) x + cx + ox, (float) y, (float) z + cz + oz).color(r, g, b, a).next();
            buf.vertex(mat, (float) x + cx - ox, (float) y, (float) z + cz - oz).color(r, g, b, 0f).next();
        }
        Tessellator.getInstance().draw();
    }

    static void column(Matrix4f mat, double x, double y, double z, float radius, float height, int argb) {
        float a = ((argb >>> 24) & 255) / 255f;
        float r = ((argb >> 16) & 255) / 255f;
        float g = ((argb >> 8) & 255) / 255f;
        float b = (argb & 255) / 255f;
        int segs = 8;
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= segs; i++) {
            double ang = Math.PI * 2 * i / segs;
            float cx = (float) (x + Math.cos(ang) * radius);
            float cz = (float) (z + Math.sin(ang) * radius);
            buf.vertex(mat, cx, (float) y, cz).color(r, g, b, a).next();
            buf.vertex(mat, cx, (float) (y + height), cz).color(r, g, b, 0f).next();
        }
        Tessellator.getInstance().draw();
    }

    static void shard(Matrix4f mat, double x, double y, double z, float size, double rot, int argb) {
        float a = ((argb >>> 24) & 255) / 255f;
        float r = ((argb >> 16) & 255) / 255f;
        float g = ((argb >> 8) & 255) / 255f;
        float b = (argb & 255) / 255f;
        float c = (float) Math.cos(rot) * size;
        float s = (float) Math.sin(rot) * size;
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        buf.vertex(mat, (float) x, (float) y + size * 1.8f, (float) z).color(r, g, b, a).next();
        buf.vertex(mat, (float) x + c, (float) y, (float) z + s).color(r, g, b, a * 0.2f).next();
        buf.vertex(mat, (float) x - s, (float) y, (float) z + c).color(r, g, b, a * 0.2f).next();
        Tessellator.getInstance().draw();
    }
}
