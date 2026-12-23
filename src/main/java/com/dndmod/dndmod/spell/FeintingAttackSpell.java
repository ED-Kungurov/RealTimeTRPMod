package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class FeintingAttackSpell extends Spell {
    public FeintingAttackSpell() {
        super(
                "feinting_attack",
                "Атака с финтом (Feinting Attack)",
                MagicSchool.EVOCATION,
                0, // Cantrip level so no spell slot consumed
                false, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit
                null,
                13.5, // Range = 13.5 feet (4.5 blocks)
                DamageType.FORCE,
                Set.of(CharacterClass.WARRIOR)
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

        // Sound effect
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        // NBT on caster
        caster.getPersistentData().putString("FeintingAttackTarget", target.getStringUUID());
        caster.getPersistentData().putLong("FeintingAttackExpiry", caster.level().getGameTime() + 240); // 12 seconds = 240 ticks

        String logMsg = "Атака с финтом: Потрачена кость превосходства. Вы совершили финт против " + target.getName().getString() + ".";
        CombatLogManager.logAndSync(logMsg, caster);
    }
}
