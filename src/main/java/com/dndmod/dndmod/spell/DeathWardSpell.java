package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class DeathWardSpell extends Spell {
    public DeathWardSpell() {
        super(
                "death_ward",
                "Защита от смерти (Death Ward)",
                MagicSchool.ABJURATION,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                false, // Material (no materials)
                ItemStack.EMPTY, 0,
                false, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 13.5 feet (same as invisibility)
                null, // Damage type
                Set.of(CharacterClass.CLERIC, CharacterClass.PALADIN)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        // Cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.ILLUSIONER_PREPARE_MIRROR, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.0f);

        // Apply Death Ward ticks on target and sync it
        target.getPersistentData().putLong("DeathWardExpiry", target.level().getGameTime() + 576000);
        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "DeathWardTicks", 576000); // 8 hours = 576000 ticks

        CombatLogManager.logAndSync("Spell [Death Ward]: Наложено на " + target.getName().getString() + " на 8 часов.", caster);
        if (target instanceof ServerPlayer targetPlayer) {
            CombatLogManager.logAndSync("Spell [Death Ward]: На вас наложено Защита от смерти на 8 часов.", targetPlayer);
        }
    }
}
