package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class AbjureEnemySpell extends Spell {
    public AbjureEnemySpell() {
        super(
                "abjure_enemy",
                "Порицание врага (Abjure Enemy)",
                MagicSchool.ABJURATION,
                0, // Level 0
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                90.0, // Range = 90 feet (30 blocks)
                null, // Damage type
                Set.of(CharacterClass.PALADIN)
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

        if (!com.dndmod.dndmod.effect.ModEffects.canSee(caster)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.caster_blinded"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int chaMod = casterData.getAbilityModifier(AbilityType.CHARISMA);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + chaMod + profBonus;

        boolean forceDisadv = isFiendOrUndead(target);

        // БАГФИКС: Порицание врага накладывает испуг, но не устанавливало DndSaveVsFrightened для проверок преимуществ.
        // ПРИЧИНА: Из-за отсутствия флага Храбрый и Стальная воля не работали против этого заклинания.
        boolean saveSucceeded;
        target.getPersistentData().putBoolean("DndSaveVsFrightened", true);
        try {
            saveSucceeded = TurnTheUnholySpell.rollWisdomSave(target, caster, dc, forceDisadv);
        } finally {
            target.getPersistentData().remove("DndSaveVsFrightened");
        }

        if (saveSucceeded) {
            // Particles and sounds for successful save
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.ANVIL_PLACE, net.minecraft.sounds.SoundSource.PLAYERS,
                    0.5f, 1.5f);
        } else {
            // Apply frightened MobEffect
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    com.dndmod.dndmod.effect.ModEffects.FRIGHTENED,
                    1200, // 1 minute
                    0,
                    false, // ambient
                    true,  // showParticles
                    true   // showIcon
            ));
            target.getPersistentData().putUUID("FrightenedSource", caster.getUUID());

            // Sound and particles for fright
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.PHANTOM_BITE, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 0.8f);

            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER,
                        target.getX(), target.getY() + 1.5, target.getZ(),
                        10, 0.3, 0.3, 0.3, 0.1);
            }

            String logMsg = "Божественный канал: " + caster.getName().getString() + " испугал " + target.getName().getString() + " на 1 минуту с помощью Порицания врага.";
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync(logMsg, sp);
            }
        }
    }

    @Override
    public boolean isHarmful() {
        return true;
    }

    public static boolean isFiendOrUndead(LivingEntity entity) {
        if (entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)) {
            return true;
        }
        String name = entity.getType().getDescriptionId().toLowerCase();
        if (name.contains("blaze") || name.contains("ghast") || name.contains("magma_cube") ||
            name.contains("wither") || name.contains("piglin") || name.contains("hoglin") ||
            name.contains("demon") || name.contains("devil") || name.contains("fiend")) {
            return true;
        }
        return false;
    }
}
