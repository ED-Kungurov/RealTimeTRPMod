package com.dndmod.dndmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class EndTowerDestructionManager {

    private static class TowerTask {
        final ServerLevel level;
        final BlockPos center;
        int currentY;
        int ticksLeft;

        TowerTask(ServerLevel level, BlockPos center) {
            this.level = level;
            this.center = center;
            this.currentY = center.getY() + 5; // Start a few blocks above bedrock to catch iron bars / crystals
            this.ticksLeft = 0;
        }

        boolean tick() {
            if (ticksLeft > 0) {
                ticksLeft--;
                return true; // keep alive
            }

            // Destroy this layer
            destroyLayer(currentY);
            currentY--;
            ticksLeft = 2; // delay 2 ticks per layer

            // Keep going down until y = 50
            return currentY >= 50;
        }

        private void destroyLayer(int y) {
            int radius = 6; // spikes have radius up to 6
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x*x + z*z <= radius*radius) {
                        pos.set(center.getX() + x, y, center.getZ() + z);
                        BlockState state = level.getBlockState(pos);
                        if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK) || state.is(Blocks.IRON_BARS)) {
                            level.destroyBlock(pos, false); // destroy without default drops

                            // Visual effect & sound
                            if (level.random.nextFloat() < 0.15f) {
                                level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(state));
                            }

                            // Calculate outward vector from tower center
                            double dx = pos.getX() - center.getX();
                            double dz = pos.getZ() - center.getZ();
                            double dist = Math.sqrt(dx * dx + dz * dz);
                            
                            // 25% chance to drop crying obsidian block as falling block
                            if (level.random.nextFloat() < 0.25f) {
                                FallingBlockEntity falling = FallingBlockEntity.fall(
                                        level,
                                        pos.immutable(),
                                        Blocks.CRYING_OBSIDIAN.defaultBlockState()
                                );
                                
                                double vx, vz;
                                if (dist > 0.1) {
                                    vx = (dx / dist) * (0.35 + level.random.nextDouble() * 0.5);
                                    vz = (dz / dist) * (0.35 + level.random.nextDouble() * 0.5);
                                } else {
                                    double angle = level.random.nextDouble() * 2 * Math.PI;
                                    vx = Math.cos(angle) * (0.35 + level.random.nextDouble() * 0.5);
                                    vz = Math.sin(angle) * (0.35 + level.random.nextDouble() * 0.5);
                                }
                                falling.setDeltaMovement(
                                        vx,
                                        level.random.nextDouble() * 0.35 + 0.15,
                                        vz
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    private static final List<TowerTask> ACTIVE_TASKS = new ArrayList<>();

    public static void startDestruction(ServerLevel level, List<BlockPos> centers) {
        synchronized (ACTIVE_TASKS) {
            for (BlockPos center : centers) {
                ACTIVE_TASKS.add(new TowerTask(level, center));
            }
        }
    }

    public static void tick() {
        synchronized (ACTIVE_TASKS) {
            Iterator<TowerTask> iterator = ACTIVE_TASKS.iterator();
            while (iterator.hasNext()) {
                TowerTask task = iterator.next();
                if (!task.tick()) {
                    iterator.remove();
                }
            }
        }
    }

    public static List<BlockPos> findTowerCenters(ServerLevel level) {
        List<BlockPos> centers = new ArrayList<>();
        BlockPos centerPos = new BlockPos(0, 70, 0);
        int radius = 100;
        // Scan in a grid
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                // To find the bedrock top, we can scan from y = 105 down to 70
                for (int y = 105; y >= 70; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BEDROCK)) {
                        // Check if we already registered this tower (avoid duplicates from adjacent bedrock blocks)
                        boolean duplicate = false;
                        for (BlockPos existing : centers) {
                            if (existing.closerThan(p, 5)) {
                                duplicate = true;
                                break;
                            }
                        }
                        if (!duplicate) {
                            centers.add(p);
                        }
                        break; // go to next column
                    }
                }
            }
        }
        return centers;
    }
}
