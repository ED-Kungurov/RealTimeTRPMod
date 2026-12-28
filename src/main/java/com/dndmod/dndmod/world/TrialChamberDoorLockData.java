package com.dndmod.dndmod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Хранилище разблокированных медных дверей в камерах испытаний (Trial Chambers).
 * Сохраняется на уровне измерения: как только дверь взломана отмычкой (или поставлена игроком),
 * её нижняя координата запоминается навсегда, и дверь больше никогда не запирается при закрытии.
 */
public class TrialChamberDoorLockData extends SavedData {

    private static final String DATA_NAME = "dndmod_trial_chamber_doors";
    private static final String TAG_UNLOCKED_DOORS = "unlockedDoors";

    public static final SavedData.Factory<TrialChamberDoorLockData> FACTORY =
            new SavedData.Factory<>(TrialChamberDoorLockData::new, TrialChamberDoorLockData::load);

    private final Set<Long> unlockedDoorPositions = new HashSet<>();

    public TrialChamberDoorLockData() {
    }

    public static TrialChamberDoorLockData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    /**
     * Приводит координату верхней половины двери к нижней, чтобы обе половины считались одной дверью.
     */
    public static BlockPos normalizeDoorPos(BlockState state, BlockPos pos) {
        if (state != null && state.hasProperty(DoorBlock.HALF)
                && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }

    /**
     * Возвращает сложность (DC) взлома медной двери в зависимости от степени окисления.
     * Учитываются как обычные, так и вощёные (waxed) медные двери из ванильных камер испытаний.
     */
    public static int getCopperDoorLockDC(BlockState state) {
        if (state == null) {
            return 0;
        }
        Block block = state.getBlock();
        if (block == Blocks.COPPER_DOOR || block == Blocks.WAXED_COPPER_DOOR) {
            return 10;
        }
        if (block == Blocks.EXPOSED_COPPER_DOOR || block == Blocks.WAXED_EXPOSED_COPPER_DOOR) {
            return 13;
        }
        if (block == Blocks.WEATHERED_COPPER_DOOR || block == Blocks.WAXED_WEATHERED_COPPER_DOOR) {
            return 16;
        }
        if (block == Blocks.OXIDIZED_COPPER_DOOR || block == Blocks.WAXED_OXIDIZED_COPPER_DOOR) {
            return 20;
        }
        return 0;
    }

    public static boolean isInTrialChamber(ServerLevel level, BlockPos pos) {
        Map<Structure, ?> structures = level.structureManager().getAllStructuresAt(pos);
        if (structures.isEmpty()) {
            return false;
        }
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure : structures.keySet()) {
            ResourceLocation structId = registry.getKey(structure);
            if (structId != null && "minecraft:trial_chambers".equals(structId.toString())) {
                return true;
            }
        }
        return false;
    }

    public static int getLockedTrialChamberDoorDC(ServerLevel level, BlockPos pos, BlockState state) {
        if (state == null || !(state.getBlock() instanceof DoorBlock)) {
            return 0;
        }
        int dc = getCopperDoorLockDC(state);
        if (dc <= 0) {
            return 0;
        }
        BlockPos basePos = normalizeDoorPos(state, pos);
        if (get(level).isUnlocked(basePos)) {
            return 0;
        }
        if (!isInTrialChamber(level, basePos)) {
            return 0;
        }
        return dc;
    }

    public boolean isUnlocked(BlockPos basePos) {
        return unlockedDoorPositions.contains(basePos.asLong());
    }

    public void markUnlocked(BlockPos basePos) {
        if (unlockedDoorPositions.add(basePos.asLong())) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] arr = new long[unlockedDoorPositions.size()];
        int i = 0;
        for (Long posLong : unlockedDoorPositions) {
            arr[i++] = posLong;
        }
        tag.putLongArray(TAG_UNLOCKED_DOORS, arr);
        return tag;
    }

    public static TrialChamberDoorLockData load(CompoundTag tag, HolderLookup.Provider registries) {
        TrialChamberDoorLockData data = new TrialChamberDoorLockData();
        for (long posLong : tag.getLongArray(TAG_UNLOCKED_DOORS)) {
            data.unlockedDoorPositions.add(posLong);
        }
        return data;
    }
}
