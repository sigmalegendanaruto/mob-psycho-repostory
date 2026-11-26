package dev.esper.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The three overworld spirit types. One file, three subclasses — small, focused mobs. */
public final class Spirits {

    private Spirits() {}

    // ============================================================ DRIFTER
    /** Neutral-leaning lesser spirit: drifts, only attacks if provoked. Weak psychic zap. */
    public static class Drifter extends SpiritEntity {
        public Drifter(EntityType<? extends HostileEntity> type, World w) { super(type, w); }

        public static DefaultAttributeContainer.Builder attrs() {
            return SpiritEntity.baseAttributes(14, 3, 0.3);
        }

        @Override
        public void tick() {
            super.tick();
            if (getWorld().isClient) return;
            ServerWorld sw = (ServerWorld) getWorld();
            if (age % 10 == 0) sw.spawnParticles(ParticleTypes.END_ROD, getX(), getY() + getHeight() * 0.7, getZ(), 2, 0.3, 0.3, 0.3, 0.01);
            LivingEntity tgt = getTarget();
            if (tgt != null && age % 30 == 0 && squaredDistanceTo(tgt) < 100) zap(tgt, 2.5f);
        }

        protected void zap(LivingEntity tgt, float dmg) {
            tgt.damage(getDamageSources().mobAttack(this), dmg);
            if (tgt.getWorld() instanceof ServerWorld sw) {
                Vec3d a = getPos().add(0, getHeight() / 2, 0), b = tgt.getPos().add(0, tgt.getHeight() / 2, 0);
                for (int k = 0; k <= 8; k++) {
                    Vec3d q = a.lerp(b, k / 8.0);
                    sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0.02);
                }
            }
            playSound(SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 0.7f, 1.6f);
        }
    }

    // ============================================================ VENGEFUL
    /** Aggressive hunter: shoots psychic orbs from range. */
    public static class Vengeful extends SpiritEntity {
        private int attackCd = 40;

        public Vengeful(EntityType<? extends HostileEntity> type, World w) { super(type, w); }

        public static DefaultAttributeContainer.Builder attrs() {
            return SpiritEntity.baseAttributes(24, 5, 0.35);
        }

        @Override
        public void tick() {
            super.tick();
            if (getWorld().isClient) return;
            ServerWorld sw = (ServerWorld) getWorld();
            if (age % 6 == 0) sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + getHeight() * 0.6, getZ(), 1, 0.25, 0.25, 0.25, 0.01);
            LivingEntity tgt = getTarget();
            if (tgt != null && --attackCd <= 0 && squaredDistanceTo(tgt) < 144) {
                attackCd = 45;
                Vec3d dir = tgt.getPos().add(0, tgt.getHeight() * 0.5, 0).subtract(getPos().add(0, getHeight() * 0.7, 0)).normalize();
                PsyOrb orb = new PsyOrb(getX(), getY() + getHeight() * 0.7, getZ(), dir, getWorld(), this, 5f);
                sw.spawnEntity(orb);
                playSound(SoundEvents.ENTITY_BLAZE_SHOOT, 0.9f, 0.6f);
            }
        }
    }

    // ============================================================ WRAITH SOVEREIGN (rare boss-like)
    public static class Sovereign extends SpiritEntity {
        private int slamCd = 100, orbCd = 30;

        public Sovereign(EntityType<? extends HostileEntity> type, World w) { super(type, w); }

        public static DefaultAttributeContainer.Builder attrs() {
            return SpiritEntity.baseAttributes(80, 8, 0.4);
        }

        @Override
        public void tick() {
            super.tick();
            if (getWorld().isClient) return;
            ServerWorld sw = (ServerWorld) getWorld();
            if (age % 5 == 0) {
                sw.spawnParticles(ParticleTypes.PORTAL, getX(), getY() + getHeight() * 0.5, getZ(), 4, 0.6, 0.8, 0.6, 0.05);
                sw.spawnParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 0.2, getZ(), 2, 1.2, 0.1, 1.2, 0.02);
            }
            LivingEntity tgt = getTarget();
            if (tgt == null) return;
            if (--orbCd <= 0 && squaredDistanceTo(tgt) < 200) {
                orbCd = 35;
                Vec3d dir = tgt.getPos().add(0, tgt.getHeight() * 0.5, 0).subtract(getPos().add(0, getHeight() * 0.7, 0)).normalize();
                sw.spawnEntity(new PsyOrb(getX(), getY() + getHeight() * 0.7, getZ(), dir, getWorld(), this, 7f));
                playSound(SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1f, 0.6f);
            }
            if (--slamCd <= 0 && squaredDistanceTo(tgt) < 64) {
                slamCd = 140;
                // Psychic slam: radial damage + lift everything nearby
                for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(8),
                        x -> x != this && x != tgt.getVehicle() && !(x instanceof SpiritEntity))) {
                    e.damage(getDamageSources().mobAttack(this), 6f);
                    e.addVelocity(0, 0.55, 0);
                    e.velocityModified = true;
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
                }
                for (int r = 2; r <= 8; r += 2) {
                    for (int i = 0; i < 20; i++) {
                        double a = Math.PI * 2 * i / 20;
                        sw.spawnParticles(ParticleTypes.REVERSE_PORTAL,
                                getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.03);
                    }
                }
                playSound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 1.1f);
            }
        }

        @Override
        protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_WARDEN_AMBIENT; }
    }
}
