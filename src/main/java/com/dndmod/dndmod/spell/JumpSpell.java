package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class JumpSpell extends Spell {
    public JumpSpell() {
        super(
                "jump",
                "Прыжок (Jump)",
                MagicSchool.TRANSMUTATION,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.RABBIT_FOOT), 0,
                false, // Concentration: false
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                13.5, // Touch range = 13.5 feet (4.5 blocks)
                null,
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.RANGER, CharacterClass.SORCERER)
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

        // Sound
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.RABBIT_JUMP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.BREEZE_JUMP, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.3f);

        // Apply ticks on target
        DamageRelations.setStatusTick(target, "JumpSpellTicks", 1200); // 1 minute = 1200 ticks

        // Particles
        try {
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CLOUD,
                        target.getX(), target.getY() + 0.2, target.getZ(),
                        8, 0.2, 0.1, 0.2, 0.05
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        CombatLogManager.logAndSync("Spell [Jump]: Наложено на " + target.getName().getString() + " на 1 минуту (высота и длина прыжков увеличены в 3 раза).", caster);
        if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
            CombatLogManager.logAndSync("Spell [Jump]: На вас наложено Прыжок на 1 минуту.", targetPlayer);
        }
    }
}
