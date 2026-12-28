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

public class TurnTheFaithlessSpell extends Spell {
    public TurnTheFaithlessSpell() {
        super(
                "turn_the_faithless",
                "Изгнание неверных (Turn the Faithless)",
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
                45.0, // Range = 45 feet (15 blocks)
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
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int chaMod = casterData.getAbilityModifier(AbilityType.CHARISMA);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + chaMod + profBonus;

        double radius = 15.0; // 15 blocks
        net.minecraft.world.phys.AABB area = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> undeadList = caster.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive() && entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
        );

        int affectedCount = 0;
        for (LivingEntity undead : undeadList) {
            // Check line of sight and hearing check (H)
            if (undead.hasLineOfSight(caster) && com.dndmod.dndmod.effect.ModEffects.canHear(undead)) {
                // БАГФИКС: Изгнание неверных накладывает испуг, но не устанавливало DndSaveVsFrightened.
                boolean saveSucceeded;
                undead.getPersistentData().putBoolean("DndSaveVsFrightened", true);
                try {
                    saveSucceeded = TurnTheUnholySpell.rollWisdomSave(undead, caster, dc, false);
                } finally {
                    undead.getPersistentData().remove("DndSaveVsFrightened");
                }
                if (!saveSucceeded) {
                    undead.getPersistentData().putInt("TurnedTicks", 1200); // 1 minute
                    undead.getPersistentData().putUUID("TurnedCasterUuid", caster.getUUID());
                    affectedCount++;

                    // Particles on turned
                    if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                                undead.getX(), undead.getY() + 1.0, undead.getZ(),
                                10, 0.3, 0.3, 0.3, 0.02);
                    }
                }
            }
        }

        // Sound effect
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        String logMsg = "Божественный канал: " + caster.getName().getString() + " использует Изгнание неверных. Изгнано существ: " + affectedCount + " из " + undeadList.size() + " в радиусе 15 блоков.";
        CombatLogManager.logAndSync(logMsg, caster);
    }

    @Override
    public boolean isHarmful() {
        return true;
    }
}
