package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.entity.MagicMissileProjectile;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class MagicMissileSpell extends Spell {

    public MagicMissileSpell() {
        super(
                "magic_missile",
                "Волшебные стрелы (Magic Missile)",
                MagicSchool.EVOCATION,
                1,     // Spell level 1
                true,  // Verbal
                true,  // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true,  // Guaranteed hit
                null,  // Saving throw
                120.0, // 120 feet = 24 blocks
                DamageType.FORCE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER, CharacterClass.BARD)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        int missiles = 3 + (castLevel - 1); // 3 at level 1, +1 per upcast level
        double range  = getSpellRange(caster, this);

        CombatLogManager.logAndSync(
                "Каст Волшебных стрел (" + missiles + " снарядов) на " + targets.size() + " целей", caster);

        // Missiles are spawned all at once but each carries a launchDelayTicks =
        // i × MagicMissileProjectile.LAUNCH_INTERVAL_TICKS so they appear and
        // arrive sequentially, bypassing Minecraft's invincibility frame limit.
        for (int i = 0; i < missiles; i++) {
            LivingEntity target = targets.get(Math.min(i, targets.size() - 1));

            MagicMissileProjectile missile =
                    MagicMissileProjectile.create(caster, target, range, i, castLevel);

            caster.level().addFreshEntity(missile);
        }
    }
}
