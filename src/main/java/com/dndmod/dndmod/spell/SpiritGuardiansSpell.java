package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;
import java.util.Set;

public class SpiritGuardiansSpell extends Spell {
    public SpiritGuardiansSpell() {
        super(
                "spirit_guardians",
                "Духовные стражи (Spirit Guardians)",
                MagicSchool.CONJURATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.GLOW_INK_SAC), 0,
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // Saving throw
                0.0, // Self (0.0 feet range)
                DamageType.RADIANT,
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(CharacterCapability.getCharacterData(caster).getCharacterClass());
        CharacterData data = CharacterCapability.getCharacterData(caster);
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        // Store spell stats on caster for active cylinder ticks
        caster.getPersistentData().putInt("SpiritGuardiansCastLevel", castLevel);
        caster.getPersistentData().putInt("SpiritGuardiansDC", dc);

        // Sound of activation
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.1f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EVOKER_PREPARE_SUMMON, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.2f);

        // Start concentration on self
        SpellRegistry.startConcentration(caster, this);

        CombatLogManager.logAndSync("Spell [Spirit Guardians]: Наложено на себя на 10 минут (Концентрация).", caster);
    }
}
