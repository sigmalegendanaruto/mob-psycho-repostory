package dev.esper.entity;

import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import dev.esper.EsperMod;

/** Entity registrations. */
public class EsperEntities {
    public static final EntityType<Spirits.Drifter> DRIFTER = register("drifter",
            EntityType.Builder.create(Spirits.Drifter::new, SpawnGroup.MONSTER)
                    .dimensions(0.7f, 1.4f));
    public static final EntityType<Spirits.Vengeful> VENGEFUL = register("vengeful",
            EntityType.Builder.create(Spirits.Vengeful::new, SpawnGroup.MONSTER)
                    .dimensions(0.8f, 1.6f));
    public static final EntityType<Spirits.Sovereign> SOVEREIGN = register("sovereign",
            EntityType.Builder.create(Spirits.Sovereign::new, SpawnGroup.MONSTER)
                    .dimensions(1.2f, 2.4f));
    public static final EntityType<PsyOrb> PSY_ORB = register("psy_orb",
            EntityType.Builder.<PsyOrb>create(PsyOrb::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.4f).disableSummon());

    private static <T extends net.minecraft.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> b) {
        return Registry.register(Registries.ENTITY_TYPE, new Identifier(EsperMod.ID, name), b.build(name));
    }

    public static void init() {}
}
