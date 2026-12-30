package com.dndmod.dndmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Декоративный блок морозной/снежной волны для ледяных AoE-эффектов (например, Конус холода).
 * Не имеет коллизии и отсутствует в меню креатива, но отбрасывает реальную тень на землю под волной.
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

    // ФИКС БАГА: После включения теней на frost_wave 6 диагональных волнистых плоскостей (±45°) стали полностью чёрными,
    // тогда как грани core_cube оставались светлыми.
    // ПРИЧИНА СБОЯ: Снятие .noOcclusion() и getOcclusionShape = Shapes.block() делали isSolidRender = true,
    // а getLightBlock = 15 обнулял внутренний уровень света в самом блоке pos. Грани core_cube с cullface брали
    // свет из соседнего воздуха (15), а диагональные плоскости без cullface читали внутренний свет блока (0).
    // РЕШЕНИЕ: Возвращаем .noOcclusion() и убираем Shapes.block(), а getLightBlock = 3 ослабляет свет постепенно:
    // конус в 3–5 блоков по-прежнему отбрасывает густую тень на землю, но внешние диагональные плоскости сохраняют свет (~12).
    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 3;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.55F;
    }
}
