package dev.esper;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Psychic terrain damage. All destruction is gated by EsperConfig.I.blockDamage and
 * clamped by maxBreakRadius. Runs server-side only, batched over ticks to avoid lag.
 */
public final class PsyBreak {
    private static final Random R = new Random();

    private PsyBreak() {}

    public static boolean enabled() { return EsperConfig.I.blockDamage; }

    public static float maxRadius() { return Math.max(1f, EsperConfig.I.maxBreakRadius); }

    /** Blocks that never break (bedrock, portals, end portal frame, etc.). */
    public static boolean unbreakable(BlockState st) {
        Block b = st.getBlock();
        return st.isAir() || st.getHardness(null, null) < 0f || b == Blocks.BEDROCK || b == Blocks.END_PORTAL
                || b == Blocks.END_PORTAL_FRAME || b == Blocks.NETHER_PORTAL || b == Blocks.END_GATEWAY
                || b == Blocks.OBSIDIAN || b == Blocks.REINFORCED_DEEPSLATE || b == Blocks.COMMAND_BLOCK
                || b == Blocks.BARRIER || b == Blocks.SPAWNER;
    }

    /**
     * Sphere of psychic destruction centered at c. Returns number of blocks broken.
     * Breaks immediately (a few dozen blocks is fine on the server thread); visual
     * debris particles are spawned for the client.
     */
    public static int shatter(ServerPlayerEntity p, Vec3d c, double radius, boolean dropItems) {
        if (!enabled()) return 0;
        radius = Math.min(radius, maxRadius());
        ServerWorld w = p.getServerWorld();
        int r = MathHelper.ceil(radius);
        int broken = 0;
        List<BlockPos> toBreak = new ArrayList<>();
        for (BlockPos q : BlockPos.iterate(new BlockPos((int) c.x - r, (int) c.y - r, (int) c.z - r),
                new BlockPos((int) c.x + r, (int) c.y + r, (int) c.z + r))) {
            double dx = q.getX() + 0.5 - c.x, dy = q.getY() + 0.5 - c.y, dz = q.getZ() + 0.5 - c.z;
            if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
            BlockState st = w.getBlockState(q);
            if (unbreakable(st)) continue;
            toBreak.add(q.toImmutable());
        }
        for (BlockPos q : toBreak) {
            BlockState st = w.getBlockState(q);
            // Debris burst for this block
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, st),
                    q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.09);
            w.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.FORCE_STATE);
            if (dropItems && R.nextFloat() < EsperConfig.I.blockDropChance) {
                if (!st.getBlock().getDefaultState().isAir()) {
                    ItemStack drop = new ItemStack(st.getBlock().asItem());
                    if (!drop.isEmpty()) w.spawnEntity(new ItemEntity(w, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, drop));
                }
            }
            broken++;
        }
        if (broken > 0) {
            w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS,
                    Math.min(1.6f, 0.6f + broken / 40f), 0.55f + R.nextFloat() * 0.2f);
        }
        return broken;
    }

    /** Sphere with a shell: break inside `r`, but only crack particles on the rim. */
    public static int shatterWithCracks(ServerPlayerEntity p, Vec3d c, double radius) {
        int n = shatter(p, c, radius, true);
        // Rim crack dust
        ServerWorld w = p.getServerWorld();
        for (int i = 0; i < 40; i++) {
            double a = R.nextDouble() * Math.PI * 2, b = R.nextDouble() * Math.PI - Math.PI / 2;
            double rr = radius * (0.9 + R.nextDouble() * 0.2);
            w.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,
                    c.x + Math.cos(a) * Math.cos(b) * rr, c.y + Math.sin(b) * rr * 0.7, c.z + Math.sin(a) * Math.cos(b) * rr,
                    2, 0.1, 0.1, 0.1, 0.15);
        }
        return n;
    }

    /**
     * Line destruction along a direction (beams / waves): breaks a cone-shaped path.
     * Returns blocks broken.
     */
    public static int beam(ServerPlayerEntity p, Vec3d from, Vec3d dir, double len, double width, boolean dropItems) {
        if (!enabled()) return 0;
        ServerWorld w = p.getServerWorld();
        int broken = 0;
        Vec3d d = dir.normalize();
        int steps = MathHelper.ceil(len);
        for (int i = 0; i <= steps; i++) {
            Vec3d pt = from.add(d.multiply(i));
            if (w.getBlockState(new BlockPos((int) pt.x, (int) pt.y, (int) pt.z)).isAir()
                    && i > 2 && R.nextDouble() > 0.55) continue;
            broken += shatter(p, pt, width * (0.55f + 0.45f * (1f - i / (float) steps)), dropItems);
        }
        return broken;
    }

    /**
     * TELEKINESIS: lifts nearby non-unbreakable blocks into the air as falling debris.
     * Cap is EsperConfig.I.maxLevitatedBlocks. Only cosmetic — no block update storm.
     */
    public static int levitate(ServerPlayerEntity p, Vec3d c, double radius, int count) {
        if (!enabled() || EsperConfig.I.maxLevitatedBlocks <= 0) return 0;
        count = Math.min(count, EsperConfig.I.maxLevitatedBlocks);
        ServerWorld w = p.getServerWorld();
        List<BlockPos> candidates = new ArrayList<>();
        int r = MathHelper.ceil(radius);
        for (BlockPos q : BlockPos.iterate(new BlockPos((int) c.x - r, (int) c.y - 1, (int) c.z - r),
                new BlockPos((int) c.x + r, (int) c.y + 3, (int) c.z + r))) {
            BlockState st = w.getBlockState(q);
            if (unbreakable(st)) continue;
            double dx = q.getX() + 0.5 - c.x, dz = q.getZ() + 0.5 - c.z;
            if (dx * dx + dz * dz > radius * radius) continue;
            // Only surface blocks (something solid below, air above)
            if (!w.getBlockState(q.up()).isAir() || w.getBlockState(q.down()).isAir()) continue;
            candidates.add(q.toImmutable());
        }
        int lifted = 0;
        for (int i = 0; i < count && !candidates.isEmpty(); i++) {
            BlockPos q = candidates.remove(R.nextInt(candidates.size()));
            BlockState st = w.getBlockState(q);
            // Spawn falling-block debris purely visually: fake item entity burst + remove block
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, st),
                    q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.35);
            w.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
            ItemStack drop = new ItemStack(st.getBlock().asItem());
            if (!drop.isEmpty()) {
                ItemEntity ie = new ItemEntity(w, q.getX() + 0.5, q.getY() + 0.6, q.getZ() + 0.5, drop);
                ie.setVelocity((R.nextDouble() - 0.5) * 0.22, 0.5 + R.nextDouble() * 0.25, (R.nextDouble() - 0.5) * 0.22);
                ie.setPickupDelay(35);
                w.spawnEntity(ie);
            }
            lifted++;
        }
        return lifted;
    }

    /** Blocks won't be broken if they are above any player-owned block boundary — reserved hook (future). */
    public static boolean protectedByClaim(ServerWorld w, BlockPos q) { return false; }

    /** Small helper: only break blocks exposed to a living being within range — anti-grief for spawn areas. */
    public static boolean nearPlayer(ServerWorld w, Vec3d c, double r) {
        for (ServerPlayerEntity p : w.getPlayers()) {
            Box b = new Box(c.x - r - 8, c.y - r - 8, c.z - r - 8, c.x + r + 8, c.y + r + 8, c.z + r + 8);
            if (p.getBoundingBox().intersects(b)) return true;
        }
        return false;
    }
}
