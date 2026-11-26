package dev.esper;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.CampfireBlock;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import dev.esper.entity.EsperEntities;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class EsperMod implements ModInitializer {
    public static final String ID = "esper";
    static final Random R = new Random();
    static final List<Delayed> DELAYED = new ArrayList<>();

    static class Delayed {
        int t; final Runnable r;
        Delayed(int t, Runnable r) { this.t = t; this.r = r; }
    }

    public static void later(int ticks, Runnable r) { DELAYED.add(new Delayed(ticks, r)); }

    @Override
    public void onInitialize() {
        EsperConfig.load();
        EsperEntities.init();
        Registry.register(Registries.ITEM, new Identifier(ID, "esper_implant"), EsperItems.IMPLANT);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(EsperItems.IMPLANT));

        ServerPlayNetworking.registerGlobalReceiver(EsperNet.ABILITY, (server, player, handler, buf, sender) -> {
            int idx = buf.readByte();
            server.execute(() -> {
                EsperState s = EsperData.get(server).of(player.getUuid());
                if (s.state == EsperState.OVERLOAD) EsperAbilities.use(player, idx);
                else EmotionAbilities.use(player, idx);
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);

        // Intercept death BEFORE it finalizes — only place ??? can start
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity p) || !worn(p)) return true;
            EsperState s = EsperData.get(p.getServer()).of(p.getUuid());
            if (s.state == EsperState.OVERLOAD || s.state == EsperState.TRANSITION || s.deathHandled) return true;
            if (R.nextFloat() >= EsperConfig.I.deathOverloadChance) return true;
            // Activate ???
            s.deathHandled = true;
            p.setHealth(Math.max(1f, p.getMaxHealth() * 0.35f));
            startTransition(p, s);
            return false; // cancel death
        });

        ServerLivingEntityEvents.AFTER_DEATH.register(this::onDeath);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.player;
            EsperState s = EsperData.get(server).of(p.getUuid());
            revokeFlight(p, s);
            s.lastHealth = -1;
            s.deathHandled = false;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity sp && entity instanceof LivingEntity && worn(sp)) {
                EsperState s = EsperData.get(sp.getServer()).of(sp.getUuid());
                s.combatTicks = Math.max(s.combatTicks, 100);
            }
            return ActionResult.PASS;
        });
        CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(
                CommandManager.literal("esper").requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("set").then(CommandManager.argument("value", FloatArgumentType.floatArg(0, 100)).executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            EsperState s = EsperData.get(c.getSource().getServer()).of(p.getUuid());
                            float v = FloatArgumentType.getFloat(c, "value");
                            if (s.state == EsperState.NORMAL) { s.percent = v; if (v >= 100) triggerExplosion(p, s); }
                            return 1;
                        })))
                        .then(CommandManager.literal("emotion").then(CommandManager.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(Arrays.stream(Emotion.values()).map(e -> e.label.toLowerCase()).toList(), b))
                                .executes(c -> {
                                    ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                                    EsperState s = EsperData.get(c.getSource().getServer()).of(p.getUuid());
                                    String n = StringArgumentType.getString(c, "name");
                                    for (Emotion e : Emotion.values()) if (e.label.equalsIgnoreCase(n)) s.emo[e.ordinal()] = 80f;
                                    return 1;
                                })))
                        .then(CommandManager.literal("overload").executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            EsperState s = EsperData.get(c.getSource().getServer()).of(p.getUuid());
                            s.percent = 100; startTransition(p, s);
                            return 1;
                        }))
                        .then(CommandManager.literal("reset").executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
                            EsperState s = EsperData.get(c.getSource().getServer()).of(p.getUuid());
                            endAll(p, s); s.percent = 0; s.lockout = 0; s.instability = 0; s.emo = new float[EsperState.EMOTIONS];
                            s.fatigue = new float[EsperState.EMOTIONS]; s.cd = new int[9]; s.deathHandled = false;
                            return 1;
                        }))));
    }

    public static boolean worn(ServerPlayerEntity p) { return p.getEquippedStack(EquipmentSlot.HEAD).isOf(EsperItems.IMPLANT); }

    public static void revokeFlight(ServerPlayerEntity p, EsperState s) {
        if (s.grantedFlight) {
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().allowFlying = false;
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
            }
            s.grantedFlight = false;
        }
    }

    static void endAll(ServerPlayerEntity p, EsperState s) {
        s.state = EsperState.NORMAL; s.stateTicks = 0; s.hidden = 0;
        s.blackout = 0; s.gravity = 0; s.unbound = 0;
        revokeFlight(p, s);
    }

    static void snd(ServerPlayerEntity p, SoundEvent e, float v, float pitch) { EsperFx.sound(p, e, v, pitch); }

    /** Adds emotional tension with strong anti-farm saturation. Slow accumulation. */
    public static void gain(ServerPlayerEntity p, EsperState s, Emotion e, float amt) {
        if (s.state != EsperState.NORMAL) return;
        int i = e.ordinal();
        // Heavy fatigue + low multiplier → long sessions needed
        float a = amt / (1f + s.fatigue[i] / 12f) * EsperConfig.I.accumulationMultiplier * (s.lockout > 0 ? 0.4f : 1f);
        s.fatigue[i] += amt * 1.1f;
        s.emo[i] += a;
        s.percent = Math.min(100f, s.percent + a * 0.8f);
        s.lastEvent = p.getServer().getTicks();
        if (s.percent >= 100f) triggerExplosion(p, s);
    }

    static void triggerExplosion(ServerPlayerEntity p, EsperState s) {
        Emotion e = s.dominant();
        s.locked = e;
        s.state = EsperState.EXPLOSION;
        s.stateMax = s.stateTicks = EsperConfig.I.explosionSeconds * 20;
        s.percent = 100f; s.hidden = 0;
        s.instability = Math.min(3f, s.instability + 0.6f);
        EsperFx.burst(p, s, e);
        EsperNet.fx(p, 0, e.ordinal());
        // Terrain shock: 100% explosion leaves a mark
        PsyBreak.shatter(p, p.getPos().subtract(0, 1, 0), 3.2f + (e == Emotion.ANGER ? 2.2f : 1.0f), false);
    }

    static void endExplosion(ServerPlayerEntity p, EsperState s) {
        EsperFx.end(p, s.locked);
        s.state = EsperState.NORMAL; s.hidden = 0;
        s.percent = 12f;
        for (int i = 0; i < s.emo.length; i++) s.emo[i] *= 0.25f;
        snd(p, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 1f);
    }

    static void startTransition(ServerPlayerEntity p, EsperState s) {
        s.state = EsperState.TRANSITION;
        s.stateMax = s.stateTicks = 130; // ~6.5s cinematic buildup
        s.percent = 100f; s.hidden = 0;
        EsperFx.eff(p, StatusEffects.RESISTANCE, 200, 4);
        EsperFx.eff(p, StatusEffects.SLOWNESS, 160, 2);
        EsperNet.fx(p, 1, 0);
        snd(p, SoundEvents.ENTITY_WITHER_SPAWN, 1.1f, 0.45f);
        snd(p, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.9f, 0.7f);
        // Objects rising into the air — telekinetic charge-up
        PsyBreak.levitate(p, p.getPos(), 6, EsperConfig.I.maxLevitatedBlocks);
        // Cracks in the ground under psychic pressure
        PsyBreak.shatter(p, p.getPos().subtract(0, 1, 0), 2.4f, false);
    }

    static void startOverload(ServerPlayerEntity p, EsperState s) {
        s.state = EsperState.OVERLOAD;
        s.stateMax = s.stateTicks = EsperConfig.I.overloadSeconds * 20;
        s.cd = new int[9];
        s.surge = 50;
        s.deathHandled = false;
        for (LivingEntity e : EsperFx.near(p, 14, x -> !EsperFx.isAlly(p, x))) {
            EsperFx.hit(p, e, 18f);
            EsperFx.push(p, e, 3.2);
        }
        ServerWorld w = p.getServerWorld();
        EsperFx.ring(w, p.getPos(), 5, 0xE8D4FF, 50, 2.3f);
        EsperFx.ring(w, p.getPos(), 10, 0xB88CFF, 70, 2.5f);
        EsperFx.ring(w, p.getPos(), 15, 0x9060E0, 40, 2f);
        // Detonation crater
        PsyBreak.shatter(p, p.getPos().subtract(0, 1, 0), 4.5f, true);
        EsperNet.fx(p, 9, 0);
        snd(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.4f, 0.5f);
        snd(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.1f, 0.55f);
        snd(p, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.9f);
    }

    static void endOverload(ServerPlayerEntity p, EsperState s) {
        endAll(p, s);
        s.state = EsperState.EXHAUST;
        s.stateMax = s.stateTicks = 700;
        s.lockout = EsperConfig.I.lockoutMinutes * 1200;
        s.percent = 0; s.instability = 0;
        s.emo = new float[EsperState.EMOTIONS];
        s.fatigue = new float[EsperState.EMOTIONS];
        EsperFx.eff(p, StatusEffects.SLOWNESS, 500, 0);
        EsperFx.eff(p, StatusEffects.WEAKNESS, 350, 0);
        EsperNet.fx(p, 2, 0);
        snd(p, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.4f, 0.4f);
    }

    void tick(MinecraftServer server) {
        EsperData data = EsperData.get(server);
        List<Delayed> due = new ArrayList<>();
        for (Delayed d : DELAYED) if (--d.t <= 0) due.add(d);
        DELAYED.removeAll(due);
        for (Delayed d : due) { try { d.r.run(); } catch (Exception ignored) { } }

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            EsperState s = data.of(p.getUuid());
            boolean worn = worn(p);
            tickPlayer(server, p, s, worn);
            if (p.age % 4 == 0) EsperNet.broadcast(server, p, s, worn);
        }
        if (server.getTicks() % 100 == 0) data.markDirty();
    }

    void tickPlayer(MinecraftServer server, ServerPlayerEntity p, EsperState s, boolean worn) {
        int now = server.getTicks();
        for (int i = 0; i < s.cd.length; i++) if (s.cd[i] > 0) s.cd[i]--;
        if (s.lockout > 0) s.lockout--;
        if (s.instability > 0 && ++s.instabilityTimer >= 24000) { s.instability = Math.max(0, s.instability - 1); s.instabilityTimer = 0; }

        float hp = p.getHealth();
        if (s.lastHealth < 0) s.lastHealth = hp;
        float drop = s.lastHealth - hp;
        s.lastHealth = hp;

        if (!worn) {
            if (s.state != EsperState.NORMAL) endAll(p, s);
            s.percent = Math.max(0, s.percent - 0.04f);
            return;
        }
        if (drop > 0.5f) onDamage(p, s, drop);

        switch (s.state) {
            case EsperState.NORMAL -> { detect(p, s, now); calm(p, s, now); }
            case EsperState.EXPLOSION -> {
                int t = s.stateMax - s.stateTicks;
                EsperFx.sustain(p, s, s.locked, t);
                if (--s.stateTicks <= 0) endExplosion(p, s);
            }
            case EsperState.TRANSITION -> {
                // Cinematic ???: rising distortion + camera pulls, world FX driven client-side by state 2
                int t = s.stateMax - s.stateTicks;
                if (t == 40) snd(p, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.4f, 0.6f);
                if (t == 70) snd(p, SoundEvents.ENTITY_WARDEN_LISTENING, 1.2f, 0.5f);
                if (t == 95) snd(p, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 0.5f);
                if (t == 105) { // second levitation wave
                    PsyBreak.levitate(p, p.getPos(), 8, EsperConfig.I.maxLevitatedBlocks);
                    snd(p, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.2f);
                }
                if (t % 10 == 0) {
                    ServerWorld w = p.getServerWorld();
                    EsperFx.ring(w, p.getPos(), 2 + (t / 10f) * 0.6f, 0xE8D4FF, 20, 1.6f);
                    EsperFx.ring(w, p.getPos().add(0, 1.6, 0), 1.5 + (t / 12f), 0xC9A6FF, 14, 1.2f);
                }
                if (--s.stateTicks <= 0) startOverload(p, s);
            }
            case EsperState.OVERLOAD -> {
                int t = s.stateMax - s.stateTicks;
                if (t % 20 == 0) { EsperFx.eff(p, StatusEffects.RESISTANCE, 40, 1); EsperFx.eff(p, StatusEffects.SPEED, 40, 0); }
                if (t % 35 == 0) snd(p, SoundEvents.BLOCK_BEACON_AMBIENT, 1.0f, 0.6f);
                if (--s.surge <= 0) { s.surge = 60 + R.nextInt(80); EsperFx.surge(p); }
                EsperAbilities.tick(p, s);
                EsperFx.dust(p.getServerWorld(), p.getX(), p.getY() + 1, p.getZ(), R.nextBoolean() ? 0xE8D4FF : 0xB88CFF, 1.5f, 4, 0.7);
                if (--s.stateTicks <= 0) endOverload(p, s);
            }
            case EsperState.EXHAUST -> {
                if (--s.stateTicks <= 0) { s.state = EsperState.NORMAL; s.deathHandled = false; }
            }
        }
    }

    void onDamage(ServerPlayerEntity p, EsperState s, float drop) {
        if (s.state == EsperState.EXPLOSION) { s.hidden += drop * 2f; return; }
        if (s.state != EsperState.NORMAL) return;
        boolean combat = !EsperFx.foes(p, 10).isEmpty();
        if (combat) s.combatTicks = Math.max(s.combatTicks, 80);
        gain(p, s, Emotion.FEAR, drop * 0.9f);
        if (combat) gain(p, s, Emotion.ANGER, drop * 0.35f);
        if (p.getHealth() <= 7f) gain(p, s, Emotion.DESPAIR, drop * 0.6f);
    }

    /** Context-based emotion sources — values deliberately low for slow progression. */
    void detect(ServerPlayerEntity p, EsperState s, int now) {
        ServerWorld w = p.getServerWorld();
        float hp = p.getHealth();
        if (hp <= 5f) gain(p, s, Emotion.DESPAIR, hp <= 2.5f ? 0.035f : 0.015f);
        if (s.combatTicks > 0) {
            s.combatTicks--;
            s.fightLen++;
            gain(p, s, Emotion.ANGER, 0.008f + Math.min(s.fightLen, 800) / 800f * 0.018f);
        } else s.fightLen = 0;

        if (p.age % 40 == 0) {
            String biome = w.getRegistryKey().getValue() + "/" + w.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().toString()).orElse("?");
            if (s.biomes.add(biome) && s.biomes.size() > 1) gain(p, s, Emotion.UNEASE, 2.2f);
            if (p.getY() < 35 && !w.isSkyVisible(p.getBlockPos()) && w.getLightLevel(p.getBlockPos()) <= 3) gain(p, s, Emotion.UNEASE, 0.08f);
            if (!w.getEntitiesByClass(WardenEntity.class, p.getBoundingBox().expand(20), Entity::isAlive).isEmpty()) gain(p, s, Emotion.FEAR, 0.9f);

            boolean foe = !EsperFx.foes(p, 12).isEmpty();
            List<LivingEntity> allies = EsperFx.near(p, 8, e -> e instanceof VillagerEntity || e instanceof net.minecraft.entity.passive.IronGolemEntity
                    || (e instanceof TameableEntity t && p.getUuid().equals(t.getOwnerUuid())));
            if (foe && !allies.isEmpty()) {
                gain(p, s, Emotion.COURAGE, 0.22f);
                if (allies.stream().anyMatch(e -> e instanceof TameableEntity && e.squaredDistanceTo(p) < 25)) gain(p, s, Emotion.ATTACHMENT, 0.18f);
            }
            s.safe = !foe;
            s.nearCamp = false;
            if (s.percent > 0) {
                for (BlockPos q : BlockPos.iterate(p.getBlockPos().add(-4, -2, -4), p.getBlockPos().add(4, 2, 4))) {
                    if (CampfireBlock.isLitCampfire(w.getBlockState(q))) { s.nearCamp = true; break; }
                }
            }
        }
    }

    void calm(ServerPlayerEntity p, EsperState s, int now) {
        if (s.state != EsperState.NORMAL) return;
        for (int i = 0; i < s.emo.length; i++) { s.emo[i] *= 0.99985f; s.fatigue[i] *= 0.9985f; }
        if (s.percent <= 0 || s.combatTicks > 0 || now - s.lastEvent < 140) return;
        float d = 0.004f;
        if (p.isSneaking() && p.getVelocity().horizontalLengthSquared() < 1e-4) d += 0.012f;
        if (p.isSleeping()) d += 0.07f;
        if (s.nearCamp) d += 0.01f;
        if (s.safe) d += 0.006f;
        s.percent = Math.max(0, s.percent - d);
    }

    void onDeath(LivingEntity victim, DamageSource src) {
        if (victim.getWorld().isClient) return;
        MinecraftServer server = victim.getServer();
        if (server == null) return;
        EsperData data = EsperData.get(server);
        if (victim instanceof ServerPlayerEntity dp) {
            EsperState ds = data.of(dp.getUuid());
            // Only fully reset if death was not cancelled into ???
            if (ds.state != EsperState.TRANSITION && ds.state != EsperState.OVERLOAD) {
                endAll(dp, ds);
                ds.percent = 0; ds.combatTicks = 0; ds.lastHealth = -1;
                ds.emo = new float[EsperState.EMOTIONS];
                ds.deathHandled = false;
            }
            return;
        }
        int now = server.getTicks();
        Entity attacker = src.getAttacker();
        if (attacker instanceof ServerPlayerEntity ap && worn(ap)) {
            EsperState s = data.of(ap.getUuid());
            float mh = victim.getMaxHealth();
            if (s.state == EsperState.EXPLOSION) s.hidden += mh * 0.3f;
            if (victim instanceof Monster) {
                if (mh >= 20f) {
                    float v = Math.min(8f, mh * 0.25f);
                    gain(ap, s, Emotion.JOY, v * 0.4f);
                    gain(ap, s, Emotion.EXCITEMENT, v * 0.35f);
                } else {
                    s.killStreak = now - s.lastKill < 240 ? s.killStreak + 1 : 1;
                    gain(ap, s, Emotion.EXCITEMENT, Math.min(2.2f, 0.3f * s.killStreak));
                }
                s.lastKill = now;
                boolean ally = !victim.getWorld().getEntitiesByClass(LivingEntity.class, victim.getBoundingBox().expand(6),
                        e -> e instanceof VillagerEntity || (e instanceof TameableEntity t && ap.getUuid().equals(t.getOwnerUuid()))).isEmpty();
                if (ally) { gain(ap, s, Emotion.COURAGE, 1.8f); gain(ap, s, Emotion.ATTACHMENT, 1.2f); }
            }
        }
        boolean pet = victim instanceof TameableEntity;
        if (pet || victim instanceof VillagerEntity) {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (!worn(p) || p.squaredDistanceTo(victim) > 24 * 24) continue;
                if (pet && !p.getUuid().equals(((TameableEntity) victim).getOwnerUuid())) continue;
                EsperState s = data.of(p.getUuid());
                gain(p, s, Emotion.SADNESS, pet ? 7f : 3.5f);
                if (attacker != null && attacker != p) gain(p, s, Emotion.ANGER, 2.5f);
            }
        }
    }
}
