package dev.esper.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Psychic orb projectile used by Vengeful and Sovereign spirits. */
public class PsyOrb extends ThrownEntity {
    private float damage = 5f;

    public PsyOrb(EntityType<? extends PsyOrb> type, World w) {
        super(type, w);
    }

    @Override
    protected void initDataTracker() {}

    public PsyOrb(EntityType<? extends PsyOrb> type, World w, LivingEntity owner, float dmg) {
        super(type, owner, w);
        this.damage = dmg;
    }

    public PsyOrb(double x, double y, double z, Vec3d dir, World w, LivingEntity owner, float dmg) {
        super(EsperEntities.PSY_ORB, x, y, z, w);
        setVelocity(dir.x * 0.7, dir.y * 0.7, dir.z * 0.7);
        setOwner(owner);
        this.damage = dmg;
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        if (getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.005);
            if (age > 100) discard();
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (getWorld() instanceof ServerWorld sw) {
            if (hit.getEntity() instanceof LivingEntity l && !(hit.getEntity() instanceof SpiritEntity)) {
                l.damage(getDamageSources().mobProjectile(this, getOwner() instanceof LivingEntity o ? o : null), damage);
                l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0));
            }
            impact(sw);
        }
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (getWorld() instanceof ServerWorld sw) impact(sw);
    }

    private void impact(ServerWorld sw) {
        sw.spawnParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        playSound(SoundEvents.ENTITY_VEX_DEATH, 0.8f, 1.4f);
        discard();
    }

    @Override
    protected float getGravity() { return 0f; }
}
