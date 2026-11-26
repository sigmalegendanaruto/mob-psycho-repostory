package dev.esper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Five ??? (Psychic Overload) abilities — vastly stronger than normal 100% ultimates.
 * Keys: Z X C V B → indices 0-4 (stored in cd[4..8]).
 */
public class EsperAbilities {
    public static final int[] CD = {200, 280, 240, 300, 420};
    public static final float[] COST = {3f, 4f, 3.5f, 4f, 5f};
    public static final String[] NAMES = {
            "PSYCHIC ERUPTION", "IMPULSE CHAIN", "SPACE WARP", "DEVASTATING WAVES", "TOTAL RELEASE"
    };

    public static void use(ServerPlayerEntity p, int i) {
        if (i < 0 || i > 4) return;
        EsperState s = EsperData.get(p.getServer()).of(p.getUuid());
        if (s.state != EsperState.OVERLOAD || s.cd[4 + i] > 0 || p.getHungerManager().getFoodLevel() <= 2) return;
        switch (i) {
            case 0 -> eruption(p);
            case 1 -> impulseChain(p);
            case 2 -> spaceWarp(p, s);
            case 3 -> devastatingWaves(p);
            case 4 -> totalRelease(p, s);
        }
        s.cd[4 + i] = CD[i];
        p.getHungerManager().addExhaustion(COST[i]);
        EsperNet.fx(p, 3 + i, 0);
    }

    /** Z — Giant psychic eruption with expanding blast. */
    static void eruption(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        Vec3d c = p.getPos();
        for (LivingEntity e : EsperFx.foes(p, 18)) {
            EsperFx.hit(p, e, 18f);
            EsperFx.push(p, e, 3.5);
            EsperFx.eff(e, StatusEffects.SLOWNESS, 80, 2);
        }
        for (int r = 4; r <= 18; r += 3) {
            EsperFx.ring(w, c, r, 0xE8D4FF, 40, 2.4f);
            EsperFx.ring(w, c.add(0, 1.2, 0), r * 0.85, 0xB88CFF, 30, 2f);
        }
        w.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1, c.z, 12, 3, 1.5, 3, 0.15);
        w.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 1.5, c.z, 80, 4, 2, 4, 0.12);
        PsyBreak.shatter(p, c.subtract(0, 1, 0), 6.5f, true);
        EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.5f, 0.55f);
        EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.1f, 0.7f);
    }

    /** X — Series of powerful psychic impulses in a chain. */
    static void impulseChain(ServerPlayerEntity p) {
        for (int k = 0; k < 5; k++) {
            final int kk = k;
            EsperMod.later(k * 6, () -> {
                if (p.isRemoved()) return;
                ServerWorld w = p.getServerWorld();
                double r = 6 + kk * 2.5;
                for (LivingEntity e : EsperFx.foes(p, r)) {
                    EsperFx.hit(p, e, 7f);
                    EsperFx.push(p, e, 1.6);
                }
                EsperFx.ring(w, p.getPos(), r, 0xD0A8FF, (int) (r * 8), 2f);
                PsyBreak.shatter(p, p.getPos().add(0, -1, 0), 2f + kk * 0.5f, false);
                w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, r / 2, 0.8, r / 2, 0.08);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_ATTACK_IMPACT, 1f, 1.1f + kk * 0.08f);
            });
        }
    }

    /** C — Huge zone of psychic force that deforms space / gravity. */
    static void spaceWarp(ServerPlayerEntity p, EsperState s) {
        s.gravity = 160;
        s.gravityPos = p.getPos();
        EsperFx.eff(p, StatusEffects.SLOW_FALLING, 180, 0);
        EsperFx.eff(p, StatusEffects.RESISTANCE, 100, 0);
        ServerWorld w = p.getServerWorld();
        EsperFx.ring(w, p.getPos(), 10, 0xC090FF, 50, 2.2f);
        EsperFx.ring(w, p.getPos().add(0, 2, 0), 6, 0xE8D4FF, 36, 1.8f);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 4, 2, 4, 0.2);
        EsperFx.sound(p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.4f, 0.5f);
        EsperFx.sound(p, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.7f, 0.8f);
    }

    /** V — Multiple destructive expanding waves. */
    static void devastatingWaves(ServerPlayerEntity p) {
        for (int k = 0; k < 4; k++) {
            final double r = 7 + 4 * k;
            EsperMod.later(k * 7, () -> {
                if (p.isRemoved()) return;
                ServerWorld w = p.getServerWorld();
                for (LivingEntity e : EsperFx.foes(p, r)) {
                    EsperFx.hit(p, e, 9f);
                    EsperFx.push(p, e, 2.0);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 60, 1);
                }
                EsperFx.ring(w, p.getPos(), r, 0xB070FF, (int) (r * 10), 2.3f);
                EsperFx.ring(w, p.getPos().add(0, 1, 0), r * 0.75, 0xE0C0FF, (int) (r * 6), 2f);
                Vec3d d = p.getRotationVec(1f);
                PsyBreak.beam(p, p.getPos().add(0, 1, 0), d, r * 1.2, 2.2f, false);
                w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 4, r / 3, 0.6, r / 3, 0.05);
                EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.1f, 0.7f + (float) (r - 7) / 20f);
            });
        }
    }

    /** B — Most spectacular: full psychic release, temporary god-mode burst. */
    static void totalRelease(ServerPlayerEntity p, EsperState s) {
        s.unbound = 180;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().allowFlying = true;
            p.sendAbilitiesUpdate();
            s.grantedFlight = true;
        }
        EsperFx.eff(p, StatusEffects.SPEED, 180, 3);
        EsperFx.eff(p, StatusEffects.RESISTANCE, 180, 2);
        EsperFx.eff(p, StatusEffects.STRENGTH, 180, 1);
        EsperFx.eff(p, StatusEffects.SLOW_FALLING, 220, 0);

        ServerWorld w = p.getServerWorld();
        for (LivingEntity e : EsperFx.foes(p, 20)) {
            EsperFx.hit(p, e, 14f);
            EsperFx.push(p, e, 3.0);
        }
        for (int r = 5; r <= 20; r += 5) {
            EsperFx.ring(w, p.getPos(), r, 0xF0E0FF, 50, 2.5f);
        }
        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.5, p.getZ(), 120, 6, 3, 6, 0.15);
        w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 10, 4, 2, 4, 0.1);
        PsyBreak.shatter(p, p.getPos().add(0, -1, 0), 7.5f, true);
        PsyBreak.levitate(p, p.getPos(), 9, 16);
        EsperFx.sound(p, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 0.8f);
        EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.4f, 0.5f);
        EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1f, 0.6f);
    }

    /** Per-tick logic for lasting OVERLOAD abilities. */
    public static void tick(ServerPlayerEntity p, EsperState s) {
        ServerWorld w = p.getServerWorld();
        if (s.blackout > 0) s.blackout--;
        if (s.gravity > 0) {
            s.gravity--;
            if (s.gravity % 2 == 0) {
                Vec3d c = s.gravityPos;
                Box b = new Box(c.x - 11, c.y - 7, c.z - 11, c.x + 11, c.y + 14, c.z + 11);
                for (Entity e : w.getEntitiesByClass(Entity.class, b, x -> x.isAlive()
                        && (x instanceof LivingEntity || x instanceof ItemEntity)
                        && !EsperFx.isAlly(p, x) && x.squaredDistanceTo(c) <= 121)) {
                    if (e instanceof LivingEntity l) {
                        EsperFx.eff(l, StatusEffects.LEVITATION, 10, 0);
                        e.addVelocity(-(e.getX() - c.x) * 0.012, 0.02, -(e.getZ() - c.z) * 0.012);
                    } else {
                        e.setVelocity(e.getVelocity().x * 0.75, 0.1, e.getVelocity().z * 0.75);
                    }
                    e.velocityModified = true;
                }
                if (s.gravity % 4 == 0) {
                    EsperFx.ring(w, c, 11, 0xC090FF, 36, 1.6f);
                    EsperFx.ring(w, c.add(0, 2.5, 0), 5.5, 0xE8D4FF, 24, 1.4f);
                    w.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 6, 4, 2, 4, 0.02);
                }
            }
        }
        if (s.unbound > 0) {
            s.unbound--;
            if (s.unbound % 4 == 0) for (LivingEntity e : EsperFx.foes(p, 3.5)) EsperFx.hit(p, e, 3.5f);
            w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 8, 0.4, 0.6, 0.4, 0.08);
            if (s.unbound == 0) {
                EsperFx.eff(p, StatusEffects.SLOW_FALLING, 120, 0);
                EsperMod.revokeFlight(p, s);
            }
        }
    }
}
