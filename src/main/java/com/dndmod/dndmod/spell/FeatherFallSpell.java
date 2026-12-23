package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class FeatherFallSpell extends Spell {
    public FeatherFallSpell() {
        super(
                "feather_fall",
                "Падение пёрышком (Feather Fall)",
                MagicSchool.TRANSMUTATION,
                1, // Level 1
                true, // Verbal
                false, // Somatic
                true, // Material
                new ItemStack(Items.FEATHER), 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (buff)
                null, // Saving throw
                90.0, // 30 blocks = 90 feet
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.SORCERER)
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
                net.minecraft.sounds.SoundEvents.PHANTOM_FLAP, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 0.8f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.2f);

        for (LivingEntity target : targets) {
            // Apply Slow Falling for 1 minute (1200 ticks)
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING,
                    1200, // 1 minute
                    0,
                    false,
                    false,
                    true
                ));

            // Particles around target
            try {
                double cx = target.getX();
                double cy = target.getY();
                double cz = target.getZ();
                
                // Spawn particles on server
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CLOUD,
                        cx, cy + 1.0, cz,
                        15,
                        0.4, 0.4, 0.4,
                        0.02
                );
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            CombatLogManager.logAndSync("Spell [Feather Fall]: Наложено на " + target.getName().getString() + " на 1 минуту.", caster);
        }
    }
}
