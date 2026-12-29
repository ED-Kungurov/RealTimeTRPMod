package com.dndmod.dndmod.block;

/**
 * Декоративный блок морозной/снежной волны для ледяных AoE-эффектов (например, Конус холода).
 * Не имеет коллизии, даёт мягкое свечение 6 и отсутствует в меню креатива.
 * Наследует страховку авто-очистки через AoEWaveEffectManager и отсечение внутренних
 * граней между соседними блоками frost_wave из {@link FireWaveBlock}.
 */
public class FrostWaveBlock extends FireWaveBlock {

    public FrostWaveBlock(Properties properties) {
        super(properties);
    }
}
