package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class DivinePunishmentSpell extends Spell {
    public DivinePunishmentSpell() {
        super(
                "divine_punishment",
                "Божественная кара (Divine Punishment)",
                MagicSchool.EVOCATION,
                1, // Level 1
                false, // Verbal: none
                false, // Somatic: none
                false, // Material: none
                ItemStack.EMPTY, 0,
                false, // Concentration: none
                false, // Ritual: none
                true, // Guaranteed hit
                null, // Saving throw
                0.0, // Range: self
                DamageType.RADIANT,
                Set.of(CharacterClass.PALADIN)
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
        // БАГФИКС: Подсказка «Божественной кары» была захардкожена на русском через Component.literal.
        // ПРИЧИНА: Отсутствовал ключ локализации message.dndmod.divine_punishment_melee_hint.
        caster.displayClientMessage(Component.translatable("message.dndmod.divine_punishment_melee_hint"), true);
    }
}
