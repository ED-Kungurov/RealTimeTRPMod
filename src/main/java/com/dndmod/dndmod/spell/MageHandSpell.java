package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/**
 * Волшебная рука (Mage Hand) — Заговор, Школа Вызова.
 * Время накладывания: 1 действие | Дистанция: 30 футов | Компоненты: В, С | Длительность: 1 минута.
 * Повторное нажатие, пока рука жива, переносит игрока на прямое управление рукой (и обратно).
 */
public class MageHandSpell extends Spell {

    public MageHandSpell() {
        super(
                "mage_hand",
                "Волшебная рука (Mage Hand)",
                MagicSchool.CONJURATION,
                0, // Заговор
                true, // Вербальный
                true, // Соматический
                false, // Материальный
                ItemStack.EMPTY,
                0,
                false, // Без концентрации
                false, // Не ритуал
                true, // Гарантированное появление
                null,
                30.0, // 30 футов = 10 блоков
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() {
        return AoEShape.NONE;
    }

    @Override
    public double getAoESizeFeet() {
        return 0;
    }

    @Override
    public boolean isSelfTargetableOnAirRightClick() {
        return true;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        MageHandManager.summonOrToggleControl(caster, targetBlockPos);
    }
}
