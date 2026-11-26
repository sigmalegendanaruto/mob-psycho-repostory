package dev.esper;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Abilities unlocked by emotion charge:
 * 25% → slot 0, 50% → slot 1, 75% → slot 2, 100% → slot 3 (ultimate of dominant emotion).
 */
public class EmotionAbilities {
    /** Cooldowns in ticks for the four tiers. */
    public static final int[] CD = {80, 120, 180, 360};
    public static final String[] TIER = {"I", "II", "III", "ULT"};

    public static void use(ServerPlayerEntity p, int tier) {
        if (tier < 0 || tier > 3) return;
        EsperState s = EsperData.get(p.getServer()).of(p.getUuid());
        if (s.state != EsperState.NORMAL && s.state != EsperState.EXPLOSION) return;
        if (s.cd[tier] > 0) return;
        float need = tier == 0 ? 25f : tier == 1 ? 50f : tier == 2 ? 75f : 100f;
        if (s.percent < need) return;

        Emotion em = s.dominant();
        switch (em) {
            case ANGER -> anger(p, s, tier);
            case SADNESS -> sadness(p, s, tier);
            case FEAR -> fear(p, s, tier);
            case JOY -> joy(p, s, tier);
            case COURAGE -> courage(p, s, tier);
            case DESPAIR -> despair(p, s, tier);
            case EXCITEMENT -> excitement(p, s, tier);
            case ATTACHMENT -> attachment(p, s, tier);
            case UNEASE -> unease(p, s, tier);
        }
        s.cd[tier] = CD[tier];
        EsperNet.fx(p, 10 + tier, em.ordinal());
    }

    // ---------- ANGER: destructive psychic bursts ----------
    static void anger(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.ANGER.rgb;
        switch (t) {
            case 0 -> { // Shock Pulse
                for (LivingEntity e : EsperFx.foes(p, 6)) { EsperFx.hit(p, e, 5f); EsperFx.push(p, e, 1.4); }
                EsperFx.ring(w, p.getPos(), 4, rgb, 32, 1.6f);
                EsperFx.sound(p, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.1f, 0.7f);
            }
            case 1 -> { // Impact Wave — cracks the ground
                for (LivingEntity e : EsperFx.foes(p, 9)) { EsperFx.hit(p, e, 8f); EsperFx.push(p, e, 2.0); EsperFx.eff(e, StatusEffects.SLOWNESS, 40, 1); }
                EsperFx.ring(w, p.getPos(), 7, rgb, 48, 2f);
                PsyBreak.shatter(p, p.getPos().subtract(0, 1, 0), 2.2f, false);
                EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.9f, 1.3f);
            }
            case 2 -> { // Fury Barrage — delayed psychic mortar shells that dig
                for (int k = 0; k < 3; k++) {
                    final int kk = k;
                    EsperMod.later(k * 6, () -> {
                        if (p.isRemoved()) return;
                        Vec3d aim = p.getPos().add(p.getRotationVec(1f).multiply(5 + kk * 2));
                        for (LivingEntity e : EsperFx.foes(p, 8)) { EsperFx.hit(p, e, 4f); EsperFx.push(p, e, 0.9); }
                        PsyBreak.shatter(p, aim.subtract(0, 1, 0), 1.6f, false);
                        EsperFx.ring(p.getServerWorld(), p.getPos(), 5 + kk, rgb, 30, 1.5f);
                    });
                }
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_ATTACK_IMPACT, 1f, 1.2f);
            }
            case 3 -> { // Cataclysmic Burst — real crater
                for (LivingEntity e : EsperFx.foes(p, 14)) { EsperFx.hit(p, e, 16f); EsperFx.push(p, e, 3.2); EsperFx.eff(e, StatusEffects.WEAKNESS, 100, 1); }
                EsperFx.ring(w, p.getPos(), 5, rgb, 40, 2.2f);
                EsperFx.ring(w, p.getPos(), 10, rgb, 70, 2.5f);
                EsperFx.ring(w, p.getPos(), 14, rgb, 50, 2f);
                w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 8, 2, 1, 2, 0.1);
                PsyBreak.shatterWithCracks(p, p.getPos().subtract(0, 1, 0), 5.5f);
                EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.4f, 0.6f);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.8f, 0.8f);
            }
        }
    }

    // ---------- SADNESS: heavy suppressing waves ----------
    static void sadness(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.SADNESS.rgb;
        switch (t) {
            case 0 -> {
                for (LivingEntity e : EsperFx.foes(p, 7)) { EsperFx.eff(e, StatusEffects.SLOWNESS, 60, 1); EsperFx.eff(e, StatusEffects.WEAKNESS, 40, 0); }
                EsperFx.ring(w, p.getPos(), 5, rgb, 28, 1.4f);
                EsperFx.sound(p, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.9f, 0.6f);
            }
            case 1 -> {
                for (LivingEntity e : EsperFx.foes(p, 10)) { EsperFx.hit(p, e, 4f); EsperFx.eff(e, StatusEffects.SLOWNESS, 80, 2); }
                EsperFx.ring(w, p.getPos(), 8, rgb, 40, 1.8f);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 0.5f);
            }
            case 2 -> {
                for (LivingEntity e : EsperFx.foes(p, 12)) {
                    EsperFx.hit(p, e, 6f);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 100, 2);
                    EsperFx.eff(e, StatusEffects.MINING_FATIGUE, 80, 1);
                }
                EsperFx.ring(w, p.getPos(), 10, rgb, 50, 2f);
                EsperFx.sound(p, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 0.7f);
            }
            case 3 -> { // Ocean of Grief — drown the land: erodes the terrain in a wide ring
                for (LivingEntity e : EsperFx.foes(p, 16)) {
                    EsperFx.hit(p, e, 12f);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 160, 3);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 120, 1);
                    EsperFx.eff(e, StatusEffects.BLINDNESS, 40, 0);
                }
                for (int r = 4; r <= 16; r += 4) EsperFx.ring(w, p.getPos(), r, rgb, 36, 2f);
                w.spawnParticles(ParticleTypes.SOUL, p.getX(), p.getY() + 1, p.getZ(), 40, 4, 1.5, 4, 0.02);
                // tear the ground apart in a band, not a crater — like a flood receding
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2 * k / 8.0;
                    PsyBreak.shatter(p, p.getPos().add(Math.cos(a) * 6, -1, Math.sin(a) * 6), 2.6f, false);
                }
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_DEATH, 1.1f, 0.5f);
            }
        }
    }

    // ---------- FEAR: disorienting space distortion ----------
    static void fear(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.FEAR.rgb;
        switch (t) {
            case 0 -> {
                for (LivingEntity e : EsperFx.foes(p, 8)) { EsperFx.eff(e, StatusEffects.BLINDNESS, 30, 0); EsperFx.eff(e, StatusEffects.NAUSEA, 60, 0); }
                EsperFx.dust(w, p.getX(), p.getY() + 1, p.getZ(), rgb, 1.5f, 20, 2);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_NEARBY_CLOSE, 0.9f, 1.4f);
            }
            case 1 -> {
                for (LivingEntity e : EsperFx.foes(p, 10)) {
                    EsperFx.hit(p, e, 3f);
                    EsperFx.eff(e, StatusEffects.BLINDNESS, 50, 0);
                    Vec3d away = e.getPos().subtract(p.getPos()).normalize().multiply(1.5);
                    e.addVelocity(away.x, 0.4, away.z); e.velocityModified = true;
                }
                EsperFx.ring(w, p.getPos(), 7, rgb, 36, 1.6f);
                EsperFx.sound(p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 0.8f);
            }
            case 2 -> {
                for (LivingEntity e : EsperFx.foes(p, 12)) {
                    EsperFx.eff(e, StatusEffects.BLINDNESS, 70, 0);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 60, 2);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 60, 0);
                }
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 50, 3, 1.5, 3, 0.15);
                EsperFx.sound(p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.1f, 0.5f);
            }
            case 3 -> { // Panic Collapse
                for (LivingEntity e : EsperFx.foes(p, 15)) {
                    EsperFx.hit(p, e, 9f);
                    EsperFx.eff(e, StatusEffects.BLINDNESS, 100, 0);
                    EsperFx.eff(e, StatusEffects.NAUSEA, 120, 0);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 80, 3);
                    Vec3d pull = p.getPos().subtract(e.getPos()).normalize().multiply(0.8);
                    e.addVelocity(pull.x, 0.6, pull.z); e.velocityModified = true;
                }
                for (int i = 0; i < 3; i++) EsperFx.ring(w, p.getPos().add(0, i * 0.8, 0), 12 - i * 2, rgb, 40, 2f);
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 80, 5, 2, 5, 0.2);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 0.4f);
            }
        }
    }

    // ---------- JOY: dynamic movement & energetic bursts ----------
    static void joy(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.JOY.rgb;
        switch (t) {
            case 0 -> {
                EsperFx.kick(p, 0, 0.9, 0);
                EsperFx.eff(p, StatusEffects.SPEED, 60, 1);
                EsperFx.dust(w, p.getX(), p.getY() + 1, p.getZ(), rgb, 1.3f, 15, 0.8);
                EsperFx.sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1.4f);
            }
            case 1 -> {
                Vec3d look = p.getRotationVec(1f);
                EsperFx.kick(p, look.x * 1.8, 0.5 + look.y * 0.6, look.z * 1.8);
                for (LivingEntity e : EsperFx.foes(p, 5)) { EsperFx.hit(p, e, 5f); EsperFx.push(p, e, 1.2); }
                EsperFx.sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1.2f);
            }
            case 2 -> {
                EsperFx.eff(p, StatusEffects.SPEED, 100, 2);
                EsperFx.eff(p, StatusEffects.JUMP_BOOST, 100, 2);
                for (LivingEntity e : EsperFx.foes(p, 8)) { EsperFx.hit(p, e, 6f); EsperFx.push(p, e, 1.6); }
                EsperFx.ring(w, p.getPos(), 6, rgb, 40, 1.8f);
                EsperFx.sound(p, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.9f, 1.5f);
            }
            case 3 -> { // Radiant Cascade
                EsperFx.eff(p, StatusEffects.SPEED, 160, 3);
                EsperFx.eff(p, StatusEffects.JUMP_BOOST, 160, 3);
                EsperFx.eff(p, StatusEffects.RESISTANCE, 80, 0);
                for (int k = 0; k < 4; k++) {
                    final int kk = k;
                    EsperMod.later(k * 5, () -> {
                        if (p.isRemoved()) return;
                        for (LivingEntity e : EsperFx.foes(p, 10)) { EsperFx.hit(p, e, 5f); EsperFx.push(p, e, 1.4); }
                        EsperFx.ring(p.getServerWorld(), p.getPos(), 4 + kk * 2, rgb, 36, 2f);
                    });
                }
                w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 60, 3, 2, 3, 0.08);
                EsperFx.sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 1.1f);
            }
        }
    }

    // ---------- COURAGE: protective waves ----------
    static void courage(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.COURAGE.rgb;
        switch (t) {
            case 0 -> {
                EsperFx.eff(p, StatusEffects.RESISTANCE, 80, 0);
                EsperFx.eff(p, StatusEffects.ABSORPTION, 100, 0);
                EsperFx.ring(w, p.getPos(), 3, rgb, 24, 1.4f);
                EsperFx.sound(p, SoundEvents.ITEM_SHIELD_BLOCK, 1f, 0.8f);
            }
            case 1 -> {
                EsperFx.eff(p, StatusEffects.RESISTANCE, 120, 1);
                for (LivingEntity a : EsperFx.allies(p, 8)) { EsperFx.eff(a, StatusEffects.RESISTANCE, 80, 0); }
                for (LivingEntity e : EsperFx.foes(p, 7)) { EsperFx.hit(p, e, 4f); EsperFx.push(p, e, 1.0); }
                EsperFx.ring(w, p.getPos(), 6, rgb, 36, 1.7f);
                EsperFx.sound(p, SoundEvents.ITEM_TOTEM_USE, 0.7f, 1.2f);
            }
            case 2 -> {
                EsperFx.eff(p, StatusEffects.RESISTANCE, 140, 1);
                EsperFx.eff(p, StatusEffects.ABSORPTION, 120, 1);
                for (LivingEntity a : EsperFx.allies(p, 10)) {
                    EsperFx.eff(a, StatusEffects.RESISTANCE, 100, 0);
                    EsperFx.eff(a, StatusEffects.ABSORPTION, 80, 0);
                }
                EsperFx.ring(w, p.getPos(), 8, rgb, 44, 2f);
                EsperFx.sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 1.1f);
            }
            case 3 -> { // Unyielding Aegis
                EsperFx.eff(p, StatusEffects.RESISTANCE, 200, 2);
                EsperFx.eff(p, StatusEffects.ABSORPTION, 160, 2);
                EsperFx.eff(p, StatusEffects.FIRE_RESISTANCE, 200, 0);
                for (LivingEntity a : EsperFx.allies(p, 14)) {
                    EsperFx.eff(a, StatusEffects.RESISTANCE, 160, 1);
                    EsperFx.eff(a, StatusEffects.ABSORPTION, 120, 1);
                }
                for (LivingEntity e : EsperFx.foes(p, 12)) { EsperFx.hit(p, e, 8f); EsperFx.push(p, e, 2.0); }
                for (int r = 3; r <= 12; r += 3) EsperFx.ring(w, p.getPos(), r, rgb, 30, 2f);
                EsperFx.sound(p, SoundEvents.ITEM_TOTEM_USE, 1.2f, 0.9f);
                EsperFx.sound(p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 0.8f);
            }
        }
    }

    // ---------- DESPAIR: oppressive heavy power ----------
    static void despair(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.DESPAIR.rgb;
        switch (t) {
            case 0 -> {
                for (LivingEntity e : EsperFx.foes(p, 7)) { EsperFx.hit(p, e, 4f); EsperFx.eff(e, StatusEffects.WEAKNESS, 60, 0); }
                EsperFx.ring(w, p.getPos(), 5, rgb, 28, 1.5f);
                EsperFx.sound(p, SoundEvents.ENTITY_WITHER_HURT, 0.8f, 0.6f);
            }
            case 1 -> {
                for (LivingEntity e : EsperFx.foes(p, 10)) {
                    EsperFx.hit(p, e, 7f);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 80, 1);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 60, 1);
                }
                EsperFx.ring(w, p.getPos(), 8, rgb, 40, 1.9f);
                EsperFx.sound(p, SoundEvents.ENTITY_WITHER_SHOOT, 0.9f, 0.5f);
            }
            case 2 -> {
                for (LivingEntity e : EsperFx.foes(p, 12)) {
                    EsperFx.hit(p, e, 9f);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 100, 1);
                    EsperFx.eff(e, StatusEffects.WITHER, 40, 0);
                }
                EsperFx.ring(w, p.getPos(), 10, rgb, 48, 2.1f);
                w.spawnParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 30, 3, 1, 3, 0.02);
                EsperFx.sound(p, SoundEvents.ENTITY_WITHER_SPAWN, 0.6f, 1.4f);
            }
            case 3 -> { // Abyss Release
                for (LivingEntity e : EsperFx.foes(p, 16)) {
                    EsperFx.hit(p, e, 14f);
                    EsperFx.eff(e, StatusEffects.WEAKNESS, 140, 2);
                    EsperFx.eff(e, StatusEffects.WITHER, 60, 1);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 100, 2);
                }
                for (int r = 4; r <= 16; r += 4) EsperFx.ring(w, p.getPos(), r, rgb, 36, 2.2f);
                w.spawnParticles(ParticleTypes.SOUL, p.getX(), p.getY() + 1, p.getZ(), 50, 5, 2, 5, 0.03);
                EsperFx.sound(p, SoundEvents.ENTITY_WITHER_DEATH, 1f, 0.7f);
            }
        }
    }

    // ---------- EXCITEMENT: rapid multi-hit chains ----------
    static void excitement(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.EXCITEMENT.rgb;
        switch (t) {
            case 0 -> {
                for (LivingEntity e : EsperFx.foes(p, 6)) { EsperFx.hit(p, e, 3.5f); }
                EsperFx.eff(p, StatusEffects.SPEED, 40, 1);
                EsperFx.dust(w, p.getX(), p.getY() + 1, p.getZ(), rgb, 1.2f, 12, 0.7);
                EsperFx.sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.3f);
            }
            case 1 -> {
                for (int k = 0; k < 2; k++) {
                    EsperMod.later(k * 4, () -> {
                        if (p.isRemoved()) return;
                        for (LivingEntity e : EsperFx.foes(p, 7)) { EsperFx.hit(p, e, 4f); EsperFx.push(p, e, 0.7); }
                        EsperFx.ring(p.getServerWorld(), p.getPos(), 5, rgb, 24, 1.4f);
                    });
                }
                EsperFx.sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1f, 1.4f);
            }
            case 2 -> {
                for (int k = 0; k < 4; k++) {
                    final int kk = k;
                    EsperMod.later(k * 3, () -> {
                        if (p.isRemoved()) return;
                        for (LivingEntity e : EsperFx.foes(p, 8)) { EsperFx.hit(p, e, 3.5f); }
                        EsperFx.ring(p.getServerWorld(), p.getPos(), 4 + kk, rgb, 20, 1.5f);
                    });
                }
                EsperFx.eff(p, StatusEffects.SPEED, 80, 2);
                EsperFx.sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.9f, 1.5f);
            }
            case 3 -> { // Hyper Cascade
                for (int k = 0; k < 6; k++) {
                    final int kk = k;
                    EsperMod.later(k * 3, () -> {
                        if (p.isRemoved()) return;
                        for (LivingEntity e : EsperFx.foes(p, 11)) { EsperFx.hit(p, e, 4.5f); EsperFx.push(p, e, 0.9); }
                        EsperFx.ring(p.getServerWorld(), p.getPos(), 5 + kk, rgb, 28, 1.8f);
                    });
                }
                EsperFx.eff(p, StatusEffects.SPEED, 120, 3);
                w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 40, 2.5, 1.5, 2.5, 0.1);
                EsperFx.sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.1f, 1.4f);
            }
        }
    }

    // ---------- ATTACHMENT: support & recovery ----------
    static void attachment(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.ATTACHMENT.rgb;
        switch (t) {
            case 0 -> {
                p.heal(4f);
                EsperFx.eff(p, StatusEffects.REGENERATION, 60, 0);
                EsperFx.dust(w, p.getX(), p.getY() + 1, p.getZ(), rgb, 1.3f, 15, 0.6);
                EsperFx.sound(p, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            }
            case 1 -> {
                p.heal(6f);
                EsperFx.eff(p, StatusEffects.REGENERATION, 80, 0);
                for (LivingEntity a : EsperFx.allies(p, 8)) { a.heal(4f); EsperFx.eff(a, StatusEffects.REGENERATION, 60, 0); }
                EsperFx.ring(w, p.getPos(), 6, rgb, 32, 1.5f);
                EsperFx.sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 0.8f, 1.3f);
            }
            case 2 -> {
                p.heal(8f);
                EsperFx.eff(p, StatusEffects.REGENERATION, 100, 1);
                EsperFx.eff(p, StatusEffects.ABSORPTION, 80, 0);
                for (LivingEntity a : EsperFx.allies(p, 10)) {
                    a.heal(6f);
                    EsperFx.eff(a, StatusEffects.REGENERATION, 80, 0);
                    EsperFx.eff(a, StatusEffects.ABSORPTION, 60, 0);
                }
                EsperFx.ring(w, p.getPos(), 8, rgb, 40, 1.8f);
                EsperFx.sound(p, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.9f, 1.1f);
            }
            case 3 -> { // Bond Resonance
                p.heal(14f);
                EsperFx.eff(p, StatusEffects.REGENERATION, 160, 1);
                EsperFx.eff(p, StatusEffects.ABSORPTION, 120, 1);
                EsperFx.eff(p, StatusEffects.RESISTANCE, 100, 0);
                for (LivingEntity a : EsperFx.allies(p, 14)) {
                    a.heal(10f);
                    EsperFx.eff(a, StatusEffects.REGENERATION, 140, 1);
                    EsperFx.eff(a, StatusEffects.ABSORPTION, 100, 1);
                    EsperFx.eff(a, StatusEffects.RESISTANCE, 80, 0);
                }
                for (int r = 3; r <= 12; r += 3) EsperFx.ring(w, p.getPos(), r, rgb, 28, 1.9f);
                w.spawnParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 20, 2, 1, 2, 0.05);
                EsperFx.sound(p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.1f, 1.0f);
            }
        }
    }

    // ---------- UNEASE: detection & space distortion ----------
    static void unease(ServerPlayerEntity p, EsperState s, int t) {
        ServerWorld w = p.getServerWorld();
        int rgb = Emotion.UNEASE.rgb;
        switch (t) {
            case 0 -> {
                for (LivingEntity e : EsperFx.near(p, 16, x -> true)) EsperFx.eff(e, StatusEffects.GLOWING, 80, 0);
                EsperFx.dust(w, p.getX(), p.getY() + 1, p.getZ(), rgb, 1.2f, 18, 1.5);
                EsperFx.sound(p, SoundEvents.BLOCK_SCULK_SENSOR_CLICKING, 1f, 0.8f);
            }
            case 1 -> {
                for (LivingEntity e : EsperFx.foes(p, 12)) {
                    EsperFx.eff(e, StatusEffects.GLOWING, 100, 0);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 40, 0);
                }
                EsperFx.ring(w, p.getPos(), 8, rgb, 36, 1.5f);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_LISTENING, 0.9f, 1.2f);
            }
            case 2 -> {
                for (LivingEntity e : EsperFx.foes(p, 14)) {
                    EsperFx.hit(p, e, 5f);
                    EsperFx.eff(e, StatusEffects.GLOWING, 120, 0);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 60, 1);
                    EsperFx.eff(e, StatusEffects.NAUSEA, 40, 0);
                }
                w.spawnParticles(ParticleTypes.SCULK_SOUL, p.getX(), p.getY() + 1, p.getZ(), 30, 4, 1.5, 4, 0.02);
                EsperFx.sound(p, SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.8f, 1.1f);
            }
            case 3 -> { // Reality Fracture
                for (LivingEntity e : EsperFx.foes(p, 16)) {
                    EsperFx.hit(p, e, 11f);
                    EsperFx.eff(e, StatusEffects.GLOWING, 160, 0);
                    EsperFx.eff(e, StatusEffects.SLOWNESS, 100, 2);
                    EsperFx.eff(e, StatusEffects.NAUSEA, 80, 0);
                    EsperFx.eff(e, StatusEffects.BLINDNESS, 30, 0);
                }
                for (int i = 0; i < 4; i++) EsperFx.ring(w, p.getPos().add(0, i * 0.6, 0), 14 - i, rgb, 32, 2f);
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 70, 5, 2, 5, 0.18);
                EsperFx.sound(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.1f, 0.55f);
            }
        }
    }
}
