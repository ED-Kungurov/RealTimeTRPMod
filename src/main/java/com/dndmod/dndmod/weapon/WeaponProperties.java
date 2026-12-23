package com.dndmod.dndmod.weapon;

import java.util.EnumSet;
import java.util.Set;

public class WeaponProperties {
    private final DamageFormula primaryDamage;
    private final DamageFormula alternativeDamage;
    private final double attackCooldownSlowdown;
    private final Set<WeaponTrait> traits;

    public WeaponProperties(DamageFormula primaryDamage, DamageFormula alternativeDamage, double attackCooldownSlowdown, WeaponTrait... traits) {
        this.primaryDamage = primaryDamage;
        this.alternativeDamage = alternativeDamage;
        this.attackCooldownSlowdown = attackCooldownSlowdown;
        this.traits = EnumSet.noneOf(WeaponTrait.class);
        for (WeaponTrait trait : traits) {
            this.traits.add(trait);
        }
    }

    public WeaponProperties(DamageFormula primaryDamage, DamageFormula alternativeDamage, WeaponTrait... traits) {
        this(primaryDamage, alternativeDamage, 2.0, traits);
    }

    public DamageFormula getPrimaryDamage() {
        return primaryDamage;
    }

    public DamageFormula getAlternativeDamage() {
        return alternativeDamage;
    }

    public double getAttackCooldownSlowdown() {
        return attackCooldownSlowdown;
    }

    public Set<WeaponTrait> getTraits() {
        return traits;
    }

    public boolean hasTrait(WeaponTrait trait) {
        return traits.contains(trait);
    }
}
