package com.donutthanks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Random;

public final class Effects {
    // tier 0: under 1M, 1: 1M+, 2: 10M+, 3: 25M+, 4: 50M+, 5: 100M+ (NUCLEAR)
    private static final double[] LIMITS = {1e6, 1e7, 2.5e7, 5e7, 1e8};
    private static final int[] COLORS = {0x55FF55, 0x55FF55, 0x55FFFF, 0xFF55FF, 0xFFAA00, 0xFF3300};
    private static final int[] PARTICLES = {15, 40, 100, 180, 300, 600};
    private static final long[] DURATION = {2000, 3000, 4000, 5000, 6500, 9000};
    private static final String[] TITLES = {"Payment!", "NICE!", "BIG MONEY!", "HUGE!!", "INSANE!!!", "☢ NUCLEAR ☢"};

    private static long start;
    private static int tier = -1;
    private static String line = "";

    static void start(String name, String shown, double amount) {
        int t = 0;
        for (double limit : LIMITS) if (amount >= limit) t++;
        // A small payment must not cut off a bigger show that is still playing
        if (tier > t && System.currentTimeMillis() - start < DURATION[tier]) return;
        tier = t;
        line = name + " paid you " + shown;
        start = System.currentTimeMillis();

        if (t <= 1) play(SoundEvents.PLAYER_LEVELUP, 1.2f);
        else play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        if (t >= 3) play(SoundEvents.LIGHTNING_BOLT_THUNDER, 1f);
        if (t >= 4) play(SoundEvents.GENERIC_EXPLODE.value(), 0.7f);
        if (t == 5) play(SoundEvents.WITHER_SPAWN, 0.8f);
    }

    private static void play(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.8f));
    }

    private static int argb(float alpha, int rgb) {
        int a = (int) (Math.max(0, Math.min(1, alpha)) * 255);
        return (a << 24) | rgb;
    }

    static void render(GuiGraphics g) {
        if (tier < 0) return;
        long ms = System.currentTimeMillis() - start;
        if (ms > DURATION[tier]) { tier = -1; return; }

        int w = g.guiWidth(), h = g.guiHeight();
        float time = ms / 1000f;
        float fade = Math.min(1f, (DURATION[tier] - ms) / 800f);
        int color = COLORS[tier];

        // 1. one bright flash at the start (25M+)
        if (tier >= 3 && ms < 700) g.fill(0, 0, w, h, argb((1 - ms / 700f) * (tier == 5 ? 0.95f : 0.5f), 0xFFFFFF));

        // 2. glowing screen edges
        int depth = 12 + tier * 12;
        for (int i = 0; i < depth; i += 3) {
            int c = argb(fade * (0.15f + tier * 0.07f) * (1 - (float) i / depth), color);
            g.fill(i, i, w - i, i + 3, c);
            g.fill(i, h - i - 3, w - i, h - i, c);
            g.fill(i, i + 3, i + 3, h - i - 3, c);
            g.fill(w - i - 3, i + 3, w - i, h - i - 3, c);
        }

        // 3. shockwave rings (10M+)
        for (int r = 0; r < tier - 1; r++) {
            float p = time * 0.9f - r * 0.25f;
            if (p > 0 && p < 1) ring(g, w / 2, h / 2, p * w * 0.7f, argb(1 - p, color));
        }

        // 4. mushroom cloud (100M+)
        if (tier == 5) mushroom(g, w, h, time, fade);

        // 5. money confetti
        Random rnd = new Random(42);
        for (int i = 0; i < PARTICLES[tier]; i++) {
            float x = rnd.nextFloat() * w;
            float speed = 40 + rnd.nextFloat() * (60 + tier * 30);
            float y = (rnd.nextFloat() * (h + 20) + time * speed) % (h + 20) - 10;
            x += (float) Math.sin(time * 3 + i) * 6;
            int size = 2 + rnd.nextInt(2 + tier / 2);
            int c = i % 3 == 0 ? 0xFFD700 : (i % 3 == 1 ? color : 0xFFFFFF);
            g.fill((int) x, (int) y, (int) x + size, (int) y + size, argb(fade, c));
        }

        // 6. big shaking text
        float shake = tier >= 2 ? (tier - 1) * 1.5f * Math.max(0, 1 - time / 3) : 0;
        float sx = (float) Math.sin(ms * 0.09) * shake;
        float sy = (float) Math.cos(ms * 0.13) * shake;
        float pop = 1 + Math.max(0, 0.6f - time * 2);
        text(g, TITLES[tier], w / 2f + sx, h * 0.22f + sy, (1.5f + tier * 0.5f) * pop, argb(fade, color));
        text(g, line, w / 2f - sx, h * 0.22f + 30 + tier * 4 - sy, 1.2f + tier * 0.15f, argb(fade, 0xFFFFFF));
    }

    private static void text(GuiGraphics g, String s, float x, float y, float scale, int color) {
        if ((color >>> 24) < 8) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawCenteredString(Minecraft.getInstance().font, s, 0, 0, color);
        g.pose().popMatrix();
    }

    private static void ring(GuiGraphics g, int cx, int cy, float radius, int color) {
        for (int i = 0; i < 180; i++) {
            double a = i * Math.PI / 90;
            int x = cx + (int) (Math.cos(a) * radius);
            int y = cy + (int) (Math.sin(a) * radius);
            g.fill(x - 2, y - 2, x + 2, y + 2, color);
        }
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy += 2) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx, cy + dy + 2, color);
        }
    }

    private static void mushroom(GuiGraphics g, int w, int h, float time, float fade) {
        float rise = Math.min(1, time / 3);
        int cx = w / 2;
        int top = (int) (h - rise * h * 0.55f);
        int r = (int) (h * (0.07f + rise * 0.12f));
        float a = fade * 0.65f;
        g.fill(cx - r / 3, top, cx + r / 3, h, argb(a, 0xCC4400));
        for (int i = -3; i <= 3; i++) circle(g, cx + i * r / 2, h, r / 2, argb(a, 0x993300));
        for (int i = -2; i <= 2; i++) circle(g, cx + i * r * 2 / 3, top + Math.abs(i) * r / 6, r * 3 / 4, argb(a, 0xFF5500));
        circle(g, cx, top - r / 3, r, argb(a, 0xFF8800));
        circle(g, cx, top - r / 3, r / 2, argb(a, 0xFFEE55));
    }
}
