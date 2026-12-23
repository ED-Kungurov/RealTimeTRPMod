package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class HealingWordSpell extends Spell {
    public HealingWordSpell() {
        super(
                "healing_word",
                "Лечащее слово (Healing Word)",
                MagicSchool.EVOCATION,
                1, // Level 1
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires Concentration: false
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // No saving throw
                90.0, // Range = 90.0 feet (30 blocks)
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.DRUID, CharacterClass.CLERIC)
        );
    }

    @Override
    public boolean isHealingSpell() {
        return true;
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    private boolean isUndeadOrConstruct(LivingEntity entity) {
        if (entity.isInvertedHealAndHarm()) return true;
        if (entity instanceof net.minecraft.world.entity.animal.IronGolem) return true;
        if (entity instanceof net.minecraft.world.entity.animal.SnowGolem) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        return path.contains("golem") || path.contains("undead");
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        if (isUndeadOrConstruct(target)) {
            String rejectMsg = "Spell [Healing Word]: Лечащее слово не действует на нежить и конструктов (" + target.getName().getString() + ").";
            CombatLogManager.logAndSync(rejectMsg, caster);
            return;
        }

        // Play sound
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.4f);
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS,
                0.6f, 1.2f);

        // Reset Blessed Healer check flag
        caster.getPersistentData().remove("BlessedHealerTriggeredThisCast");

        // Calculate healing: 1d4 per level of slot + modifier
        int healRoll = 0;
        if (target.getPersistentData().getBoolean("BeaconOfHopeActive")) {
            healRoll = castLevel * 4;
        } else {
            for (int i = 0; i < castLevel; i++) {
                healRoll += WeaponManager.roll(4);
            }
        }

        CharacterData data = CharacterCapability.getCharacterData(caster);
        int mod = 0;
        if (data != null) {
            mod = data.getAbilityModifier(SpellRegistry.getSpellcastingAbility(data.getCharacterClass()));
        }
        int baseHeal = healRoll + mod;

        // Perform healing via healTarget which automatically applies Life Domain (Disciple of Life & Blessed Healer) features
        int finalHeal = Spell.healTarget(caster, target, baseHeal, this, castLevel);

        // Spawns chimes/glow particles
        try {
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.GLOW,
                    target.getX(), target.getY() + 1.0, target.getZ(),
                    10,
                    0.3, 0.4, 0.3,
                    0.05
            );
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        String logMsg = "Spell [Healing Word]: " + caster.getName().getString() + " вылечил " + target.getName().getString() +
                " на " + finalHeal + " ОЗ (ячейка уровня " + castLevel + ", бросок: " + healRoll + " + модификатор: " + mod + ").";
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
            CombatLogManager.logAndSync("Spell [Healing Word]: Вас вылечили на " + finalHeal + " ОЗ.", targetPlayer);
        }
    }
}
