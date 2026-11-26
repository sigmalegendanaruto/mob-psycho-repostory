package dev.esper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/** Emotional forms of the 100% explosion + shared helpers. */
public class EsperFx {
    static final Random R = new Random();

    // ---------- helpers ----------
    public static boolean isAlly(ServerPlayerEntity p, Entity e) {
        return e instanceof PlayerEntity || e instanceof VillagerEntity || e instanceof IronGolemEntity
                || (e instanceof TameableEntity t && p.getUuid().equals(t.getOwnerUuid()));
    }

    public static boolean isFoe(ServerPlayerEntity p, Entity e) {
        return !isAlly(p, e) && (e instanceof Monster || (e instanceof MobEntity m && m.getTarget() == p));
    }

    public static List<LivingEntity> near(ServerPlayerEntity p, double r, Predicate<LivingEntity> f) {
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(r),
                e -> e != p && e.isAlive() && e.squaredDistanceTo(p) <= r * r && f.test(e));
    }

    public static List<LivingEntity> foes(ServerPlayerEntity p, double r) { return near(p, r, e -> isFoe(p, e)); }
    public static List<LivingEntity> allies(ServerPlayerEntity p, double r) { return near(p, r, e -> isAlly(p, e)); }

    public static void push(Entity from, LivingEntity e, double s) {
        Vec3d d = e.getPos().subtract(from.getPos());
        d = new Vec3d(d.x, 0, d.z);
        if (d.lengthSquared() < 1e-4) d = new Vec3d(0, 0, 1);
        d = d.normalize().multiply(s);
        e.addVelocity(d.x, 0.35 + s * 0.1, d.z);
        e.velocityModified = true;
    }

    public static void eff(LivingEntity e, StatusEffect t, int ticks, int amp) {
        e.addStatusEffect(new StatusEffectInstance(t, ticks, amp, false, false, true));
    }

    public static void hit(ServerPlayerEntity p, LivingEntity e, float dmg) {
        e.damage(p.getDamageSources().playerAttack(p), dmg);
    }

    public static void kick(ServerPlayerEntity p, double x, double y, double z) {
        p.addVelocity(x, y, z);
        p.velocityModified = true;
        p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
    }

    public static void sound(ServerPlayerEntity p, SoundEvent e, float vol, float pitch) {
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), e, SoundCategory.PLAYERS, vol, pitch);
    }

    public static void dust(ServerWorld w, double x, double y, double z, int rgb, float size, int count, double spread) {
        w.spawnParticles(new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size),
                x, y, z, count, spread, spread, spread, 0.02);
    }

    public static void ring(ServerWorld w, Vec3d c, double radius, int rgb, int count, float size) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            dust(w, c.x + Math.cos(a) * radius, c.y + 0.2, c.z + Math.sin(a) * radius, rgb, size, 1, 0.05);
        }
    }

    // ---------- 100% burst ----------
    public static void burst(ServerPlayerEntity p, EsperState s, Emotion em) {
        ServerWorld w = p.getServerWorld();
        Vec3d c = p.getPos();
        int dur = EsperConfig.I.explosionSeconds * 20;
        ring(w, c, 3, em.rgb, 40, 2f);
        ring(w, c, 6, em.rgb, 70, 2f);
        switch (em) {
            case ANGER -> {
                for (LivingEntity e : foes(p, 9)) { hit(p, e, 10); push(p, e, 2.2); }
                w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
                eff(p, StatusEffects.STRENGTH, dur, 1);
                sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
            }
            case SADNESS -> {
                for (LivingEntity e : foes(p, 12)) { eff(e, StatusEffects.SLOWNESS, 140, 3); eff(e, StatusEffects.WEAKNESS, 140, 1); }
                eff(p, StatusEffects.RESISTANCE, dur, 0);
                eff(p, StatusEffects.REGENERATION, dur, 0);
                dust(w, c.x, c.y + 1, c.z, em.rgb, 3f, 80, 3.5);
                sound(p, SoundEvents.PARTICLE_SOUL_ESCAPE, 1.5f, 0.5f);
            }
            case FEAR -> {
                for (LivingEntity e : foes(p, 14)) { eff(e, StatusEffects.WEAKNESS, 200, 1); eff(e, StatusEffects.BLINDNESS, 60, 0); }
                eff(p, StatusEffects.INVISIBILITY, dur, 0);
                eff(p, StatusEffects.SPEED, dur, 1);
                w.spawnParticles(ParticleTypes.PORTAL, c.x, c.y + 1, c.z, 120, 2, 1, 2, 0.6);
                sound(p, SoundEvents.ENTITY_ENDERMAN_SCREAM, 1f, 0.5f);
            }
            case JOY -> {
                for (LivingEntity e : foes(p, 8)) { e.addVelocity(0, 1.1, 0); e.velocityModified = true; }
                eff(p, StatusEffects.SPEED, dur, 2);
                eff(p, StatusEffects.JUMP_BOOST, dur, 3);
                eff(p, StatusEffects.REGENERATION, dur, 1);
                eff(p, StatusEffects.SLOW_FALLING, dur + 100, 0);
                w.spawnParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 80, 1.5, 1, 1.5, 0.2);
                sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 1.3f);
            }
            case COURAGE -> {
                p.heal(6f);
                eff(p, StatusEffects.ABSORPTION, dur + 200, 3);
                eff(p, StatusEffects.SPEED, dur, 2);
                eff(p, StatusEffects.RESISTANCE, dur, 0);
                eff(p, StatusEffects.JUMP_BOOST, dur, 1);
                for (LivingEntity e : allies(p, 14)) {
                    eff(e, StatusEffects.RESISTANCE, 300, 1); eff(e, StatusEffects.REGENERATION, 300, 1); eff(e, StatusEffects.SPEED, 300, 1);
                }
                for (LivingEntity e : foes(p, 8)) push(p, e, 1.8);
                sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.5f, 1.2f);
            }
            case DESPAIR -> {
                eff(p, StatusEffects.ABSORPTION, dur + 200, 4);
                eff(p, StatusEffects.RESISTANCE, dur, 1);
                eff(p, StatusEffects.STRENGTH, dur, 2);
                eff(p, StatusEffects.SLOWNESS, dur, 0);
                for (LivingEntity e : foes(p, 7)) { eff(e, StatusEffects.WITHER, 100, 0); push(p, e, 1.0); }
                w.spawnParticles(ParticleTypes.SOUL, c.x, c.y + 1, c.z, 60, 1.5, 1, 1.5, 0.05);
                sound(p, SoundEvents.ENTITY_WITHER_AMBIENT, 1f, 0.5f);
            }
            case EXCITEMENT -> {
                eff(p, StatusEffects.HASTE, dur, 2);
                eff(p, StatusEffects.SPEED, dur, 1);
                eff(p, StatusEffects.JUMP_BOOST, dur, 1);
                eff(p, StatusEffects.STRENGTH, dur, 0);
                chain(p, 4, 12, 6f);
                sound(p, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
            }
            case ATTACHMENT -> {
                p.heal(10f);
                eff(p, StatusEffects.REGENERATION, dur, 1);
                eff(p, StatusEffects.RESISTANCE, dur, 0);
                for (LivingEntity e : allies(p, 16)) {
                    e.heal(e.getMaxHealth());
                    eff(e, StatusEffects.REGENERATION, 300, 1); eff(e, StatusEffects.RESISTANCE, 300, 1);
                    if (e instanceof TameableEntity) eff(e, StatusEffects.STRENGTH, 300, 1);
                    w.spawnParticles(ParticleTypes.HEART, e.getX(), e.getY() + 1, e.getZ(), 8, 0.4, 0.4, 0.4, 0.1);
                }
                sound(p, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2f, 1.5f);
            }
            case UNEASE -> {
                for (LivingEntity e : near(p, 32, x -> true)) eff(e, StatusEffects.GLOWING, 200, 0);
                eff(p, StatusEffects.NIGHT_VISION, dur + 100, 0);
                eff(p, StatusEffects.SPEED, dur, 1);
                sound(p, SoundEvents.ENTITY_WARDEN_LISTENING, 1.5f, 0.9f);
            }
        }
    }

    // ---------- while the explosion lasts (t = ticks elapsed) ----------
    public static void sustain(ServerPlayerEntity p, EsperState s, Emotion em, int t) {
        ServerWorld w = p.getServerWorld();
        Vec3d c = p.getPos();
        switch (em) {
            case ANGER -> {
                if (t % 20 == 0) {
                    for (LivingEntity e : foes(p, 5)) { hit(p, e, 3f); push(p, e, 1.2); }
                    ring(w, c, 4.5, em.rgb, 50, 1.8f);
                    sound(p, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 0.8f, 0.5f);
                }
            }
            case SADNESS -> {
                if (t % 20 == 0) for (LivingEntity e : foes(p, 10)) { eff(e, StatusEffects.SLOWNESS, 40, 1); eff(e, StatusEffects.MINING_FATIGUE, 40, 1); }
                if (t % 4 == 0) w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 2.5, c.z, 6, 3, 0.5, 3, 0.01);
            }
            case FEAR -> {
                if (t % 20 == 0) for (LivingEntity e : foes(p, 12)) { eff(e, StatusEffects.WEAKNESS, 40, 0); eff(e, StatusEffects.GLOWING, 40, 0); }
                if (t % 8 == 0) {
                    for (LivingEntity e : foes(p, 12)) { e.addVelocity((R.nextDouble() - .5) * .3, 0, (R.nextDouble() - .5) * .3); e.velocityModified = true; }
                    w.spawnParticles(ParticleTypes.PORTAL, c.x, c.y + 1, c.z, 20, 3, 1, 3, 0.3);
                    dust(w, c.x, c.y + 1, c.z, em.rgb, 2f, 10, 3);
                }
            }
            case JOY -> {
                if (t % 12 == 0) {
                    kick(p, (R.nextDouble() - .5) * .9, .25 + R.nextDouble() * .5, (R.nextDouble() - .5) * .9);
                    for (LivingEntity e : foes(p, 6)) { e.addVelocity(0, .5, 0); e.velocityModified = true; }
                    for (int i = 0; i < 8; i++) dust(w, c.x, c.y + 1, c.z, R.nextInt(0xFFFFFF), 1.6f, 1, 1.5);
                    w.spawnParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 6, 1, 1, 1, 0.1);
                }
            }
            case COURAGE -> {
                if (t % 40 == 0) {
                    for (LivingEntity e : allies(p, 14)) eff(e, StatusEffects.REGENERATION, 60, 1);
                    for (LivingEntity e : foes(p, 6)) push(p, e, 1.0);
                    ring(w, c, 5, em.rgb, 60, 1.6f);
                    w.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 25, 2.5, 1, 2.5, 0.05);
                    sound(p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.4f);
                }
            }
            case DESPAIR -> {
                if (t % 10 == 0) { w.spawnParticles(ParticleTypes.SOUL, c.x, c.y + 1, c.z, 4, 1, 1, 1, 0.02); dust(w, c.x, c.y + 1, c.z, 0x15151F, 2f, 6, 1.2); }
                if (t % 40 == 0) for (LivingEntity e : foes(p, 6)) eff(e, StatusEffects.WITHER, 60, 0);
            }
            case EXCITEMENT -> {
                if (t % 30 == 0) { chain(p, 3, 10, 4f); sound(p, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4f, 2f); }
            }
            case ATTACHMENT -> {
                if (t % 40 == 0) {
                    eff(p, StatusEffects.REGENERATION, 60, 0);
                    for (LivingEntity e : allies(p, 14)) {
                        eff(e, StatusEffects.REGENERATION, 60, 0);
                        w.spawnParticles(ParticleTypes.HEART, e.getX(), e.getY() + 1, e.getZ(), 3, 0.4, 0.4, 0.4, 0.05);
                    }
                }
            }
            case UNEASE -> {
                if (t % 30 == 0) {
                    for (LivingEntity e : near(p, 24, x -> true)) eff(e, StatusEffects.GLOWING, 40, 0);
                    for (LivingEntity e : foes(p, 16)) eff(e, StatusEffects.SLOWNESS, 40, 0);
                    eff(p, StatusEffects.RESISTANCE, 40, 0);
                }
            }
        }
    }

    /** Called when an explosion ends: some emotions leave a short crash. */
    public static void end(ServerPlayerEntity p, Emotion em) {
        switch (em) {
            case DESPAIR -> { eff(p, StatusEffects.WEAKNESS, 200, 1); eff(p, StatusEffects.SLOWNESS, 100, 0); }
            case JOY -> eff(p, StatusEffects.WEAKNESS, 100, 0);
            case FEAR -> eff(p, StatusEffects.NAUSEA, 100, 0);
            default -> { }
        }
    }

    /** Electric chain between the player and the nearest foes. */
    static void chain(ServerPlayerEntity p, int count, double range, float dmg) {
        ServerWorld w = p.getServerWorld();
        List<LivingEntity> list = foes(p, range);
        list.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(p)));
        for (int i = 0; i < Math.min(count, list.size()); i++) {
            LivingEntity e = list.get(i);
            hit(p, e, dmg);
            Vec3d a = p.getPos().add(0, 1, 0), b = e.getPos().add(0, e.getHeight() / 2, 0);
            for (int k = 0; k <= 8; k++) {
                Vec3d q = a.lerp(b, k / 8.0);
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0.05);
            }
        }
    }

    /** Uncontrolled psychic discharge during OVERLOAD. */
    public static void surge(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        for (LivingEntity e : near(p, 7, x -> !isAlly(p, x))) { hit(p, e, 5f); push(p, e, 1.5); }
        kick(p, (R.nextDouble() - .5) * .8, .3, (R.nextDouble() - .5) * .8);
        ring(w, p.getPos(), 3.5, 0xE8D4FF, 40, 2f);
        ring(w, p.getPos(), 5.5, 0xB88CFF, 40, 2f);
        sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5f, 1.7f);
        EsperNet.fx(p, 8, 0);
    }
}
