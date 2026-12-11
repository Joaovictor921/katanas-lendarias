package com.katanaslendarias.combat;

import com.katanaslendarias.item.Theme;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Powers and ultimates tear up the ground: craters, flying debris and themed leftovers (ice, fire, moss...).
 * Follows the "mobGriefing" game rule, never touches containers/block entities or unbreakable blocks.
 */
public final class KLTerrain {
    private static final int MAX_BLOCKS = 12000;

    private KLTerrain() {
    }

    public static boolean enabled(ServerLevel level) {
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    /** a crater of radius r around c; big ones are carved shell by shell over a few ticks */
    public static void crater(ServerLevel level, Vec3 c, double r, Theme t) {
        if (!enabled(level) || r <= 0.5) {
            return;
        }
        double radius = Math.min(r, 26.0);
        if (radius <= 6.0) {
            carve(level, c, radius, t, 0.0, radius + 1);
            return;
        }
        int shells = Mth.ceil(radius / 2.0);
        for (int k = 0; k < shells; k++) {
            final double from = k * 2.0;
            final double to = from + 2.0;
            KLPowers.later(level, 1 + k, () -> carve(level, c, radius, t, from, to));
        }
    }

    /** a straight trench from a to b (cannon shots, wave paths, ground splits) */
    public static void trench(ServerLevel level, Vec3 a, Vec3 b, double r, Theme t) {
        if (!enabled(level)) {
            return;
        }
        double len = a.distanceTo(b);
        int steps = Math.max(1, Mth.ceil(len / Math.max(1.0, r)));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.lerp(b, i / (double) steps);
            final int delay = i / 2;
            KLPowers.later(level, 1 + delay, () -> carve(level, p, r, t, 0.0, r + 1));
        }
    }

    private static boolean breakable(ServerLevel level, BlockPos p, BlockState s) {
        if (s.isAir() || level.getBlockEntity(p) != null) {
            return false;
        }
        float hardness = s.getDestroySpeed(level, p);
        return hardness >= 0 && hardness < 50.0F;
    }

    private static void carve(ServerLevel level, Vec3 c, double r, Theme t, double from, double to) {
        RandomSource rnd = level.random;
        BlockPos center = BlockPos.containing(c);
        int R = Mth.ceil(r);
        int count = 0;
        int flung = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -R; dx <= R; dx++) {
            for (int dy = -R; dy <= R; dy++) {
                for (int dz = -R; dz <= R; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz);
                    if (d < from || d >= to || d > r - rnd.nextDouble() * 1.3) {
                        continue;
                    }
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState s = level.getBlockState(p);
                    if (!breakable(level, p, s)) {
                        continue;
                    }
                    if (++count > MAX_BLOCKS) {
                        return;
                    }
                    BlockPos at = p.immutable();
                    switch (t) {
                        case FROST -> {
                            // the core shatters, the rim freezes
                            if (d < r * 0.55) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            } else {
                                level.setBlock(at, rnd.nextInt(4) == 0 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        case NATURE -> {
                            if (d < r * 0.5) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            } else if (!s.getFluidState().isEmpty()) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            } else {
                                level.setBlock(at, rnd.nextBoolean() ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.ROOTED_DIRT.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        case VOID, GRAVITY, PURPLE, SHADOW, LUNAR -> level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        case CRYSTAL -> {
                            // the core shatters, the rim turns to crystal
                            if (d < r * 0.55 || !s.getFluidState().isEmpty()) {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            } else {
                                level.setBlock(at, rnd.nextInt(3) == 0 ? Blocks.CALCITE.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        default -> {
                            if (flung < 40 && d > r * 0.45 && rnd.nextInt(14) == 0 && s.getFluidState().isEmpty()) {
                                fling(level, at, s, at.getCenter().subtract(c), t == Theme.WIND ? 1.6 : 0.8);
                                flung++;
                            } else {
                                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                    }
                }
            }
        }
        if (t == Theme.INFERNO || t == Theme.DRAGON || t == Theme.ATOMIC) {
            scorch(level, center, R, t);
        }
    }

    /** the floor of a fire crater turns to magma/netherrack and burns */
    private static void scorch(ServerLevel level, BlockPos center, int R, Theme t) {
        RandomSource rnd = level.random;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                if (dx * dx + dz * dz > R * R || rnd.nextInt(3) != 0) {
                    continue;
                }
                for (int dy = R; dy >= -R - 2; dy--) {
                    BlockPos floor = center.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(floor);
                    if (!s.isAir() && level.getBlockState(floor.above()).isAir()) {
                        if (breakable(level, floor, s) && s.isSolidRender(level, floor)) {
                            level.setBlock(floor, t == Theme.ATOMIC ? Blocks.TUFF.defaultBlockState()
                                : rnd.nextBoolean() ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
                            if (t != Theme.ATOMIC && rnd.nextInt(3) == 0) {
                                level.setBlock(floor.above(), Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        break;
                    }
                }
            }
        }
    }

    /** throws a real block into the air; it vanishes when it lands */
    public static void fling(ServerLevel level, BlockPos pos, BlockState s, Vec3 away, double speed) {
        FallingBlockEntity fb = FallingBlockEntity.fall(level, pos, s);
        fb.disableDrop();
        Vec3 dir = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : away.normalize();
        fb.setDeltaMovement(dir.x * speed * 0.6, 0.6 + level.random.nextDouble() * speed * 0.6, dir.z * speed * 0.6);
        fb.hurtMarked = true;
    }

    /** a real spike of blocks growing out of the ground (only into air) */
    public static void spike(ServerLevel level, Vec3 ground, int height, BlockState body, BlockState tip) {
        if (!enabled(level)) {
            return;
        }
        BlockPos base = BlockPos.containing(ground.x, ground.y, ground.z);
        for (int y = 0; y < height; y++) {
            BlockPos p = base.above(y);
            if (!level.getBlockState(p).isAir()) {
                if (y == 0) {
                    continue;
                }
                return;
            }
            level.setBlock(p, y == height - 1 ? tip : body, Block.UPDATE_ALL);
        }
    }

    /** rips up to n surface blocks around c and returns the debris (for telekinesis-style ultimates) */
    public static java.util.List<FallingBlockEntity> rip(ServerLevel level, Vec3 c, double r, int n) {
        java.util.List<FallingBlockEntity> out = new java.util.ArrayList<>();
        if (!enabled(level)) {
            return out;
        }
        RandomSource rnd = level.random;
        for (int i = 0; i < n * 4 && out.size() < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double d = 2 + rnd.nextDouble() * r;
            int x = Mth.floor(c.x + Math.cos(a) * d);
            int z = Mth.floor(c.z + Math.sin(a) * d);
            BlockPos top = new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            BlockState s = level.getBlockState(top);
            if (!breakable(level, top, s) || !s.getFluidState().isEmpty()) {
                continue;
            }
            FallingBlockEntity fb = FallingBlockEntity.fall(level, top, s);
            fb.disableDrop();
            fb.setNoGravity(true);
            fb.setDeltaMovement(0, 0.25 + rnd.nextDouble() * 0.2, 0);
            fb.hurtMarked = true;
            out.add(fb);
        }
        return out;
    }
}
