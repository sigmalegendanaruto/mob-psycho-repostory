package dev.esper.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** Base class: a floating psychic spirit. Hovers, drifts toward targets, immune to poison. */
public abstract class SpiritEntity extends HostileEntity {
    protected int ambientSoundChance;

    protected SpiritEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 10;
    }

    public static DefaultAttributeContainer.Builder baseAttributes(double hp, double dmg, double speed) {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, hp)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, dmg)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, speed)
                .add(EntityAttributes.GENERIC_FLYING_SPEED, speed * 1.4)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(2, new LookAtEntityGoal(this, PlayerEntity.class, 12f));
        this.goalSelector.add(3, new LookAroundGoal(this));
        this.targetSelector.add(1, new RevengeGoal(this));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, LivingEntity.class, 10, true, false, null));
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) return;
        // Constant psychic haze + hover bob (no gravity)
        ServerWorld w = (ServerWorld) getWorld();
        if (this.age % 4 == 0) {
            w.spawnParticles(ParticleTypes.POOF,
                    getX() + (random.nextDouble() - 0.5) * 0.6,
                    getY() + getHeight() * 0.6,
                    getZ() + (random.nextDouble() - 0.5) * 0.6,
                    1, 0.05, 0.05, 0.05, 0.005);
        }
        // Slowly drift toward the target like a ghost
        LivingEntity tgt = getTarget();
        if (tgt != null && tgt.isAlive()) {
            double dx = tgt.getX() - getX(), dy = tgt.getEyeY() - getY(), dz = tgt.getZ() - getZ();
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d > 4.5) {
                double v = 0.045;
                setVelocity(getVelocity().add(dx / d * v, dy / d * v, dz / d * v));
            }
        } else if (this.age % 40 == 0) {
            setVelocity(getVelocity().x * 0.9, 0.02 + Math.sin(age * 0.05) * 0.02, getVelocity().z * 0.9);
        }
        // No gravity — supernatural float
        setNoGravity(true);
        setOnFireForTicks(0);
        this.setFireImmune(true);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_VEX_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.ENTITY_VEX_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_VEX_DEATH; }

    @Override
    protected void initDataTracker() {}

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void pushAway(Entity entity) {
        // spirits phase through others — no physical push
    }
}
