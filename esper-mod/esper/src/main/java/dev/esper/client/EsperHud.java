package dev.esper.client;

import dev.esper.Emotion;
import dev.esper.EmotionAbilities;
import dev.esper.EsperAbilities;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/** Psychic energy gauge + ability panel. Minimal, atmospheric, no cyberpunk glitch aesthetic. */
public class EsperHud {
    static void scaled(DrawContext c, TextRenderer f, String t, float x, float y, float k, int color) {
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(k, k, 1f);
        c.drawText(f, t, 0, 0, color, true);
        c.getMatrices().pop();
    }

    static int dim(int argb, float k) {
        return 0xFF000000 | ((int) (((argb >> 16) & 255) * k) << 16) | ((int) (((argb >> 8) & 255) * k) << 8) | (int) ((argb & 255) * k);
    }

    public static void render(DrawContext c, float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        ClientState s = ClientState.self();
        if (s == null || !s.worn) return;
        s.shown += (s.percent - s.shown) * 0.12f;
        ScreenFx.render(c, s, td);

        TextRenderer f = mc.textRenderer;
        long time = mc.world.getTime();
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        boolean overload = s.state == 2 || s.state == 3;
        boolean boom = s.state == 1;
        boolean exh = s.state == 4;
        Emotion em = Emotion.byId(s.emotion);
        int col = 0xFF000000 | em.rgb;
        int H = Math.min(120, sh / 3), W = 8, x = 12, y = sh / 2 - H / 2;
        Random r = new Random((time / 3) * 13L);

        // background bar
        c.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xAA0A0814);
        c.fill(x, y, x + W, y + H, 0xFF100E1C);

        if (!overload) {
            int h = (int) (H * Math.min(100f, s.shown) / 100f);
            c.fillGradient(x, y + H - h, x + W, y + H, col, dim(col, 0.3f));
            if (boom) {
                int pulse = (int) (90 + 60 * Math.sin(time * 0.4));
                c.fill(x, y + H - h, x + W, y + H, (pulse << 24) | (em.rgb & 0xFFFFFF));
            }
        } else {
            // soft psychic glow instead of digital glitch
            for (int i = 0; i < 8; i++) {
                int ty = y + i * (H / 8);
                int alpha = 80 + (int) (40 * Math.sin(time * 0.2 + i));
                int cc = (alpha << 24) | (i % 2 == 0 ? 0xE8D4FF : 0xB88CFF);
                c.fill(x, ty, x + W, ty + H / 8 - 1, cc);
            }
        }

        // threshold markers
        for (int pct : new int[]{25, 50, 75, 100}) {
            int ty = y + H - H * pct / 100;
            c.fill(x - 1, ty, x + W + 1, ty + 1, 0x55FFFFFF);
        }

        // value + emotion
        if (overload) {
            int flick = (time % 20 < 10) ? 0xFFE8D4FF : 0xFFB88CFF;
            scaled(c, f, "???", x - 2, y - 36, 2.2f, flick);
            c.drawText(f, "PSYCHIC OVERLOAD", x, y - 12, 0xFFE0C8FF, true);
        } else if (exh) {
            scaled(c, f, "--%", x, y - 22, 1.4f, 0xFF666680);
            c.drawText(f, "EXHAUSTED", x, y - 8, 0xFF666680, false);
        } else {
            String t = (int) Math.min(100f, s.shown) + "%";
            scaled(c, f, t, x, y - 22, 1.5f, boom ? 0xFFFFFFFF : col);
            String label = boom ? em.label + " // BREAK" : s.percent < 1 ? "CALM" : em.label;
            c.drawText(f, label, x, y - 8, s.percent < 1 && !boom ? 0xFF8888A0 : col, true);
        }

        // core pulse
        int cx = x + W / 2, cy = y + H + 11;
        float pulse = (float) (0.45 + 0.55 * Math.sin(time * (0.12 + s.shown / 100f * 0.4)));
        int rgb = overload ? 0xC090FF : exh ? 0x555566 : em.rgb;
        int a = (int) (70 + 140 * pulse);
        for (int dy = -3; dy <= 3; dy++) {
            int w = 3 - Math.abs(dy);
            c.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, (a << 24) | rgb);
        }
        c.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);

        if (s.lockout > 0 && s.state != 3 && s.state != 2) {
            int sec = s.lockout / 20;
            c.drawText(f, String.format("RECOVERY %d:%02d", sec / 60, sec % 60), x - 4, cy + 9, 0xFF777790, false);
        }

        // ability panel
        if (s.state == 3) {
            // Overload abilities Z X C V B
            for (int i = 0; i < 5; i++) {
                int x0 = sw - 118, y0 = sh / 2 - 50 + i * 20;
                float frac = s.cd[4 + i] / (float) Math.max(1, EsperAbilities.CD[i]);
                c.fill(x0, y0, x0 + 108, y0 + 16, 0xAA0A0818);
                c.fill(x0, y0, x0 + (int) (108 * (1f - frac)), y0 + 16, frac > 0 ? 0x449060E0 : 0x55C090FF);
                String key = "ZXCVB".charAt(i) + "  " + EsperAbilities.NAMES[i];
                c.drawText(f, key, x0 + 4, y0 + 4, frac > 0 ? 0xFF9980C0 : 0xFFE8D4FF, false);
            }
        } else if (s.percent >= 20f && !exh) {
            // Emotion ability tiers
            String[] keys = {"Z", "X", "C", "V"};
            float[] needs = {25f, 50f, 75f, 100f};
            for (int i = 0; i < 4; i++) {
                int x0 = sw - 100, y0 = sh / 2 - 40 + i * 18;
                boolean unlocked = s.percent >= needs[i];
                float frac = unlocked && i < s.cd.length ? s.cd[i] / (float) Math.max(1, EmotionAbilities.CD[i]) : 1f;
                c.fill(x0, y0, x0 + 90, y0 + 15, 0xAA0A0814);
                if (unlocked) {
                    c.fill(x0, y0, x0 + (int) (90 * (1f - frac)), y0 + 15, frac > 0 ? 0x44AA88FF : (0x55000000 | (em.rgb & 0xFFFFFF)));
                }
                String label = keys[i] + "  " + EmotionAbilities.TIER[i] + (unlocked ? "" : "  [" + (int) needs[i] + "%]");
                int txtCol = !unlocked ? 0xFF555570 : (frac > 0 ? 0xFF9980B0 : 0xFFE0D0FF);
                c.drawText(f, label, x0 + 3, y0 + 3, txtCol, false);
            }
        }
    }
}
