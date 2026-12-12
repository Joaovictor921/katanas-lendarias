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
        // one star barely scratches the ground, three stars tear it open
        double radius = Math.min(r * (t.tier() == 1 ? 0.7 : t.tier() == 2 ? 1.0 : 1.4), 26.0);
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

    // ------------------------------------------------------------------ impact of an ultimate

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** crater radius of an ultimate: 1 star tiny, 2 stars medium, 3 stars giant, the falling moon the biggest */
    public static double impactRadius(Theme t) {
        return t == Theme.LUNAR ? 60 : t.tier() == 3 ? 44 : t.tier() == 2 ? 17 : 6;
    }

    /**
     * The crater an ultimate leaves: a bowl lined with the katana's material, a raised rim of thrown earth and, for three stars,
     * a blast zone that flattens the forest around it. Spread over many ticks with a time budget so the game keeps running.
     */
    public static void impact(ServerLevel level, Vec3 c, Theme t) {
        if (!enabled(level)) {
            return;
        }
        double r = impactRadius(t);
        int reach = Mth.ceil(r * (t.tier() == 3 ? 2.1 : t.tier() == 2 ? 1.45 : 1.15));
        BlockPos o = BlockPos.containing(c);
        java.util.List<java.util.List<int[]>> rings = new java.util.ArrayList<>();
        for (int i = 0; i <= reach; i++) {
            rings.add(new java.util.ArrayList<>());
        }
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int d = (int) Math.sqrt(dx * dx + dz * dz);
                if (d <= reach) {
                    rings.get(d).add(new int[] {dx, dz});
                }
            }
        }
        java.util.List<int[]> order = new java.util.ArrayList<>();
        rings.forEach(order::addAll);
        double seed = level.random.nextDouble() * 10;
        impactStep(level, o, r, t, order, 0, 0, seed);
    }

    private static void impactStep(ServerLevel level, BlockPos o, double r, Theme t, java.util.List<int[]> order, int from, int age, double seed) {
        long end = System.nanoTime() + 14_000_000L;
        double wave = (age + 1) * Math.max(2.0, r / 10.0);
        int i = from;
        for (; i < order.size(); i++) {
            int[] q = order.get(i);
            double d = Math.sqrt(q[0] * q[0] + q[1] * q[1]);
            if (d > wave || (i & 7) == 0 && System.nanoTime() > end) {
                break;
            }
            column(level, o, r, t, q[0], q[1], d, seed);
        }
        if (i < order.size()) {
            final int next = i;
            KLPowers.later(level, 1, () -> impactStep(level, o, r, t, order, next, age + 1, seed));
        }
    }

    private static void column(ServerLevel level, BlockPos o, double r, Theme t, int dx, int dz, double d, double seed) {
        int x = o.getX() + dx, z = o.getZ() + dz;
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        RandomSource rnd = level.random;
        double a = Math.atan2(dz, dx);
        // an irregular outline: lobes and streaks of thrown earth
        double wob = 1 + 0.06 * Math.sin(a * 3 + seed) + 0.05 * Math.sin(a * 7 + seed * 2) + 0.03 * Math.sin(a * 13 + seed * 3);
        double k = d / (r * wob);
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        if (k < 1) {
            double depth = r * (t.tier() == 1 ? 0.5 : 0.4) * Math.pow(1 - k * k, 0.8) + rnd.nextDouble() * 0.9;
            int floor = Math.max(level.getMinBuildHeight() + 1, Mth.floor(o.getY() - depth));
            // hills close to the impact vanish completely, a mountain or a cave roof is only hollowed out
            int roof = top - o.getY() > r * 1.5 + 12 ? o.getY() + Mth.ceil(r * Math.sqrt(1 - k * k)) : top;
            boolean sea = !level.getFluidState(p.set(x, Math.min(top, roof), z)).isEmpty() && level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock;
            int seaTop = top;
            for (int y = Math.min(top, roof); y > floor; y--) {
                p.set(x, y, z);
                BlockState s = level.getBlockState(p);
                if (s.isAir() || sea && s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock || !breakable(level, p, s)) {
                    continue;
                }
                boolean water = sea && y <= seaTop || t == Theme.TIDE && y < o.getY() - 1;
                level.setBlock(p, water ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), QUIET);
            }
            for (int n = 0; n < 2; n++) {
                p.set(x, floor - n, z);
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && s.getFluidState().isEmpty() && breakable(level, p, s) && rnd.nextDouble() < (n == 0 ? 1.15 - k * 0.75 : 0.5 - k * 0.5)) {
                    level.setBlock(p, lining(t, rnd, k, x, z), QUIET);
                }
            }
            p.set(x, floor + 1, z);
            if (fiery(t) && rnd.nextInt(36) == 0 && level.getBlockState(p).isAir() && level.getBlockState(p.below()).isSolidRender(level, p.below())) {
                level.setBlock(p, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
            }
            if (sea || k > 0.9) {
                // water and sand on the edge start moving again
                for (int y = Math.min(top, o.getY() + 12); y >= floor; y--) {
                    for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        BlockPos b = new BlockPos(x, y, z).relative(dir);
                        if (level.hasChunk(b.getX() >> 4, b.getZ() >> 4)) {
                            var f = level.getFluidState(b);
                            if (!f.isEmpty() && level.getBlockState(b.relative(dir.getOpposite())).isAir()) {
                                level.scheduleTick(b, f.getType(), 10 + rnd.nextInt(30));
                            }
                        }
                    }
                }
            }
            return;
        }
        if (t.tier() == 1) {
            return;
        }
        // outside: the forest is blown away, earth piles up on the rim
        boolean near = k < 1.45;
        for (int n = 0; n < 48; n++) {
            p.set(x, top, z);
            BlockState s = level.getBlockState(p);
            boolean leaves = s.is(net.minecraft.tags.BlockTags.LEAVES), log = s.is(net.minecraft.tags.BlockTags.LOGS);
            boolean plant = !s.isAir() && s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty();
            if (!s.isAir() && !leaves && !log && !plant || top <= level.getMinBuildHeight() || level.getBlockEntity(p) != null) {
                break;
            }
            if ((leaves || plant || log) && !com.katanaslendarias.compat.VanguardCompat.isProtected(level, p)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
            }
            top--;
        }
        p.set(x, top, z);
        BlockState ground = level.getBlockState(p);
        if (!breakable(level, p, ground) || !ground.getFluidState().isEmpty() || !ground.isSolidRender(level, p)) {
            return;
        }
        if (near) {
            double ray = 0.55 + 0.45 * Math.sin(a * 9 + seed) * Math.sin(a * 4 + seed * 3) + rnd.nextDouble() * 0.35;
            double h = r * 0.075 * Math.pow(Math.max(0, 1 - (k - 1) / 0.45), 1.6) * ray;
            int n = Mth.floor(h + rnd.nextDouble() * 0.6);
            for (int y = 1; y <= n; y++) {
                p.set(x, top + y, z);
                if (!level.getBlockState(p).isAir()) {
                    break;
                }
                level.setBlock(p, rnd.nextInt(5) == 0 ? lining(t, rnd, 0.9, x, z) : y == n && rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : ejecta(ground, rnd), QUIET);
            }
            top += Math.max(0, n);
        } else if (ground.is(Blocks.GRASS_BLOCK) && rnd.nextDouble() < 1.9 - k * 0.8) {
            level.setBlock(p, rnd.nextInt(3) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState(), QUIET);
        }
        p.set(x, top + 1, z);
        if (fiery(t) && rnd.nextInt(60) == 0 && level.getBlockState(p).isAir()) {
            level.setBlock(p, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static BlockState ejecta(BlockState ground, RandomSource rnd) {
        if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.MYCELIUM)) {
            return rnd.nextInt(4) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        }
        // falling blocks on the rim would keep sliding: use their solid kin
        if (ground.getBlock() instanceof net.minecraft.world.level.block.FallingBlock) {
            return ground.is(Blocks.GRAVEL) ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState();
        }
        return ground;
    }

    private static boolean fiery(Theme t) {
        return t == Theme.INFERNO || t == Theme.DRAGON || t == Theme.ATOMIC || t == Theme.LUNAR || t == Theme.AURUM;
    }

    /** what the bowl is made of; k is 0 in the middle, 1 at the edge */
    private static BlockState lining(Theme t, RandomSource rnd, double k, int x, int z) {
        Block[] m = switch (t) {
            case FROST -> new Block[] {Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK};
            case CRYSTAL -> new Block[] {Blocks.AMETHYST_BLOCK, Blocks.AMETHYST_BLOCK, Blocks.CALCITE, Blocks.SMOOTH_BASALT};
            case NATURE -> new Block[] {Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL};
            case TIDE -> new Block[] {Blocks.CLAY, Blocks.PRISMARINE, Blocks.MUD, Blocks.STONE};
            case VOID, GRAVITY, SHADOW -> new Block[] {Blocks.SCULK, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE};
            case PURPLE -> new Block[] {Blocks.AMETHYST_BLOCK, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE};
            case VENOM -> new Block[] {Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.MUD};
            case CRIMSON -> new Block[] {Blocks.NETHERRACK, Blocks.NETHER_WART_BLOCK, Blocks.BLACKSTONE, Blocks.NETHERRACK};
            case INFERNO, DRAGON, ATOMIC, LUNAR, AURUM -> k < 0.55
                ? new Block[] {Blocks.MAGMA_BLOCK, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE}
                : new Block[] {Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.TUFF};
            default -> new Block[] {Blocks.COBBLESTONE, Blocks.TUFF, Blocks.COARSE_DIRT, Blocks.ANDESITE, Blocks.STONE};
        };
        // patches and veins instead of a checkerboard
        double n = 0.5 + (Math.sin(x * 0.29 + Math.sin(z * 0.21) * 2) + Math.sin(z * 0.33 + Math.sin(x * 0.17) * 2.4)) * 0.27 + (rnd.nextDouble() - 0.5) * 0.3;
        return m[Mth.clamp((int) (n * m.length), 0, m.length - 1)].defaultBlockState();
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
        return hardness >= 0 && hardness < 50.0F && !com.katanaslendarias.compat.VanguardCompat.isProtected(level, p);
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
