package com.tunisiandelight.worldgen;

import com.mojang.serialization.Codec;
import com.tunisiandelight.block.DateClusterBlock;
import com.tunisiandelight.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Date palm: a bare trunk 6-9 logs tall topped by a crown of drooping fronds, with strands of
 * dates hanging under the crown.
 * <p>
 * Vanilla tree placers can't make that shape, so it is built here. Every frond touches the trunk
 * through other fronds (no diagonal-only links) and stays within 6 blocks of it, so the fronds
 * never decay on a living palm and decay normally once the trunk is chopped.
 */
public class DatePalmFeature extends Feature<NoneFeatureConfiguration> {

    public DatePalmFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        BlockState ground = level.getBlockState(origin.below());
        if (!ground.is(BlockTags.SAND) && !ground.is(BlockTags.DIRT)) {
            return false;
        }

        int height = 6 + random.nextInt(4);
        for (int y = 0; y <= height + 1; y++) {
            if (!TreeFeature.validTreePos(level, origin.above(y))) {
                return false;
            }
        }

        // Trunk
        BlockState log = ModBlocks.DATE_PALM_LOG.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        Set<BlockPos> logs = new LinkedHashSet<>();
        for (int y = 0; y < height; y++) {
            BlockPos p = origin.above(y);
            level.setBlock(p, log, 19);
            logs.add(p);
        }
        BlockPos top = origin.above(height - 1);

        // Crown: a tuft on top, then four straight arms and four diagonal arms that droop outward
        Set<BlockPos> fronds = new LinkedHashSet<>();
        fronds.add(top.above());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int dx = d.getStepX(), dz = d.getStepZ();
            fronds.add(top.offset(dx, 1, dz));
            fronds.add(top.offset(dx * 2, 1, dz * 2));
            fronds.add(top.offset(dx, 0, dz));
            fronds.add(top.offset(dx * 2, 0, dz * 2));
            fronds.add(top.offset(dx * 3, 0, dz * 3));
            fronds.add(top.offset(dx * 3, -1, dz * 3));
            fronds.add(top.offset(dx * 4, -1, dz * 4));
            if (random.nextInt(4) != 0) {
                fronds.add(top.offset(dx * 4, -2, dz * 4));
            }
        }
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                fronds.add(top.offset(sx, 0, sz));
                fronds.add(top.offset(sx * 2, 0, sz));
                fronds.add(top.offset(sx, 0, sz * 2));
                fronds.add(top.offset(sx * 2, 0, sz * 2));
                fronds.add(top.offset(sx * 2, -1, sz * 2));
                if (random.nextInt(3) != 0) {
                    fronds.add(top.offset(sx * 3, -1, sz * 2));
                    fronds.add(top.offset(sx * 2, -1, sz * 3));
                }
            }
        }

        // Leaf distance by breadth-first search from the trunk, so no frond starts out "decaying"
        Map<BlockPos, Integer> distance = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos p : fronds) {
            for (Direction d : Direction.values()) {
                if (logs.contains(p.relative(d))) {
                    distance.put(p, 1);
                    queue.add(p);
                    break;
                }
            }
        }
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            int next = distance.get(p) + 1;
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (fronds.contains(n) && !distance.containsKey(n)) {
                    distance.put(n, next);
                    queue.add(n);
                }
            }
        }
        BlockState frond = ModBlocks.DATE_PALM_FRONDS.get().defaultBlockState();
        for (BlockPos p : fronds) {
            Integer dist = distance.get(p);
            if (dist == null || dist >= LeavesBlock.DECAY_DISTANCE || !TreeFeature.validTreePos(level, p)) {
                continue;
            }
            level.setBlock(p, frond.setValue(LeavesBlock.DISTANCE, dist), 19);
        }

        // Date strands hang under the first frond of each straight arm, against the trunk
        boolean placedAny = false;
        BlockState cluster = ModBlocks.DATE_CLUSTER.get().defaultBlockState();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            boolean last = d == Direction.EAST && !placedAny;
            if (!last && random.nextInt(2) != 0) {
                continue;
            }
            BlockPos p = top.relative(d).below();
            if (level.isEmptyBlock(p) && level.getBlockState(p.above()).is(ModBlocks.DATE_PALM_FRONDS.get())) {
                // naturally generated palms may already carry ripening fruit
                level.setBlock(p, cluster.setValue(DateClusterBlock.AGE, random.nextInt(DateClusterBlock.MAX_AGE + 1)), 19);
                placedAny = true;
            }
        }
        return true;
    }
}
