package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class ThunderousSmiteSpell extends Spell {
    public ThunderousSmiteSpell() {
        super(
                "thunderous_smite",
                "Громовая кара (Thunderous smite)",
                MagicSchool.EVOCATION,
                1, // Level 1
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                true, // Concentration
                false, // Ritual
                true, // Self/Guaranteed hit
                null,
                0.0, // Self range
                com.dndmod.dndmod.weapon.DamageType.THUNDER,
                Set.of(CharacterClass.PALADIN)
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
        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        // Set smite active NBT on caster
        caster.getPersistentData().putInt("ThunderousSmiteActive", 1200); // 1 minute active

        // Sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                0.5f, 1.5f);

        // Particles
        try {
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                        caster.getX(), caster.getY() + 1.0, caster.getZ(),
                        5, 0.2, 0.2, 0.2, 0.05
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        CombatLogManager.logAndSync("Spell [Thunderous smite]: Наложено на себя на 1 минуту (Концентрация). Ваша следующая рукопашная атака нанесет дополнительный урон звуком.", caster);
    }
}
