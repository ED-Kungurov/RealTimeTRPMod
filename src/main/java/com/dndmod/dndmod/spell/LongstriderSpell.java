package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class LongstriderSpell extends Spell {
    public LongstriderSpell() {
        super(
                "longstrider",
                "Скороход (Longstrider)",
                MagicSchool.TRANSMUTATION,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.DIRT), 0,
                false, // Requires Concentration: false
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // No saving throw
                13.5, // Touch range = 13.5 feet (4.5 blocks)
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.RANGER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;

        // Play cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.HORSE_GALLOP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.5f);

        // Apply to up to castLevel targets
        int targetsCount = 0;
        for (LivingEntity target : targets) {
            if (targetsCount >= castLevel) break;

            // Set LongstriderTicks = 72000 (1 hour)
            com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "LongstriderTicks", 72000);

            // Particles
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        target.getX(), target.getY() + 0.5, target.getZ(),
                        15,
                        0.4, 0.4, 0.4,
                        0.15
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            String logMsg = "Spell [Longstrider]: Скорость существа " + target.getName().getString() + " увеличена на 33% на 1 час.";
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
                CombatLogManager.logAndSync("Spell [Longstrider]: Ваша скорость увеличена на 33% на 1 час.", targetPlayer);
            }

            targetsCount++;
        }
    }
}
