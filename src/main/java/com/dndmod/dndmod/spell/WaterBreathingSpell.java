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

public class WaterBreathingSpell extends Spell {
    public WaterBreathingSpell() {
        super(
                "water_breathing",
                "Подводное дыхание (Water Breathing)",
                MagicSchool.TRANSMUTATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.SEAGRASS), 0,
                false, // Concentration
                true, // Ritual
                true, // Guaranteed hit (buff)
                null, // Saving throw
                45.0, // 45 feet = 15 blocks
                DamageType.FORCE,
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.RANGER, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.GENERIC_SPLASH, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.0f);

        for (LivingEntity target : targets) {
            // Give target water breathing effect for 24 hours (1728000 ticks)
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WATER_BREATHING,
                    1728000, 0, false, false, true
            ));

            // Particles on target
            try {
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.BUBBLE,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        12, 0.3, 0.5, 0.3, 0.05
                );
            } catch (Exception e) {
                // ignore
            }

            String logMsg = "Spell [Water Breathing]: Наложено на " + target.getName().getString() + " на 24 часа.";
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
                CombatLogManager.logAndSync("Spell [Water Breathing]: На вас наложено Подводное дыхание на 24 часа.", targetPlayer);
            }
        }
    }
}
