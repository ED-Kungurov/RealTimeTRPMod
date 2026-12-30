package com.dndmod.dndmod.block;

import com.dndmod.dndmod.spell.custom.CustomWorldMagicManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Блок клубящейся магической тьмы (перерисовка FrostWaveBlock в цветах чернильного мешочка).
 * Заполняет всю сферу заклинания «Тьма», отбрасывает тень без затемнения диагональных граней
 * и не добавляется в меню креатива. В отличие от FireWaveBlock/FrostWaveBlock, проверяет
 * принадлежность позиции менеджеру активных зон Тьмы ({@link CustomWorldMagicManager}),
 * а не AoEWaveEffectManager, чтобы блоки не исчезали раньше окончания концентрации.
 */
public class DarknessSmokeBlock extends FrostWaveBlock {

    private static final int SAFETY_CHECK_TICKS = 60;

    public DarknessSmokeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, SAFETY_CHECK_TICKS);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Если сервер перезапустился/упал посреди действия Тьмы, бесхозный блок автоматически самоуничтожается.
        if (!CustomWorldMagicManager.isDarknessBlockPos(level.dimension(), pos)) {
            level.removeBlock(pos, false);
        } else {
            level.scheduleTick(pos, this, SAFETY_CHECK_TICKS);
        }
    }
}
