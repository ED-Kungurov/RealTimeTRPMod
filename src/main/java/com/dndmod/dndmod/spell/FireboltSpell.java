package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Set;

public class FireboltSpell extends Spell {
    public FireboltSpell() {
        super(
                "firebolt",
                "Огненный снаряд (Firebolt)",
                MagicSchool.EVOCATION,
                0,
                true, true, false, null, 0,
                false, false, false, null,
                180.0,
                DamageType.FIRE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        SpellRaycastHelper.TargetResult resolved = SpellRaycastHelper.resolveSingleTarget(caster, this, targets, targetBlockPos);
        LivingEntity target = resolved.target();

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 1.2f);

        SpellCombatHelper.spawnParticleBeam(caster, caster.getEyePosition().subtract(0, 0.2, 0), resolved.endPos(), ParticleTypes.FLAME, 2);

        if (target == null || !target.isAlive()) return;

        SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(caster, data, target, "Firebolt", null);
        if (outcome.hit()) {
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0f, 1.2f);
            SpellCombatHelper.spawnImpactParticles(caster, target, ParticleTypes.FLAME, 10, 0.2, 0.1);

            int playerLvl = data.getLevel();
            int diceCount = (playerLvl >= 11) ? 3 : (playerLvl >= 5 ? 2 : 1);
            if (outcome.critical()) {
                diceCount *= 2;
            }
            int dmg = 0;
            for (int i = 0; i < diceCount; i++) {
                dmg += WeaponManager.roll(10);
            }
            dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, dmg);
            SpellCombatHelper.applySpellDamage(caster, target, this, DamageType.FIRE, dmg, outcome.critical());
        }
    }
}
