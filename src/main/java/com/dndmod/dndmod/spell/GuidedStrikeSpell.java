package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.Set;

/**
 * Умение Направленный удар (Guided Strike).
 * Бонусное действие, активируется на следующую атаку (+10 к попаданию, тратит заряд Божественного канала только при промахе).
 */
public class GuidedStrikeSpell extends Spell {
    public GuidedStrikeSpell() {
        super(
                "guided_strike",
                "Божественный канал: Направленный удар",
                MagicSchool.ABJURATION,
                0,
                false, false, false,
                ItemStack.EMPTY, 0,
                false, false, true,
                null,
                0.0, // Self/Instant
                null,
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public boolean isBonusAction() {
        return false;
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
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int cdCharges = casterData.getClassResourceCharges();
        if (cdCharges <= 0) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_channel_divinity"), true);
            return;
        }

        caster.getPersistentData().putBoolean("GuidedStrikeActive", true);
        
        String logMsg = "Направленный удар: способность подготовлена на следующую атаку. +10 к попаданию при промахе (потратит 1 заряд Божественного канала).";
        CombatLogManager.logAndSync(logMsg, caster);
    }
}
