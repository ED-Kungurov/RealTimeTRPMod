package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Set;

/**
 * Hunter's Mark / Метка охотника — Divination Level 1, Concentration (up to 1 hour).
 *
 * Effects while active:
 *   1. +1d6 weapon damage on marked target (handled in ModEvents weapon attack event).
 *   2. Concentration tracked in player NBT: "ActiveConcentrationSpell" = "hunters_mark",
 *      "HuntersMarkTarget" = targetUUID.
 *
 * Concentration breaks when:
 *   a) Player dies
 *   b) Player casts another concentration spell
 *   c) Player takes damage and fails CON save (DC = max(10, floor(dmg/2)))
 *
 * When marked target's HP drops to 0:
 *   - Concentration is NOT broken.
 *   - "HuntersMarkCanRecast" is set true — next cast of this spell costs no slot.
 *
 * Targeting: uses ClientSpellTargetingManager single-target mode (same glow system as Magic Missile).
 * Server-side: targets list contains exactly one entity.
 */
public class HuntersMarkSpell extends Spell {

    public HuntersMarkSpell() {
        super(
                "hunters_mark",
                "Метка охотника (Hunter's Mark)",
                MagicSchool.DIVINATION,
                1,      // Spell level 1
                true,   // Verbal
                false,  // Somatic
                false,  // Material
                null, 0,
                true,   // Requires Concentration
                false,  // Ritual
                true,   // Guaranteed (debuff mark, no attack roll)
                null,   // No saving throw
                225.0,  // 45 blocks = 225 feet
                DamageType.FORCE, // damage type tagged for the +1d6 bonus
                Set.of(CharacterClass.RANGER)
        );
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target_mark"), true);
            return;
        }

        // ── Free recast after target died ──────────────────────────────────────
        // If HuntersMarkCanRecast is set, no slot was spent — the spell was already
        // "running". We just redirect the mark to the new target.
        boolean freeRecast = caster.getPersistentData().getBoolean("HuntersMarkCanRecast");
        caster.getPersistentData().remove("HuntersMarkCanRecast");

        LivingEntity target = targets.get(0);
        caster.getPersistentData().putString("HuntersMarkTarget", target.getStringUUID());

        // Start (or keep) concentration
        SpellRegistry.startConcentration(caster, this);

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.ARROW_HIT_PLAYER,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.45F);
        if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    target.getX(), target.getY() + target.getBbHeight() * 0.7, target.getZ(),
                    10, 0.3, 0.3, 0.3, 0.03);
        }

        String recastNote = freeRecast ? " (бесплатный перезаряд)" : "";
        CombatLogManager.logAndSync(
                "Метка охотника помечает " + target.getName().getString() + recastNote +
                " — +1к6 урона оружием по этой цели",
                caster);
    }
}
