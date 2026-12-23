package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/**
 * Фальшивый двойник (Mislead) — Illusion Level 5, Concentration (up to 1 hour).
 *
 * На вашем месте появляется двойник (используется механика Trickery Domain, но без возможности каста заклинаний).
 * Вы становитесь невидимым (накладывается невидимость 1 уровня на время концентрации или до первой атаки).
 * Сразу после появления клон повторяет действия игрока на момент каста (бег, прыжок и т.д.).
 * Пока активен, повторный каст заклинания без расхода ячеек переносит сознание в клона и обратно.
 * При возвращении в исходное тело клон продолжает делать то, что игрок делал в его облике.
 */
public class MisleadSpell extends Spell {

    public MisleadSpell() {
        super(
                "mislead",
                "Фальшивый двойник (Mislead)",
                MagicSchool.ILLUSION,
                5, // Level 5
                false, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY,
                0,
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null,
                0.0, // Self
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (TrickeryCloneEntity.hasActiveClone(caster)) {
            // Already has clone: toggle control
            TrickeryCloneEntity.toggleCloneControl(caster);
        } else {
            // Create clone at player's exact position
            TrickeryCloneEntity.createClone(caster, true, true);

            // Apply invisibility to caster
            caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.INVISIBILITY,
                    72000,
                    0,
                    false,
                    false,
                    true
            ));

            CompoundTag casterTag = caster.getPersistentData();
            casterTag.putBoolean("InvisibleBySpell", true);
            casterTag.putString("InvisibilityCaster", caster.getStringUUID());
            casterTag.putBoolean("MisleadInvisibilityActive", true);

            ListTag targetList = new ListTag();
            targetList.add(StringTag.valueOf(caster.getStringUUID()));
            casterTag.put("InvisibilityTargets", targetList);

            // Start concentration
            SpellRegistry.startConcentration(caster, this);
        }
    }
}
