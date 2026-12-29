package com.dndmod.dndmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Декоративный блок морозной/снежной волны для ледяных AoE-эффектов (например, Конус холода).
 * Не имеет коллизии и отсутствует в меню креатива, но отбрасывает и принимает тени как обычный
 * сплошной снежный блок (блокирует небесный свет, включает AO и направленное затенение граней).
 * Наследует страховку авто-очистки через AoEWaveEffectManager и отсечение внутренних
 * граней между соседними блоками frost_wave из {@link FireWaveBlock}.
 */
public class FrostWaveBlock extends FireWaveBlock {

    public FrostWaveBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.2F;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }
}
