package com.dndmod.dndmod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Простой D&D-эффект состояния (Restrained, Prone, Stunned, Unconscious, Incapacitated).
 * Боевые правила применяются централизованно через ModEffects, WeaponManager,
 * SpellCombatHelper, CastSpellPacket и CustomSpellRuntimeManager.
 */
public class SimpleConditionEffect extends MobEffect {
    public SimpleConditionEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
