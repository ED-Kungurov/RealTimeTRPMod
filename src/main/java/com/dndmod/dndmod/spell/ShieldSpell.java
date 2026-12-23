package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class ShieldSpell extends Spell {
    public ShieldSpell() {
        super(
                "shield",
                "Щит (Shield)",
                MagicSchool.ABJURATION,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit/self buff
                null, // Saving throw
                0.0, // Self
                com.dndmod.dndmod.weapon.DamageType.FORCE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(caster, "ShieldSpellTicks", 120); // 6 seconds
        CombatLogManager.logAndSync("Spell Shield: Вы наложили на себя магический щит (+5 к КД на 6 секунд)", caster);
    }
}
