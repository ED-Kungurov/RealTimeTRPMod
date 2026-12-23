package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.Set;

public class InvokeDuplicitySpell extends Spell {

    public InvokeDuplicitySpell() {
        super(
                "invoke_duplicity",
                "Божественный канал: Двуличность (Invoke Duplicity)",
                MagicSchool.ILLUSION,
                0, // Cantrip level
                false, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY,
                0,
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null,
                45.0, // 45 feet = 15 blocks range
                null,
                Set.of(CharacterClass.CLERIC)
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
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (TrickeryCloneEntity.hasActiveClone(caster)) {
            // Already has clone: toggle control
            TrickeryCloneEntity.toggleCloneControl(caster);
        } else {
            // Create clone
            TrickeryCloneEntity.createClone(caster);
            // Start concentration
            SpellRegistry.startConcentration(caster, this);
        }
    }
}
