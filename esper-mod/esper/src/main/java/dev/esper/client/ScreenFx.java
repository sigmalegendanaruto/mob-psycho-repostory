package dev.esper.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.esper.Emotion;
import dev.esper.EsperConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.Random;

/**
 * Own screen-effect pipeline (no vanilla vignette / red screen): neon edge bands, glitch slices that displace a real
 * snapshot of the frame, chromatic split, world doubling, scanlines, geometric fractures, shockwave rings.
 * Everything scales with EsperConfig.screenEffectIntensity.
 */
public class ScreenFx {
    static int shock, shockRgb, flash, flashRgb, burst;
    static final int[] abil = new int[5];
    static SimpleFramebuffer snap;
    static BufferBuilder buf;
    static final Random R = new Random();
    static final int PSYCH_A = 0xE8D4FF, PSYCH_B = 0xB88CFF;

    static void trigger(int kind, int arg) {
        EsperConfig c = EsperConfig.I;
        switch (kind) {
            case 0 -> { shock = 26; shockRgb = Emotion.byId(arg).rgb; flash = c.screenFlashes ? 10 : 0; flashRgb = 0xFFFFFF; punch(-2.5f); }
            case 1 -> { burst = 70; shock = 40; shockRgb = PSYCH_B; flash = c.screenFlashes ? 16 : 0; flashRgb = 0xF4E8FF; punch(-6f); }
            case 2 -> { flash = c.screenFlashes ? 14 : 0; flashRgb = PSYCH_A; }
            case 8 -> { burst = 8; punch((R.nextFloat() - .5f) * 4f); }
            case 9 -> { flash = c.screenFlashes ? 20 : 0; flashRgb = PSYCH_B; shock = 30; shockRgb = PSYCH_B; punch(-4f); }
            default -> { if (kind >= 3 && kind <= 7) { abil[kind - 3] = 16; punch(-1.5f); } else if (kind >= 10 && kind <= 13) { abil[Math.min(4, kind - 10)] = 12; punch(-1.2f); } }
        }
    }

    static void punch(float amt) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !EsperConfig.I.cameraShake) return;
        float k = EsperConfig.I.screenEffectIntensity;
        mc.player.setPitch(mc.player.getPitch() + amt * k);
        mc.player.setYaw(mc.player.getYaw() + (R.nextFloat() - .5f) * amt * k);
    }

    static void tick(MinecraftClient mc, ClientState s) {
        if (shock > 0) shock--;
        if (flash > 0) flash--;
        if (burst > 0) burst--;
        for (int i = 0; i < 5; i++) if (abil[i] > 0) abil[i]--;
        if (s == null || !s.worn) return;
        long t = mc.world.getTime();
        boolean overload = s.state == 3;
        if (overload && t % 37 == 0) punch((R.nextFloat() - .5f) * 1.6f);
        if (overload && R.nextInt(25) == 0)
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_REDSTONE_TORCH_BURNOUT, 0.5f + R.nextFloat() * 1.5f, 0.4f));
        int beat = s.state == 3 ? 16 : s.state == 2 ? 10 : s.state == 1 ? 14 : s.percent >= 75 ? Math.max(14, (int) (44 - (s.percent - 75) * 1.2f)) : 0;
        if (beat > 0 && t % beat == 0)
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_WARDEN_HEARTBEAT, overload ? 0.7f : 1f, 0.8f));
    }

    // ---------------------------------------------------------------- primitives
    static void begin(boolean additive) {
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
    }

    static void end() {
        Tessellator.getInstance().draw();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    static void v(Matrix4f m, float x, float y, int argb) {
        buf.vertex(m, x, y, 0).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).next();
    }

    static void quad(Matrix4f m, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
        v(m, x1, y1, c1); v(m, x2, y2, c2); v(m, x3, y3, c3); v(m, x4, y4, c4);
    }

    static void tri(Matrix4f m, float x1, float y1, float x2, float y2, float x3, float y3, int c) {
        quad(m, x1, y1, c, x2, y2, c, x3, y3, c, x3, y3, c);
    }

    static void rect(Matrix4f m, float x1, float y1, float x2, float y2, int c) { quad(m, x1, y1, c, x2, y1, c, x2, y2, c, x1, y2, c); }

    static void line(Matrix4f m, float x1, float y1, float x2, float y2, float w, int c) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) return;
        float nx = -dy / len * w / 2, ny = dx / len * w / 2;
        quad(m, x1 + nx, y1 + ny, c, x2 + nx, y2 + ny, c, x2 - nx, y2 - ny, c, x1 - nx, y1 - ny, c);
    }

    static void ring(Matrix4f m, float cx, float cy, float rad, float width, int c) {
        int n = 56;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            float r0 = rad, r1 = rad + width;
            quad(m, cx + (float) Math.cos(a0) * r0, cy + (float) Math.sin(a0) * r0, c, cx + (float) Math.cos(a0) * r1, cy + (float) Math.sin(a0) * r1, c,
                    cx + (float) Math.cos(a1) * r1, cy + (float) Math.sin(a1) * r1, c, cx + (float) Math.cos(a1) * r0, cy + (float) Math.sin(a1) * r0, c);
        }
    }

    static int argb(int a, int rgb) { return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF); }

    static void edge(Matrix4f m, int sw, int sh, int rgb, int a, int sz) {
        int c1 = argb(a, rgb), c0 = argb(0, rgb);
        quad(m, 0, 0, c1, sw, 0, c1, sw, sz, c0, 0, sz, c0);
        quad(m, 0, sh, c1, 0, sh - sz, c0, sw, sh - sz, c0, sw, sh, c1);
        quad(m, 0, 0, c1, 0, sh, c1, sz, sh, c0, sz, 0, c0);
        quad(m, sw, 0, c1, sw - sz, 0, c0, sw - sz, sh, c0, sw, sh, c1);
    }

    // ---------------------------------------------------------------- frame snapshot (glitch displacement / doubling)
    static boolean snapshot(MinecraftClient mc) {
        try {
            Framebuffer main = mc.getFramebuffer();
            int w = main.textureWidth, h = main.textureHeight;
            if (snap == null) snap = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
            else if (snap.textureWidth != w || snap.textureHeight != h) snap.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, snap.fbo);
            GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            main.beginWrite(false);
            return true;
        } catch (Throwable t) {
            snap = null;
            return false;
        }
    }

    /** Draws a horizontal band [y0,y1] of the snapshot shifted by dx. */
    static void slice(Matrix4f m, int sw, int sh, float y0, float y1, float dx, int argb, boolean additive) {
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, snap.getColorAttachment());
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        b.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        float v0 = 1f - y0 / sh, v1 = 1f - y1 / sh;
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, bl = argb & 255, a = (argb >>> 24) & 255;
        b.vertex(m, dx, y1, 0).texture(0, v1).color(r, g, bl, a).next();
        b.vertex(m, sw + dx, y1, 0).texture(1, v1).color(r, g, bl, a).next();
        b.vertex(m, sw + dx, y0, 0).texture(1, v0).color(r, g, bl, a).next();
        b.vertex(m, dx, y0, 0).texture(0, v0).color(r, g, bl, a).next();
        Tessellator.getInstance().draw();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    // ---------------------------------------------------------------- main render
    public static void render(DrawContext c, ClientState s, float td) {
        float I = EsperConfig.I.screenEffectIntensity;
        if (I <= 0.01f) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        long time = mc.world.getTime();
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        Matrix4f m = c.getMatrices().peek().getPositionMatrix();
        Random r = new Random((time / 2) * 7919L);
        int st = s.state;
        Emotion em = Emotion.byId(s.emotion);

        if (flash > 0 && EsperConfig.I.screenFlashes) c.fill(0, 0, sw, sh, argb((int) (flash / 20f * 140 * I), flashRgb));

        if (st == 1) { // 100% explosion: emotion-coloured pressure bands
            float p = 0.6f + 0.4f * (float) Math.sin(time * 0.5);
            begin(true); edge(m, sw, sh, em.rgb, (int) (90 * I * p), (int) (sh * 0.16f)); end();
        }
        boolean overload = st == 3, trans = st == 2;
        if (trans || overload || burst > 0) {
            float t = trans ? 1f - s.stateTicks / (float) s.stateMax : 1f;
            boolean glitchFrame = overload ? (time / 2) % 6 < 2 || burst > 0 : r.nextFloat() < 0.3f + t * 0.6f;
            if (glitchFrame && snapshot(mc)) {
                if (EsperConfig.I.worldDoubling) {
                    float d = (4 + r.nextInt(8)) * I;
                    slice(m, sw, sh, 0, sh, -d, argb((int) (110 * I), 0xFF0000), true);       // chromatic split
                    slice(m, sw, sh, 0, sh, d, argb((int) (110 * I), 0x00FFFF), true);
                    slice(m, sw, sh, 0, sh, (r.nextBoolean() ? 1 : -1) * 14 * I, argb((int) (70 * I), 0xFFFFFF), false); // doubled world
                }
                int n = 3 + (int) (4 * I);
                for (int i = 0; i < n; i++) { // displaced glitch slices
                    float y0 = r.nextInt(sh), hh = 3 + r.nextInt(26);
                    slice(m, sw, sh, y0, Math.min(sh, y0 + hh), (r.nextFloat() - .5f) * 90 * I, 0xF0FFFFFF, false);
                }
            }
            begin(true);
            edge(m, sw, sh, (time / 4) % 2 == 0 ? PSYCH_A : PSYCH_B, (int) (110 * I * t), (int) (sh * 0.14f));
            edge(m, sw, sh, (time / 4) % 2 == 0 ? PSYCH_B : 0xFFE600, (int) (60 * I * t), (int) (sh * 0.07f));
            for (int i = 0; i < 3; i++) { // scanline bars
                float y = (time * 7 + i * sh / 3f) % sh;
                rect(m, 0, y, sw, y + 2 + i, argb((int) (45 * I * t), PSYCH_A));
            }
            Random fr = new Random((time / 4) * 104729L);
            int cracks = 1 + (int) (3 * I);
            for (int k = 0; k < cracks; k++) { // geometric fracture lines
                float x = fr.nextInt(sw), y = fr.nextInt(sh);
                int seg = 3 + fr.nextInt(4);
                for (int j = 0; j < seg; j++) {
                    float nx = x + (fr.nextFloat() - .5f) * sw * .35f, ny = y + (fr.nextFloat() - .5f) * sh * .35f;
                    line(m, x, y, nx, ny, 2f, argb((int) (210 * I * t), 0xFFFFFF));
                    line(m, x + 2, y + 1, nx + 2, ny + 1, 4f, argb((int) (90 * I * t), fr.nextBoolean() ? PSYCH_B : PSYCH_A));
                    if (fr.nextInt(3) == 0) tri(m, x, y, nx, ny, x + (fr.nextFloat() - .5f) * 140, y + (fr.nextFloat() - .5f) * 140, argb((int) (40 * I * t), PSYCH_A));
                    x = nx; y = ny;
                }
            }
            for (int i = 0; i < 4; i++) { // neon verticals
                float x = r.nextInt(sw);
                rect(m, x, 0, x + 1 + r.nextInt(2), sh, argb((int) (70 * I * t), r.nextBoolean() ? PSYCH_B : PSYCH_A));
            }
            end();
        }
        if (overload && s.blackout > 0) { // DEAD SIGNAL
            float f = Math.min(1f, s.blackout / 15f);
            c.fill(0, 0, sw, sh, argb((int) (165 * I * f), 0x02020A));
            begin(true);
            for (int x = (int) ((time * 3) % 40); x < sw; x += 40) rect(m, x, 0, x + 1, sh, argb((int) (40 * I * f), PSYCH_A));
            for (int y = (int) ((time * 2) % 40); y < sh; y += 40) rect(m, 0, y, sw, y + 1, argb((int) (40 * I * f), PSYCH_A));
            end();
        }
        if (st == 4) { // recovery static
            begin(false);
            for (int i = 0; i < 2 + (int) (3 * I); i++) { float y = r.nextInt(sh); rect(m, 0, y, sw, y + 1 + r.nextInt(3), argb((int) (28 * I), 0xAAAAAA)); }
            end();
        }
        if (shock > 0) { // shockwave ring
            float f = shock / 26f;
            begin(true);
            ring(m, sw / 2f, sh / 2f, (1f - f) * Math.max(sw, sh) * 0.7f, 6 + 18 * f, argb((int) (170 * f * I), shockRgb));
            end();
        }
        abilityFx(m, sw, sh, I);
    }

    static void abilityFx(Matrix4f m, int sw, int sh, float I) {
        float cx = sw / 2f, cy = sh / 2f;
        begin(true);
        if (abil[0] > 0) { // RIFT SCREAM: a slit tearing open
            float f = abil[0] / 16f, w = 3 + (1f - f) * 26;
            quad(m, cx, 0, argb((int) (200 * f * I), PSYCH_B), cx + w, cy, argb((int) (200 * f * I), PSYCH_A), cx, sh, argb((int) (200 * f * I), PSYCH_B), cx - w, cy, argb((int) (200 * f * I), PSYCH_A));
            quad(m, cx, 0, argb((int) (255 * f * I), 0xFFFFFF), cx + w * .3f, cy, argb((int) (255 * f * I), 0xFFFFFF), cx, sh, argb((int) (255 * f * I), 0xFFFFFF), cx - w * .3f, cy, argb((int) (255 * f * I), 0xFFFFFF));
        }
        if (abil[2] > 0) { float f = abil[2] / 16f; ring(m, cx, cy, (1f - f) * sh * .5f, 5, argb((int) (180 * f * I), PSYCH_A)); }
        if (abil[3] > 0) { // SHARD CASCADE: radial shards
            float f = abil[3] / 16f, len = (1f - f) * sh * .9f + 20;
            Random sr = new Random(77);
            for (int i = 0; i < 12; i++) {
                double a = sr.nextDouble() * Math.PI * 2, w = .05 + sr.nextDouble() * .08;
                tri(m, cx, cy, cx + (float) Math.cos(a - w) * len, cy + (float) Math.sin(a - w) * len, cx + (float) Math.cos(a + w) * len, cy + (float) Math.sin(a + w) * len,
                        argb((int) (120 * f * I), i % 2 == 0 ? PSYCH_A : 0xFFFFFF));
            }
        }
        if (abil[4] > 0) { // UNCHAINED: speed lines
            float f = abil[4] / 16f;
            Random sr = new Random(abil[4] * 31L);
            for (int i = 0; i < 16; i++) {
                float y = sr.nextInt(sh), len = sw * (.25f + sr.nextFloat() * .4f);
                quad(m, 0, y, argb((int) (180 * f * I), PSYCH_A), len, y, argb(0, PSYCH_A), len, y + 2, argb(0, PSYCH_A), 0, y + 2, argb((int) (180 * f * I), PSYCH_A));
                quad(m, sw, y, argb((int) (180 * f * I), PSYCH_B), sw - len, y, argb(0, PSYCH_B), sw - len, y + 2, argb(0, PSYCH_B), sw, y + 2, argb((int) (180 * f * I), PSYCH_B));
            }
        }
        end();
    }
}
